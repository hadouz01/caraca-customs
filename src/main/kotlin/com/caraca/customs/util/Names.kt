package com.caraca.customs.util

import net.fabricmc.loader.api.FabricLoader
import java.util.Locale

/**
 * Readable names for ids that have no translation, like a color folder, a biome tag or a mod nobody named. Plain text
 * only, so the server can use it too.
 *
 * @author hadouz01
 * @since 1.7.11
 */
object Names {

    /**
     * Writes an id as capitalized words, so `snowy_forest` becomes "Snowy Forest".
     *
     * @param id Id or path, words split by `_` or `-`.
     */
    fun titleCase(id: String): String {
        return id.split('_', '-')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }
    }

    /**
     * Names a mod from its own metadata, or its id as capitalized words when it isn't loaded.
     *
     * @param id Mod id.
     */
    fun modName(id: String): String {
        return FabricLoader.getInstance().getModContainer(id).map { it.metadata.name }.orElse(titleCase(id))
    }
}
