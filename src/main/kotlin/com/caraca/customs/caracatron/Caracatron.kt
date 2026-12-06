package com.caraca.customs.caracatron

import com.caraca.CaracaCustoms
import com.caraca.customs.caracatron.notes.CaracatronNotes
import com.caraca.customs.caracatron.wiki.CaracatronWiki
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.caraca.customs.network.CaracatronOpenPayload
import com.caraca.customs.network.CaracatronScanSpeedPayload
import com.caraca.customs.network.CaracatronSnackSeasoning
import com.caraca.customs.network.CaracatronSpawnEntry
import com.caraca.customs.network.CaracatronSpawnInfoPayload
import com.caraca.customs.network.CaracatronSpawnRequestPayload
import com.caraca.customs.network.ServerNetworkHandler
import com.caraca.customs.progression.EvolutionLevels
import com.caraca.customs.progression.MobmonSpecies
import com.caraca.customs.progression.PlayerTiers
import com.caraca.customs.progression.SharedPokedex
import com.caraca.customs.progression.SpawnGroupRegistry
import com.caraca.customs.progression.SpawnTierTable
import com.caraca.customs.progression.TierSpawnLevels
import com.cobblemon.mod.common.Cobblemon
import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.CobblemonRecipeTypes
import com.cobblemon.mod.common.api.conditional.RegistryLikeCondition
import com.cobblemon.mod.common.api.conditional.RegistryLikeIdentifierCondition
import com.cobblemon.mod.common.api.conditional.RegistryLikeTagCondition
import com.cobblemon.mod.common.api.cooking.Seasonings
import com.cobblemon.mod.common.api.fishing.SpawnBait
import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress
import com.cobblemon.mod.common.api.pokedex.SpeciesDexRecord
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.egg.EggGroup
import com.cobblemon.mod.common.api.pokemon.stats.Stats
import com.cobblemon.mod.common.api.types.ElementalTypes
import com.cobblemon.mod.common.api.spawning.CobblemonSpawnPools
import com.cobblemon.mod.common.api.spawning.TimeRange
import com.cobblemon.mod.common.api.spawning.condition.SpawningCondition
import com.cobblemon.mod.common.api.spawning.detail.PokemonHerdSpawnDetail
import com.cobblemon.mod.common.api.spawning.detail.PokemonSpawnDetail
import com.cobblemon.mod.common.api.spawning.detail.SpawnDetail
import com.cobblemon.mod.common.item.crafting.CookingPotRecipeBase
import com.cobblemon.mod.common.item.group.CobblemonItemGroups
import com.cobblemon.mod.common.pokemon.FormData
import com.cobblemon.mod.common.pokemon.Species
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeManager
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.PushReaction

/**
 * Server side of the Caracatron 3000: registers the item and its placed block, and builds the data its screen shows.
 *
 * Every implemented species is listed. Species with natural spawns go in the first tier they can spawn in (reduced rate
 * included, like the species surplus counts them), the others in their spawn group's tier ([SpawnTierTable.homeTierOf]).
 * With the spawn cap off, everything is tier 1.
 *
 * @author hadouz01
 * @since 1.7.0
 */
object Caracatron {

    private const val SPAWN_BAIT_PROCESSOR = "spawn_bait"

    private val SNACK_EFFECTS = listOf("typing", "egg_group", "ev", "rarity_bucket")

    /**
     * Hardness making the placed Caracatron take [BREAK_TICKS] to break, by hand or with any tool: none mines it faster,
     * and blocks that don't ask for a tool lose `1 / hardness / 30` of their progress per tick.
     */
    private const val BREAK_TICKS = 50
    private const val BREAK_HARDNESS = BREAK_TICKS / 30.0f
    private const val LIGHT_LEVEL = 15
    private const val OPERATOR_LEVEL = 2

    /**
     * The Caracatron 3000 item.
     */
    val ITEM: Item = CaracatronItem(Item.Properties().stacksTo(1))

    /**
     * The Caracatron 3000 placed in the world.
     */
    val BLOCK: Block = CaracatronBlock(
        BlockBehaviour.Properties.of()
            .strength(BREAK_HARDNESS)
            .lightLevel { LIGHT_LEVEL }
            .noOcclusion()
            .noCollission()
            .sound(SoundType.METAL)
            .pushReaction(PushReaction.DESTROY)
    )

    /**
     * Block entity of the placed Caracatron, drawn by `CaracatronBlockRenderer`.
     */
    val BLOCK_ENTITY: BlockEntityType<CaracatronBlockEntity> = BlockEntityType.Builder.of(::CaracatronBlockEntity, BLOCK).build(null)

    /**
     * Registers the item, its block and block entity, adds the item to Cobblemon's utility tab and binds the spawn info,
     * material and scan speed requests.
     */
    fun register() {
        Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("caracatron_3000"), ITEM)
        Registry.register(BuiltInRegistries.BLOCK, CaracaCustoms.id("caracatron_3000"), BLOCK)
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CaracaCustoms.id("caracatron_3000"), BLOCK_ENTITY)

        ItemGroupEvents.modifyEntriesEvent(CobblemonItemGroups.UTILITY_ITEMS_KEY).register { entries ->
            entries.accept(ITEM)
        }

        ServerPlayNetworking.registerGlobalReceiver(CaracatronSpawnRequestPayload.TYPE) { payload, context ->
            context.server().execute { sendSpawnInfo(context.player(), payload.species, payload.form) }
        }
        ServerPlayNetworking.registerGlobalReceiver(CaracatronScanSpeedPayload.TYPE) { payload, context ->
            context.server().execute { changeScanSpeed(context.player(), payload.speed) }
        }
        CaracatronMaterials.register()
        CaracatronItemSources.register()
        CaracatronMobDrops.register()
        CaracatronWiki.register()
        CaracatronNotes.register()
    }

    /**
     * Sends the player's tier progress, opening the Caracatron screen on their client.
     *
     * @param player Player using the Caracatron.
     */
    fun open(player: ServerPlayer) {
        if (!ServerPlayNetworking.canSend(player, CaracatronOpenPayload.TYPE)) return

        val playerId = player.uuid
        val info = PlayerTiers.infoFor(playerId)
        val speciesTiers = speciesTiers()
        val records = Cobblemon.playerDataManager.getPokedexData(playerId).speciesRecords
        val ownCaught = records.filter { (id, record) -> id in speciesTiers && record.getKnowledge() == PokedexEntryProgress.OWNED }.keys
        val ownForms = ownCaught.mapNotNull { id -> ownFormsOf(id, records[id] ?: return@mapNotNull null)?.let { id to it } }.toMap()
        val worldCaught = if (info.isShared) SharedPokedex.countedSpecies().filterTo(HashSet()) { it in speciesTiers } else emptySet()
        val othersCaught = SharedPokedex.caughtByOthers(playerId).filterTo(HashSet()) { it in speciesTiers }

        ServerPlayNetworking.send(
            player,
            CaracatronOpenPayload(
                info.tier, info.tierCount, info.isShared, speciesTiers, ownCaught, ownForms, worldCaught, othersCaught,
                PastureLootCompat.settings(), CaracatronItemSources.naturalBerries(), CaracatronMobDrops.dropsOf(player.server)
            )
        )
    }

    /**
     * Slots a player caught of a species with regional forms ([CaracatronForms]).
     *
     * @param species Species identifier.
     * @param record The player's Pokédex record of it.
     * @return The caught slot names, empty for the species' own slot, or `null` when the species has a single slot.
     */
    private fun ownFormsOf(species: ResourceLocation, record: SpeciesDexRecord): Set<String>? {
        val data = PokemonSpecies.getByIdentifier(species) ?: return null
        if (CaracatronForms.listedForms(data).isEmpty()) return null
        return data.forms.ifEmpty { listOf(data.standardForm) }
            .filter { record.getFormRecord(it.name)?.knowledge == PokedexEntryProgress.OWNED }
            .mapTo(HashSet()) { CaracatronForms.slotOf(data, it) }
    }

    /**
     * Whether a player can change the server's Caracatron settings from the side panel: the singleplayer host or an
     * operator.
     *
     * @param player Player asking.
     */
    fun canChangeSettings(player: ServerPlayer): Boolean {
        return player.hasPermissions(OPERATOR_LEVEL) || player.server.isSingleplayerOwner(player.gameProfile)
    }

    /**
     * Changes the scan speed asked from a Caracatron's side panel, saves it and sends the config to everyone, the same
     * as `/caraca reload` after editing the file.
     */
    private fun changeScanSpeed(player: ServerPlayer, speed: Int) {
        if (!canChangeSettings(player)) return
        DynamicConfig.data.caracatronScanSpeed = speed
        DynamicConfig.save()
        ServerNetworkHandler.broadcastConfig(player.server)
    }

    /**
     * Ticks of scanning Cobblemon's server needs before registering a scan. A Caracatron scans
     * [com.caraca.customs.config.ConfigData.caracatronScanSpeed] times faster, so it needs that many times fewer ticks
     * (rounded up); any other scan keeps Cobblemon's.
     *
     * @param player Player finishing the scan.
     * @param ticks Ticks Cobblemon requires.
     * @return The ticks the scan needs.
     */
    @JvmStatic
    fun requiredScanTicks(player: ServerPlayer, ticks: Int): Int {
        if (!player.isUsingItem || !player.useItem.`is`(ITEM)) return ticks
        val speed = DynamicConfig.data.caracatronScanSpeed.coerceAtLeast(1)
        return (ticks + speed - 1) / speed
    }

    /**
     * Maps every implemented species, natural spawns or not, to the tier it's listed in: the first tier it can naturally
     * spawn in, reduced rates and early unlocks included, so each tier lists every species that counts towards the
     * species surplus. Species without natural spawns go to their group's tier ([homeTierOf]). Mobmon's mobs never count, so
     * they're left out.
     *
     * @return Species identifiers and their tiers.
     */
    private fun speciesTiers(): Map<ResourceLocation, Int> {
        val spawnable = SpawnTierTable.spawnableSpecies().orEmpty()
        return PokemonSpecies.implemented.filterNot { MobmonSpecies.isMob(it.resourceIdentifier) }.associate { species ->
            val id = species.resourceIdentifier
            val firstTier = if (id in spawnable) firstTierOf(id) else null
            id to (firstTier ?: homeTierOf(id))
        }
    }

    /**
     * Tier a species belongs to: its group's tier ([SpawnTierTable.homeTierOf]), or `1` for species outside every group
     * or with the spawn cap off.
     */
    private fun homeTierOf(species: ResourceLocation): Int {
        if (!Feature.SPAWN_CAP.isEnabled) return 1
        val group = SpawnGroupRegistry.groupOf(species) ?: return 1
        return SpawnTierTable.homeTierOf(group)
    }

    /**
     * First tier a species can naturally spawn in.
     *
     * @param species Species identifier.
     * @return The tier, or `null` when no tier lets it spawn.
     */
    private fun firstTierOf(species: ResourceLocation): Int? {
        return (1..PlayerTiers.tierCount).firstOrNull { multiplierAt(species, it) > 0.0f }
    }

    /**
     * Spawn rate multiplier of a species at a tier, `1` for species outside every group or with the spawn cap off.
     */
    private fun multiplierAt(species: ResourceLocation, tier: Int): Float {
        if (!Feature.SPAWN_CAP.isEnabled) return 1.0f
        val group = SpawnGroupRegistry.groupOf(species) ?: return 1.0f
        return SpawnTierTable.multiplierAt(group, tier)
    }

    /**
     * Levels a species' slot can spawn at in a tier: the tier's levels, starting at the slot's evolution level when
     * that's higher ([EvolutionLevels]).
     *
     * @param tier Tier of the player.
     * @param species Species shown.
     * @param slot Selected slot ([CaracatronForms]).
     */
    private fun spawnLevelsOf(tier: Int, species: Species, slot: String): IntRange {
        val levels = TierSpawnLevels.levelsFor(tier)
        val floor = EvolutionLevels.minimumOf(species, CaracatronForms.formOf(species, slot) ?: species.standardForm)
        return if (floor > levels.last) floor..floor else maxOf(levels.first, floor)..levels.last
    }

    /**
     * Answers a spawn info request with every natural spawn of the species, or of one of its regional forms, and how the
     * player's tier affects it.
     *
     * @param player Player asking for it.
     * @param species Selected species identifier.
     * @param form Selected slot, a form name or empty for the species' own ([CaracatronForms]).
     */
    private fun sendSpawnInfo(player: ServerPlayer, species: ResourceLocation, form: String) {
        val speciesData = PokemonSpecies.getByIdentifier(species) ?: return
        val slot = CaracatronForms.formOf(speciesData, form)?.name.orEmpty()
        if (!ServerPlayNetworking.canSend(player, CaracatronSpawnInfoPayload.TYPE)) return

        val tier = PlayerTiers.cachedTier(player.uuid)
        val tierLevels = if (Feature.SPAWN_LEVELS.isEnabled) spawnLevelsOf(tier, speciesData, slot) else null
        val details = runCatching { CobblemonSpawnPools.WORLD_SPAWN_POOL.details.toList() }.getOrDefault(emptyList())
        val entries = details.mapNotNull { detail -> entryOf(detail, speciesData, slot) }
        val snackRecipes = baitRecipes(player.server.recipeManager, CobblemonItems.POKE_SNACK)
        val forms = spawnFormsOf(speciesData, slot, details)
        val hasRareSpawns = entries.any { it.bucket != "common" }
        val registries = player.server.registryAccess()
        val snackRecipe = snackRecipes.firstOrNull()?.let { CaracatronItemSources.recipeOf(it, registries) }
        val snackSeasonings = if (entries.isEmpty()) emptyList() else seasoningsFor(snackRecipes, forms, hasRareSpawns)
        val baitRecipe = baitRecipes(player.server.recipeManager, CobblemonItems.POKE_BAIT).firstOrNull()
            ?.let { CaracatronItemSources.recipeOf(it, registries) }
        val snackItems = listOfNotNull(snackRecipe, baitRecipe).flatMap { it.ingredients }.map { it.item } + snackSeasonings.map { it.item }
        val evolutions = CaracatronEvolutions.lineOf(speciesData)

        ServerPlayNetworking.send(
            player,
            CaracatronSpawnInfoPayload(
                species = species,
                form = slot,
                firstTier = firstTierOf(species) ?: 0,
                tierMultiplier = multiplierAt(species, tier),
                tierLevels = tierLevels,
                entries = entries,
                snackRecipe = snackRecipe,
                baitRecipe = baitRecipe,
                snackSeasonings = snackSeasonings,
                itemSources = CaracatronItemSources.sourcesOf(snackItems + CaracatronEvolutions.itemsOf(evolutions), player.server),
                evolutions = evolutions
            )
        )
    }

    /**
     * Every cooking pot recipe that makes an item (a Poké Snack or Poké Bait) with spawn bait seasonings.
     */
    private fun baitRecipes(recipes: RecipeManager, result: Item): List<CookingPotRecipeBase> {
        val all = recipes.getAllRecipesFor(CobblemonRecipeTypes.COOKING_POT_COOKING).map { it.value() } +
            recipes.getAllRecipesFor(CobblemonRecipeTypes.COOKING_POT_SHAPELESS).map { it.value() }
        return all.filter { recipe ->
            recipe.result.`is`(result) && recipe.seasoningProcessors.any { it.type == SPAWN_BAIT_PROCESSOR }
        }
    }

    /**
     * Forms a species can spawn as with a Poké Snack, read from its single spawns (bait effects never touch herds), or
     * its standard form when it has none. Regional forms matter here, since their types and egg groups can differ, so a
     * regional form's slot only gets that form.
     */
    private fun spawnFormsOf(species: Species, slot: String, details: List<SpawnDetail>): Set<FormData> {
        CaracatronForms.formOf(species, slot)?.let { return setOf(it) }
        val forms = details.asSequence()
            .filterIsInstance<PokemonSpawnDetail>()
            .filter { matches(it.pokemon, species, slot) }
            .map { species.getForm(it.pokemon.aspects) }
            .toSet()
        return forms.ifEmpty { setOf(species.standardForm) }
    }

    /**
     * Finds every seasoning accepted by the Poké Snack recipes whose bait effects favor one of the forms, following
     * Cobblemon's `SpawnBaitInfluence`: matching type and egg group multiply the weight, an EV effect leaves only the
     * species that yield that EV, and rarity effects favor the rarer buckets.
     *
     * @param recipes Poké Snack recipes, their seasoning tags give the accepted items.
     * @param forms Forms the species spawns as.
     * @param hasRareSpawns Whether the species has any spawn outside the common bucket.
     * @return The seasonings, types first, then egg groups, EVs and rarity.
     */
    private fun seasoningsFor(recipes: List<CookingPotRecipeBase>, forms: Set<FormData>, hasRareSpawns: Boolean): List<CaracatronSnackSeasoning> {
        val items = recipes.flatMap { BuiltInRegistries.ITEM.getTagOrEmpty(it.seasoningTag) }.distinct()
        val seasonings = items.flatMap { holder ->
            val item = holder.unwrapKey().map { it.location() }.orElse(null) ?: return@flatMap emptyList()
            Seasonings.getBaitEffectsFromItemStack(ItemStack(holder))
                .mapNotNull { effect -> seasoningOf(item, effect, forms, hasRareSpawns) }
        }
        return seasonings.distinct().sortedBy { SNACK_EFFECTS.indexOf(it.effect) }
    }

    private fun seasoningOf(item: ResourceLocation, effect: SpawnBait.Effect, forms: Set<FormData>, hasRareSpawns: Boolean): CaracatronSnackSeasoning? {
        val target = effect.subcategory?.path.orEmpty()
        val matches = when (effect.type) {
            SpawnBait.Effects.TYPING -> {
                val type = ElementalTypes.get(target)
                type != null && forms.any { type in it.types }
            }
            SpawnBait.Effects.EGG_GROUP -> {
                val eggGroup = EggGroup.fromIdentifier(target)
                eggGroup != null && forms.any { eggGroup in it.eggGroups }
            }
            SpawnBait.Effects.EV -> {
                val stat = Stats.getStat(target)
                return if (forms.any { (it.evYield[stat] ?: 0) > 0 }) {
                    CaracatronSnackSeasoning(item, effect.type.path, stat.showdownId, 0.0f)
                } else null
            }
            SpawnBait.Effects.RARITY_BUCKET -> return if (hasRareSpawns) {
                CaracatronSnackSeasoning(item, effect.type.path, "", effect.value.toFloat())
            } else null
            else -> false
        }
        return if (matches) CaracatronSnackSeasoning(item, effect.type.path, target, effect.value.toFloat()) else null
    }

    /**
     * Simplifies a spawn detail of the species. When a detail has more than one condition, their biomes are joined and
     * the other requirements come from the first one.
     *
     * @param species Selected species.
     * @param slot Selected slot, a form name or empty for the species' own.
     * @return The entry, or `null` when the detail doesn't spawn the species in that slot.
     */
    private fun entryOf(detail: SpawnDetail, species: Species, slot: String): CaracatronSpawnEntry? {
        val levels = when (detail) {
            is PokemonSpawnDetail -> {
                if (!matches(detail.pokemon, species, slot)) return null
                detail.levelRange ?: runCatching { detail.pokemon.deriveLevelRange(null) }.getOrNull()
            }
            is PokemonHerdSpawnDetail -> {
                val member = detail.herdablePokemon.firstOrNull { matches(it.pokemon, species, slot) } ?: return null
                member.levelRange ?: detail.levelRange
            }
            else -> return null
        }

        val condition = detail.conditions.firstOrNull()
        return CaracatronSpawnEntry(
            bucket = detail.bucket,
            position = runCatching { detail.spawnablePositionType.name }.getOrDefault(""),
            isHerd = detail is PokemonHerdSpawnDetail,
            weight = detail.weight,
            biomes = detail.conditions.flatMap { it.biomes.orEmpty() }.mapNotNull(::conditionId).distinct(),
            excludedBiomes = detail.anticonditions.flatMap { it.biomes.orEmpty() }.mapNotNull(::conditionId).distinct(),
            timeRange = condition?.timeRange?.let(::timeRangeName).orEmpty(),
            weather = condition?.let(::weatherOf).orEmpty(),
            canSeeSky = condition?.canSeeSky,
            minY = condition?.minY?.toInt(),
            maxY = condition?.maxY?.toInt(),
            structures = condition?.structures.orEmpty().map { either ->
                either.map({ it.toString() }, { "#${it.location}" })
            },
            levels = levels
        )
    }

    /**
     * Whether spawn properties make the species in the given slot ([CaracatronForms.spawnSlotOf]).
     */
    private fun matches(properties: PokemonProperties, species: Species, slot: String): Boolean {
        val raw = properties.species ?: return false
        if (SpawnGroupRegistry.parseSpecies(raw) != species.resourceIdentifier) return false
        return CaracatronForms.spawnSlotOf(species, properties) == slot
    }

    private fun conditionId(condition: RegistryLikeCondition<*>): String? = when (condition) {
        is RegistryLikeTagCondition<*> -> "#${condition.tag.location}"
        is RegistryLikeIdentifierCondition<*> -> condition.identifier.toString()
        else -> null
    }

    private fun timeRangeName(range: TimeRange): String {
        return TimeRange.timeRanges.entries.firstOrNull { it.value == range }?.key.orEmpty()
    }

    private fun weatherOf(condition: SpawningCondition<*>): String = when {
        condition.isThundering == true -> "thunder"
        condition.isRaining == true -> "rain"
        condition.isRaining == false -> "clear"
        else -> ""
    }
}
