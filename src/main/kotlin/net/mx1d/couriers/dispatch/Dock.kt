package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.core.UUIDUtil
import net.minecraft.server.permissions.Permissions
import net.minecraft.util.StringRepresentable
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.Vec3
import net.mx1d.couriers.items.UpgradeItem
import net.mx1d.couriers.registry.ModComponents
import net.mx1d.couriers.registry.ModItems
import net.neoforged.neoforge.transfer.DelegatingResourceHandler
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler
import net.neoforged.neoforge.transfer.item.ItemResource
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler
import net.neoforged.neoforge.transfer.transaction.TransactionContext
import java.util.Locale
import java.util.Optional
import java.util.UUID
import kotlin.math.min

data class Member(val id: UUID, val name: String) {
    companion object {
        val CODEC: Codec<Member> = RecordCodecBuilder.create {
            it.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
                Codec.STRING.fieldOf("name").forGetter(Member::name)
            ).apply(it, ::Member)
        }
    }
}

enum class DockStatus : StringRepresentable {
    IDLE, AIRBORNE, NO_DRONE, NO_ROUTES, NO_SKY, HOLD_FULL, NO_ITEMS, CHARGING, TOO_FAR, TARGET_FULL, TARGET_GONE, NO_ACCESS;

    override fun getSerializedName() = name.lowercase(Locale.ROOT)
}

// everything a dock owns. It lives in the CourierNetwork instead of the block entity, so docks keep working in unloaded chunks
class Dock(val id: Int, val pos: BlockPos, var name: String, val owner: Member?) {
    val members = mutableListOf<Member>()
    val routes = mutableListOf<Route>()
    val served = HashMap<Int, Long>()
    var nextRoute = 1

    // cargo that came back with the drone and still has to fit into the storage
    val hold = mutableListOf<ItemStack>()

    // hoppers and pipes can always fill a dock, but anyone can put one next to it
    var extraction = false

    var airborne = false
    var openSky = true
    var status = DockStatus.IDLE
    var onChange: () -> Unit = {}

    val storage = Slots(STORAGE_SLOTS)
    val droneSlot = Slots(1) { !airborne && it.`is`(ModItems.DRONE.get()) }
    val upgrades = Slots(UPGRADE_SLOTS, 1) { it.item is UpgradeItem }
    val energy = object : SimpleEnergyHandler(ENERGY, ENERGY_INPUT, 0) {
        override fun onEnergyChanged(previousAmount: Int) = onChange()
    }

    val automation = Automation { owner == null || extraction }
    val intake = Automation { owner == null }

    // the tenths shown on the dock and the map. Can be more than full after a range upgrade was taken out
    val charge get() = (battery * 10 / stats.battery).coerceAtMost(10)

    val pad get() = Vec3(pos.x + 0.5, pos.y + PAD_HEIGHT, pos.z + 0.5)
    val hover get() = pad.add(0.0, HOVER_HEIGHT, 0.0)

    val stats: DroneStats
        get() {
            val kinds = upgrades.copyToList().mapNotNull { (it.item as? UpgradeItem)?.kind }.groupingBy { it }.eachCount()
            return DroneStats(
                kinds[UpgradeItem.Kind.SPEED] ?: 0,
                kinds[UpgradeItem.Kind.CARGO] ?: 0,
                kinds[UpgradeItem.Kind.RANGE] ?: 0
            )
        }

    var drone: ItemStack
        get() = droneSlot.getResource(0).toStack()
        set(value) = droneSlot.set(0, ItemResource.of(value), value.count)

    val battery get() = drone.getOrDefault(ModComponents.BATTERY.get(), 0)

    fun allows(id: UUID) = owner == null || owner.id == id || members.any { it.id == id }

    fun allows(player: Player) = allows(player.uuid) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)

    fun allows(other: Dock) = other.owner == null || allows(other.owner.id)

    fun canManage(player: Player) = owner == null || owner.id == player.uuid || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)

    fun charge() {
        val stack = drone
        if (stack.isEmpty || energy.amountAsInt == 0) return

        val battery = battery
        val moved = min(min(CHARGE_RATE, energy.amountAsInt), stats.battery - battery)
        if (moved <= 0) return

        energy.set(energy.amountAsInt - moved)
        stack.set(ModComponents.BATTERY.get(), battery + moved)
        drone = stack
    }

    fun contents(): List<ItemStack> =
        (storage.copyToList() + droneSlot.copyToList() + upgrades.copyToList() + hold).filterNot { it.isEmpty }

    inner class Slots(size: Int, private val limit: Int = 99, private val accepts: (ItemResource) -> Boolean = { true }) : ItemStacksResourceHandler(size) {
        override fun isValid(index: Int, resource: ItemResource) = accepts(resource)
        override fun getCapacity(index: Int, resource: ItemResource) = min(limit, super.getCapacity(index, resource))
        override fun onContentsChanged(index: Int, previousContents: ItemStack) = onChange()

        fun load(saved: List<ItemStack>) = saved.take(size()).forEachIndexed { index, stack -> stacks[index] = stack }
    }

    // the storage as hoppers and pipes see it
    inner class Automation(private val mayExtract: () -> Boolean) : DelegatingResourceHandler<ItemResource>(storage) {
        override fun extract(index: Int, resource: ItemResource, amount: Int, transaction: TransactionContext) =
            if (mayExtract()) super.extract(index, resource, amount, transaction) else 0

        override fun extract(resource: ItemResource, amount: Int, transaction: TransactionContext) =
            if (mayExtract()) super.extract(resource, amount, transaction) else 0
    }

    companion object {
        const val STORAGE_SLOTS = 18
        const val UPGRADE_SLOTS = 3
        const val ENERGY = 100_000
        const val ENERGY_INPUT = 1000
        const val CHARGE_RATE = 100
        const val PAD_HEIGHT = 0.75
        const val HOVER_HEIGHT = 1.5
        const val MAX_NAME = 32
        const val MAX_MEMBERS = 32

        val STACK_CODEC: Codec<ItemStack> = TolerantCodec(ItemStack.OPTIONAL_CODEC, ItemStack.EMPTY)

        val CODEC: Codec<Dock> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("id").forGetter(Dock::id),
                BlockPos.CODEC.fieldOf("pos").forGetter(Dock::pos),
                Codec.STRING.fieldOf("name").forGetter(Dock::name),
                Member.CODEC.optionalFieldOf("owner").forGetter { dock -> Optional.ofNullable(dock.owner) },
                Member.CODEC.listOf().fieldOf("members").forGetter(Dock::members),
                Route.CODEC.listOf().fieldOf("routes").forGetter(Dock::routes),
                Codec.INT.fieldOf("next_route").forGetter(Dock::nextRoute),
                STACK_CODEC.listOf().fieldOf("hold").forGetter(Dock::hold),
                STACK_CODEC.listOf().fieldOf("storage").forGetter { dock -> dock.storage.copyToList() },
                STACK_CODEC.fieldOf("drone").forGetter { dock -> dock.drone },
                STACK_CODEC.listOf().fieldOf("upgrades").forGetter { dock -> dock.upgrades.copyToList() },
                Codec.INT.fieldOf("energy").forGetter { dock -> dock.energy.amountAsInt },
                Codec.BOOL.optionalFieldOf("extraction", false).forGetter(Dock::extraction)
            ).apply(it) { id, pos, name, owner, members, routes, nextRoute, hold, storage, drone, upgrades, energy, extraction ->
                Dock(id, pos, name, owner.orElse(null)).apply {
                    this.members.addAll(members)
                    this.routes.addAll(routes)
                    this.nextRoute = nextRoute
                    this.hold.addAll(hold.filterNot { stack -> stack.isEmpty })
                    this.storage.load(storage)
                    this.droneSlot.load(listOf(drone))
                    this.upgrades.load(upgrades)
                    this.extraction = extraction
                    this.energy.set(energy.coerceIn(0, ENERGY))
                }
            }
        }
    }
}
