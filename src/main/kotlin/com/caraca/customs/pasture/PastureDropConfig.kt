package com.caraca.customs.pasture

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory
import java.nio.file.Files

/**
 * Settings of the pasture drops, in `config/caraca_customs/pasture_loot_config.json`, read on start and on
 * `/caraca reload`. The file is written with the defaults the first time. It only matters to the server, so it isn't
 * synced and has no Mod Menu screen.
 *
 * @property dropMinutes Average game minutes between the drop rolls of a Pokémon in a pasture, from 1 to 1440 (a whole
 * game day). Each roll comes between half and one and a half times of it, so 30 means every 15 to 45 minutes.
 * @property blocklist Items (`namespace:item`) and item tags (`#namespace:tag`) no pasture drops, even when they are in
 * the Pokémon's drop table.
 *
 * @author hadouz01
 * @since 1.10.1
 */
data class PastureDropConfig(
    var dropMinutes: Int = 30,
    var blocklist: MutableList<String> = DEFAULT_BLOCKLIST.toMutableList()
) {

    companion object {
        /**
         * Bounds of [dropMinutes].
         */
        const val MIN_DROP_MINUTES = 1
        const val MAX_DROP_MINUTES = 1440

        /**
         * Items no pasture drops by default: raw fish and rotten flesh.
         */
        val DEFAULT_BLOCKLIST = listOf(
            "minecraft:cod",
            "minecraft:salmon",
            "minecraft:tropical_fish",
            "minecraft:pufferfish",
            "minecraft:rotten_flesh"
        )

        private val LOGGER = LoggerFactory.getLogger("caraca_customs/pasture_drops")
        private val GSON = GsonBuilder().setPrettyPrinting().create()
        private val FILE = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve("pasture_loot_config.json")

        /**
         * Settings in use.
         */
        var current = PastureDropConfig()
            private set

        /**
         * Reads the file, writing it with the defaults when it doesn't exist, and keeps the values in range.
         */
        fun load() {
            current = runCatching {
                if (Files.exists(FILE)) Files.newBufferedReader(FILE).use { GSON.fromJson(it, PastureDropConfig::class.java) } else PastureDropConfig()
            }.onFailure { LOGGER.warn("Couldn't read {}: {}", FILE, it.message) }.getOrNull() ?: PastureDropConfig()
            current.apply {
                dropMinutes = dropMinutes.coerceIn(MIN_DROP_MINUTES, MAX_DROP_MINUTES)
                blocklist = (blocklist as MutableList<String>?).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toMutableList()
            }
            if (!Files.exists(FILE)) runCatching {
                Files.createDirectories(FILE.parent)
                Files.writeString(FILE, GSON.toJson(current))
            }
        }
    }
}
