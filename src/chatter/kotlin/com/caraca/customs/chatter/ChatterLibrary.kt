package com.caraca.customs.chatter

import com.caraca.CaracaCustoms
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.Species
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path

/**
 * Every line and species file of the chatter, read from data packs (`data/<namespace>/chatter/`) and then from
 * `config/caraca_customs/chatter/`, where a file with the same name replaces the pack's. Read again on `/reload`, so lines
 * can be written and changed without building the mod:
 *
 * - `lines/<name>.json`: `{"group", "voice", "requires", "lines": [{"id", "text", "when", "weight", "tone", "group", "voice"}]}`
 *   ([ChatterLine]); everything but `lines` is optional.
 * - `species/<species>.json`: `{"age", "temperaments", "sounds", "bodies", "groups", "voice", "requires"}` ([ChatterSpecies]).
 * - `requires` lists mod ids: a file whose mods aren't all loaded is left out, like the Mobmon mobs' lines.
 * - `nature_groups.json`: nature group names, each with its natures.
 * - `nature_tones.json`: how each nature talks ([ChatterNature]), by nature name.
 * - `type_tones.json`: how much each type likes each tone, by type name, like `{"dark": {"sweet": 0.0}}`.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterLibrary : SimpleSynchronousResourceReloadListener {

    private const val FOLDER = "chatter"
    private const val EXTENSION = ".json"
    private const val NATURE_GROUPS = "nature_groups"
    private const val NATURE_TONES = "nature_tones"
    private const val TYPE_TONES = "type_tones"
    private const val QUIRKY = "quirky"

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/chatter")

    /**
     * Folder players and server owners can put their own lines in.
     */
    val CONFIG_FOLDER: Path = FabricLoader.getInstance().configDir.resolve("caraca_customs").resolve(FOLDER)

    /**
     * Every line read.
     */
    var lines: List<ChatterLine> = emptyList()
        private set

    private var speciesFiles: Map<String, JsonObject> = emptyMap()
    private var natureGroups: Map<String, String> = emptyMap()
    private var natures: Map<String, ChatterNature> = emptyMap()
    private var typeTones: Map<String, Map<String, Double>> = emptyMap()
    private val speciesCache = HashMap<String, ChatterSpecies>()

    /**
     * Starts reading the files on every data pack reload.
     */
    fun register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(this)
    }

    override fun getFabricId(): ResourceLocation = CaracaCustoms.id(FOLDER)

    override fun onResourceManagerReload(manager: ResourceManager) {
        val lineFiles = filesOf(manager, "lines")
        lines = lineFiles.filterValues(::isAvailable).flatMap { (name, json) ->
            val group = json.get("group")?.asString?.lowercase()
            val voices = json.get("voice")?.let(ChatterCondition::valuesOf).orEmpty()
            json.getAsJsonArray("lines")?.mapNotNull { line ->
                runCatching { ChatterLine.of(name, line.asJsonObject, group, voices) }.onFailure { LOGGER.warn("Skipped a line of {}: {}", name, it.message) }.getOrNull()
            }.orEmpty()
        }
        speciesFiles = filesOf(manager, "species").filterValues(::isAvailable)
        val rootFiles = filesOf(manager, "")
        natureGroups = rootFiles[NATURE_GROUPS]?.entrySet()
            ?.flatMap { (group, members) -> members.asJsonArray.map { it.asString.lowercase() to group.lowercase() } }
            ?.toMap().orEmpty()
        natures = rootFiles[NATURE_TONES]?.entrySet()?.mapNotNull { (nature, json) ->
            runCatching { nature.lowercase() to ChatterNature.of(json.asJsonObject) }.onFailure { LOGGER.warn("Skipped the nature {}: {}", nature, it.message) }.getOrNull()
        }?.toMap().orEmpty()
        typeTones = rootFiles[TYPE_TONES]?.entrySet()?.mapNotNull { (type, json) ->
            runCatching { type.lowercase() to json.asJsonObject.entrySet().associate { (tone, weight) -> tone.lowercase() to weight.asDouble.coerceAtLeast(0.0) } }
                .onFailure { LOGGER.warn("Skipped the type {}: {}", type, it.message) }.getOrNull()
        }?.toMap().orEmpty()
        speciesCache.clear()
        LOGGER.info("Read {} chatter lines from {} files and {} species", lines.size, lineFiles.size, speciesFiles.size)
    }

    /**
     * How a species talks: its file, or else its defaults ([ChatterSpecies.defaultsOf]).
     *
     * @param species Species to look up.
     */
    fun speciesOf(species: Species): ChatterSpecies = speciesCache.getOrPut(species.resourceIdentifier.path) {
        val file = speciesFiles[species.resourceIdentifier.path]
        runCatching { if (file != null) ChatterSpecies.of(species, file) else ChatterSpecies.defaultsOf(species) }
            .getOrElse { ChatterSpecies("adult", emptySet(), ChatterSpecies.soundsOf(species.name)) }
    }

    /**
     * Group of a nature, like `gentle` for Gentle and Calm.
     *
     * @param nature Nature name, like `gentle`.
     * @return The group, or the nature itself when no group has it.
     */
    fun natureGroupOf(nature: String): String = natureGroups[nature] ?: nature

    /**
     * How a nature talks.
     *
     * @param nature Nature name, like `quiet`.
     * @return Its tones, or [ChatterNature.PLAIN] when `nature_tones.json` leaves it out.
     */
    fun natureOf(nature: String): ChatterNature = natures[nature] ?: ChatterNature.PLAIN

    /**
     * How a Pokémon talks: its nature, kept inside what its types allow. A tone weighs the product of what each type
     * gives it, so a Dark and Fairy type still never goes sweet on the general lines. Quirky ones ignore their types,
     * the only nature that can.
     *
     * @param pokemon The Pokémon talking.
     */
    fun voiceOf(pokemon: Pokemon): ChatterNature {
        val nature = pokemon.nature.name.path
        val voice = natureOf(nature)
        if (nature == QUIRKY) return voice
        val tones = HashMap<String, Double>()
        pokemon.types.forEach { type ->
            typeTones[type.showdownId.lowercase()]?.forEach { (tone, weight) -> tones[tone] = (tones[tone] ?: 1.0) * weight }
        }
        return if (tones.isEmpty()) voice else voice.copy(typeTones = tones)
    }

    /**
     * Reads the JSON files of a folder from the data packs, then from the config folder, by file name.
     *
     * @param folder Folder inside `chatter/`, empty for the root.
     */
    private fun filesOf(manager: ResourceManager, folder: String): Map<String, JsonObject> {
        val files = linkedMapOf<String, JsonObject>()
        val path = if (folder.isEmpty()) FOLDER else "$FOLDER/$folder"
        manager.listResources(path) { it.path.endsWith(EXTENSION) }.forEach { (location, resource) ->
            val relative = location.path.removePrefix("$path/")
            if (folder.isEmpty() && '/' in relative) return@forEach
            read(location.toString()) { resource.openAsReader().use(JsonParser::parseReader).asJsonObject }?.let { files[relative.removeSuffix(EXTENSION)] = it }
        }
        val local = if (folder.isEmpty()) CONFIG_FOLDER else CONFIG_FOLDER.resolve(folder)
        runCatching {
            if (Files.isDirectory(local)) Files.list(local).use { stream ->
                stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(EXTENSION) }.sorted().forEach { file ->
                    read(file.toString()) { Files.newBufferedReader(file).use(JsonParser::parseReader).asJsonObject }
                        ?.let { files[file.fileName.toString().removeSuffix(EXTENSION)] = it }
                }
            }
        }
        return files
    }

    /**
     * Whether every mod a file `requires` is loaded.
     *
     * @param json The file as written.
     */
    private fun isAvailable(json: JsonObject): Boolean =
        json.get("requires")?.let(ChatterCondition::valuesOf)?.all(FabricLoader.getInstance()::isModLoaded) ?: true

    private fun read(name: String, reader: () -> JsonObject): JsonObject? {
        return runCatching(reader).onFailure { LOGGER.warn("Couldn't read the chatter file {}: {}", name, it.message) }.getOrNull()
    }
}
