package com.caraca.customs.addon

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.MinecraftServer
import org.slf4j.LoggerFactory

/**
 * A part of the mod shipped only in one of its jars, like the Pokémon chatter. The build makes a jar without it and one
 * with it; the mod looks for it by class name and starts it when it's there, so the plain jar never needs to know about
 * it.
 *
 * @author hadouz01
 * @since 1.8.0
 */
interface CaracaAddon {

    /**
     * Starts the addon on both sides, after the mod.
     */
    fun onInitialize()

    /**
     * Reads the addon's settings again, on `/caraca reload`.
     *
     * @param server Running server.
     */
    fun onReload(server: MinecraftServer) {}

    /**
     * Adds the addon's subcommands to `/caraca`.
     *
     * @param root The `/caraca` command.
     */
    fun registerCommands(root: LiteralArgumentBuilder<CommandSourceStack>) {}
}

/**
 * Client part of an addon ([CaracaAddon]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
interface CaracaClientAddon {

    /**
     * Starts the addon on the client, after the mod.
     */
    fun onInitializeClient()
}

/**
 * Finds and starts the addons this jar has.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object CaracaAddons {

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/addons")

    private val COMMON = listOf("com.caraca.customs.chatter.PokemonChatter")
    private val CLIENT = listOf("com.caraca.customs.chatter.client.PokemonChatterClient")

    private val loaded = mutableListOf<CaracaAddon>()

    /**
     * Whether the Pokémon chatter is in this jar.
     */
    val hasChatter: Boolean get() = loaded.any { it.javaClass.name == COMMON.first() }

    /**
     * Starts every addon found, on both sides.
     */
    fun initialize() {
        COMMON.mapNotNull { instance<CaracaAddon>(it) }.forEach { addon ->
            addon.onInitialize()
            loaded += addon
            LOGGER.info("Started {}", addon.javaClass.simpleName)
        }
    }

    /**
     * Starts the client part of every addon found.
     */
    fun initializeClient() {
        CLIENT.mapNotNull { instance<CaracaClientAddon>(it) }.forEach { it.onInitializeClient() }
    }

    /**
     * Tells every addon the settings were reloaded.
     *
     * @param server Running server.
     */
    fun reload(server: MinecraftServer) {
        loaded.forEach { it.onReload(server) }
    }

    /**
     * Lets every addon add its subcommands to `/caraca`.
     *
     * @param root The `/caraca` command.
     */
    fun registerCommands(root: LiteralArgumentBuilder<CommandSourceStack>) {
        loaded.forEach { it.registerCommands(root) }
    }

    /**
     * Gets a Kotlin object by class name, or `null` when this jar doesn't have it.
     */
    private inline fun <reified T> instance(name: String): T? {
        val type = runCatching { Class.forName(name) }.getOrNull() ?: return null
        return runCatching { type.getField("INSTANCE").get(null) as? T }.getOrNull()
    }
}
