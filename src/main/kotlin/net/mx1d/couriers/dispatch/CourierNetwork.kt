package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.SectionPos
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Mth
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.entities.DroneEntity
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModParticles
import net.mx1d.couriers.registry.ModSounds
import net.mx1d.couriers.registry.ModTriggers
import net.neoforged.neoforge.transfer.item.ItemResource

// all docks and flights of one dimension. Flights are simulated here without loading a single chunk,
// drones only turn into entities where the chunk is already ticking
class CourierNetwork(private val level: ServerLevel) : SavedData() {
    private val docks = LinkedHashMap<Int, Dock>()
    private val byPos = HashMap<BlockPos, Dock>()
    private val airborne = LinkedHashMap<Int, Flight>()
    private val entities = HashMap<Int, DroneEntity>()
    private val dispatcher = Dispatcher(this)
    private var nextId = 1
    private var plansLeft = 0

    val flights: Collection<Flight> get() = airborne.values
    val map = MapFeed(level, this)
    val time get() = level.gameTime

    private constructor(level: ServerLevel, nextId: Int, docks: List<Dock>, flights: List<Flight>) : this(level) {
        this.nextId = nextId
        docks.forEach(::register)
        flights.forEach {
            airborne[it.id] = it
            dock(it.home)?.airborne = true
        }
    }

    fun dock(id: Int): Dock? = docks[id]

    fun dockAt(pos: BlockPos): Dock? = byPos[pos]

    fun docksFor(player: Player) = docks.values.filter { it.allows(player) }

    fun mayControl(player: Player, flight: Flight) =
        dock(flight.home)?.allows(player) ?: (flight.owner == null || flight.owner.id == player.uuid)

    fun ownedBy(player: Player) = docks.values.count { it.owner?.id == player.uuid }

    fun createDock(pos: BlockPos, owner: Member?): Dock {
        byPos[pos]?.let(::removeDock)

        val id = nextId++
        return Dock(id, pos.immutable(), "Dock $id", owner).also {
            it.openSky = hasOpenSky(it)
            register(it)
            level.invalidateCapabilities(it.pos)
            setDirty()
        }
    }

    // flights notice on their own that a dock is gone
    fun removeDock(dock: Dock) {
        docks.remove(dock.id)
        byPos.remove(dock.pos)
        level.invalidateCapabilities(dock.pos)
        drop(dock.contents(), Vec3.atCenterOf(dock.pos), null)
        setDirty()
    }

    fun saveRoute(dock: Dock, player: Player, route: Route) {
        val target = dock(route.target) ?: return
        if (target === dock || !target.allows(player)) return
        if (route.batch !in 1..Route.MAX_BATCH || route.priority !in 0..Route.MAX_PRIORITY) return

        val items = route.filter.items.map { if (route.filter.exact) it else ItemResource.of(it.item) }.distinct()
        if (!items.all { it.isEmpty || canSave(it) }) return

        val checked = route.copy(filter = route.filter.copy(items = items))
        val index = dock.routes.indexOfFirst { it.id == route.id }
        when {
            index >= 0 -> dock.routes[index] = checked
            route.id == 0 && dock.routes.size < Route.MAX_PER_DOCK -> dock.routes.add(checked.copy(id = dock.nextRoute++))
            else -> return
        }
        setDirty()
    }

    // components from a client can be valid in a packet and still not survive being saved
    private fun canSave(item: ItemResource): Boolean {
        val ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE)
        val tag = ItemResource.CODEC.encodeStart(ops, item).result().orElse(null) ?: return false
        return tag.sizeInBytes() <= MAX_FILTER_ITEM_BYTES && ItemResource.CODEC.parse(ops, tag).result().orElse(null) == item
    }

    fun deleteRoute(dock: Dock, id: Int) {
        if (!dock.routes.removeIf { it.id == id }) return
        dock.served.remove(id)
        setDirty()
    }

    // keeps a rush of takeoffs from slowing down the server, the rest leaves a moment later
    fun mayPlan() = plansLeft-- > 0

    fun plan(from: Vec3, to: Vec3) = PathPlanner(::surface).plan(from, to)

    fun tick() {
        if (!level.tickRateManager().runsNormally()) return

        plansLeft = PLANS_PER_TICK
        docks.values.toList().forEach { dock ->
            dock.charge()
            if ((level.gameTime + dock.id) % DISPATCH_INTERVAL == 0L) update(dock)
        }
        airborne.values.toList().forEach(::update)
        map.tick()
    }

    private fun update(dock: Dock) {
        if (level.isLoaded(dock.pos)) {
            if (!level.getBlockState(dock.pos).`is`(ModBlocks.DOCK.get())) return removeDock(dock)
            dock.openSky = hasOpenSky(dock)
        }

        if (dock.hold.isNotEmpty()) {
            val left = Cargo.unload(dock.hold, dock.storage)
            dock.hold.clear()
            dock.hold.addAll(left)
            setDirty()
        }

        if (airborne.values.none { it.heading == dock.id && it.remaining < AIRSPACE }) {
            dispatcher.next(dock)?.let { launch(dock, it) }
        }
    }

    private fun launch(dock: Dock, order: Dispatcher.Order) {
        val flight = Flight(
            nextId++, dock.id, dock.pos, order.target.id, dock.owner,
            dock.stats, dock.drone, dock.battery.toDouble(), order.path, order.cargo
        )

        dock.airborne = true
        dock.status = DockStatus.AIRBORNE
        dock.drone = ItemStack.EMPTY
        dock.served[order.route.id] = level.gameTime
        airborne[flight.id] = flight

        setDirty()
        map.send(flight)
        play(ModSounds.TAKEOFF.get(), flight.position)
        showEntity(flight)
    }

    private fun update(flight: Flight) {
        setDirty()
        when (flight.phase) {
            Flight.Phase.OUTBOUND -> {
                if (flight.target !in docks) return turnBack(flight)

                move(flight)
                if (flight.arrived) {
                    flight.phase = Flight.Phase.UNLOADING
                    flight.timer = UNLOAD_TICKS
                }
            }

            Flight.Phase.UNLOADING -> {
                val target = dock(flight.target) ?: return turnBack(flight)
                if (--flight.timer == UNLOAD_TICKS / 2) deliver(flight, target)
                if (flight.timer <= 0) return turnBack(flight)
            }

            Flight.Phase.RETURNING -> {
                move(flight)
                if (flight.arrived && land(flight)) return
            }
        }
        showEntity(flight)
    }

    private fun move(flight: Flight) {
        if (entities[flight.id] != null && level.gameTime % REPLAN_INTERVAL == 0L) avoidTerrain(flight)

        // drones that head for the same dock queue up above it
        val ahead = airborne.values
            .filter { it !== flight && it.heading == flight.heading }
            .filter { it.remaining < flight.remaining || it.remaining == flight.remaining && it.id < flight.id }
            .maxOfOrNull { it.remaining }
        val limit = if (ahead == null || flight.remaining > APPROACH) 0.0 else ahead + QUEUE_GAP
        flight.advance(flight.path.length - limit)
    }

    // the path may cross terrain that wasn't loaded when it was planned
    private fun avoidTerrain(flight: Flight) {
        val planner = PathPlanner(::surface)
        if (flight.remaining < LOOK_AHEAD || planner.isClear(flight.path, flight.travelled, flight.travelled + LOOK_AHEAD)) return

        flight.follow(planner.plan(flight.position, flight.path.end))
        map.send(flight)
    }

    private fun deliver(flight: Flight, target: Dock) {
        val before = Cargo.count(flight.cargo)
        flight.cargo = Cargo.unload(flight.cargo, target.storage)
        val delivered = before - Cargo.count(flight.cargo)
        if (delivered == 0) return

        val owner = dock(flight.home)?.owner?.let { level.getPlayerByUUID(it.id) }
        ModTriggers.DELIVERY.get().trigger(owner, delivered, flight.homePos.distManhattan(target.pos))

        play(ModSounds.UNLOAD.get(), flight.position)
        level.sendParticles(ModParticles.SPARK.get(), target.pad.x, target.pad.y + 0.5, target.pad.z, 14, 0.2, 0.35, 0.2, 0.01)
    }

    private fun turnBack(flight: Flight) {
        val home = dock(flight.home)?.pad ?: Vec3.atBottomCenterOf(flight.homePos)
        // a path that changed on the way doesn't start at home anymore
        val sameWay = flight.arrived && flight.path.start == home
        flight.follow(if (sameWay) flight.path.reversed() else plan(flight.position, home))
        flight.phase = Flight.Phase.RETURNING
        map.send(flight)
    }

    private fun land(flight: Flight): Boolean {
        val home = dock(flight.home)
        if (home == null) {
            // nobody is around to pick anything up while the chunk is unloaded, so wait
            if (!level.isLoaded(flight.homePos)) return false
            drop(flight.cargo + flight.droneItem(), flight.position, flight.owner)
        } else {
            home.airborne = false
            home.hold.addAll(flight.cargo)
            if (home.drone.isEmpty) home.drone = flight.droneItem() else home.hold.add(flight.droneItem())
            play(ModSounds.LAND.get(), flight.position)
        }
        end(flight)
        return true
    }

    fun flight(id: Int): Flight? = airborne[id]

    // the drone was destroyed. Its cargo only falls to the ground if someone with access did it, otherwise it goes back home
    fun crash(flight: Flight, dropCargo: Boolean) {
        if (flight.id !in airborne) return

        val home = dock(flight.home)
        val pos = flight.position
        val overVoid = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(pos.x), Mth.floor(pos.z)) <= level.minY
        // nowhere to put the cargo, so the network just sends out a new entity
        if (home == null && overVoid) {
            entities.remove(flight.id)?.discard()
            return
        }

        val lost = flight.cargo + flight.droneItem()
        home?.airborne = false
        when {
            dropCargo && !overVoid -> drop(lost, pos, null)
            home == null -> drop(lost, pos, flight.owner)
            else -> home.hold.addAll(lost)
        }
        play(ModSounds.CRASH.get(), pos)
        end(flight)
    }

    private fun end(flight: Flight) {
        airborne.remove(flight.id)
        entities.remove(flight.id)?.discard()
        setDirty()
        map.remove(flight)
    }

    private fun showEntity(flight: Flight) {
        val pos = flight.position
        val visible = level.isPositionEntityTicking(BlockPos.containing(pos))
        val entity = entities[flight.id]

        if (entity != null && !entity.isRemoved) {
            if (visible) return entity.follow(flight)
            entity.discard()
        }
        entities.remove(flight.id)

        if (visible) {
            entities[flight.id] = DroneEntity(level, flight).also(level::addFreshEntity)
        }
    }

    private fun drop(stacks: List<ItemStack>, pos: Vec3, owner: Member?) = stacks.forEach {
        level.addFreshEntity(ItemEntity(level, pos.x, pos.y, pos.z, it.copy()).apply {
            setDefaultPickUpDelay()
            setUnlimitedLifetime()
            owner?.let { setTarget(it.id) }
        })
    }

    private fun play(sound: SoundEvent, pos: Vec3) = level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, 1f, 1f)

    private fun register(dock: Dock) {
        docks[dock.id] = dock
        byPos[dock.pos] = dock
        dock.onChange = ::setDirty
    }

    private fun hasOpenSky(dock: Dock) =
        !level.dimensionType().hasCeiling && level.getHeight(Heightmap.Types.MOTION_BLOCKING, dock.pos.x, dock.pos.z) <= dock.pos.y + 1

    private fun surface(x: Int, z: Int): Int? =
        level.chunkSource.getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))
            ?.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)?.plus(1)

    companion object {
        private const val DISPATCH_INTERVAL = 20
        private const val PLANS_PER_TICK = 2
        private const val REPLAN_INTERVAL = 20
        private const val MAX_FILTER_ITEM_BYTES = 4096
        private const val UNLOAD_TICKS = 40
        private const val LOOK_AHEAD = 40.0
        private const val AIRSPACE = 8.0
        private const val APPROACH = 16.0
        private const val QUEUE_GAP = 2.5

        private fun codec(level: ServerLevel): Codec<CourierNetwork> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("next_id").forGetter { network -> network.nextId },
                Dock.CODEC.listOf().fieldOf("docks").forGetter { network -> network.docks.values.toList() },
                Flight.CODEC.listOf().fieldOf("flights").forGetter { network -> network.airborne.values.toList() }
            ).apply(it) { nextId, docks, flights -> CourierNetwork(level, nextId, docks, flights) }
        }

        val TYPE = SavedDataType(
            Couriers.id("network"),
            SavedDataType.Factory { level -> CourierNetwork(requireNotNull(level)) },
            SavedDataType.Factory { level -> codec(requireNotNull(level)) }
        )

        fun get(level: ServerLevel): CourierNetwork = level.dataStorage.computeIfAbsent(TYPE)
    }
}
