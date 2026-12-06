package com.caraca

import com.caraca.customs.addon.CaracaAddons
import com.caraca.customs.battle.BattleBreath
import com.caraca.customs.caracatron.Caracatron
import com.caraca.customs.client.ConfigKeybind
import com.caraca.customs.client.CustomBallTooltipHandler
import com.caraca.customs.client.compat.CatchRateDisplayCompat
import com.caraca.customs.client.gui.ModConflictScreen
import com.caraca.customs.client.painting.BallPaintClient
import com.caraca.customs.client.radar.RadarClient
import com.caraca.customs.client.spawnalert.SpawnBeamClient
import com.caraca.customs.client.render.BeltConveyorRenderer
import com.caraca.customs.client.render.CaracatronBlockRenderer
import com.caraca.customs.client.render.CaracatronItemModels
import com.caraca.customs.client.scan.CaracatronScanner
import com.caraca.customs.client.stored.StoredPokemonClient
import com.caraca.customs.network.ClientNetworkHandler
import com.cobblemon.mod.common.client.CobblemonClient
import com.caraca.customs.client.conveyor.BeltConveyorSound
import com.caraca.customs.client.gui.conveyor.BeltConveyorScreen
import com.caraca.customs.client.gui.drops.PokemonDropTooltip
import com.caraca.customs.conveyor.BeltConveyors
import net.minecraft.client.gui.screens.MenuScreens
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers
import org.slf4j.LoggerFactory

/**
 * Client entrypoint: config sync, Poké Ball tooltips, Poké Ball painting, the Caracatron's models, placed block and
 * scanner, the title screen notice of mechanics turned off for other mods, the config shortcut and the
 * catchrate-display integration when it's installed.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object CaracaCustomsClient : ClientModInitializer {

    private const val CATCHRATE_DISPLAY_ID = "catchrate-display"

    private val LOGGER = LoggerFactory.getLogger("${CaracaCustoms.MOD_ID}/client")

    /**
     * Registers everything on the client side.
     */
    override fun onInitializeClient() {
        ClientNetworkHandler.register()
        CustomBallTooltipHandler.register()
        CaracatronItemModels.register()
        BlockEntityRenderers.register(Caracatron.BLOCK_ENTITY, ::CaracatronBlockRenderer)
        BlockEntityRenderers.register(BeltConveyors.BLOCK_ENTITY, ::BeltConveyorRenderer)
        CaracatronScanner.register()
        BallPaintClient.register()
        StoredPokemonClient.register()
        PokemonDropTooltip.register()
        BeltConveyorSound.register()
        RadarClient.register()
        SpawnBeamClient.register()
        MenuScreens.register(BeltConveyors.MENU, ::BeltConveyorScreen)
        BattleBreath.clientInBattle = { CobblemonClient.battle != null }
        ModConflictScreen.register()
        ConfigKeybind.register()
        CaracaAddons.initializeClient()

        if (FabricLoader.getInstance().isModLoaded(CATCHRATE_DISPLAY_ID)) {
            CatchRateDisplayCompat.register()
        }

        LOGGER.info("Client networking and tooltips initialized successfully!")
    }
}
