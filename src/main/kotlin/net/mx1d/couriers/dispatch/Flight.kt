package net.mx1d.couriers.dispatch

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.BlockPos
import net.minecraft.util.StringRepresentable
import net.minecraft.world.item.ItemStack
import net.mx1d.couriers.registry.ModComponents
import net.mx1d.couriers.registry.ModItems
import java.util.Locale
import java.util.Optional

// a drone in the air together with everything it carries. The entity players see is only a copy of this
class Flight(
    val id: Int,
    val home: Int,
    val homePos: BlockPos,
    val target: Int,
    val owner: Member?,
    val stats: DroneStats,
    private val drone: ItemStack,
    var battery: Double,
    var path: FlightPath,
    var cargo: List<ItemStack>
) {
    enum class Phase : StringRepresentable {
        OUTBOUND, UNLOADING, RETURNING;

        override fun getSerializedName() = name.lowercase(Locale.ROOT)

        companion object {
            val CODEC: Codec<Phase> = StringRepresentable.fromEnum(Phase::values)
        }
    }

    var phase = Phase.OUTBOUND
    var travelled = 0.0
    var timer = 0

    val position get() = path.at(travelled)
    val remaining get() = path.length - travelled
    val arrived get() = travelled >= path.length
    val heading get() = if (phase == Phase.RETURNING) home else target

    // an empty battery never strands a drone, it just limps home
    fun advance(limit: Double) {
        val cruise = if (battery > 0) stats.cruise else stats.cruise * 0.4
        val next = (travelled + path.step(travelled, cruise)).coerceAtMost(limit)
        if (next <= travelled) return

        battery = (battery - (next - travelled) * stats.energyPerBlock).coerceAtLeast(0.0)
        travelled = next
    }

    fun follow(path: FlightPath) {
        this.path = path
        travelled = 0.0
    }

    fun droneItem(): ItemStack = drone.copy().apply { set(ModComponents.BATTERY.get(), battery.toInt()) }

    companion object {
        private val DRONE_CODEC = TolerantCodec(ItemStack.CODEC, ItemStack(ModItems.DRONE.get()))

        val CODEC: Codec<Flight> = RecordCodecBuilder.create {
            it.group(
                Codec.INT.fieldOf("id").forGetter(Flight::id),
                Codec.INT.fieldOf("home").forGetter(Flight::home),
                BlockPos.CODEC.fieldOf("home_pos").forGetter(Flight::homePos),
                Codec.INT.fieldOf("target").forGetter(Flight::target),
                Member.CODEC.optionalFieldOf("owner").forGetter { flight -> Optional.ofNullable(flight.owner) },
                DroneStats.CODEC.fieldOf("stats").forGetter(Flight::stats),
                DRONE_CODEC.fieldOf("drone").forGetter(Flight::droneItem),
                Codec.DOUBLE.fieldOf("battery").forGetter(Flight::battery),
                FlightPath.CODEC.fieldOf("path").forGetter(Flight::path),
                Dock.STACK_CODEC.listOf().fieldOf("cargo").forGetter(Flight::cargo),
                Phase.CODEC.fieldOf("phase").forGetter(Flight::phase),
                Codec.DOUBLE.fieldOf("travelled").forGetter(Flight::travelled),
                Codec.INT.fieldOf("timer").forGetter(Flight::timer)
            ).apply(it) { id, home, homePos, target, owner, stats, drone, battery, path, cargo, phase, travelled, timer ->
                Flight(id, home, homePos, target, owner.orElse(null), stats, drone, battery, path, cargo.filterNot(ItemStack::isEmpty)).apply {
                    this.phase = phase
                    this.travelled = travelled
                    this.timer = timer
                }
            }
        }
    }
}
