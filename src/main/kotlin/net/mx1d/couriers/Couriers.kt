package net.mx1d.couriers

import com.mojang.logging.LogUtils
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.mx1d.couriers.dispatch.CourierNetwork
import net.mx1d.couriers.dispatch.DroneStats
import net.mx1d.couriers.listeners.DockProtection
import net.mx1d.couriers.packets.ServerPackets
import net.mx1d.couriers.registry.ModBlocks
import net.mx1d.couriers.registry.ModComponents
import net.mx1d.couriers.registry.ModEntities
import net.mx1d.couriers.registry.ModItems
import net.mx1d.couriers.registry.ModMenus
import net.mx1d.couriers.registry.ModParticles
import net.mx1d.couriers.registry.ModSounds
import net.mx1d.couriers.registry.ModTriggers
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler
import org.slf4j.Logger

@Mod(Couriers.ID)
class Couriers(bus: IEventBus, container: ModContainer) {

    init {
        ModComponents.COMPONENTS.register(bus)
        ModBlocks.BLOCKS.register(bus)
        ModBlocks.ENTITIES.register(bus)
        ModItems.ITEMS.register(bus)
        ModItems.TABS.register(bus)
        ModEntities.ENTITIES.register(bus)
        ModMenus.MENUS.register(bus)
        ModSounds.SOUNDS.register(bus)
        ModParticles.PARTICLES.register(bus)
        ModTriggers.TRIGGERS.register(bus)

        bus.addListener(ServerPackets::register)
        bus.addListener(::registerCapabilities)
        container.registerConfig(ModConfig.Type.SYNCED, Config.spec)

        NeoForge.EVENT_BUS.addListener(::onLevelTick)
        NeoForge.EVENT_BUS.addListener(DockProtection::onBreak)
        NeoForge.EVENT_BUS.addListener(DockProtection::onPlace)
    }

    private fun registerCapabilities(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlocks.DOCK_ENTITY.get()) { dock, side -> dock.items(side) }
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.DOCK_ENTITY.get()) { dock, _ -> dock.dock?.energy }
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlocks.SOLAR_PANEL_ENTITY.get()) { panel, _ -> panel.energy }
        event.registerItem(Capabilities.Energy.ITEM, { _, access ->
            ItemAccessEnergyHandler(access, ModComponents.BATTERY.get(), DroneStats.BATTERY)
        }, ModItems.DRONE)
    }

    private fun onLevelTick(event: LevelTickEvent.Post) {
        (event.level as? ServerLevel)?.let { CourierNetwork.get(it).tick() }
    }

    companion object {
        const val ID = "couriers"
        val LOGGER: Logger = LogUtils.getLogger()

        fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(ID, path)
    }
}
