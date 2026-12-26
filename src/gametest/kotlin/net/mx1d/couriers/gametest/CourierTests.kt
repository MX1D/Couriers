package net.mx1d.couriers.gametest

import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Rotation
import net.mx1d.couriers.Couriers
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Consumer
import java.util.function.Supplier

@Mod(Couriers.ID)
class CourierTests(bus: IEventBus) {
    private val functions = DeferredRegister.create(Registries.TEST_FUNCTION, Couriers.ID)

    private val tests: Map<String, (GameTestHelper) -> Unit> = mapOf(
        "delivers_a_batch" to DeliveryTests::deliversBatch,
        "brings_back_what_does_not_fit" to DeliveryTests::bringsBackWhatDoesNotFit,
        "turns_back_when_target_breaks" to DeliveryTests::turnsBackWhenTargetBreaks,
        "drops_everything_when_home_breaks" to DeliveryTests::dropsEverythingWhenHomeBreaks,
        "destroyed_drone_drops_cargo" to DeliveryTests::destroyedDroneDropsCargo,
        "flies_through_unloaded_chunks" to DeliveryTests::fliesThroughUnloadedChunks,
        "comes_home_after_a_detour" to DeliveryTests::comesHomeAfterADetour,
        "remembers_a_way_that_is_too_long" to DeliveryTests::doesNotPlanAgainAndAgain,
        "survives_a_restart" to DeliveryTests::survivesRestart,
        "queues_above_a_shared_dock" to DeliveryTests::queuesAboveSharedDock,
        "stays_home_without_energy" to DockTests::staysHomeWithoutEnergy,
        "solar_panel_charges_dock" to DockTests::solarPanelChargesDock,
        "hoppers_fill_and_empty" to DockTests::hoppersFillAndEmpty,
        "replaced_dock_drops_once" to DockTests::replacedDockDropsOnce,
        "cargo_is_conserved" to CargoTests::cargoIsConserved,
        "filters_match" to CargoTests::filtersMatch,
        "strangers_are_kept_out" to AccessTests::strangersAreKeptOut,
        "strangers_cannot_shoot_drones" to AccessTests::strangersCannotShootDrones,
        "homeless_drone_keeps_its_owner" to AccessTests::homelessDroneKeepsItsOwner,
        "killed_drone_sends_cargo_home" to AccessTests::killedDroneSendsCargoHome,
        "unsavable_filter_is_rejected" to AccessTests::unsavableFilterIsRejected,
        "hoppers_need_permission" to AccessTests::hoppersNeedPermission,
        "bosses_cannot_break_docks" to AccessTests::bossesCannotBreakDocks,
        "bad_routes_are_rejected" to AccessTests::badRoutesAreRejected
    )

    init {
        tests.forEach { (name, test) -> functions.register(name, Supplier { Consumer(test) }) }
        functions.register(bus)
        bus.addListener(::registerTests)
    }

    private fun registerTests(event: RegisterGameTestsEvent) {
        val environment = event.registerEnvironment(Couriers.id("default"))
        tests.keys.forEach {
            val data = TestData(environment, Level.OVERWORLD, Couriers.id("field"), 1200, 0, true, Rotation.NONE, false, 1, 1, true, 4)
            event.registerTest(Couriers.id(it), FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Couriers.id(it)), data))
        }
    }
}
