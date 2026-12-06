package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent
import com.cobblemon.mod.common.api.events.pokemon.PokemonSentEvent
import com.cobblemon.mod.common.api.events.pokemon.healing.PokemonHealedEvent
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.PlayerLookup
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import java.util.IdentityHashMap
import java.util.UUID
import kotlin.math.sqrt

/**
 * Makes the Pokémon out of their balls talk in their trainer's chat, "Cherry [Thayvenusx]: ...".
 *
 * After any line, a Pokémon stays quiet for the hard cooldown ([ChatterCooldowns]); only being sent out and
 * `/caraca speak` talk through it. Once it's over, the Pokémon says the reaction it held back or else an everyday line,
 * one Pokémon per trainer at a time, the kinds with shorter waits coming up more often. Lines about fights and battles
 * ([ChatterCombat], [ChatterBattle]) mind a silence of their own instead.
 * After a battle, every Pokémon that fought remembers it ([ChatterMemory]) and talks about it a few seconds later, then
 * brings it up now and then while the memory is fresh. A line is picked among the ones whose conditions fit
 * ([ChatterLine]), by weight and by how its nature talks ([ChatterNature]), leaving out the Pokémon's last few lines; a
 * line about a teammate, a Pokémon or a mob in sight gets one of those that fit it ([ChatterSubject]). On `/caraca speak`,
 * which has no kind, lines about the world around come first most of the time ([ChatterConfig.worldChance]), but only
 * when at least [MIN_WORLD_LINES] of them weren't said lately, so a lone weather line can't come back every time. Lines a teammate said lately
 * are left out too ([TEAM_RECENT_LINES]). Reactions ([ChatterTriggers]) and the send out lines about what it likes or
 * hates around it only happen with at least [MIN_CHOICES] lines to pick from and one not said lately; reactions also
 * wait between each other ([canReact]) and get rarer for topics talked about a lot lately ([ChatterHistory]). Everyone
 * who can see the Pokémon also gets the line in a speech bubble over it ([ChatterBubblePayload]). Being sent out of the
 * ball, in or out of battle, makes it talk right away; any other line waits until it has been out for [SETTLE_TICKS]
 * (5 seconds), so nothing is said before its model shows up. Every few seconds the sent out Pokémon look around for mobs ([ChatterSightings]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterSpeaker {

    private const val CHECK_TICKS = 20
    private const val TICKS_PER_SECOND = 20L
    private const val TICKS_PER_MINUTE = 1200L
    private const val TRAINER_COOLDOWN = 8 * TICKS_PER_SECOND
    private const val REACTION_GAP = 45 * TICKS_PER_SECOND
    private const val TEAM_REACTION_GAP = 20 * TICKS_PER_SECOND
    private const val TEAM_RECENT_LINES = 8
    private const val MIN_CHOICES = 3
    private const val SETTLE_TICKS = 100
    private val SEND_OUT_EVENTS = setOf(
        ChatterEvents.SENT_OUT, ChatterEvents.SENT_OUT_HEALED, ChatterEvents.SENT_OUT_REVIVED, ChatterEvents.SENT_INTO_BATTLE
    )
    private const val SPECIFICITY_BONUS = 0.5
    private const val MIN_WORLD_LINES = 3
    private const val SIGHT_TICKS = 100

    /**
     * The rare seasoning story ("Caraca. Uau..."), said on `/caraca speak <player> uau`.
     */
    const val SEASONED_MEALS_LINE = "rare/seasoning/seasoned_meals"

    private val reactions = HashMap<UUID, Long>()
    private val trainerTalk = HashMap<UUID, Long>()
    private val lastReaction = HashMap<UUID, Long>()
    private val trainerReaction = HashMap<UUID, Long>()
    private val teamSaid = HashMap<UUID, ArrayDeque<String>>()
    private val recent = HashMap<UUID, ArrayDeque<String>>()
    private var ticks = 0

    /**
     * Starts checking the Pokémon every second and listening to battles and captures.
     */
    fun register() {
        ServerTickEvents.END_SERVER_TICK.register(::tick)
        ServerTickEvents.END_SERVER_TICK.register { server ->
            if (!ChatterConfig.current.enabled) return@register
            ChatterBattle.tick(server)
            ChatterCombat.tick(server)
        }
        ChatterCombat.register()
        ChatterItems.register()
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.LOWEST, ::onBattleEnd)
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.LOWEST, ::onCapture)
        CobblemonEvents.POKEMON_SENT_POST.subscribe(Priority.LOWEST, ::onSentOut)
        CobblemonEvents.POKEMON_HEALED.subscribe(Priority.LOWEST, ::onHealed)
    }

    private fun tick(server: MinecraftServer) {
        if (++ticks % CHECK_TICKS != 0 || !ChatterConfig.current.enabled) return
        val now = server.overworld().gameTime
        val observing = ticks % SIGHT_TICKS == 0
        if (observing) ChatterSightings.prune(server)
        server.playerList.players.forEach { player ->
            ChatterSightings.look(player, now)
            if (observing) observe(player, now)
            if (now - (trainerTalk[player.uuid] ?: Long.MIN_VALUE / 2) < TRAINER_COOLDOWN) return@forEach
            for (pokemon in player.party()) {
                val entity = pokemon.entity ?: continue
                if (!entity.isAlive || entity.isBattling) continue
                if (ChatterCooldowns.isQuiet(pokemon.uuid, now)) continue
                if (reactions[pokemon.uuid]?.let { now >= it } == true) {
                    reactions -= pokemon.uuid
                    if (speak(pokemon, entity, player, true, now)) {
                        trainerTalk[player.uuid] = now
                        break
                    }
                    continue
                }
                val trigger = if (canReact(pokemon.uuid, player.uuid, now)) ChatterTriggers.take(pokemon.uuid, now, entity.random) else null
                val topicWeight = trigger?.let { ChatterHistory.of(pokemon).topicWeight(it.group) } ?: 0.0
                val rolled = entity.random.nextDouble() < topicWeight
                val reacted = trigger != null && rolled && when (trigger) {
                    ChatterTrigger.GAZE -> speak(pokemon, entity, player, false, now, gazeOnly = true)
                    else -> speak(pokemon, entity, player, false, now, topic = trigger.group)
                }
                if (trigger != null && reacted) {
                    ChatterTriggers.reacted(pokemon.uuid, trigger, now)
                    lastReaction[pokemon.uuid] = now
                    trainerReaction[player.uuid] = now
                    trainerTalk[player.uuid] = now
                    break
                }
                if (speak(pokemon, entity, player, false, now)) {
                    trainerTalk[player.uuid] = now
                    break
                }
            }
        }
    }

    /**
     * Whether a Pokémon may react to something now: at least [REACTION_GAP] since its own last reaction and
     * [TEAM_REACTION_GAP] since any reaction of its team, so a crowd of wild Pokémon walking by doesn't start a string
     * of comments. A reaction that has to wait stays queued.
     */
    private fun canReact(pokemon: UUID, player: UUID, now: Long): Boolean =
        now - (lastReaction[pokemon] ?: Long.MIN_VALUE / 2) >= REACTION_GAP &&
            now - (trainerReaction[player] ?: Long.MIN_VALUE / 2) >= TEAM_REACTION_GAP

    /**
     * Shows a trainer's sent out Pokémon the moment, so they react to what just changed ([ChatterTriggers]), lets the
     * ones at home remember what they see there ([ChatterHome]) and notices mints used on the party ([ChatterItems]).
     */
    private fun observe(player: ServerPlayer, now: Long) {
        player.party().forEach { pokemon ->
            val entity = pokemon.entity ?: return@forEach
            if (!entity.isAlive || entity.isBattling) return@forEach
            val context = ChatterContext(pokemon, player, null, entity, emptySet())
            ChatterTriggers.observe(pokemon.uuid, context, now, entity.random)
            if (context.atHome) ChatterHome.remember(pokemon, context.homeThings)
        }
        player.party().forEach(ChatterItems::checkMint)
    }

    /**
     * Makes every Pokémon a trainer has sent out say one of its everyday lines right away, of any kind, for
     * `/caraca speak`, even in their silence, which then starts over ([ChatterCooldowns]).
     *
     * @param player Trainer whose Pokémon talk.
     * @return How many Pokémon said something.
     */
    fun speakNow(player: ServerPlayer): Int {
        val now = player.server.overworld().gameTime
        var spoken = 0
        player.party().forEach { pokemon ->
            val entity = pokemon.entity ?: return@forEach
            if (!entity.isAlive || entity.isBattling) return@forEach
            if (speak(pokemon, entity, player, false, now, commanded = true)) spoken++
        }
        if (spoken > 0) trainerTalk[player.uuid] = now
        return spoken
    }

    /**
     * Makes one of the Pokémon a trainer has sent out, picked at random, say something right away, for
     * `/caraca speak <player>`, even in its silence, which then starts over ([ChatterCooldowns]).
     *
     * @param player Trainer whose Pokémon talks.
     * @param lineId Line to say no matter its conditions or chance, like [SEASONED_MEALS_LINE]; `null` for any
     * everyday line.
     * @return The Pokémon that talked, or `null` when none could.
     */
    fun speakOne(player: ServerPlayer, lineId: String? = null): Pokemon? {
        val now = player.server.overworld().gameTime
        val forced = lineId?.let { id -> ChatterLibrary.lines.firstOrNull { it.id == id } ?: return null }
        val out = player.party().mapNotNull { pokemon ->
            pokemon.entity?.takeIf { it.isAlive && !it.isBattling }?.let { pokemon to it }
        }.toMutableList()
        while (out.isNotEmpty()) {
            val (pokemon, entity) = out.removeAt(player.random.nextInt(out.size))
            if (speak(pokemon, entity, player, false, now, forced = forced, commanded = true)) {
                trainerTalk[player.uuid] = now
                return pokemon
            }
        }
        return null
    }

    /**
     * Picks a line for a Pokémon and says it.
     *
     * @param reaction Whether it's reacting to a battle that just ended, which picks a line about it when there's one.
     * @param events Events to talk about instead of the usual ones, like being sent out; only their lines are picked.
     * @param foe Foe to talk about instead of the remembered one, like the opponent it was sent out against.
     * @param topic Topic to talk about, for a reaction to something that just happened ([ChatterTriggers]); only everyday
     * lines of that topic are picked.
     * @param feelingsOnly Whether only lines about what it likes or hates around it count (`likes` and `dislikes`
     * conditions), so a Fire type let out next to water talks about the water first.
     * @param forced Line to say no matter what fits, for `/caraca speak <player> uau`. Like the lines with a chance, it
     * isn't kept among the recent ones.
     * @param commanded Whether `/caraca speak` asked for it, which talks through the silence.
     * @param fight Whether it's a line about a fight or a battle, which only minds the fight silence.
     * @return Whether it said something.
     */
    private fun speak(
        pokemon: Pokemon,
        entity: PokemonEntity,
        player: ServerPlayer,
        reaction: Boolean,
        now: Long,
        events: Set<String>? = null,
        foe: ChatterMemory? = null,
        topic: String? = null,
        feelingsOnly: Boolean = false,
        gazeOnly: Boolean = false,
        extra: Map<String, Set<String>> = emptyMap(),
        usedItem: ItemStack? = null,
        names: Map<String, Component> = emptyMap(),
        forced: ChatterLine? = null,
        commanded: Boolean = false,
        fight: Boolean = false
    ): Boolean {
        val sendOut = events?.any { it in SEND_OUT_EVENTS } == true
        if (entity.tickCount < SETTLE_TICKS && !sendOut) return false
        if (!sendOut && !commanded && forced == null && ChatterCooldowns.isQuiet(pokemon.uuid, now, fight)) return false
        val config = ChatterConfig.current
        val level = entity.level() as? ServerLevel ?: return false
        val memory = foe ?: ChatterMemory.of(pokemon)?.takeIf { now - it.time <= config.memoryMinutes * TICKS_PER_MINUTE }
        val context = ChatterContext(pokemon, player, memory, entity, events ?: eventsOf(pokemon, memory, reaction, level), extra, usedItem, names)
        val gazed = context.gazed
        if (gazeOnly && gazed == null) return false
        val language = player.clientInformation().language()
        val nature = ChatterLibrary.voiceOf(pokemon)
        val subjects = IdentityHashMap<ChatterLine, Map<ChatterSubject, List<ChatterSeen>>>()
        val fitting = ChatterLibrary.lines.filter { line ->
            if (line.chance > 0.0 || context.species.voice !in line.voices) return@filter false
            if (nature.toneWeight(line) <= 0.0 || !line.condition.matches(context)) return@filter false
            val lineText = ChatterText.textOf(line, language) ?: return@filter false
            if (!ChatterText.fits(lineText, context)) return@filter false
            val picks = HashMap<ChatterSubject, List<ChatterSeen>>()
            for (subject in ChatterSubject.entries) {
                if (!ChatterText.mentions(subject, line, lineText)) continue
                val fit = context.candidates(subject, line.condition).filter { ChatterText.fitsSubject(lineText, subject, it) }
                if (fit.isEmpty()) return@filter false
                picks[subject] = fit
            }
            if (picks.isNotEmpty()) subjects[line] = picks
            true
        }
        val eventLines = fitting.filter { line -> line.condition.events?.let { lineEvents -> events == null || lineEvents.any(events::contains) } == true }
        val pool = when {
            gazeOnly && gazed != null -> fitting.filter { line ->
                line.condition.events == null && subjects[line]?.get(gazed.first)?.any { it.id == gazed.second.id } == true
            }
            topic != null -> fitting.filter { it.condition.events == null && it.group == topic }
            feelingsOnly -> eventLines.filter { line -> line.condition.values.keys.any { it in FEELING_KEYS } }
            events != null -> eventLines
            eventLines.isNotEmpty() && (reaction || level.random.nextDouble() < config.eventChance) -> eventLines
            else -> fitting.filter { it.condition.events == null }
        }
        val aboutBattle = reaction && events == null || events?.contains(ChatterEvents.SENT_INTO_BATTLE) == true
        val said = recent.getOrPut(pokemon.uuid) { ArrayDeque() }
        val team = teamSaid.getOrPut(player.uuid) { ArrayDeque() }
        val fresh = pool.filter { it.id !in said && it.id !in team }
        if ((topic != null || feelingsOnly || gazeOnly) && (pool.size < MIN_CHOICES || fresh.isEmpty())) return false
        val candidates = fresh.ifEmpty { pool }
        val worldPool = candidates.filter { line -> line.condition.isWorld || subjects[line]?.keys?.any { it.isWorld } == true }
        val preferWorld = topic == null && !gazeOnly && !aboutBattle && worldPool.size >= MIN_WORLD_LINES && level.random.nextDouble() < config.worldChance
        val history = ChatterHistory.of(pokemon)
        val rare = if (forced == null && candidates.isNotEmpty()) rareLine(context, language, level) else null
        val line = forced ?: rare ?: pick(if (preferWorld) worldPool else candidates, nature, history, language, level) ?: return false
        subjects[line]?.forEach { (subject, fit) -> context.chosen[subject] = fit[level.random.nextInt(fit.size)] }
        if (gazeOnly && gazed != null) context.chosen[gazed.first] = gazed.second
        context.pickHousemate(level.random)
        context.ivStat = line.condition.values["iv_any"]?.let { ChatterStats.statsIn(pokemon, false, it) }?.pickWith(level)
        context.evStat = line.condition.values["ev_any"]?.let { ChatterStats.statsIn(pokemon, true, it) }?.pickWith(level)
        val text = ChatterText.textOf(line, language)?.let { ChatterText.render(it, context, level.random) } ?: return false

        val message = Component.empty()
            .append(pokemon.getDisplayName().copy().withStyle(ChatFormatting.GREEN))
            .append(Component.literal(" [${player.gameProfile.name}]: ").withStyle(ChatFormatting.GRAY))
            .append(text)
        listenersOf(player, entity, config.hearRadius).forEach { it.sendSystemMessage(message) }
        val bubble = ChatterBubblePayload(entity.id, message)
        (PlayerLookup.tracking(entity) + player).distinct().forEach { ServerPlayNetworking.send(it, bubble) }
        ChatterCooldowns.hush(pokemon.uuid, entity, now, fight)

        if (rare != null || forced != null) return true
        ChatterHistory.note(pokemon, line)
        said.addLast(line.id)
        while (said.size > config.recentLines) said.removeFirst()
        team.addLast(line.id)
        while (team.size > TEAM_RECENT_LINES) team.removeFirst()
        val aboutMemory = line.condition.events?.any { it in MEMORY_EVENTS } == true
        if (foe == null && memory != null && aboutMemory && !reaction) memory.copy(recalls = memory.recalls + 1).save(pokemon)
        return true
    }

    /**
     * Makes a Pokémon talk about an item just used on it or given to it, right away, when it's out of its ball
     * ([ChatterItems]).
     *
     * @param pokemon Pokémon the item was used on.
     * @param stack The item, for `{used}`, `null` when there's none to name.
     * @param values `used` and `used_group` values.
     */
    fun reactToItem(pokemon: Pokemon, stack: ItemStack?, values: Map<String, Set<String>>) {
        if (!ChatterConfig.current.enabled) return
        val entity = pokemon.entity ?: return
        val player = pokemon.getOwnerPlayer() ?: return
        val now = player.server.overworld().gameTime
        if (speak(pokemon, entity, player, true, now, setOf(ITEM_USED), extra = values, usedItem = stack)) trainerTalk[player.uuid] = now
    }

    /**
     * Makes a Pokémon talk about a foe's move that just hit it in battle ([ChatterBattle]).
     *
     * @param pokemon Pokémon that was hit.
     * @param player Its trainer.
     * @param foe The foe that used the move, the `{foe}` of the line.
     * @param values `hit`, `foe_effect`, `foe_move` and `move_hit` values, with how the battle stands ([ChatterBattleState]).
     * @param now Game time.
     * @return Whether it said something.
     */
    fun reactToHit(pokemon: Pokemon, player: ServerPlayer, foe: BattlePokemon, values: Map<String, Set<String>>, now: Long): Boolean =
        speakInBattle(pokemon, player, foe, ChatterBattle.HIT, values, now)

    /**
     * Makes a Pokémon talk about how its battle is going, at the start of a turn ([ChatterBattle]).
     *
     * @param pokemon Pokémon that talks.
     * @param player Its trainer.
     * @param foe The foe in front of it, the `{foe}` of the line.
     * @param values How the battle stands ([ChatterBattleState]).
     * @param now Game time.
     * @return Whether it said something.
     */
    fun reactToTurn(pokemon: Pokemon, player: ServerPlayer, foe: BattlePokemon, values: Map<String, Set<String>>, now: Long): Boolean =
        speakInBattle(pokemon, player, foe, ChatterEvents.IN_BATTLE, values, now)

    private fun speakInBattle(pokemon: Pokemon, player: ServerPlayer, foe: BattlePokemon, event: String, values: Map<String, Set<String>>, now: Long): Boolean {
        if (!ChatterConfig.current.enabled) return false
        val entity = pokemon.entity ?: return false
        val traits = ChatterTraits.compare(pokemon, foe.effectedPokemon)
        val memory = ChatterMemory(foe.originalPokemon.species.resourceIdentifier, foe.originalPokemon.uuid, traits, false, false, now, 0)
        return speak(pokemon, entity, player, true, now, setOf(event), memory, extra = values, fight = true)
    }

    /**
     * Makes a Pokémon talk about its trainer's fight with a mob ([ChatterCombat]).
     *
     * @param pokemon Pokémon that talks.
     * @param entity It, out of its ball.
     * @param player Its trainer.
     * @param event `fight`, `kill` or `threat`.
     * @param values What the fight is like, like `weapon`, `foe_kind` or `threat`.
     * @param names Names for `{target}` and `{threat}`.
     * @param now Game time.
     * @return Whether it said something.
     */
    fun reactToFight(
        pokemon: Pokemon,
        entity: PokemonEntity,
        player: ServerPlayer,
        event: String,
        values: Map<String, Set<String>>,
        names: Map<String, Component>,
        now: Long
    ): Boolean = speak(pokemon, entity, player, true, now, setOf(event), extra = values, names = names, fight = true)

    private fun <T> List<T>.pickWith(level: ServerLevel): T? = if (isEmpty()) null else this[level.random.nextInt(size)]

    private val FEELING_KEYS = setOf("likes", "dislikes")
    private const val ITEM_USED = "item_used"

    private val MEMORY_EVENTS = setOf(ChatterEvents.REMEMBER_WON, ChatterEvents.LOST_UNCAUGHT, ChatterEvents.LOST_CAUGHT)

    /**
     * Events a Pokémon can talk about: the battle that just ended when reacting, or else what it still remembers of it,
     * only now and then ([ChatterConfig.recallChance]), so the foe doesn't come up in every other line.
     */
    private fun eventsOf(pokemon: Pokemon, memory: ChatterMemory?, reaction: Boolean, level: ServerLevel): Set<String> {
        if (memory == null) return emptySet()
        if (reaction) {
            return when {
                memory.won -> setOf(ChatterEvents.JUST_WON)
                else -> setOf(ChatterEvents.JUST_LOST)
            }
        }
        val config = ChatterConfig.current
        if (memory.recalls >= config.memoryRepeats || level.random.nextDouble() >= config.recallChance) return emptySet()
        return when {
            memory.won && memory.traits.isNotEmpty() -> setOf(ChatterEvents.REMEMBER_WON)
            !memory.won && pokemon.currentHealth > 0 -> setOf(if (memory.caught) ChatterEvents.LOST_CAUGHT else ChatterEvents.LOST_UNCAUGHT)
            else -> emptySet()
        }
    }

    /**
     * Picks a topic, then a line of it ([ChatterLine.group]), so topics compete with each other and lines within their
     * topic. A topic weighs the square root of its lines' weights (so a topic with many lines doesn't drown the others)
     * times how much the Pokémon talked about it lately ([ChatterHistory]) times the priority of its kind
     * ([ChatterCooldowns.priorityOf]).
     *
     * Each line weighs its own weight, plus [SPECIFICITY_BONUS] of it for every condition besides `event` (lines written
     * for a mix of groups, like a gentle Pokémon that loves its trainer, come up a bit more than the general ones), times
     * its nature's and types' liking for its tones and length ([ChatterNature]: a Quiet one goes for short lines, a Jolly one for the
     * excited ones), times how new it is to the Pokémon (up to 6 times for a line never said).
     */
    private fun pick(lines: List<ChatterLine>, nature: ChatterNature, history: ChatterHistory.Record, language: String, level: ServerLevel): ChatterLine? {
        if (lines.isEmpty()) return null
        val weights = lines.associateWith { line ->
            val specific = line.condition.values.keys.count { it != "event" }
            val length = ChatterText.textOf(line, language)?.let(ChatterText::lengthOf) ?: 0
            line.weight.coerceAtLeast(1) * (1.0 + SPECIFICITY_BONUS * specific) * nature.toneWeight(line) *
                nature.lengthWeight(length) * history.lineWeight(line)
        }
        val topics = lines.groupBy { it.group }
        val topic = roll(topics.keys.toList(), level) { group ->
            sqrt(topics.getValue(group).sumOf { weights.getValue(it) }) * history.topicWeight(group) *
                ChatterCooldowns.priorityOf(ChatterCooldowns.categoryOf(group))
        } ?: return null
        return roll(topics.getValue(topic), level) { weights.getValue(it) }
    }

    /**
     * Rolls the lines with their own chance ([ChatterLine.chance]) once each, every time a Pokémon is about to talk.
     * They skip natures, topics and the recent lines, and say nothing about who's around, so any Pokémon can say them
     * again right away.
     */
    private fun rareLine(context: ChatterContext, language: String, level: ServerLevel): ChatterLine? =
        ChatterLibrary.lines.firstOrNull { line ->
            if (line.chance <= 0.0 || context.species.voice !in line.voices) return@firstOrNull false
            if (level.random.nextDouble() >= line.chance || !line.condition.matches(context)) return@firstOrNull false
            val text = ChatterText.textOf(line, language) ?: return@firstOrNull false
            ChatterText.fits(text, context) && ChatterSubject.entries.none { ChatterText.mentions(it, line, text) }
        }

    private fun <T> roll(options: List<T>, level: ServerLevel, weightOf: (T) -> Double): T? {
        if (options.isEmpty()) return null
        val weights = options.map(weightOf)
        var roll = level.random.nextDouble() * weights.sum()
        return options.indices.firstOrNull { index ->
            roll -= weights[index]
            roll < 0
        }?.let(options::get) ?: options.last()
    }

    private fun listenersOf(player: ServerPlayer, entity: PokemonEntity, radius: Int): List<ServerPlayer> {
        if (radius <= 0) return listOf(player)
        val level = entity.level() as? ServerLevel ?: return listOf(player)
        return (level.players().filter { it.distanceToSqr(entity) <= radius.toDouble() * radius } + player).distinct()
    }

    /**
     * Every player Pokémon that faced someone remembers the foe that stood out the most against it (the one with the
     * most [ChatterTraits], then the highest level) and how the battle went. Only some battles get a reaction a few
     * seconds later ([ChatterConfig.reactionChance]), and then from one of the team's fighters, not all of them.
     */
    private fun onBattleEnd(event: BattleVictoryEvent) {
        val server = event.battle.players.firstOrNull()?.server ?: return
        val now = server.overworld().gameTime
        val random = server.overworld().random
        (event.winners + event.losers).filterIsInstance<PlayerBattleActor>().forEach { actor ->
            val won = actor in event.winners
            val remembering = mutableListOf<Pokemon>()
            actor.pokemonList.forEach { fighter ->
                if (fighter.originalPokemon.isFainted()) ChatterRecovery.mark(fighter.originalPokemon, ChatterRecovery.FAINTED)
                val (foe, traits) = fighter.facedOpponents
                    .map { it to ChatterTraits.compare(fighter.effectedPokemon, it.effectedPokemon) }
                    .maxWithOrNull(compareBy({ it.second.size }, { it.first.effectedPokemon.level })) ?: return@forEach
                ChatterMemory(foe.originalPokemon.species.resourceIdentifier, foe.originalPokemon.uuid, traits, won, false, now, 0)
                    .save(fighter.originalPokemon)
                remembering += fighter.originalPokemon
            }
            if (remembering.isEmpty() || random.nextDouble() >= ChatterConfig.current.reactionChance) return@forEach
            val reacting = remembering[random.nextInt(remembering.size)]
            reactions[reacting.uuid] = now + ChatterConfig.current.reactionSeconds * TICKS_PER_SECOND
        }
    }

    /**
     * A Pokémon sent out of its ball says something about it right away. Out of battle it talks about the world or its
     * mood, or about being healed or back from fainting when that happened since it last went out ([ChatterRecovery]);
     * in battle it talks about the fight and the opponent in front of it, compared like a remembered foe
     * ([ChatterTraits]). Lines for the more specific moment come first: being healed or revived, then what it likes or
     * hates around it by its type (a Fire type next to water), falling back to the plain `sent_out` ones.
     */
    private fun onSentOut(event: PokemonSentEvent.Post) {
        if (!ChatterConfig.current.enabled) return
        val pokemon = event.pokemon
        val entity = event.pokemonEntity
        val player = pokemon.getOwnerPlayer() ?: return
        val now = player.server.overworld().gameTime
        ChatterTriggers.restart(pokemon.uuid)
        ChatterCooldowns.hush(pokemon.uuid, entity, now)
        val spoke = when (val battleId = entity.battleId) {
            null -> {
                val recovery = ChatterRecovery.take(pokemon)
                val specific = when (recovery) {
                    ChatterRecovery.FAINTED, ChatterRecovery.REVIVED -> ChatterEvents.SENT_OUT_REVIVED
                    ChatterRecovery.HEALED -> ChatterEvents.SENT_OUT_HEALED
                    else -> null
                }
                (specific != null && speak(pokemon, entity, player, true, now, setOf(specific))) ||
                    speak(pokemon, entity, player, true, now, setOf(ChatterEvents.SENT_OUT), feelingsOnly = true) ||
                    speak(pokemon, entity, player, true, now, setOf(ChatterEvents.SENT_OUT))
            }
            else -> {
                ChatterCooldowns.hush(pokemon.uuid, entity, now, fight = true)
                val battle = BattleRegistry.getBattle(battleId)
                val mine = battle?.actors?.firstNotNullOfOrNull { actor -> actor.pokemonList.firstOrNull { it.uuid == pokemon.uuid } }
                val foe = if (battle != null && mine != null) ChatterBattleState.foeOf(battle, mine) else null
                val values = if (battle != null && mine != null) ChatterBattleState.valuesOf(battle, mine, foe) else emptyMap()
                val memory = if (mine != null && foe != null) opponentOf(mine, foe, now) else null
                speak(pokemon, entity, player, true, now, setOf(ChatterEvents.SENT_INTO_BATTLE), memory, extra = values, fight = true)
            }
        }
        if (spoke) trainerTalk[player.uuid] = now
    }

    /**
     * The opponent a Pokémon faces when sent into a battle ([ChatterBattleState.foeOf]), as a foe it hasn't fought yet.
     */
    private fun opponentOf(mine: BattlePokemon, foe: BattlePokemon, now: Long): ChatterMemory {
        val traits = ChatterTraits.compare(mine.effectedPokemon, foe.effectedPokemon)
        return ChatterMemory(foe.originalPokemon.species.resourceIdentifier, foe.originalPokemon.uuid, traits, false, false, now, 0)
    }

    /**
     * Remembers that a hurt Pokémon was healed, or that a fainted one was brought back, so it can say so the next time
     * it's sent out. Healing a Pokémon that was already fine counts for nothing.
     */
    private fun onHealed(event: PokemonHealedEvent) {
        if (event.isCanceled) return
        val pokemon = event.pokemon
        when {
            pokemon.isFainted() -> ChatterRecovery.mark(pokemon, ChatterRecovery.REVIVED)
            pokemon.currentHealth < pokemon.maxHealth || pokemon.status != null -> ChatterRecovery.mark(pokemon, ChatterRecovery.HEALED)
        }
    }

    /**
     * A Pokémon whose last foe was just caught by its trainer remembers that.
     */
    private fun onCapture(event: PokemonCapturedEvent) {
        event.player.party().forEach { pokemon ->
            ChatterMemory.of(pokemon)?.takeIf { it.foeId == event.pokemon.uuid }?.copy(caught = true)?.save(pokemon)
        }
    }

    /**
     * Forgets a trainer's timers when they leave.
     *
     * @param player Trainer leaving.
     */
    fun forget(player: ServerPlayer) {
        trainerTalk -= player.uuid
        ChatterCombat.forget(player)
        trainerReaction -= player.uuid
        teamSaid -= player.uuid
        ChatterVillage.forget(player)
        ChatterFarms.forget(player)
        player.party().forEach {
            ChatterCooldowns.forget(it.uuid)
            reactions -= it.uuid
            recent -= it.uuid
            ChatterSightings.forget(it.uuid)
            ChatterTriggers.forget(it.uuid)
            ChatterItems.forget(it.uuid)
            lastReaction -= it.uuid
        }
    }
}
