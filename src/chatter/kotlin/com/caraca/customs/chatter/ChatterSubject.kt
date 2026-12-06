package com.caraca.customs.chatter

import com.cobblemon.mod.common.pokemon.Gender
import net.minecraft.network.chat.Component
import java.util.UUID

/**
 * Someone else a line can talk about, with the prefix of its conditions and the snippets that name it:
 *
 * - [MATE]: another Pokémon of the trainer's party, `mate_` conditions, `{mate}` and `{m:o|a|e}`.
 * - [WILD]: a wild Pokémon in sight, `wild_`, `{wild}` and `{w:o|a|e}`.
 * - [OTHER]: a Pokémon of another trainer (a player or an NPC) in sight, `other_`, `{other}`, `{other_trainer}` and
 *   `{o:o|a|e}`.
 * - [MOB]: a mob in sight or seen a moment ago, `mob_`, `{mob}`, `{mob_target}` and `{mob_job}`.
 *
 * @property prefix Prefix of its conditions.
 * @property snippet Snippet with its name.
 * @property ending Snippet with word endings by its gender, `null` when it has none.
 * @property isWorld Whether lines about it are about the world around ([ChatterConfig.worldChance]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
enum class ChatterSubject(val prefix: String, val snippet: String, val ending: String?, val isWorld: Boolean) {
    MATE("mate_", "mate", "m", false),
    WILD("wild_", "wild", "w", true),
    OTHER("other_", "other", "o", true),
    MOB("mob_", "mob", null, true)
}

/**
 * One teammate, Pokémon or mob a line can be about, as [ChatterContext] found it.
 *
 * @property name What `{mate}`, `{wild}`, `{other}` or `{mob}` says.
 * @property gender Its gender, for the word endings, `null` for mobs.
 * @property owner Its trainer's name, for `{other_trainer}`.
 * @property target Who the mob is after, for `{mob_target}`.
 * @property values What its conditions can ask, by key without the prefix.
 * @property id Its id (the Pokémon's or the mob's), to notice when someone new shows up ([ChatterTriggers]).
 * @property mine The trainer's own Pokémon of the same species, for `{wild_mine}` and `{other_mine}`.
 * @property names Names of its own snippets, like `{mob_job}` for a villager's job.
 *
 * @author hadouz01
 * @since 1.8.0
 */
class ChatterSeen(
    val name: Component,
    val gender: Gender?,
    val owner: Component?,
    val target: Component?,
    val values: Map<String, Set<String>>,
    val id: UUID,
    val mine: Component? = null,
    val names: Map<String, Component> = emptyMap()
)
