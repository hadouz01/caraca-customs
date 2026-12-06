package com.caraca.customs.chatter

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import java.nio.file.Files

/**
 * Settings of the Pokémon chatter, in `config/caraca_customs/chatter.json`, read on start and on `/caraca reload`. The
 * file is written with the defaults the first time. How often Pokémon talk is in the main config, so Mod Menu shows it.

 *
 * @property enabled Whether Pokémon talk at all.
 * @property reactionSeconds Wait before a Pokémon talks about a battle that just ended.
 * @property reactionChance Chance a battle gets a reaction at all, from 0 to 1. Only one fighter of the team reacts.
 * @property memoryMinutes How long a Pokémon keeps bringing up its last battle.
 * @property memoryRepeats How many times at most it brings it up.
 * @property recallChance Chance an everyday line may be about the remembered battle, from 0 to 1.
 * @property eventChance Chance a Pokémon talks about what it remembers instead of the moment, from 0 to 1.
 * @property worldChance Chance a Pokémon picks a line about the world around it (place, weather, time, mobs, wild
 * Pokémon) when at least 3 it didn't say lately fit, from 0 to 1. Battle lines don't use it.
 * @property recentLines How many of its last lines a Pokémon avoids repeating.
 * @property hearRadius Blocks around the Pokémon other players hear it from, 0 for only its trainer.
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterConfig(
    var enabled: Boolean = true,
    var reactionSeconds: Int = 4,
    var reactionChance: Double = 0.35,
    var memoryMinutes: Int = 40,
    var memoryRepeats: Int = 2,
    var recallChance: Double = 0.25,
    var eventChance: Double = 0.45,
    var worldChance: Double = 0.6,
    var recentLines: Int = 12,
    var hearRadius: Int = 0
) {

    companion object {
        private val LOGGER = LoggerFactory.getLogger("caraca_customs/chatter")
        private val GSON = GsonBuilder().setPrettyPrinting().create()
        private val FILE = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve("chatter.json")

        /**
         * Settings in use.
         */
        var current = ChatterConfig()
            private set

        /**
         * Reads the file, writing it with the defaults when it doesn't exist, and keeps the values in sensible ranges.
         */
        fun load() {
            current = runCatching {
                if (Files.exists(FILE)) Files.newBufferedReader(FILE).use { GSON.fromJson(it, ChatterConfig::class.java) } else ChatterConfig()
            }.onFailure { LOGGER.warn("Couldn't read {}: {}", FILE, it.message) }.getOrNull() ?: ChatterConfig()
            current.apply {
                reactionSeconds = reactionSeconds.coerceIn(0, 60)
                reactionChance = reactionChance.coerceIn(0.0, 1.0)
                memoryMinutes = memoryMinutes.coerceIn(1, 1440)
                memoryRepeats = memoryRepeats.coerceIn(0, 20)
                recallChance = recallChance.coerceIn(0.0, 1.0)
                eventChance = eventChance.coerceIn(0.0, 1.0)
                worldChance = worldChance.coerceIn(0.0, 1.0)
                recentLines = recentLines.coerceIn(0, 100)
                hearRadius = hearRadius.coerceIn(0, 64)
            }
            if (!Files.exists(FILE)) runCatching {
                Files.createDirectories(FILE.parent)
                Files.writeString(FILE, GSON.toJson(current))
            }
        }
    }
}
