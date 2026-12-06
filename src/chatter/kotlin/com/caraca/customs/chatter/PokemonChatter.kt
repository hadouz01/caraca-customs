package com.caraca.customs.chatter

import com.caraca.customs.addon.CaracaAddon
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * The Pokémon chatter, an optional part of the mod shipped only in the `-chatter` jar: Pokémon out of their balls say
 * things in their trainer's chat, picked from lines grouped by age, type, temperament, nature, stats, time, weather,
 * battles and species ([ChatterLibrary]).
 *
 * Adds `/caraca speak`, which makes your sent out Pokémon say an everyday line right away, and, for ops,
 * `/caraca speak <player>`, which makes one of someone's sent out Pokémon talk, and `/caraca speak <player> uau`, which
 * makes it tell the rare seasoning story. Alt + Shift + Q does the same as `/caraca speak` ([ChatterSpeakPayload]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object PokemonChatter : CaracaAddon {

    private const val PERMISSION_LEVEL_OP = 2

    override fun onInitialize() {
        ChatterConfig.load()
        PayloadTypeRegistry.playC2S().register(ChatterProfilePayload.TYPE, ChatterProfilePayload.CODEC)
        PayloadTypeRegistry.playC2S().register(ChatterSpeakPayload.TYPE, ChatterSpeakPayload.CODEC)
        PayloadTypeRegistry.playS2C().register(ChatterBubblePayload.TYPE, ChatterBubblePayload.CODEC)
        ServerPlayNetworking.registerGlobalReceiver(ChatterProfilePayload.TYPE) { payload, context ->
            context.server().execute { ChatterProfiles.update(context.player(), payload.gender, payload.name, payload.nickname, payload.clouds) }
        }
        ServerPlayNetworking.registerGlobalReceiver(ChatterSpeakPayload.TYPE) { _, context ->
            context.server().execute { speak(context.player().createCommandSourceStack(), context.player()) }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            ChatterProfiles.forget(handler.player)
            ChatterSpeaker.forget(handler.player)
        }
        ChatterLibrary.register()
        ChatterSpeaker.register()
    }

    override fun onReload(server: MinecraftServer) {
        ChatterConfig.load()
    }

    override fun registerCommands(root: LiteralArgumentBuilder<CommandSourceStack>) {
        root.then(
            Commands.literal("speak")
                .executes { context -> speak(context.source, context.source.playerOrException) }
                .then(
                    Commands.argument("player", EntityArgument.player())
                        .requires { it.hasPermission(PERMISSION_LEVEL_OP) }
                        .executes { context -> speakOne(context.source, EntityArgument.getPlayer(context, "player"), null) }
                        .then(
                            Commands.literal("uau")
                                .executes { context ->
                                    speakOne(context.source, EntityArgument.getPlayer(context, "player"), ChatterSpeaker.SEASONED_MEALS_LINE)
                                }
                        )
                )
        )
    }

    private fun speakOne(source: CommandSourceStack, player: ServerPlayer, lineId: String?): Int {
        val pokemon = ChatterSpeaker.speakOne(player, lineId)
        if (pokemon == null) {
            source.sendFailure(Component.translatable("text.caraca_customs.chatter.speak.none", player.displayName))
            return 0
        }
        if (source.player != player) {
            source.sendSuccess({ Component.translatable("text.caraca_customs.chatter.speak.one", pokemon.getDisplayName(), player.displayName) }, false)
        }
        return 1
    }

    private fun speak(source: CommandSourceStack, player: ServerPlayer): Int {
        val spoken = ChatterSpeaker.speakNow(player)
        if (spoken == 0) {
            source.sendFailure(Component.translatable("text.caraca_customs.chatter.speak.none", player.displayName))
            return 0
        }
        if (source.player != player) source.sendSuccess({ Component.translatable("text.caraca_customs.chatter.speak.done", spoken, player.displayName) }, false)
        return spoken
    }
}
