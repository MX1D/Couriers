package net.mx1d.couriers.packets

import io.netty.buffer.ByteBuf
import net.minecraft.core.BlockPos
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.world.item.ItemStack
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.dispatch.Flight
import net.mx1d.couriers.dispatch.FlightPath
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs

data class MapLink(val target: Int, val enabled: Boolean) {
    companion object {
        val STREAM_CODEC: StreamCodec<ByteBuf, MapLink> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MapLink::target,
            ByteBufCodecs.BOOL, MapLink::enabled,
            ::MapLink
        )
    }
}

data class MapDock(
    val id: Int,
    val name: String,
    val pos: BlockPos,
    val status: DockStatus,
    val charge: Int,
    val range: Int,
    val links: List<MapLink>
) {
    companion object {
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, MapDock> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MapDock::id,
            ByteBufCodecs.STRING_UTF8, MapDock::name,
            BlockPos.STREAM_CODEC, MapDock::pos,
            NeoForgeStreamCodecs.enumCodec(DockStatus::class.java), MapDock::status,
            ByteBufCodecs.VAR_INT, MapDock::charge,
            ByteBufCodecs.VAR_INT, MapDock::range,
            MapLink.STREAM_CODEC.apply(ByteBufCodecs.list()), MapDock::links,
            ::MapDock
        )
    }
}

// sent once per leg. The client moves the marker along the path by itself with FlightPath.step
data class MapFlight(
    val id: Int,
    val home: Int,
    val target: Int,
    val path: FlightPath,
    val travelled: Double,
    val cruise: Double,
    val phase: Flight.Phase,
    val cargo: List<ItemStack>
) : CustomPacketPayload {
    constructor(flight: Flight) : this(
        flight.id, flight.home, flight.target, flight.path, flight.travelled, flight.stats.cruise, flight.phase, flight.cargo.map(ItemStack::copy)
    )

    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<MapFlight>(Couriers.id("map_flight"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, MapFlight> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MapFlight::id,
            ByteBufCodecs.VAR_INT, MapFlight::home,
            ByteBufCodecs.VAR_INT, MapFlight::target,
            FlightPath.STREAM_CODEC, MapFlight::path,
            ByteBufCodecs.DOUBLE, MapFlight::travelled,
            ByteBufCodecs.DOUBLE, MapFlight::cruise,
            NeoForgeStreamCodecs.enumCodec(Flight.Phase::class.java), MapFlight::phase,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()), MapFlight::cargo,
            ::MapFlight
        )
    }
}

data class MapFlightEnded(val id: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<MapFlightEnded>(Couriers.id("map_flight_ended"))
        val STREAM_CODEC: StreamCodec<ByteBuf, MapFlightEnded> = ByteBufCodecs.VAR_INT.map(::MapFlightEnded, MapFlightEnded::id)
    }
}

data class MapDocks(val docks: List<MapDock>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<MapDocks>(Couriers.id("map_docks"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, MapDocks> =
            MapDock.STREAM_CODEC.apply(ByteBufCodecs.list()).map(::MapDocks, MapDocks::docks)
    }
}

// opens the map screen on the client
data class ShowMap(val docks: List<MapDock>, val flights: List<MapFlight>) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ShowMap>(Couriers.id("show_map"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, ShowMap> = StreamCodec.composite(
            MapDock.STREAM_CODEC.apply(ByteBufCodecs.list()), ShowMap::docks,
            MapFlight.STREAM_CODEC.apply(ByteBufCodecs.list()), ShowMap::flights,
            ::ShowMap
        )
    }
}

// from the map button in the dock screen
data class OpenMap(val containerId: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<OpenMap>(Couriers.id("open_map"))
        val STREAM_CODEC: StreamCodec<ByteBuf, OpenMap> = ByteBufCodecs.VAR_INT.map(::OpenMap, OpenMap::containerId)
    }
}

data object CloseMap : CustomPacketPayload {
    val TYPE = CustomPacketPayload.Type<CloseMap>(Couriers.id("close_map"))
    val STREAM_CODEC: StreamCodec<ByteBuf, CloseMap> = StreamCodec.unit(CloseMap)

    override fun type() = TYPE
}
