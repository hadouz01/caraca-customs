package com.caraca.customs.spawnalert

import com.caraca.customs.network.SpawnBeamPayload
import com.caraca.customs.progression.SpawnGroup
import com.caraca.customs.progression.SpawnGroupRegistry
import com.cobblemon.mod.common.api.pokemon.labels.CobblemonPokemonLabels
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import java.util.UUID
import kotlin.math.atan2

/**
 * Spawn alerts: when a wild Pokémon of a category or bucket turned on in [SpawnAlertConfig] spawns, everyone on the
 * server gets a color-coded chat message with its category, name, level, direction from the nearest player, biome and
 * coordinates. Hovering the name shows its IVs, nature, gender and ability; clicking it makes the Pokémon glow pink (through a scoreboard team)
 * and puts a raid crystal style beam over it, for the one who clicked, for a minute.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object SpawnAlerts {

    private const val SECTORS = 8
    private const val SECTOR_DEGREES = 360.0 / SECTORS
    private const val HIGHLIGHT_TICKS = 1200L
    private const val BEAM_INTERVAL = 10L
    private const val LEVEL_COLOR = 0xA8D400
    private const val DIRECTION_COLOR = 0xFF6B6B
    private const val CATEGORY_COLOR = 0xFF55FF
    private const val PLAYER_COLOR = 0x39FF14
    private const val BULLET = "•"
    private const val GLOW_TEAM = "caraca_spawn_alert"
    private val DIRECTIONS = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")
    private val STARTERS = setOf(SpawnGroup.STARTER_STAGE_1, SpawnGroup.STARTER_STAGE_2, SpawnGroup.STARTER_STAGE_3)
    private val VOWEL_CATEGORIES = setOf("alpha", "ultra_beast", "uncommon", "ultra_rare")
    private val STATS = listOf(Stats.HP, Stats.ATTACK, Stats.DEFENCE, Stats.SPECIAL_ATTACK, Stats.SPECIAL_DEFENCE, Stats.SPEED)

    /**
     * A highlighted Pokémon.
     *
     * @property until Game time the highlight ends.
     * @property viewers Players who clicked its alert.
     */
    private class Highlight(var until: Long, val viewers: MutableSet<UUID> = HashSet())

    /**
     * A Pokémon that set off an alert, kept to tell when it despawns.
     *
     * @property name Its name when it appeared.
     * @property level Its level when it appeared.
     * @property categories The categories that fit it.
     */
    private class Alerted(val name: Component, val level: Int, val categories: List<String>)

    /**
     * Rarity bucket of the spawn being added right now, set by `SpawnBucketMixin`, null outside Cobblemon spawns.
     */
    @JvmField
    var spawningBucket: String? = null

    private val alerted = HashMap<UUID, Alerted>()
    private val highlights = HashMap<UUID, Highlight>()
    private val beamViewers = HashSet<UUID>()

    /**
     * Keeps the highlights going: the beams every half second and the end of each one. Everything is cleared when the
     * server stops.
     */
    fun register() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            if (highlights.isNotEmpty() || beamViewers.isNotEmpty()) {
                if (server.tickCount % BEAM_INTERVAL == 0L) refresh(server)
            }
        }
        ServerEntityEvents.ENTITY_UNLOAD.register { entity, level -> onUnloaded(level, entity) }
        ServerLifecycleEvents.SERVER_STOPPING.register { server ->
            highlights.keys.forEach { uuid -> findPokemon(server, uuid)?.let { glow(server, it, false) } }
            highlights.clear()
            beamViewers.clear()
            alerted.clear()
            server.scoreboard.getPlayerTeam(GLOW_TEAM)?.let { server.scoreboard.removePlayerTeam(it) }
        }
        ServerLifecycleEvents.SERVER_STARTED.register { server ->
            server.scoreboard.getPlayerTeam(GLOW_TEAM)?.let { server.scoreboard.removePlayerTeam(it) }
        }
    }

    /**
     * Announces a Pokémon that just entered the world, if it is wild and fits an alert turned on. Called by `SpawnAlertMixin`
     * for every new entity, natural spawns and commands alike.
     *
     * @param level Level it entered.
     * @param entity The new entity.
     */
    @JvmStatic
    fun onAdded(level: ServerLevel, entity: Entity) {
        if (entity !is PokemonEntity || !entity.pokemon.isWild()) return
        val categories = categoriesOf(entity.pokemon, SpawnAlertConfig.current, spawningBucket)
        if (categories.isEmpty()) return
        alerted[entity.uuid] = Alerted(entity.pokemon.getDisplayName(), entity.pokemon.level, categories)
        announce(level, entity, categories)
    }

    /**
     * Makes a Pokémon glow and puts a beam over it for the player, when it's still out there.
     *
     * @param player Player who clicked the alert.
     * @param uuid Pokémon's entity.
     * @return Whether it was found.
     */
    fun highlight(player: ServerPlayer, uuid: UUID): Boolean {
        val server = player.server
        val entity = findPokemon(server, uuid) ?: return false
        if (!entity.pokemon.isWild()) return false
        val highlight = highlights.getOrPut(uuid) { Highlight(0L) }
        highlight.until = server.overworld().gameTime + HIGHLIGHT_TICKS
        highlight.viewers.add(player.uuid)
        glow(server, entity, true)
        sendBeams(server, player.uuid)
        return true
    }

    private fun glow(server: MinecraftServer, entity: PokemonEntity, on: Boolean) {
        val scoreboard = server.scoreboard
        val team = scoreboard.getPlayerTeam(GLOW_TEAM)
            ?: scoreboard.addPlayerTeam(GLOW_TEAM).also { it.color = ChatFormatting.LIGHT_PURPLE }
        if (on) scoreboard.addPlayerToTeam(entity.scoreboardName, team)
        else if (entity.team == team) scoreboard.removePlayerFromTeam(entity.scoreboardName, team)
        entity.setGlowingTag(on)
    }

    private fun findPokemon(server: MinecraftServer, uuid: UUID): PokemonEntity? =
        server.allLevels.firstNotNullOfOrNull { it.getEntity(uuid) as? PokemonEntity }?.takeIf { it.isAlive }

    private fun refresh(server: MinecraftServer) {
        val now = server.overworld().gameTime
        val ended = highlights.filter { (uuid, highlight) ->
            val entity = findPokemon(server, uuid)
            val over = entity == null || !entity.pokemon.isWild() || now >= highlight.until
            if (over) entity?.let { glow(server, it, false) }
            over
        }.keys
        val viewers = HashSet<UUID>(beamViewers)
        highlights.values.forEach { viewers.addAll(it.viewers) }
        ended.forEach { highlights.remove(it) }
        beamViewers.clear()
        viewers.forEach { sendBeams(server, it) }
    }

    private fun sendBeams(server: MinecraftServer, viewer: UUID) {
        val player = server.playerList.getPlayer(viewer) ?: return
        val positions = highlights.filterValues { viewer in it.viewers }.mapNotNull { (uuid, _) -> findPokemon(server, uuid)?.position() }
        if (positions.isNotEmpty()) beamViewers.add(viewer)
        ServerPlayNetworking.send(player, SpawnBeamPayload(positions))
    }

    private fun categoriesOf(pokemon: Pokemon, config: SpawnAlertConfig, bucket: String?): List<String> {
        val found = ArrayList<String>()
        if (config.shiny && pokemon.shiny) found.add("shiny")
        if (config.alpha && pokemon.isAlpha) found.add("alpha")
        if (config.mythical && pokemon.hasLabels(CobblemonPokemonLabels.MYTHICAL)) found.add("mythical")
        if (config.legendary && pokemon.hasLabels(CobblemonPokemonLabels.LEGENDARY)) found.add("legendary")
        if (config.ultraBeast && pokemon.hasLabels(CobblemonPokemonLabels.ULTRA_BEAST)) found.add("ultra_beast")
        if (config.paradox && pokemon.hasLabels(CobblemonPokemonLabels.PARADOX)) found.add("paradox")
        val group = SpawnGroupRegistry.groupOf(pokemon.species.resourceIdentifier)
        if (config.starter && group in STARTERS) found.add("starter")
        val rarity = bucket?.replace('-', '_')
        if (rarity != null && config.buckets[rarity] == true) found.add(rarity)
        return found
    }

    private fun announce(level: ServerLevel, entity: PokemonEntity, categories: List<String>) {
        val player = level.getNearestPlayer(entity.x, entity.y, entity.z, -1.0, false) ?: return
        val degrees = (Math.toDegrees(atan2(entity.x - player.x, -(entity.z - player.z))) + 360.0) % 360.0
        val sector = ((degrees + SECTOR_DEGREES / 2) / SECTOR_DEGREES).toInt() % SECTORS
        val pos = entity.blockPosition()
        val biome = level.getBiome(pos).unwrapKey().map { it.location() }.orElse(null)

        val message = Component.translatable(
            "text.caraca_customs.spawn_alert",
            styled(Component.literal("[SPAWN]"), ChatFormatting.AQUA, bold = true),
            styled(Component.literal(BULLET), ChatFormatting.WHITE),
            phrase(alertName(entity), categories, ChatFormatting.WHITE, true),
            colored(Component.translatable("text.caraca_customs.spawn_alert.level", entity.pokemon.level), LEVEL_COLOR),
            colored((player.displayName ?: Component.literal(player.gameProfile.name)).copy(), PLAYER_COLOR),
            colored(Component.translatable("text.caraca_customs.spawn_alert.${DIRECTIONS[sector]}"), DIRECTION_COLOR),
            styled(biomeName(biome), ChatFormatting.AQUA),
            styled(Component.literal("[${pos.x}, ${pos.y}, ${pos.z}]"), ChatFormatting.YELLOW)
        ).withStyle(ChatFormatting.GRAY)
        level.server.playerList.broadcastSystemMessage(message, false)
    }

    private fun alertName(entity: PokemonEntity): MutableComponent =
        styled(entity.pokemon.getDisplayName().copy(), ChatFormatting.GOLD, bold = true).withStyle {
            it.withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, details(entity.pokemon)))
                .withClickEvent(ClickEvent(ClickEvent.Action.RUN_COMMAND, "/caraca spawnalert ${entity.uuid}"))
        }

    private fun phrase(name: Component, categories: List<String>, base: ChatFormatting, tinted: Boolean): Component {
        val article = if (categories.first() in VOWEL_CATEGORIES) "an" else "a"
        val names = Component.empty()
        categories.forEachIndexed { index, id ->
            if (index > 0) names.append(" ")
            val category = Component.translatable("text.caraca_customs.spawn_alert.category.$id")
            names.append(if (tinted) colored(category, CATEGORY_COLOR) else category)
        }
        return Component.translatable(
            "text.caraca_customs.spawn_alert.phrase",
            Component.translatable("text.caraca_customs.spawn_alert.article.$article"),
            names,
            name
        ).withStyle(base)
    }

    private fun onUnloaded(level: ServerLevel, entity: Entity) {
        if (entity !is PokemonEntity) return
        val info = alerted.remove(entity.uuid) ?: return
        if (entity.removalReason != Entity.RemovalReason.DISCARDED || !entity.pokemon.isWild() || entity.pokemon.currentHealth <= 0) return
        val message = Component.translatable(
            "text.caraca_customs.spawn_alert.despawn",
            phrase(styled(info.name.copy(), ChatFormatting.GOLD), info.categories, ChatFormatting.GRAY, false),
            Component.literal(BULLET),
            Component.translatable("text.caraca_customs.spawn_alert.level", info.level),
            styled(Component.translatable("text.caraca_customs.spawn_alert.despawn.word"), ChatFormatting.RED)
        ).withStyle(ChatFormatting.GRAY)
        level.server.playerList.broadcastSystemMessage(message, false)
    }

    private fun details(pokemon: Pokemon): Component {
        val lines = Component.empty()
        lines.append(styled(Component.translatable("text.caraca_customs.spawn_alert.hover.ivs"), ChatFormatting.GOLD, bold = true))
        for (stat in STATS) {
            lines.append("\n").append(styled(stat.displayName.copy(), ChatFormatting.GRAY))
                .append(styled(Component.literal(": ${pokemon.ivs.getOrDefault(stat)}"), ChatFormatting.WHITE))
        }
        lines.append("\n").append(labeled("nature", Component.translatable(pokemon.nature.displayName)))
        lines.append("\n").append(labeled("gender", Component.translatable("cobblemon.gender.${pokemon.gender.name.lowercase()}")))
        lines.append("\n").append(labeled("ability", Component.translatable(pokemon.ability.displayName)))
        lines.append("\n").append(styled(Component.translatable("text.caraca_customs.spawn_alert.hover.click"), ChatFormatting.DARK_GRAY))
        return lines
    }

    private fun labeled(key: String, value: Component): Component =
        styled(Component.translatable("text.caraca_customs.spawn_alert.hover.$key"), ChatFormatting.GRAY)
            .append(styled(value.copy(), ChatFormatting.WHITE))

    private fun styled(component: MutableComponent, color: ChatFormatting, bold: Boolean = false): MutableComponent =
        component.withStyle(Style.EMPTY.withColor(color).withBold(bold))

    private fun colored(component: MutableComponent, rgb: Int): MutableComponent =
        component.withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)))

    private fun biomeName(id: ResourceLocation?): MutableComponent {
        if (id == null) return Component.literal("?")
        val fallback = id.path.replace('_', ' ').replaceFirstChar { it.uppercase() }
        return Component.translatableWithFallback("biome.${id.namespace}.${id.path}", fallback)
    }
}
