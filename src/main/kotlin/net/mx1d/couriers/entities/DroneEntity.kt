package net.mx1d.couriers.entities

import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.DamageTypeTags
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.InterpolationHandler
import net.minecraft.world.entity.LinearInterpolationHandler
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.Config
import net.mx1d.couriers.blocks.DockBlock
import net.mx1d.couriers.blocks.DockBlockEntity
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.registry.ModEntities
import net.mx1d.couriers.registry.ModItems

// shows a flight to players. It is never saved, the network spawns a new one whenever it is needed
class DroneEntity(type: EntityType<out DroneEntity>, level: Level) : Entity(type, level) {
    private var flightId = 0
    private var health = MAX_HEALTH

    val stats get() = DroneStats(entityData.get(SPEED), entityData.get(CARGO), entityData.get(RANGE))
    val loaded: Boolean get() = entityData.get(LOADED)

    // smoothed on the client, leans the model into its flight
    var lean = 0f
        private set
    var oldLean = 0f
        private set
    val pose = DronePose()
    var hurtTime = 0
        private set

    init {
        noPhysics = true
        isNoGravity = true
    }

    constructor(level: ServerLevel, flight: Flight) : this(ModEntities.DRONE.get(), level) {
        flightId = flight.id
        entityData.set(SPEED, flight.stats.speed)
        entityData.set(CARGO, flight.stats.cargo)
        entityData.set(RANGE, flight.stats.range)
        yRot = headingOf(level, flight) ?: 0f
        snapTo(flight.position, yRot, 0f)
        follow(flight)
    }

    override fun defineSynchedData(builder: SynchedEntityData.Builder) {
        builder.define(SPEED, 0)
        builder.define(CARGO, 0)
        builder.define(RANGE, 0)
        builder.define(LOADED, false)
    }

    fun follow(flight: Flight) {
        setPos(flight.position)
        headingOf(level(), flight)?.let { yRot = Mth.approachDegrees(yRot, it, 12f) }
        entityData.set(LOADED, flight.cargo.isNotEmpty())
    }

    // null while it only moves up or down. Above its own dock it lines up with the pad
    private fun headingOf(level: Level, flight: Flight): Float? {
        val ahead = flight.path.at(flight.travelled + 1.5).subtract(flight.position)
        if (ahead.horizontalDistanceSqr() < 0.1) {
            if (!flight.homePos.closerToCenterThan(flight.position, 8.0)) return null
            return level.getBlockState(flight.homePos).getOptionalValue(DockBlock.FACING).orElse(null)?.toYRot()
        }
        return (Mth.atan2(ahead.z, ahead.x) * Mth.RAD_TO_DEG).toFloat() - 90f
    }

    override fun tick() {
        super.tick()
        if (!level().isClientSide) return

        oldLean = lean
        val speed = Vec3(x - xo, 0.0, z - zo).length().toFloat()
        lean = Mth.lerp(0.2f, lean, (speed * 0.7f).coerceAtMost(0.45f))
        if (hurtTime > 0) hurtTime--

        val overDock = (0..3).any { level().getBlockState(blockPosition().below(it)).block is DockBlock }
        if (tickCount <= 1 && !overDock) pose.skipToFlight()
        pose.tick(true, overDock)

        val ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ)
        if (y - ground < 3 && random.nextInt(3) == 0) {
            val angle = random.nextFloat() * Mth.TWO_PI
            val (dx, dz) = Mth.cos(angle.toDouble()).toDouble() to Mth.sin(angle.toDouble()).toDouble()
            level().addParticle(ParticleTypes.CLOUD, x + dx * 0.6, ground + 0.1, z + dz * 0.6, dx * 0.08, 0.0, dz * 0.08)
        }
    }

    override fun onClientRemoval() {
        super.onClientRemoval()
        val dock = level().getBlockEntity(blockPosition()) ?: level().getBlockEntity(blockPosition().below())
        if (dock !is DockBlockEntity) return

        val height = y - dock.blockPos.y - Dock.PAD_HEIGHT
        if (height < 0.7) dock.pose.land(pose, height.toFloat().coerceAtLeast(0f))
    }

    override fun createInterpolationHandler(): InterpolationHandler = LinearInterpolationHandler.create(this, 3)

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float): Boolean {
        val network = CourierNetwork.get(level)
        val flight = network.flight(flightId) ?: return false

        val allowed = mayDestroy(source.entity as? Player, network, flight)
        if (!allowed && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false

        health -= damage
        level.broadcastEntityEvent(this, HIT)
        if (health <= 0) network.crash(flight, allowed)
        return true
    }

    // creepers and fire count as strangers too, or they could be used to get at someone's cargo
    private fun mayDestroy(player: Player?, network: CourierNetwork, flight: Flight): Boolean {
        if (flight.owner == null || Config.strangersCanShootDrones.get()) return true
        return player != null && network.mayControl(player, flight)
    }

    override fun handleEntityEvent(id: Byte) {
        if (id == HIT) hurtTime = 10 else super.handleEntityEvent(id)
    }

    override fun kill(level: ServerLevel) {
        val network = CourierNetwork.get(level)
        network.flight(flightId)?.let { network.crash(it, false) } ?: discard()
    }

    override fun isPickable() = !isRemoved

    override fun getPickResult(): ItemStack = ModItems.DRONE.get().defaultInstance

    override fun getMovementEmission() = MovementEmission.NONE

    override fun isIgnoringBlockTriggers() = true

    override fun shouldRenderAtSqrDistance(distance: Double) = distance < RENDER_DISTANCE * RENDER_DISTANCE

    override fun checkFallDamage(ya: Double, onGround: Boolean, onState: BlockState, pos: BlockPos) {}

    override fun readAdditionalSaveData(input: ValueInput) {}

    override fun addAdditionalSaveData(output: ValueOutput) {}

    companion object {
        private const val MAX_HEALTH = 10f
        private const val RENDER_DISTANCE = 160.0
        private const val HIT: Byte = 100

        private val SPEED: EntityDataAccessor<Int> = SynchedEntityData.defineId(DroneEntity::class.java, EntityDataSerializers.INT)
        private val CARGO: EntityDataAccessor<Int> = SynchedEntityData.defineId(DroneEntity::class.java, EntityDataSerializers.INT)
        private val RANGE: EntityDataAccessor<Int> = SynchedEntityData.defineId(DroneEntity::class.java, EntityDataSerializers.INT)
        private val LOADED: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(DroneEntity::class.java, EntityDataSerializers.BOOLEAN)
    }
}
