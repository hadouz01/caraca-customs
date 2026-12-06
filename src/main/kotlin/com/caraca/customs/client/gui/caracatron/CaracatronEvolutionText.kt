package com.caraca.customs.client.gui.caracatron

import com.caraca.customs.network.CaracatronEvolutionRequirement
import com.caraca.customs.network.CaracatronEvolutionStep
import com.caraca.customs.network.CaracatronSpawnInfoPayload
import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.types.ElementalTypes
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.Font
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation

/**
 * Lines of the evolution tree tab: every evolution of the selected species' line, drawn as the slots of both
 * species, with how it happens (level up, trade, an item, a block) and everything it needs, like levels, friendship, held
 * items, times of day, moves and exact stat amounts. Item and species names are links: items open on the materials page,
 * species get selected on the list.
 *
 * @author hadouz01
 * @since 1.10.3
 */
object CaracatronEvolutionText {

    /**
     * Prefix of the style insertion marking species names, followed by the species identifier.
     */
    const val SPECIES_INSERTION = "species:"

    private const val KEY = "text.caraca_customs.caracatron.evolution"
    private const val BULLET = "• "
    private const val TICKS_PER_DAY = 24000
    private const val TICKS_PER_HOUR = 1000
    private const val DAWN_TICKS = 6000
    private const val MINUTES_PER_HOUR = 60

    /**
     * Builds and wraps the evolution tab lines.
     *
     * @param info Spawn info of the selected species, with its evolution line.
     * @param selected Selected species, written bold wherever it shows.
     * @param hovered Link under the mouse, drawn in [linkColor].
     * @param linkColor RGB color of the hovered link.
     * @param font Font used to wrap the lines.
     * @param width Wrapping width, in font units.
     * @return The wrapped lines, blank ones included as spacing.
     */
    fun lines(info: CaracatronSpawnInfoPayload, selected: ResourceLocation, hovered: String?, linkColor: Int, font: Font, width: Int): List<CaracatronInfoLine> {
        val out = CaracatronInfoLines(font, width)
        out.title(tr("title"))
        if (info.evolutions.isEmpty()) {
            out.add(tr("none"))
            return out.lines
        }
        val links = Links(selected, hovered, linkColor)
        info.evolutions.forEachIndexed { index, step ->
            if (index > 0) out.space()
            out.evolution(step.from, step.fromForm, step.to, step.toForm, selected)
            out.add(bullet(methodOf(step, links)))
            step.requirements.forEach { requirement -> lines(requirement, links).forEach { out.add(bullet(it)) } }
            if (step.consumesHeldItem && step.requirements.any { it.kind == "held_item" }) out.add(bullet(tr("consumes_held_item")))
        }
        return out.lines
    }

    private fun methodOf(step: CaracatronEvolutionStep, links: Links): Component = when (step.method) {
        "trade" -> if (step.context.isBlank()) tr("method.trade") else tr("method.trade_for", pokemonOf(step.context, links))
        "item_interaction" -> tr("method.item", links.item(step.context))
        "block_click" -> tr("method.block", blockName(step.context))
        else -> tr("method.level_up")
    }

    /**
     * Turns a condition into text. `any` takes a line of its own followed by its options.
     */
    private fun lines(requirement: CaracatronEvolutionRequirement, links: Links): List<Component> {
        val values = requirement.values
        fun value(index: Int) = values.getOrNull(index).orEmpty()
        val line: Component = when (requirement.kind) {
            "level" -> if (value(1).isBlank()) tr("req.level", bold(value(0))) else tr("req.level_range", bold(value(0)), bold(value(1)))
            "friendship" -> tr("req.friendship", bold(value(0)))
            "time" -> timeOf(values)
            "held_item" -> tr("req.held_item", links.item(value(0)))
            "owner_held_item" -> tr("req.owner_held_item", links.item(value(0)))
            "biome" -> conditionOf("biome", value(0), value(1)) { CaracatronSpawnText.biomeName(it) }
            "structure" -> conditionOf("structure", value(0), value(1)) { Component.literal(CaracatronSpawnText.readable(it)) }
            "moon_phase" -> tr("req.moon_phase", tr("moon.${value(0)}"))
            "move" -> tr("req.move", moveName(value(0)))
            "move_type" -> tr("req.move_type", typeName(value(0)))
            "party_member" -> tr("req.party_member", pokemonOf(value(0), links))
            "not_party_member" -> tr("req.not_party_member", pokemonOf(value(0), links))
            "properties" -> propertiesOf(value(0), links)
            "weather" -> weatherOf(value(0), value(1))
            "stat_compare" -> tr("req.stat_compare", statName(value(0)), statName(value(1)))
            "stat_equal" -> tr("req.stat_equal", statName(value(0)), statName(value(1)))
            "stat_ratio" -> tr("req.stat_ratio.${value(0)}")
            "blocks_traveled" -> tr("req.blocks_traveled", bold(value(0)))
            "damage_taken" -> tr("req.damage_taken", bold(value(0)))
            "recoil" -> tr("req.recoil", bold(value(0)))
            "critical_hits" -> tr("req.critical_hits", bold(value(0)))
            "defeat" -> tr("req.defeat", bold(value(1)), pokemonOf(value(0), links))
            "use_move" -> tr("req.use_move", moveName(value(0)), bold(value(1)))
            "property_range" -> tr("req.property_range", CaracatronSpawnText.readable(value(0)), bold(value(1)), bold(value(2)))
            "dimension" -> tr("req.dimension", dimensionName(value(0)))
            "advancement" -> tr("req.advancement", CaracatronSpawnText.readable(value(0)))
            "chance" -> tr("req.chance", bold(chanceOf(value(0))))
            "any" -> return listOf(tr("req.any")) + requirement.inner.flatMap { lines(it, links) }.map { Component.literal(CaracatronSpawnText.LIST_BULLET).append(it) }
            "not" -> tr("req.not", CaracatronSpawnText.join(requirement.inner.flatMap { lines(it, links) }))
            else -> tr("req.other", value(0))
        }
        return listOf(line)
    }

    /**
     * Writes a time range by its Cobblemon name, when it has one, and its hours, like "Day (06:00 – 18:32)".
     */
    private fun timeOf(values: List<String>): Component {
        val hours = values.drop(1).mapNotNull { range ->
            val (start, end) = range.split('-').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 } ?: return@mapNotNull null
            "${clockOf(start)} – ${clockOf(end + 1)}"
        }.joinToString(", ")
        val name = values.firstOrNull().orEmpty()
        val shown = if (name.isBlank()) Component.literal(hours) else {
            Component.translatableWithFallback("cobblemon.ui.time_range.$name", CaracatronSpawnText.readable(name)).append(" ($hours)")
        }
        return tr("req.time", shown.copy().withStyle(ChatFormatting.BOLD))
    }

    private fun clockOf(ticks: Int): String {
        val time = Math.floorMod(ticks + DAWN_TICKS, TICKS_PER_DAY)
        return "%02d:%02d".format(time / TICKS_PER_HOUR, time % TICKS_PER_HOUR * MINUTES_PER_HOUR / TICKS_PER_HOUR)
    }

    private fun conditionOf(kind: String, needed: String, avoided: String, name: (String) -> Component): Component {
        val parts = listOfNotNull(
            needed.takeIf { it.isNotBlank() }?.let { tr("req.$kind", name(it)) },
            avoided.takeIf { it.isNotBlank() }?.let { tr("req.not_$kind", name(it)) }
        )
        return CaracatronSpawnText.join(parts)
    }

    private fun weatherOf(raining: String, thundering: String): Component = when {
        thundering == "true" -> tr("req.weather.thunder")
        raining == "true" -> tr("req.weather.rain")
        raining == "false" || thundering == "false" -> tr("req.weather.clear")
        else -> tr("req.other", "weather")
    }

    /**
     * Names the Pokémon a condition asks for: a species, a type ("a Dark type Pokémon") or the raw properties.
     */
    private fun pokemonOf(text: String, links: Links): Component {
        val properties = runCatching { PokemonProperties.parse(text) }.getOrNull() ?: return Component.literal(text)
        properties.species?.let { name -> speciesIdOf(name)?.let { return links.species(it, properties.form.orEmpty()) } }
        properties.type?.let { return tr("type_pokemon", typeName(it)) }
        return Component.literal(text)
    }

    private fun propertiesOf(text: String, links: Links): Component {
        val properties = runCatching { PokemonProperties.parse(text) }.getOrNull() ?: return tr("req.other", text)
        properties.gender?.let { return tr("req.gender.${it.name.lowercase()}") }
        return tr("req.properties", pokemonOf(text, links))
    }

    private fun speciesIdOf(name: String): ResourceLocation? {
        val species = if (':' in name) ResourceLocation.tryParse(name)?.let(PokemonSpecies::getByIdentifier) else PokemonSpecies.getByName(name)
        return species?.resourceIdentifier
    }

    private fun chanceOf(raw: String): String = raw.toDoubleOrNull()?.let { CaracatronSpawnText.percent(it * 100) } ?: raw

    private fun moveName(name: String): Component = (Moves.getByName(name)?.displayName ?: Component.literal(CaracatronSpawnText.readable(name)))
        .copy().withStyle(ChatFormatting.BOLD)

    private fun typeName(name: String): Component = ElementalTypes.get(name)?.displayName ?: Component.literal(CaracatronSpawnText.readable(name))

    private fun statName(name: String): Component = runCatching { Stats.getStat(name).displayName }.getOrNull() ?: Component.literal(CaracatronSpawnText.readable(name))

    private fun blockName(raw: String): Component {
        if (raw.startsWith("#")) return tagName("block", raw)
        val id = ResourceLocation.tryParse(raw) ?: return Component.literal(raw)
        return BuiltInRegistries.BLOCK.get(id).name.copy().withStyle(ChatFormatting.BOLD)
    }

    private fun dimensionName(raw: String): Component {
        val id = ResourceLocation.tryParse(raw) ?: return Component.literal(raw)
        return Component.translatableWithFallback("$KEY.dimension.${id.path}", CaracatronSpawnText.readable(id.path))
    }

    private fun tagName(registry: String, raw: String): Component {
        val id = ResourceLocation.tryParse(raw.removePrefix("#")) ?: return Component.literal(raw)
        return Component.translatableWithFallback("tag.$registry.${id.namespace}.${id.path.replace('/', '.')}", CaracatronSpawnText.readable(id.path))
            .withStyle(ChatFormatting.BOLD)
    }

    private fun bullet(text: Component): Component = Component.literal(BULLET).append(text)

    private fun bold(text: String): Component = Component.literal(text).withStyle(ChatFormatting.BOLD)

    private fun tr(key: String, vararg args: Any): MutableComponent = Component.translatable("$KEY.$key", *args)

    /**
     * Writes item and species names as links, marked by their style insertion, with the hovered one in the link color.
     */
    private class Links(private val selected: ResourceLocation, private val hovered: String?, private val linkColor: Int) {

        fun item(raw: String): Component {
            if (raw.isBlank()) return Component.literal("?")
            if (raw.startsWith("#")) return tagName("item", raw)
            val id = ResourceLocation.tryParse(raw) ?: return Component.literal(raw)
            return link(CaracatronInfoLines.itemName(id).copy().withStyle(ChatFormatting.BOLD), "${CaracatronSnackText.ITEM_INSERTION}$id")
        }

        fun species(id: ResourceLocation, form: String): MutableComponent {
            val name = PokemonSpecies.getByIdentifier(id)?.translatedName?.copy() ?: Component.literal(CaracatronSpawnText.readable(id.path))
            if (form.isNotBlank()) name.append(" ($form)")
            if (id == selected) name.withStyle(ChatFormatting.BOLD)
            return link(name, "$SPECIES_INSERTION$id")
        }

        private fun link(name: MutableComponent, insertion: String): MutableComponent {
            name.withStyle { it.withInsertion(insertion) }
            return if (insertion == hovered) name.withStyle { it.withColor(linkColor).withUnderlined(true) } else name
        }
    }
}
