package com.caraca.customs.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

/**
 * The option in another mod's own config file that turns its version of a mechanic off, like `allowOverLeveling` in
 * Radical Cobblemon Trainers' TOML. A missing file or key counts as on, since that's those mods' default.
 *
 * @property file Path of the file inside the config folder.
 *
 * @author hadouz01
 * @since 1.8.1
 */
sealed class ModSwitch(val file: String) {

    protected val path: Path get() = FabricLoader.getInstance().configDir.resolve(file)

    /**
     * Whether the other mod's version is on.
     */
    abstract fun isOn(): Boolean

    /**
     * Writes the option that turns the other mod's version off, keeping the rest of the file.
     */
    abstract fun turnOff()

    /**
     * Boolean keys of a JSON file, all set to `false` to turn it off. On while any of them isn't `false`.
     *
     * @property keys Top level keys.
     */
    class Json(file: String, private val keys: List<String>) : ModSwitch(file) {

        override fun isOn(): Boolean {
            val json = read() ?: return true
            return keys.any { key -> json.get(key)?.takeIf { it.isJsonPrimitive }?.asBoolean != false }
        }

        override fun turnOff() {
            val json = read() ?: JsonObject()
            keys.forEach { json.addProperty(it, false) }
            Files.createDirectories(path.parent)
            Files.writeString(path, GsonBuilder().setPrettyPrinting().create().toJson(json))
        }

        private fun read(): JsonObject? {
            if (!Files.exists(path)) return null
            return runCatching { JsonParser.parseString(Files.readString(path)).asJsonObject }.getOrNull()
        }
    }

    /**
     * A key of a TOML section, like the ones Forge Config API Port writes. Lines are edited in place, so comments and
     * the other values stay as they were.
     *
     * @property section Section name, without brackets.
     * @property key Key inside it.
     * @property offValue Value that turns the mechanic off, as written in the file.
     */
    class Toml(file: String, private val section: String, private val key: String, private val offValue: String) : ModSwitch(file) {

        private val keyLine = Regex("^(\\s*)${Regex.escape(key)}\\s*=\\s*(.*?)\\s*$")

        override fun isOn(): Boolean {
            val lines = read() ?: return true
            val index = keyIndex(lines) ?: return true
            return keyLine.find(lines[index])?.groupValues?.get(2) != offValue
        }

        override fun turnOff() {
            val lines = read()?.toMutableList() ?: mutableListOf()
            val keyIndex = keyIndex(lines)
            val sectionIndex = sectionIndex(lines)
            when {
                keyIndex != null -> lines[keyIndex] = keyLine.replace(lines[keyIndex]) { "${it.groupValues[1]}$key = $offValue" }
                sectionIndex != null -> lines.add(sectionIndex + 1, "\t$key = $offValue")
                else -> lines += listOf("", "[$section]", "\t$key = $offValue")
            }
            Files.createDirectories(path.parent)
            Files.write(path, lines)
        }

        private fun read(): List<String>? = if (Files.exists(path)) Files.readAllLines(path) else null

        private fun sectionIndex(lines: List<String>): Int? = lines.indexOfFirst { it.trim() == "[$section]" }.takeIf { it >= 0 }

        private fun keyIndex(lines: List<String>): Int? {
            val start = sectionIndex(lines) ?: return null
            for (index in start + 1 until lines.size) {
                if (lines[index].trim().startsWith("[")) return null
                if (keyLine.matches(lines[index])) return index
            }
            return null
        }
    }
}
