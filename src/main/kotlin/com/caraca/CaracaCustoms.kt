package com.caraca

import com.caraca.customs.addon.CaracaAddons
import com.caraca.customs.armor.StoneArmor
import com.caraca.customs.balls.BallFireResistance
import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.battle.BattleBreath
import com.caraca.customs.berry.ApricornHarvestHandler
import com.caraca.customs.berry.BerryGrowthModifier
import com.caraca.customs.berry.BerryHarvestHandler
import com.caraca.customs.caracatron.Caracatron
import com.caraca.customs.command.CaracaCommand
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.collector.PortableCollectors
import com.caraca.customs.pasture.PastureDropConfig
import com.caraca.customs.spawnalert.SpawnAlertConfig
import com.caraca.customs.spawnalert.SpawnAlerts
import com.caraca.customs.config.FeatureConditions
import com.caraca.customs.config.ModConflicts
import com.caraca.customs.endurance.PokemonEndurance
import com.caraca.customs.follow.FollowSpeedHandler
import com.caraca.customs.conveyor.BeltConveyors
import com.caraca.customs.furnace.TieredFurnaces
import com.caraca.customs.loot.CustomLootInjector
import com.caraca.customs.network.ServerNetworkHandler
import com.caraca.customs.painting.BallPainting
import com.caraca.customs.pasture.PortablePastures
import com.caraca.customs.plate.CarpetPressurePlates
import com.caraca.customs.progression.CaughtByOthersSync
import com.caraca.customs.radar.Radar
import com.caraca.customs.progression.ExpShareAll
import com.caraca.customs.progression.LevelCapHandler
import com.caraca.customs.progression.SharedPokedex
import com.caraca.customs.progression.SpawnGroupRegistry
import com.caraca.customs.progression.SpawnTierTable
import com.caraca.customs.progression.TierSpawningInfluence
import com.caraca.customs.stored.StoredPokemonBalls
import com.caraca.customs.util.BuiltinPackRegistry
import net.fabricmc.api.ModInitializer
import net.minecraft.resources.ResourceLocation
import org.slf4j.LoggerFactory

/**
 * Main entrypoint of Caraca Customs.
 *
 * Custom Poké Balls are registered before [DynamicConfig.load], so the config file gets an override entry for every
 * ball.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object CaracaCustoms : ModInitializer {

    /**
     * Mod id and asset namespace.
     */
    const val MOD_ID: String = "caraca_customs"

    private val LOGGER = LoggerFactory.getLogger(MOD_ID)

    /**
     * Registers everything on the common side, the balls and the config first.
     */
    override fun onInitialize() {
        CustomBallRegistry.initialize()
        DynamicConfig.load()
        PastureDropConfig.load()
        SpawnAlertConfig.load()
        SpawnAlerts.register()
        ModConflicts.apply()
        FeatureConditions.register()

        ServerNetworkHandler.register()
        Caracatron.register()
        Radar.register()
        BallPainting.register()
        BallFireResistance.register()
        StoredPokemonBalls.register()
        PortablePastures.register()
        PortableCollectors.register()
        StoneArmor.register()
        TieredFurnaces.register()
        CarpetPressurePlates.register()
        BeltConveyors.register()
        BerryGrowthModifier.register()
        BerryHarvestHandler.register()
        ApricornHarvestHandler.register()
        BuiltinPackRegistry.register()
        CustomLootInjector.register()
        SharedPokedex.register()
        CaughtByOthersSync.register()
        LevelCapHandler.register()
        ExpShareAll.register()
        SpawnGroupRegistry.register()
        SpawnTierTable.register()
        TierSpawningInfluence.register()
        FollowSpeedHandler.register()
        PokemonEndurance.register()
        BattleBreath.register()
        CaracaCommand.register()
        CaracaAddons.initialize()

        LOGGER.info("Custom PokéBalls, Berry System, player tiers, spawn groups, Exp. Share All and the Caracatron 3000 initialized successfully!")
    }

    /**
     * Builds an id in the mod's namespace.
     *
     * @param path Path of the id.
     */
    fun id(path: String): ResourceLocation = ResourceLocation.fromNamespaceAndPath(MOD_ID, path)
}
