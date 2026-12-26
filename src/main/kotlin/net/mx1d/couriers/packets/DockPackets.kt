package net.mx1d.couriers.packets

import io.netty.buffer.ByteBuf
import net.minecraft.core.UUIDUtil
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.dispatch.Dock
import net.mx1d.couriers.dispatch.DockStatus
import net.mx1d.couriers.dispatch.Member
import net.mx1d.couriers.dispatch.Route
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs

private val MEMBER_CODEC: StreamCodec<ByteBuf, Member> = StreamCodec.composite(
    UUIDUtil.STREAM_CODEC, Member::id,
    ByteBufCodecs.STRING_UTF8, Member::name,
    ::Member
)

data class RouteTarget(val id: Int, val name: String, val distance: Int) {
    companion object {
        val STREAM_CODEC: StreamCodec<ByteBuf, RouteTarget> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RouteTarget::id,
            ByteBufCodecs.STRING_UTF8, RouteTarget::name,
            ByteBufCodecs.VAR_INT, RouteTarget::distance,
            ::RouteTarget
        )
    }
}

// server to client, sent again whenever something in it changes
data class DockInfo(
    val containerId: Int,
    val name: String,
    val owner: String,
    val canManage: Boolean,
    val extraction: Boolean,
    val members: List<Member>,
    val routes: List<Route>,
    val targets: List<RouteTarget>
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<DockInfo>(Couriers.id("dock_info"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, DockInfo> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DockInfo::containerId,
            ByteBufCodecs.STRING_UTF8, DockInfo::name,
            ByteBufCodecs.STRING_UTF8, DockInfo::owner,
            ByteBufCodecs.BOOL, DockInfo::canManage,
            ByteBufCodecs.BOOL, DockInfo::extraction,
            MEMBER_CODEC.apply(ByteBufCodecs.list()), DockInfo::members,
            Route.STREAM_CODEC.apply(ByteBufCodecs.list()), DockInfo::routes,
            RouteTarget.STREAM_CODEC.apply(ByteBufCodecs.list()), DockInfo::targets,
            ::DockInfo
        )
    }
}

data class DockGauges(
    val containerId: Int,
    val status: DockStatus,
    val energy: Int,
    val battery: Int,
    val maxBattery: Int,
    val cargoSlots: Int
) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<DockGauges>(Couriers.id("dock_gauges"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, DockGauges> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DockGauges::containerId,
            NeoForgeStreamCodecs.enumCodec(DockStatus::class.java), DockGauges::status,
            ByteBufCodecs.VAR_INT, DockGauges::energy,
            ByteBufCodecs.VAR_INT, DockGauges::battery,
            ByteBufCodecs.VAR_INT, DockGauges::maxBattery,
            ByteBufCodecs.VAR_INT, DockGauges::cargoSlots,
            ::DockGauges
        )
    }
}

data class RenameDock(val containerId: Int, val name: String) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<RenameDock>(Couriers.id("rename_dock"))
        val STREAM_CODEC: StreamCodec<ByteBuf, RenameDock> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameDock::containerId,
            ByteBufCodecs.stringUtf8(Dock.MAX_NAME), RenameDock::name,
            ::RenameDock
        )
    }
}

// a route with id 0 is a new one
data class SaveRoute(val containerId: Int, val route: Route) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<SaveRoute>(Couriers.id("save_route"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, SaveRoute> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SaveRoute::containerId,
            Route.STREAM_CODEC, SaveRoute::route,
            ::SaveRoute
        )
    }
}

data class DeleteRoute(val containerId: Int, val route: Int) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<DeleteRoute>(Couriers.id("delete_route"))
        val STREAM_CODEC: StreamCodec<ByteBuf, DeleteRoute> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeleteRoute::containerId,
            ByteBufCodecs.VAR_INT, DeleteRoute::route,
            ::DeleteRoute
        )
    }
}

data class SetExtraction(val containerId: Int, val allowed: Boolean) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<SetExtraction>(Couriers.id("set_extraction"))
        val STREAM_CODEC: StreamCodec<ByteBuf, SetExtraction> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SetExtraction::containerId,
            ByteBufCodecs.BOOL, SetExtraction::allowed,
            ::SetExtraction
        )
    }
}

data class ChangeMember(val containerId: Int, val name: String, val add: Boolean) : CustomPacketPayload {
    override fun type() = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<ChangeMember>(Couriers.id("change_member"))
        val STREAM_CODEC: StreamCodec<ByteBuf, ChangeMember> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChangeMember::containerId,
            ByteBufCodecs.stringUtf8(16), ChangeMember::name,
            ByteBufCodecs.BOOL, ChangeMember::add,
            ::ChangeMember
        )
    }
}
