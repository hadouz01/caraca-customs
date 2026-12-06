package com.caraca.customs.command

import com.caraca.customs.addon.CaracaAddons
import com.caraca.customs.berry.BerryGrowthModifier
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.pasture.PastureDropConfig
import com.caraca.customs.spawnalert.SpawnAlertConfig
import com.caraca.customs.spawnalert.SpawnAlerts
import com.caraca.customs.config.Feature
import com.caraca.customs.config.FeatureToggles
import com.caraca.customs.network.ServerNetworkHandler
import com.caraca.customs.progression.LevelCapHandler
import com.caraca.customs.progression.PlayerTiers
import com.caraca.customs.progression.SharedPokedex
import com.caraca.customs.progression.SpawnTierTable
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.context.CommandContext
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.UuidArgument
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.storage.LevelResource
import java.util.UUID

/**
 * The `/caraca` command.
 *
 * - `/caraca reload` (ops): reloads the config.
 * - `/caraca tier`: shows your tier.
 * - `/caraca tier <player>` (ops): shows another player's tier.
 * - `/caraca spawnalert <pokemon>`: what clicking a spawn alert runs, to highlight that Pokémon.
 * - `/caraca sharedex rebuild` (ops): fills the shared Pokédex with the captures of everyone who ever joined.
 * - Subcommands of the addons in this jar, like `/caraca speak` with the Pokémon chatter.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object CaracaCommand {

    private const val PERMISSION_LEVEL_OP = 2

    /**
     * Registers all mod command trees with Fabric's command dispatcher.
     */
    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            registerCommandTree(dispatcher)
        }
    }

    private fun registerCommandTree(dispatcher: CommandDispatcher<CommandSourceStack>) {
        val root = Commands.literal("caraca")
            .then(
                Commands.literal("reload")
                    .requires { source -> source.hasPermission(PERMISSION_LEVEL_OP) }
                    .executes(::executeReload)
            )
            .then(
                Commands.literal("tier")
                    .executes { context -> executeTier(context, context.source.playerOrException) }
                    .then(
                        Commands.argument("player", EntityArgument.player())
                            .requires { source -> source.hasPermission(PERMISSION_LEVEL_OP) }
                            .executes { context -> executeTier(context, EntityArgument.getPlayer(context, "player")) }
                    )
            )
            .then(
                Commands.literal("spawnalert")
                    .then(
                        Commands.argument("pokemon", UuidArgument.uuid())
                            .executes(::executeSpawnAlert)
                    )
            )
            .then(
                Commands.literal("sharedex")
                    .requires { source -> source.hasPermission(PERMISSION_LEVEL_OP) }
                    .then(Commands.literal("rebuild").executes(::executeSharedexRebuild))
            )
        CaracaAddons.registerCommands(root)
        dispatcher.register(root)
    }

    private fun executeSpawnAlert(context: CommandContext<CommandSourceStack>): Int {
        val player = context.source.playerOrException
        if (SpawnAlerts.highlight(player, UuidArgument.getUuid(context, "pokemon"))) return 1
        context.source.sendFailure(Component.translatable("text.caraca_customs.spawn_alert.gone"))
        return 0
    }

    /**
     * Reloads [DynamicConfig], [PastureDropConfig] and [SpawnAlertConfig] from disk, re-applies [BerryGrowthModifier] parameters, refreshes the online players'
     * tiers, re-syncs the new configuration to every connected client and reloads the datapacks when the custom Poké Balls
     * toggle changed.
     *
     * @param context Command being run.
     * @return 1 when it worked, 0 when it failed.
     */
    private fun executeReload(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source

        return runCatching {
            val before = FeatureToggles.snapshot()
            DynamicConfig.load()
            PastureDropConfig.load()
            SpawnAlertConfig.load()
            BerryGrowthModifier.applyGrowthConfigurations()
            LevelCapHandler.refreshTiers(source.server)
            SpawnTierTable.rebuild()
            ServerNetworkHandler.broadcastConfig(source.server)
            FeatureToggles.applyChanges(source.server, before)
            CaracaAddons.reload(source.server)
        }.fold(
            onSuccess = {
                source.sendSuccess({ Component.translatable("text.caraca_customs.command.reload_success") }, true)
                1
            },
            onFailure = { throwable ->
                source.sendFailure(
                    Component.translatable("text.caraca_customs.command.reload_failure", throwable.localizedMessage)
                )
                0
            }
        )
    }

    /**
     * Shows a player's tier, caught species, level cap and what the next tier requires.
     *
     * @param context Command being run.
     * @param target Player whose tier is shown.
     * @return The target's tier.
     */
    private fun executeTier(context: CommandContext<CommandSourceStack>, target: ServerPlayer): Int {
        val info = PlayerTiers.infoFor(target.uuid)
        val source = context.source

        source.sendSuccess({
            Component.translatable(
                "text.caraca_customs.command.tier.header",
                target.name.copy().withStyle(ChatFormatting.AQUA),
                colored(info.tier, ChatFormatting.GOLD),
                colored(info.tierCount, ChatFormatting.GOLD),
                colored(info.caughtSpecies, ChatFormatting.LIGHT_PURPLE)
            )
        }, false)

        if (info.isShared) {
            source.sendSuccess({
                Component.translatable(
                    "text.caraca_customs.command.tier.shared",
                    colored(info.caughtSpecies, ChatFormatting.GREEN),
                    colored(info.ownCaughtSpecies, ChatFormatting.LIGHT_PURPLE)
                )
            }, false)
        } else if (Feature.SHARED_TIERING.isEnabled) {
            source.sendSuccess({ Component.translatable("text.caraca_customs.command.tier.solo") }, false)
        }

        if (Feature.LEVEL_CAP.isEnabled) {
            source.sendSuccess({
                Component.translatable("text.caraca_customs.command.tier.level_cap", colored(info.levelCap, ChatFormatting.RED))
            }, false)
        }

        val nextCaptures = info.nextTierCaptures
        val nextLevelCap = info.nextLevelCap
        val nextLine = when {
            nextCaptures == null || nextLevelCap == null -> Component.translatable("text.caraca_customs.command.tier.max")
            Feature.LEVEL_CAP.isEnabled -> Component.translatable(
                "text.caraca_customs.command.tier.next",
                colored(nextCaptures, ChatFormatting.GREEN),
                colored(nextLevelCap, ChatFormatting.RED)
            )
            else -> Component.translatable("text.caraca_customs.command.tier.next_no_cap", colored(nextCaptures, ChatFormatting.GREEN))
        }
        source.sendSuccess({ nextLine }, false)

        return info.tier
    }

    /**
     * Writes a number in the given color, to fill a `%s` of the tier lines.
     *
     * @param value Number shown.
     * @param color Color of the number.
     * @return The colored text.
     */
    private fun colored(value: Int, color: ChatFormatting): Component = Component.literal(value.toString()).withStyle(color)

    /**
     * Backfills the shared Pokédex from every player who ever joined the world, online or not, and refreshes the online
     * players' tiers without notifying them.
     *
     * @param context Command being run.
     * @return How many players were read.
     */
    private fun executeSharedexRebuild(context: CommandContext<CommandSourceStack>): Int {
        val server = context.source.server
        val playerFiles = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toFile()
            .listFiles { file -> file.extension == "dat" }
            .orEmpty()
        val playerIds = playerFiles.mapNotNull { runCatching { UUID.fromString(it.nameWithoutExtension) }.getOrNull() }

        playerIds.forEach { SharedPokedex.backfill(it) }
        LevelCapHandler.refreshTiers(server)

        context.source.sendSuccess({
            Component.translatable("text.caraca_customs.command.sharedex.rebuilt", playerIds.size, SharedPokedex.sharedCount())
        }, true)
        return playerIds.size
    }
}
