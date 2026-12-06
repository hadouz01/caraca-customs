package com.caraca.customs.chatter

import com.cobblemon.mod.common.api.moves.Move
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.Gender
import com.cobblemon.mod.common.util.party
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.util.RandomSource

/**
 * Turns a line's text into what the Pokémon says, filling its snippets:
 *
 * - `{self}`: the Pokémon's name; `{trainer}`: the trainer's nickname when the Pokémon is close to them
 *   ([ChatterContext.isClose]), the name they picked otherwise; `{trainer_name}`, `{nickname}`: always one or the other.
 * - `{foe}`: the foe of its last battle, by its nickname once caught; `{next}`: what it evolves into next; `{level}`.
 * - `{move}`: one of the moves it knows; `{move:quickattack}`: that move, and the line is only said when it knows it. Both
 *   are sent as the move's translation key, so each player reads them in their own language.
 * - `{sound}`: one of its sounds; `{sound_short}`: its shortest; `{sound_long}`: stretched, like "Chii";
 *   `{sound_twice}`: twice, like "Chi chi".
 * - `{mate}`, `{wild}`, `{other}`, `{mob}`: the teammate, wild Pokémon, other trainer's Pokémon or mob the line is
 *   about ([ChatterSubject]), one that fits its conditions about it; the line is skipped when there's none.
 *   `{other_trainer}` is the other Pokémon's trainer, `{mob_target}` who the mob is after and `{mob_job}` a
 *   villager's job, like "Farmer"; `{wild_mine}` and
 *   `{other_mine}` are the trainer's own Pokémon of the same species, when they have one.
 * - `{housemate}`: another trainer living in the same home ([ChatterHome]); `{housemate_pokemon}`: one of their Pokémon.
 * - `{player}`: the name another trainer within 16 blocks picked ([ChatterProfiles]); the line is skipped when there's none.
 * - `{target}`: the mob the trainer is fighting; `{threat}`: a monster after the trainer ([ChatterCombat]);
 *   `{trainer_item}`, `{trainer_ball}`, `{trainer_accessory}`: what the trainer holds or wears ([ChatterGear]).
 * - `{iv_stat}` / `{ev_stat}`: a stat in the band the line asks for ([ChatterStats]); `{held}`: the item the Pokémon
 *   holds; `{used}`: the item just used on it ([ChatterItems]).
 * - `{s:o|a|e}`: a word ending by the Pokémon's gender (male, female, genderless); `{t:o|a|e}` by the trainer's
 *   ([ChatterProfiles]), `{m:o|a|e}` by the teammate's, `{w:o|a|e}` by the wild Pokémon's and `{o:o|a|e}` by the
 *   other trainer's Pokémon's. A line needing an ending that isn't written, like a genderless Pokémon on `{s:o|a}`,
 *   is skipped.
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterText {

    private val SNIPPET = Regex("\\{([a-z_]+)(?::([^}]*))?}")
    private const val ENGLISH = "en_us"
    private const val BRAZILIAN = "pt_br"
    private const val TRAINER_OF_OTHER = "other_trainer"
    private const val TARGET_OF_MOB = "mob_target"
    private const val MINE_SUFFIX = "_mine"
    private val SUBJECT_NAMES = setOf("mob_job")
    private val NAMED = setOf("target", "threat", "trainer_item", "trainer_ball", "trainer_accessory")
    private val MOVE_SEPARATORS = Regex("[ _-]")

    /**
     * Text of a line in a language: the language itself, Brazilian Portuguese for any Portuguese, then English.
     *
     * @param line Line to read.
     * @param language Language code of the trainer's client.
     */
    fun textOf(line: ChatterLine, language: String): String? {
        val code = language.lowercase()
        return line.texts[code]
            ?: line.texts[BRAZILIAN].takeIf { code.startsWith("pt_") }
            ?: line.texts[ENGLISH]
            ?: line.texts.values.firstOrNull()
    }

    /**
     * Length of a text without its snippets, to tell short lines from long ones ([ChatterNature.lengthWeight]).
     *
     * @param text Text of the line.
     */
    fun lengthOf(text: String): Int = text.replace(SNIPPET, "").length

    /**
     * Fills a text's snippets.
     *
     * @param text Text of the line.
     * @param context The Pokémon and the moment.
     * @param random Random source of the world.
     * @return What the Pokémon says, or `null` when a snippet can't be filled.
     */
    fun render(text: String, context: ChatterContext, random: RandomSource): MutableComponent? {
        val result = Component.empty()
        var last = 0
        SNIPPET.findAll(text).forEach { match ->
            if (match.range.first > last) result.append(text.substring(last, match.range.first))
            val (name, arguments) = match.destructured
            result.append(snippet(name, arguments, context, random) ?: return null)
            last = match.range.last + 1
        }
        if (last < text.length) result.append(text.substring(last))
        return result
    }

    /**
     * Whether a line talks about someone of a subject, by its conditions about it or by the snippets naming it, like
     * `{mate}`, `{m:...}` or `{other_trainer}`.
     *
     * @param subject Who the line may talk about.
     * @param line Line to check.
     * @param text Text of the line in the trainer's language.
     */
    fun mentions(subject: ChatterSubject, line: ChatterLine, text: String): Boolean =
        subject in line.condition.subjects || SNIPPET.findAll(text).any { belongsTo(it.groupValues[1], subject) }

    /**
     * Whether a text can be said by a Pokémon: every gendered ending it asks for is written. Endings of the subjects are
     * checked by [fitsSubject].
     *
     * @param text Text of the line.
     * @param context The Pokémon and the moment.
     */
    fun fits(text: String, context: ChatterContext): Boolean = SNIPPET.findAll(text).all { match ->
        val (name, arguments) = match.destructured
        when (name) {
            "s" -> pick(arguments, genderIndex(context.pokemon.gender)) != null
            "t" -> pick(arguments, trainerIndex(context)) != null
            "foe" -> context.memory != null
            "next" -> context.nextEvolution != null
            "move" -> moveOf(context, arguments, null) != null
            "housemate", "housemate_pokemon" -> context.hasHousemate
            "player" -> context.nearbyPlayer != null
            "held" -> !context.pokemon.heldItem().isEmpty
            "used" -> context.usedItem != null
            in NAMED -> name in context.names
            else -> true
        }
    }

    /**
     * Whether a text can be said about someone of a subject: every ending of its snippet is written for their gender,
     * and a mob named with `{mob_target}` is after someone, and one named
     * with `{mob_job}` is a villager.
     *
     * @param text Text of the line.
     * @param subject Who the line talks about.
     * @param seen The teammate, Pokémon or mob.
     */
    fun fitsSubject(text: String, subject: ChatterSubject, seen: ChatterSeen): Boolean = SNIPPET.findAll(text).all { match ->
        val name = match.groupValues[1]
        when {
            !belongsTo(name, subject) -> true
            name == subject.ending -> seen.gender != null && pick(match.groupValues[2], genderIndex(seen.gender)) != null
            name == TRAINER_OF_OTHER -> seen.owner != null
            name == TARGET_OF_MOB -> seen.target != null
            name == subject.snippet + MINE_SUFFIX -> seen.mine != null
            name in SUBJECT_NAMES -> name in seen.names
            else -> true
        }
    }

    private fun belongsTo(name: String, subject: ChatterSubject): Boolean =
        name == subject.snippet || name == subject.ending || name.startsWith(subject.snippet + "_")

    private fun snippet(name: String, arguments: String, context: ChatterContext, random: RandomSource): Component? {
        val sounds = context.species.sounds
        ChatterSubject.entries.firstOrNull { belongsTo(name, it) }?.let { subject ->
            val seen = context.chosen[subject] ?: return null
            return when (name) {
                subject.snippet -> seen.name.copy()
                subject.ending -> seen.gender?.let { pick(arguments, genderIndex(it)) }?.let(Component::literal)
                TRAINER_OF_OTHER -> seen.owner?.copy()
                TARGET_OF_MOB -> seen.target?.copy()
                subject.snippet + MINE_SUFFIX -> seen.mine?.copy()
                else -> seen.names[name]?.copy()
            }
        }
        return when (name) {
            "self" -> context.pokemon.getDisplayName()
            "trainer" -> Component.literal(
                if (context.isClose) ChatterProfiles.nicknameOf(context.player) else ChatterProfiles.nameOf(context.player)
            )
            "trainer_name" -> Component.literal(ChatterProfiles.nameOf(context.player))
            "nickname" -> Component.literal(ChatterProfiles.nicknameOf(context.player))
            "foe" -> foeName(context)
            "next" -> context.nextEvolution?.translatedName?.copy()
            "level" -> Component.literal(context.pokemon.level.toString())
            "housemate" -> context.housemate?.name?.copy()
            "player" -> context.nearbyPlayer?.let { Component.literal(ChatterProfiles.nameOf(it)) }
            "housemate_pokemon" -> context.housemate?.party()?.toList()?.takeIf { it.isNotEmpty() }
                ?.let { it[random.nextInt(it.size)].getDisplayName() }
            "iv_stat" -> context.ivStat?.let { Component.literal(ChatterStats.nameOf(it, context.language)) }
            "ev_stat" -> context.evStat?.let { Component.literal(ChatterStats.nameOf(it, context.language)) }
            "held" -> context.pokemon.heldItem().takeUnless { it.isEmpty }?.hoverName?.copy()
            "used" -> context.usedItem?.hoverName?.copy()
            "move" -> moveOf(context, arguments, random)?.displayName?.copy()
            "sound" -> Component.literal(sounds[random.nextInt(sounds.size)])
            "sound_short" -> Component.literal(sounds.first())
            "sound_long" -> Component.literal(sounds.getOrElse(1) { sounds.first() })
            "sound_twice" -> Component.literal("${sounds.first()} ${sounds.first().lowercase()}")
            "s" -> pick(arguments, genderIndex(context.pokemon.gender))?.let(Component::literal)
            "t" -> pick(arguments, trainerIndex(context))?.let(Component::literal)
            else -> context.names[name]?.copy() ?: Component.literal("{$name${if (arguments.isEmpty()) "" else ":$arguments"}}")
        }
    }

    /**
     * Name of the remembered foe: its nickname when the trainer caught it and keeps it in the party, its species
     * otherwise.
     */
    private fun foeName(context: ChatterContext): Component? {
        val memory = context.memory ?: return null
        if (memory.caught) {
            context.player.party().firstOrNull { it.uuid == memory.foeId }?.let { return it.getDisplayName() }
        }
        return PokemonSpecies.getByIdentifier(memory.foe)?.translatedName?.copy()
    }

    /**
     * A move the Pokémon knows right now: the one named (`{move:quickattack}`), or any of them (`{move}`), picked with
     * [random] when given.
     */
    private fun moveOf(context: ChatterContext, arguments: String, random: RandomSource?): Move? {
        val moves = context.pokemon.moveSet.getMoves()
        if (arguments.isNotEmpty()) return moves.firstOrNull { it.name.equals(arguments.replace(MOVE_SEPARATORS, ""), ignoreCase = true) }
        if (moves.isEmpty()) return null
        return if (random == null) moves.first() else moves[random.nextInt(moves.size)]
    }

    private fun genderIndex(gender: Gender): Int = when (gender) {
        Gender.MALE -> 0
        Gender.FEMALE -> 1
        Gender.GENDERLESS -> 2
    }

    private fun trainerIndex(context: ChatterContext): Int = when (ChatterProfiles.genderOf(context.player)) {
        ChatterProfiles.MASCULINE -> 0
        ChatterProfiles.FEMININE -> 1
        else -> 2
    }

    private fun pick(arguments: String, index: Int): String? = arguments.split('|').getOrNull(index)
}
