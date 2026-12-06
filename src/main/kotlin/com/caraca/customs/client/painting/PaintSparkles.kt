package com.caraca.customs.client.painting

import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.modules.BallTier
import com.caraca.customs.painting.BallPainting
import com.cobblemon.mod.common.api.pokeball.PokeBalls
import com.cobblemon.mod.common.pokeball.PokeBall
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.Resource
import net.minecraft.server.packs.resources.ResourceManager

/**
 * Send out sparkles a Colourful Ball can have: every ball with a send out effect (`bedrock/particles/.../<ball>/battle/
 * sendflash.particle.json`, Cobblemon's, Caraca Customs' and any pack's). Ancient balls that share the sparkle of a
 * plain ball are left out. Each one is named after its ball without the word "Ball" ("Azure", "Ultra Azure",
 * "Master"), except Cobblemon's Ultra Ball, which keeps its full name so it isn't mistaken for the Ultra balls. The
 * regular balls share one sparkle, so they show up as a single "Regular" with the Poké Ball's.
 *
 * The flash shown in the painter is read from the effect itself (its texture and flipbook), since Cobblemon names its
 * textures after each ball, like `greatsendflash.png`.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object PaintSparkles {

    /**
     * Kind of ball a sparkle comes from, in the order they're listed.
     *
     * @property key Lang key of its name.
     */
    enum class Group(val key: String) {
        REGULAR("text.caraca_customs.painter.group.regular"),
        ULTRA("text.caraca_customs.painter.group.ultra"),
        CARACA("text.caraca_customs.painter.group.caraca"),
        COBBLEMON("text.caraca_customs.painter.group.cobblemon"),
        OTHER("text.caraca_customs.painter.group.other")
    }

    /**
     * How the list is sorted.
     *
     * @property key Lang key of its name.
     */
    enum class Sorting(val key: String) {
        BY_TYPE("text.caraca_customs.painter.sort.type"),
        BY_NAME("text.caraca_customs.painter.sort.name")
    }

    /**
     * Frames of a send out flash on its texture.
     *
     * @property texture The texture.
     * @property width Texture width.
     * @property height Texture height.
     * @property frames Number of frames.
     * @property frameWidth Width of one frame.
     * @property frameHeight Height of one frame.
     * @property stepX Distance from one frame to the next, across.
     * @property stepY Distance from one frame to the next, down.
     */
    data class Flash(
        val texture: ResourceLocation,
        val width: Int,
        val height: Int,
        val frames: Int,
        val frameWidth: Int,
        val frameHeight: Int,
        val stepX: Int,
        val stepY: Int
    )

    /**
     * One sparkle.
     *
     * @property id Particle folder, like `azureball`.
     * @property name Name shown.
     * @property group Kind of ball it comes from.
     * @property order Place inside its group.
     * @property flash Its send out flash, `null` when it can't be read.
     */
    data class Sparkle(val id: String, val name: Component, val group: Group, val order: Int, val flash: Flash?)

    private const val PARTICLES = "bedrock/particles"
    private const val SENDFLASH = "/battle/sendflash.particle.json"
    private const val ANCIENT = "ancient"
    private const val ULTRA = "ultra"
    private const val REGULAR_ID = "pokeball"
    private const val REGULAR_NAME_KEY = "text.caraca_customs.painter.sparkle.regular"
    private const val PARTICLE_TEXTURES = "textures/particles/"
    private const val TEXTURES = "textures/particle/"
    private val BALL_WORD = Regex("(?i)\\s*-?\\b(ball|bola)\\b\\s*|(?i)bola$")

    /**
     * Regular balls by color: the seven Apricorn colors first, then their mixes, like the color mixing recipes.
     */
    private val COLOR_ORDER = listOf(
        "poke", "citrine", "azure", "verdant", "roseate", "slate", "premier",
        "aquamarine", "cherry", "cinnamon", "lavender", "lime", "saffron", "smoked"
    )

    private var cached: List<Sparkle>? = null

    /**
     * Every sparkle, by type.
     */
    fun all(): List<Sparkle> = cached ?: load().also { cached = it }

    /**
     * Every sparkle, sorted.
     *
     * @param sorting How to sort them.
     */
    fun sorted(sorting: Sorting): List<Sparkle> = when (sorting) {
        Sorting.BY_TYPE -> all()
        Sorting.BY_NAME -> all().sortedBy { it.name.string.lowercase() }
    }

    /**
     * Finds a sparkle.
     *
     * @param id Particle folder.
     */
    fun byId(id: String?): Sparkle? = id?.let { wanted -> all().firstOrNull { it.id == wanted } }

    /**
     * Forgets the list, after a resource reload or a language change.
     */
    fun clear() {
        cached = null
    }

    private fun load(): List<Sparkle> {
        val manager = Minecraft.getInstance().resourceManager
        val effects = manager.listResources(PARTICLES) { it.path.endsWith(SENDFLASH) }.entries
            .associate { (file, resource) -> file.path.removeSuffix(SENDFLASH).substringAfterLast('/') to (file to resource) }
            .filterKeys { key -> key.isNotEmpty() && BallPainting.COLOURFUL_BALLS.none { key == it.name.path.replace("_", "") } }
        val balls = HashMap<String, PokeBall>()
        PokeBalls.all().forEach { ball -> balls.putIfAbsent(ball.name.path.replace("_", ""), ball) }
        PokeBalls.all().filter { CustomBallRegistry.getBallByName(it.name.path)?.id == it.name }
            .forEach { balls[it.name.path.replace("_", "")] = it }
        val cobblemonOrder = PokeBalls.all().map { it.name }

        return effects.entries
            .filter { (id, _) -> balls.containsKey(id) && !(id.startsWith(ANCIENT) && effects.containsKey(id.removePrefix(ANCIENT))) }
            .map { (id, effect) ->
                val ball = balls.getValue(id)
                val group = groupOf(ball)
                Sparkle(id, nameOf(ball), group, orderOf(ball, group, cobblemonOrder), flashOf(manager, effect.first.namespace, effect.second))
            }
            .filter { it.group != Group.REGULAR || it.id == REGULAR_ID }
            .map { if (it.group == Group.REGULAR) it.copy(name = Component.translatable(REGULAR_NAME_KEY)) else it }
            .sortedWith(compareBy<Sparkle>({ it.group.ordinal }, { it.order }, { it.name.string.lowercase() }))
    }

    private fun groupOf(ball: PokeBall): Group {
        val custom = CustomBallRegistry.getBallByName(ball.name.path)?.takeIf { it.id == ball.name }
        return when {
            custom != null -> when (custom.props.tier) {
                BallTier.REGULAR -> Group.REGULAR
                BallTier.ULTRA -> Group.ULTRA
                BallTier.CARACA -> Group.CARACA
            }
            ball.name.namespace == "cobblemon" -> Group.COBBLEMON
            else -> Group.OTHER
        }
    }

    private fun orderOf(ball: PokeBall, group: Group, cobblemonOrder: List<ResourceLocation>): Int = when (group) {
        Group.REGULAR, Group.ULTRA -> {
            val color = ball.name.path.removePrefix("${ULTRA}_").removeSuffix("_ball")
            COLOR_ORDER.indexOf(color).takeIf { it >= 0 } ?: (COLOR_ORDER.size + 1)
        }
        else -> cobblemonOrder.indexOf(ball.name)
    }

    private fun nameOf(ball: PokeBall): Component {
        val full = ball.item().description.string
        val short = full.replace(BALL_WORD, " ").trim()
        return Component.literal(if (short.isEmpty() || short.equals(ULTRA, ignoreCase = true)) full else short)
    }

    /**
     * Reads the texture and flipbook of a send out flash effect.
     */
    private fun flashOf(manager: ResourceManager, namespace: String, resource: Resource): Flash? {
        return runCatching {
            val json = resource.openAsReader().use { JsonParser.parseReader(it).asJsonObject }
            val effect = json.getAsJsonObject("particle_effect")
            val texturePath = effect.getAsJsonObject("description").getAsJsonObject("basic_render_parameters").get("texture").asString
            val uv = effect.getAsJsonObject("components").getAsJsonObject("minecraft:particle_appearance_billboard").getAsJsonObject("uv")
            val texture = textureOf(manager, namespace, texturePath) ?: return null
            val flipbook = uv.getAsJsonObject("flipbook")
            val width = uv.get("texture_width").asInt
            val height = uv.get("texture_height").asInt
            if (flipbook == null) return Flash(texture, width, height, 1, width, height, 0, 0)
            val size = flipbook.getAsJsonArray("size_UV")
            val step = flipbook.getAsJsonArray("step_UV")
            Flash(texture, width, height, maxOf(1, number(flipbook, "max_frame")), size[0].asInt, size[1].asInt, step[0].asInt, step[1].asInt)
        }.getOrNull()
    }

    /**
     * Finds the texture file of an effect: Bedrock paths say `textures/particles/...`, the files live in
     * `textures/particle/...`.
     */
    private fun textureOf(manager: ResourceManager, namespace: String, path: String): ResourceLocation? {
        val id = ResourceLocation.tryParse(path.substringBefore(':', namespace) + ":" + path.substringAfter(':')) ?: return null
        val candidates = listOf(id.withPath { it.replaceFirst(PARTICLE_TEXTURES, TEXTURES) + ".png" }, id.withPath { "$it.png" })
        return candidates.firstOrNull { manager.getResource(it).isPresent }
    }

    private fun number(json: JsonObject, key: String): Int = json.get(key)?.let { runCatching { it.asInt }.getOrNull() } ?: 1
}
