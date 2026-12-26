package net.mx1d.couriers.client

import net.minecraft.client.Minecraft
import net.mx1d.couriers.Couriers
import net.mx1d.couriers.client.gui.CargoTooltip
import net.mx1d.couriers.client.gui.DockScreen
import net.mx1d.couriers.client.gui.RouteMapScreen
import net.mx1d.couriers.client.particle.SparkParticle
import net.mx1d.couriers.client.render.DockRenderer
import net.mx1d.couriers.client.render.DroneItemRenderer
import net.mx1d.couriers.client.render.DroneModel
import net.mx1d.couriers.client.render.DroneRenderer
import net.mx1d.couriers.client.sound.DroneHum
import net.mx1d.couriers.datagen.DataGen
import net.mx1d.couriers.gui.DockMenu
import net.mx1d.couriers.packets.DockGauges
import net.mx1d.couriers.packets.DockInfo
import net.mx1d.couriers.packets.MapDocks
import net.mx1d.couriers.packets.MapFlight
import net.mx1d.couriers.packets.MapFlightEnded
import net.mx1d.couriers.packets.ShowMap
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModEntities
import net.mx1d.couriers.registry.ModMenus
import net.mx1d.couriers.registry.ModParticles
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.client.event.EntityRenderersEvent
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent
import net.neoforged.neoforge.common.NeoForge

@Mod(value = Couriers.ID, dist = [Dist.CLIENT])
class CouriersClient(bus: IEventBus) {

    init {
        bus.addListener(::registerPackets)
        bus.addListener(::registerRenderers)
        bus.addListener(::registerLayers)
        bus.addListener(::registerItemRenderers)
        bus.addListener(::registerParticles)
        NeoForge.EVENT_BUS.addListener(DroneHum::onTick)
        bus.addListener(::registerScreens)
        bus.addListener(::registerTooltips)
        DataGen.register(bus)
    }

    private val map get() = Minecraft.getInstance().gui.screen() as? RouteMapScreen

    private fun registerScreens(event: RegisterMenuScreensEvent) {
        event.register(ModMenus.DOCK.get(), ::DockScreen)
    }

    private fun registerTooltips(event: RegisterClientTooltipComponentFactoriesEvent) {
        event.register(CargoTooltip::class.java) { it }
    }

    private fun registerPackets(event: RegisterClientPayloadHandlersEvent) {
        event.register(DockInfo.TYPE) { packet, context ->
            (context.player().containerMenu as? DockMenu)?.takeIf { it.containerId == packet.containerId }?.info = packet
        }
        event.register(DockGauges.TYPE) { packet, context ->
            (context.player().containerMenu as? DockMenu)?.takeIf { it.containerId == packet.containerId }?.gauges = packet
        }
        event.register(ShowMap.TYPE) { packet, _ ->
            val gui = Minecraft.getInstance().gui
            map?.reset(packet) ?: gui.setScreen(RouteMapScreen(packet, gui.screen() as? DockScreen))
        }
        event.register(MapDocks.TYPE) { packet, _ -> map?.update(packet.docks) }
        event.register(MapFlight.TYPE) { packet, _ -> map?.state?.add(packet) }
        event.register(MapFlightEnded.TYPE) { packet, _ -> map?.state?.remove(packet.id) }
    }

    private fun registerRenderers(event: EntityRenderersEvent.RegisterRenderers) {
        event.registerEntityRenderer(ModEntities.DRONE.get(), ::DroneRenderer)
        event.registerBlockEntityRenderer(ModBlocks.DOCK_ENTITY.get(), ::DockRenderer)
    }

    private fun registerLayers(event: EntityRenderersEvent.RegisterLayerDefinitions) {
        event.registerLayerDefinition(DroneModel.LAYER, DroneModel::createLayer)
    }

    private fun registerItemRenderers(event: RegisterSpecialModelRendererEvent) {
        event.register(Couriers.id("drone"), DroneItemRenderer.CODEC)
    }

    private fun registerParticles(event: RegisterParticleProvidersEvent) {
        event.registerSpriteSet(ModParticles.SPARK.get(), SparkParticle::Provider)
    }
}
