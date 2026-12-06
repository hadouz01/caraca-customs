package com.caraca.customs.spawnalert

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import java.nio.file.Files

/**
 * Settings of the spawn alerts, in `config/caraca_customs/spawn_alert_config.json`, read on start and on `/caraca reload`.
 * The file is written with the defaults the first time. A wild Pokémon that fits any category or bucket turned on
 * is announced in the chat. It only matters to the server, so it isn't synced and has no Mod Menu screen.
 *
 * @property mythical Alert for mythical Pokémon.
 * @property legendary Alert for legendary Pokémon.
 * @property shiny Alert for shiny Pokémon.
 * @property alpha Alert for alpha Pokémon.
 * @property ultraBeast Alert for Ultra Beasts.
 * @property paradox Alert for paradox Pokémon.
 * @property starter Alert for the starters of every region (the three stages of the starter groups).
 * @property buckets Alert for each spawn rarity bucket (`common`, `uncommon`, `rare` and `ultra_rare`), the one the spawn pool
 * of the biome put the Pokémon in. Spawns with no bucket, like commands, never match.
 *
 * @author hadouz01
 * @since 1.10.11
 */
data class SpawnAlertConfig(
    var mythical: Boolean = true,
    var legendary: Boolean = true,
    var shiny: Boolean = true,
    var alpha: Boolean = true,
    var ultraBeast: Boolean = true,
    var paradox: Boolean = true,
    var starter: Boolean = false,
    var buckets: MutableMap<String, Boolean> = defaultBuckets()
) {

    companion object {
        private val LOGGER = LoggerFactory.getLogger("caraca_customs/spawn_alert")
        private val GSON = GsonBuilder().setPrettyPrinting().create()
        private val FILE = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve("spawn_alert_config.json")

        /**
         * Spawn rarity buckets, like Cobblemon names them but with `_` instead of `-`.
         */
        val BUCKETS = listOf("common", "uncommon", "rare", "ultra_rare")

        /**
         * Settings in use.
         */
        var current = SpawnAlertConfig()
            private set

        private fun defaultBuckets(): MutableMap<String, Boolean> = BUCKETS.associateTo(linkedMapOf()) { it to false }

        /**
         * Reads the file, writing it with the defaults when it doesn't exist, and fills the buckets it misses.
         */
        fun load() {
            current = runCatching {
                if (Files.exists(FILE)) Files.newBufferedReader(FILE).use { GSON.fromJson(it, SpawnAlertConfig::class.java) } else SpawnAlertConfig()
            }.onFailure { LOGGER.warn("Couldn't read {}: {}", FILE, it.message) }.getOrNull() ?: SpawnAlertConfig()
            val read = (current.buckets as MutableMap<String, Boolean>?).orEmpty()
            current.buckets = BUCKETS.associateTo(linkedMapOf()) { it to (read[it] ?: false) }
            runCatching {
                Files.createDirectories(FILE.parent)
                Files.writeString(FILE, GSON.toJson(current))
            }
        }
    }
}
