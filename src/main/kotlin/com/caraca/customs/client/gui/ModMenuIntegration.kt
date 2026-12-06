package com.caraca.customs.client.gui

import com.caraca.customs.addon.CaracaAddons
import com.caraca.customs.balls.BallMaterials
import com.caraca.customs.berry.BerryGrowthModifier
import com.caraca.customs.client.gui.caracatron.CaracatronColors
import com.caraca.customs.config.BerryConfigEntry
import com.caraca.customs.config.ChatterCategory
import com.caraca.customs.config.ConfigData
import com.caraca.customs.config.DEFAULT_TIER_LEVEL_CAPS
import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.FeatureToggles
import com.caraca.customs.config.PokeBallConfigEntry
import com.caraca.customs.config.SpawnGroupConfigEntry
import com.caraca.customs.constants.CaracatronMemory
import com.caraca.customs.constants.ExpDivisionMethod
import com.caraca.customs.constants.ExpShareMethod
import com.caraca.customs.constants.TramplingProtection
import com.caraca.customs.progression.LevelCapHandler
import com.caraca.customs.progression.SpawnGroup
import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry
import me.shedaniel.clothconfig2.api.ConfigBuilder
import me.shedaniel.clothconfig2.api.ConfigCategory
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import java.util.Locale

/**
 * Mod Menu config screens, built with Cloth Config.
 *
 * Global options reset to a fresh [ConfigData]'s values.
 *
 * @author hadouz01
 * @since 1.0.0
 */
class ModMenuIntegration : ModMenuApi {

    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> {
        return ConfigScreenFactory { parent -> createConfigScreen(parent) }
    }

    companion object {

        /**
         * Key suffix of the global berry fields, the only berry fields that can't be left at `0`.
         */
        private const val GLOBAL_BERRY_KEY = "berry_default"

        private val DEFAULTS = ConfigData()

        /**
         * Builds an option's tooltip as a narrow list, so it doesn't cover the screen: its short line
         * (`tooltip.caraca_customs.<key>`), then one gray bullet per explanation line found in the lang file
         * (`tooltip.caraca_customs.<key>.1`, `.2`... up to the first missing one), then the extra bullets, like the
         * choices of a select. Explanation lines starting with spaces go on with the bullet above them, without one of
         * their own.
         *
         * @param key Option key.
         * @param extra Extra bullets, in order.
         */
        private fun tooltipOf(key: String, extra: List<Component> = emptyList()): Array<Component> {
            val language = Language.getInstance()
            val details = generateSequence(1) { it + 1 }
                .map { "tooltip.caraca_customs.$key.$it" }
                .takeWhile(language::has)
                .map { detailKey ->
                    val continues = language.getOrDefault(detailKey).startsWith(" ")
                    val line = if (continues) Component.translatable(detailKey) else Component.literal("• ").append(Component.translatable(detailKey))
                    line.withStyle(ChatFormatting.GRAY)
                }
                .toList()
            val extraBullets = extra.map { Component.literal("• ").append(it).withStyle(ChatFormatting.GRAY) }
            return arrayOf<Component>(Component.translatable("tooltip.caraca_customs.$key")) + details + extraBullets
        }

        /**
         * Builds the config screen. While connected to a server, saving only keeps the personal choices, since every
         * other value shown is the server's.
         *
         * @param parent Screen to go back to when it closes, `null` to go back to the game.
         * @return The config screen.
         */
        fun createConfigScreen(parent: Screen?): Screen {
            val togglesBefore = FeatureToggles.snapshot()
            val builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("title.caraca_customs.config"))

            val entryBuilder = builder.entryBuilder()
            fun tab(key: String) = builder.getOrCreateCategory(Component.translatable("category.caraca_customs.$key"))

            appendMechanicToggles(tab("general"), entryBuilder)
            appendPokeBallSettings(tab("poke_balls"), entryBuilder)
            appendBerrySettings(tab("berry_settings"), entryBuilder)
            appendProgressionSettings(tab("progression"), entryBuilder)
            appendSpawnSettings(tab("spawn_groups"), entryBuilder)
            appendCaracatronSettings(tab("caracatron"), entryBuilder)
            if (CaracaAddons.hasChatter) appendChatterSettings(tab("chatter"), entryBuilder)

            builder.setSavingRunnable {
                if (DynamicConfig.isFromServer && Minecraft.getInstance().singleplayerServer == null) {
                    DynamicConfig.savePersonalChoices()
                    return@setSavingRunnable
                }
                DynamicConfig.save()
                BerryGrowthModifier.applyGrowthConfigurations()
                Minecraft.getInstance().singleplayerServer?.let { server ->
                    server.execute {
                        LevelCapHandler.refreshTiers(server)
                        FeatureToggles.applyChanges(server, togglesBefore)
                    }
                }
            }

            return builder.build()
        }

        private fun toggle(entryBuilder: ConfigEntryBuilder, key: String, value: Boolean, reset: Boolean, save: (Boolean) -> Unit) =
            entryBuilder.startBooleanToggle(Component.translatable("option.caraca_customs.$key"), value)
                .setDefaultValue(reset)
                .setTooltip(*tooltipOf("$key"))
                .setSaveConsumer { save(it) }
                .build()

        /**
         * Appends the switch of every mechanic to the Mechanics tab, so they can all be turned on or off from one place.
         */
        private fun appendMechanicToggles(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data
            fun toggle(key: String, value: Boolean, reset: Boolean, save: (Boolean) -> Unit) = toggle(entryBuilder, key, value, reset, save)

            category.addEntry(toggle("custom_balls_enabled", data.customBallsEnabled, DEFAULTS.customBallsEnabled) { data.customBallsEnabled = it })
            category.addEntry(toggle("berry_mechanics_enabled", data.berryMechanicsEnabled, DEFAULTS.berryMechanicsEnabled) { data.berryMechanicsEnabled = it })
            category.addEntry(toggle("level_cap_enabled", data.levelCapEnabled, DEFAULTS.levelCapEnabled) { data.levelCapEnabled = it })
            category.addEntry(toggle("spawn_cap_enabled", data.spawnCapEnabled, DEFAULTS.spawnCapEnabled) { data.spawnCapEnabled = it })
            category.addEntry(toggle("spawn_levels_enabled", data.tierSpawnLevelsEnabled, DEFAULTS.tierSpawnLevelsEnabled) { data.tierSpawnLevelsEnabled = it })
            category.addEntry(toggle("follow_speed_enabled", data.dynamicFollowSpeedEnabled, DEFAULTS.dynamicFollowSpeedEnabled) { data.dynamicFollowSpeedEnabled = it })
            category.addEntry(toggle("exp_share_all_enabled", data.expShareAllEnabled, DEFAULTS.expShareAllEnabled) { data.expShareAllEnabled = it })
            category.addEntry(toggle("player_shared_tiering_enabled", data.playerSharedTieringEnabled, DEFAULTS.playerSharedTieringEnabled) { data.playerSharedTieringEnabled = it })
            category.addEntry(toggle("pokemon_endurance_enabled", data.pokemonEnduranceEnabled, DEFAULTS.pokemonEnduranceEnabled) { data.pokemonEnduranceEnabled = it })
            category.addEntry(toggle("pokemon_retreat_enabled", data.pokemonRetreatEnabled, DEFAULTS.pokemonRetreatEnabled) { data.pokemonRetreatEnabled = it })
            category.addEntry(toggle("pokemon_to_inventory_enabled", data.pokemonToInventoryEnabled, DEFAULTS.pokemonToInventoryEnabled) { data.pokemonToInventoryEnabled = it })
            category.addEntry(toggle("easy_healing_machine_recipe", data.easyHealingMachineRecipe, DEFAULTS.easyHealingMachineRecipe) { data.easyHealingMachineRecipe = it })
            category.addEntry(toggle("easy_pc_recipe", data.easyPcRecipe, DEFAULTS.easyPcRecipe) { data.easyPcRecipe = it })
            category.addEntry(toggle("apricorn_drop_boost_enabled", data.apricornDropBoostEnabled, DEFAULTS.apricornDropBoostEnabled) { data.apricornDropBoostEnabled = it })
            category.addEntry(toggle("creeper_griefing", data.creeperGriefing, DEFAULTS.creeperGriefing) { data.creeperGriefing = it })
            category.addEntry(toggle("enderman_griefing", data.endermanGriefing, DEFAULTS.endermanGriefing) { data.endermanGriefing = it })
            category.addEntry(toggle("ghast_griefing", data.ghastGriefing, DEFAULTS.ghastGriefing) { data.ghastGriefing = it })
            category.addEntry(toggle("xaero_pokemon_level",data.xaeroPokemonLevel, DEFAULTS.xaeroPokemonLevel) { data.xaeroPokemonLevel = it })
            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.xaero_pokemon_level_distance"),
                    data.xaeroPokemonLevelDistance,
                    DynamicConfig.MIN_XAERO_LEVEL_DISTANCE,
                    DynamicConfig.MAX_XAERO_LEVEL_DISTANCE
                )
                    .setDefaultValue(DEFAULTS.xaeroPokemonLevelDistance)
                    .setTooltip(*tooltipOf("xaero_pokemon_level_distance"))
                    .setSaveConsumer { data.xaeroPokemonLevelDistance = it }
                    .build()
            )
        }

        /**
         * Appends the Poké Ball materials and the default catch rates of each ball category to the Poké Balls tab.
         */
        private fun appendPokeBallSettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data

            fun material(key: String, options: List<String>, value: String, reset: String, save: (String) -> Unit) =
                entryBuilder.startSelector(Component.translatable("option.caraca_customs.$key"), options.toTypedArray(), value)
                    .setDefaultValue(reset)
                    .setNameProvider(BallMaterials::displayName)
                    .setTooltip(*tooltipOf(key, options.map(BallMaterials::displayName)))
                    .setSaveConsumer { save(it) }
                    .build()

            category.addEntry(material("regular_ball_material", BallMaterials.REGULAR_OPTIONS, data.regularBallMaterial, DEFAULTS.regularBallMaterial) {
                data.regularBallMaterial = it
            })
            category.addEntry(material("ultra_ball_material", BallMaterials.ULTRA_OPTIONS, data.ultraBallMaterial, DEFAULTS.ultraBallMaterial) {
                data.ultraBallMaterial = it
            })
            category.addEntry(material("ultra_ball_corner_fill", BallMaterials.CORNER_OPTIONS, data.ultraBallCornerFill, DEFAULTS.ultraBallCornerFill) {
                data.ultraBallCornerFill = it
            })

            appendPokeBallCategoryDrawer(category, entryBuilder, "regular_ball_title", "regular_default", data.defaultRegularPokeBallConfig, DEFAULTS.defaultRegularPokeBallConfig)
            appendPokeBallCategoryDrawer(category, entryBuilder, "ultra_ball_title", "ultra_default", data.defaultUltraPokeBallConfig, DEFAULTS.defaultUltraPokeBallConfig)
            appendPokeBallCategoryDrawer(category, entryBuilder, "caraca_ball_title", "caraca_default", data.defaultCaracaBallConfig, DEFAULTS.defaultCaracaBallConfig)
        }

        /**
         * Appends the Hoe Fortune chance, the global berry settings, the Apricorn drop bounds, the trampling protection and the growth debugger to the
         * Berries tab.
         */
        private fun appendBerrySettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data

            category.addEntry(
                entryBuilder.startFloatField(
                    Component.translatable("option.caraca_customs.global_hoe_fortune_chance"),
                    data.globalHoeFortuneChance
                )
                    .setDefaultValue(DEFAULTS.globalHoeFortuneChance)
                    .setMin(0.0f)
                    .setMax(1.0f)
                    .setTooltip(*tooltipOf("global_hoe_fortune_chance"))
                    .setSaveConsumer { data.globalHoeFortuneChance = it }
                    .build()
            )
            appendBerryFields(category::addEntry, entryBuilder, data.defaultBerryConfig, DEFAULTS.defaultBerryConfig, GLOBAL_BERRY_KEY)

            fun apricornDrop(key: String, value: Int, default: Int, save: (Int) -> Unit) = entryBuilder
                .startIntSlider(Component.translatable("option.caraca_customs.$key"), value, DynamicConfig.MIN_APRICORN_DROP, DynamicConfig.MAX_APRICORN_DROP)
                .setDefaultValue(default)
                .setTooltip(*tooltipOf(key))
                .setSaveConsumer(save)
                .build()
            category.addEntry(apricornDrop("apricorn_min_drop", data.apricornMinDrop, DEFAULTS.apricornMinDrop) { data.apricornMinDrop = it })
            category.addEntry(apricornDrop("apricorn_max_drop", data.apricornMaxDrop, DEFAULTS.apricornMaxDrop) { data.apricornMaxDrop = it })
            category.addEntry(
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.apricorn_seed_chance"), data.apricornSeedChance)
                    .setDefaultValue(DEFAULTS.apricornSeedChance)
                    .setMin(DynamicConfig.MIN_APRICORN_SEED_CHANCE)
                    .setMax(DynamicConfig.MAX_APRICORN_SEED_CHANCE)
                    .setTooltip(*tooltipOf("apricorn_seed_chance"))
                    .setSaveConsumer { data.apricornSeedChance = it }
                    .build()
            )

            fun protectionName(value: TramplingProtection): Component =
                Component.translatable("option.caraca_customs.trampling_protection.${value.name.lowercase()}")
            category.addEntry(
                entryBuilder.startEnumSelector(
                    Component.translatable("option.caraca_customs.trampling_protection"),
                    TramplingProtection::class.java,
                    data.tramplingProtection
                )
                    .setDefaultValue(DEFAULTS.tramplingProtection)
                    .setEnumNameProvider { protectionName(it as TramplingProtection) }
                    .setTooltip(*tooltipOf("trampling_protection"))
                    .setSaveConsumer { data.tramplingProtection = it }
                    .build()
            )

            category.addEntry(toggle(entryBuilder, "berry.debug_growth_tick", data.debugGrowthTick, DEFAULTS.debugGrowthTick) { data.debugGrowthTick = it })
        }

        /**
         * Appends the two silences (everyday lines, fights and battles), a drawer per kind of everyday line with its
         * shortest and longest wait, how long the speech bubbles stay and how long Pokémon hold back from reacting to the
         * same kind of moment to the Pokémon Chatter tab, shown only with the chatter jar.
         */
        private fun appendChatterSettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data
            fun silence(key: String, value: Int, default: Int, save: (Int) -> Unit) = entryBuilder
                .startIntSlider(
                    Component.translatable("option.caraca_customs.$key"),
                    value,
                    DynamicConfig.MIN_CHATTER_SILENCE_SECONDS,
                    DynamicConfig.MAX_CHATTER_SILENCE_SECONDS
                )
                .setDefaultValue(default)
                .setTextGetter { Component.literal("${it}s") }
                .setTooltip(*tooltipOf(key))
                .setSaveConsumer(save)
                .build()
            category.addEntry(silence("chatter_hard_cooldown", data.chatterHardCooldownSeconds, DEFAULTS.chatterHardCooldownSeconds) {
                data.chatterHardCooldownSeconds = it
            })
            category.addEntry(silence("chatter_fight_cooldown", data.chatterFightCooldownSeconds, DEFAULTS.chatterFightCooldownSeconds) {
                data.chatterFightCooldownSeconds = it
            })
            ChatterCategory.entries.filter { it != ChatterCategory.FIGHTS }.forEach { kind ->
                val entry = data.chatterCooldowns.getOrPut(kind.id) { kind.defaultEntry() }
                fun seconds(bound: String, value: Int, default: Int, save: (Int) -> Unit) = entryBuilder
                    .startIntField(Component.translatable("option.caraca_customs.chatter_cooldown.$bound"), value)
                    .setDefaultValue(default)
                    .setMin(DynamicConfig.MIN_CHATTER_SECONDS)
                    .setMax(DynamicConfig.MAX_CHATTER_SECONDS)
                    .setTooltip(*tooltipOf("chatter_cooldown.$bound"))
                    .setSaveConsumer(save)
                    .build()
                val drawer = entryBuilder.startSubCategory(Component.translatable("option.caraca_customs.chatter_cooldown.${kind.id}"))
                    .setTooltip(*tooltipOf("chatter_cooldown.${kind.id}"))
                drawer.add(seconds("min", entry.minSeconds, kind.defaultMinSeconds) { entry.minSeconds = it })
                drawer.add(seconds("max", entry.maxSeconds, kind.defaultMaxSeconds) { entry.maxSeconds = it })
                category.addEntry(drawer.build())
            }
            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.chatter_bubble_seconds"),
                    data.chatterBubbleSeconds,
                    DynamicConfig.MIN_CHATTER_BUBBLE_SECONDS,
                    DynamicConfig.MAX_CHATTER_BUBBLE_SECONDS
                )
                    .setDefaultValue(DEFAULTS.chatterBubbleSeconds)
                    .setTextGetter { Component.literal("${it}s") }
                    .setTooltip(*tooltipOf("chatter_bubble_seconds"))
                    .setSaveConsumer { data.chatterBubbleSeconds = it }
                    .build()
            )
            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.chatter_trigger_seconds"),
                    data.chatterTriggerSeconds,
                    DynamicConfig.MIN_CHATTER_TRIGGER_SECONDS,
                    DynamicConfig.MAX_CHATTER_TRIGGER_SECONDS
                )
                    .setDefaultValue(DEFAULTS.chatterTriggerSeconds)
                    .setTextGetter { Component.literal("${it}s") }
                    .setTooltip(*tooltipOf("chatter_trigger_seconds"))
                    .setSaveConsumer { data.chatterTriggerSeconds = it }
                    .build()
            )
        }

        /**
         * Appends the Caracatron screen color, its scan speed, what it remembers when closed and drawers with its page and
         * Wiki tier switches to the Caracatron tab.
         */
        private fun appendCaracatronSettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data
            val caracatronColors = CaracatronColors.available().ifEmpty { listOf(DynamicConfig.DEFAULT_CARACATRON_COLOR) }
            category.addEntry(
                entryBuilder.startSelector(
                    Component.translatable("option.caraca_customs.caracatron_color"),
                    caracatronColors.toTypedArray(),
                    CaracatronColors.current(caracatronColors)
                )
                    .setDefaultValue(DEFAULTS.caracatronScreenColor)
                    .setNameProvider(CaracatronColors::displayName)
                    .setTooltip(*tooltipOf("caracatron_color", caracatronColors.map(CaracatronColors::displayName)))
                    .setSaveConsumer { data.caracatronScreenColor = it }
                    .build()
            )

            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.caracatron_scan_speed"),
                    data.caracatronScanSpeed,
                    DynamicConfig.MIN_CARACATRON_SCAN_SPEED,
                    DynamicConfig.MAX_CARACATRON_SCAN_SPEED
                )
                    .setDefaultValue(DEFAULTS.caracatronScanSpeed)
                    .setTextGetter { Component.literal("${it}x") }
                    .setTooltip(*tooltipOf("caracatron_scan_speed"))
                    .setSaveConsumer { data.caracatronScanSpeed = it }
                    .build()
            )

            fun memoryName(value: CaracatronMemory): Component =
                Component.translatable("option.caraca_customs.caracatron_memory.${value.name.lowercase()}")
            category.addEntry(
                entryBuilder.startEnumSelector(
                    Component.translatable("option.caraca_customs.caracatron_memory"),
                    CaracatronMemory::class.java,
                    data.caracatronMemory
                )
                    .setDefaultValue(DEFAULTS.caracatronMemory)
                    .setEnumNameProvider { memoryName(it as CaracatronMemory) }
                    .setTooltip(*tooltipOf("caracatron_memory"))
                    .setSaveConsumer { data.caracatronMemory = it }
                    .build()
            )

            val pagesDrawer = entryBuilder.startSubCategory(Component.translatable("option.caraca_customs.caracatron_pages_title"))
            DynamicConfig.TOGGLEABLE_CARACATRON_PAGES.forEach { page ->
                pagesDrawer.add(toggle(entryBuilder, "caracatron_page.$page", page !in data.caracatronDisabledPages, true) { shown ->
                    data.caracatronDisabledPages.remove(page)
                    if (!shown) data.caracatronDisabledPages.add(page)
                })
            }
            category.addEntry(pagesDrawer.build())

            val tiersDrawer = entryBuilder.startSubCategory(Component.translatable("option.caraca_customs.caracatron_wiki_tiers_title"))
            DynamicConfig.WIKI_TIERS.forEach { tier ->
                tiersDrawer.add(toggle(entryBuilder, "caracatron_wiki_tier.$tier", tier !in data.caracatronDisabledWikiTiers, true) { shown ->
                    data.caracatronDisabledWikiTiers.remove(tier)
                    if (!shown) data.caracatronDisabledWikiTiers.add(tier)
                })
            }
            category.addEntry(tiersDrawer.build())

            category.addEntry(
                entryBuilder.startStrField(Component.translatable("option.caraca_customs.wiki_ffmpeg_path"), data.wikiFfmpegPath)
                    .setDefaultValue(DEFAULTS.wikiFfmpegPath)
                    .setTooltip(*tooltipOf("wiki_ffmpeg_path"))
                    .setSaveConsumer { data.wikiFfmpegPath = it.trim() }
                    .build()
            )
        }

        /**
         * Appends the tier count, the max capture count, the tier-share blocklist and the Exp. Share All drawer to the
         * Progression tab.
         */
        private fun appendProgressionSettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data

            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.tier_count"),
                    data.tierCount,
                    DynamicConfig.MIN_TIER_COUNT,
                    DynamicConfig.MAX_TIER_COUNT
                )
                    .setDefaultValue(DEFAULTS.tierCount)
                    .setTooltip(*tooltipOf("tier_count"))
                    .setSaveConsumer { data.tierCount = it }
                    .build()
            )

            for (index in 0 until DynamicConfig.MAX_TIER_COUNT) {
                category.addEntry(
                    entryBuilder.startIntField(
                        Component.translatable("option.caraca_customs.tier_level_cap", index + 1),
                        data.tierLevelCaps.getOrElse(index) { DEFAULT_TIER_LEVEL_CAPS[index] }
                    )
                        .setDefaultValue(DEFAULT_TIER_LEVEL_CAPS[index])
                        .setMin(DynamicConfig.MIN_TIER_LEVEL_CAP)
                        .setMax(DynamicConfig.MAX_TIER_LEVEL_CAP)
                        .setTooltip(*tooltipOf("tier_level_cap"))
                        .setSaveConsumer { cap ->
                            while (data.tierLevelCaps.size <= index) data.tierLevelCaps.add(DEFAULT_TIER_LEVEL_CAPS[data.tierLevelCaps.size])
                            data.tierLevelCaps[index] = cap
                        }
                        .build()
                )
            }

            category.addEntry(
                entryBuilder.startIntField(
                    Component.translatable("option.caraca_customs.max_tier_capture_count"),
                    data.maxTierCaptureCount
                )
                    .setDefaultValue(DEFAULTS.maxTierCaptureCount)
                    .setMin(DynamicConfig.MIN_TIER_CAPTURE_COUNT)
                    .setMax(DynamicConfig.MAX_TIER_CAPTURE_COUNT)
                    .setTooltip(*tooltipOf("max_tier_capture_count"))
                    .setSaveConsumer { data.maxTierCaptureCount = it }
                    .build()
            )

            category.addEntry(
                entryBuilder.startStrList(
                    Component.translatable("option.caraca_customs.tier_share_blocklist"),
                    data.tierShareBlocklist
                )
                    .setDefaultValue(DEFAULTS.tierShareBlocklist)
                    .setTooltip(*tooltipOf("tier_share_blocklist"))
                    .setSaveConsumer { data.tierShareBlocklist = it.toMutableList() }
                    .build()
            )

            val expShare = data.defaultExpShareConfig
            val expShareDefaults = DEFAULTS.defaultExpShareConfig
            val expShareDrawer = entryBuilder.startSubCategory(Component.translatable("option.caraca_customs.exp_share_all_title"))

            expShareDrawer.add(
                entryBuilder.startEnumSelector(
                    Component.translatable("option.caraca_customs.exp_division"),
                    ExpDivisionMethod::class.java,
                    expShare.expDivisionMethod
                )
                    .setDefaultValue(expShareDefaults.expDivisionMethod)
                    .setEnumNameProvider { Component.translatable("option.caraca_customs.exp_division.${it.name.lowercase()}") }
                    .setTooltip(*tooltipOf("exp_division"))
                    .setSaveConsumer { expShare.expDivisionMethod = it }
                    .build()
            )

            expShareDrawer.add(
                entryBuilder.startEnumSelector(
                    Component.translatable("option.caraca_customs.exp_share_method"),
                    ExpShareMethod::class.java,
                    expShare.expShareMethod
                )
                    .setDefaultValue(expShareDefaults.expShareMethod)
                    .setEnumNameProvider { Component.translatable("option.caraca_customs.exp_share_method.${it.name.lowercase()}") }
                    .setTooltip(*tooltipOf("exp_share_method"))
                    .setSaveConsumer { expShare.expShareMethod = it }
                    .build()
            )

            expShareDrawer.add(
                fraction(entryBuilder, "exp_share_multiplier", expShare.expShareMultiplier, expShareDefaults.expShareMultiplier) {
                    expShare.expShareMultiplier = it
                }
            )

            expShareDrawer.add(
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.exp_share_item_bonus"), expShare.expShareItemBonus)
                    .setDefaultValue(expShareDefaults.expShareItemBonus)
                    .setMin(0.0f)
                    .setMax(DynamicConfig.MAX_EXP_SHARE_ITEM_BONUS)
                    .setTooltip(*tooltipOf("exp_share_item_bonus"))
                    .setSaveConsumer { expShare.expShareItemBonus = it }
                    .build()
            )

            expShareDrawer.add(
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.trainer_exp_rate"), expShare.trainerExpRate)
                    .setDefaultValue(expShareDefaults.trainerExpRate)
                    .setMin(DynamicConfig.MIN_TRAINER_EXP_RATE)
                    .setMax(DynamicConfig.MAX_TRAINER_EXP_RATE)
                    .setTooltip(*tooltipOf("trainer_exp_rate"))
                    .setSaveConsumer { expShare.trainerExpRate = it }
                    .build()
            )

            expShareDrawer.add(
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.capture_exp_rate"), expShare.captureExpRate)
                    .setDefaultValue(expShareDefaults.captureExpRate)
                    .setMin(0.0f)
                    .setMax(1.0f)
                    .setTooltip(*tooltipOf("capture_exp_rate"))
                    .setSaveConsumer { expShare.captureExpRate = it }
                    .build()
            )

            category.addEntry(expShareDrawer.build())
        }

        private fun fraction(entryBuilder: ConfigEntryBuilder, key: String, value: Float, reset: Float, save: (Float) -> Unit) =
            entryBuilder.startFloatField(Component.translatable("option.caraca_customs.$key"), value)
                .setDefaultValue(reset)
                .setMin(0.0f)
                .setMax(1.0f)
                .setTooltip(*tooltipOf("$key"))
                .setSaveConsumer { save(it) }
                .build()

        /**
         * Appends the spawn level range, the species surplus and a drawer with the spawn rules of every [SpawnGroup] to
         * the Spawns tab.
         */
        private fun appendSpawnSettings(category: ConfigCategory, entryBuilder: ConfigEntryBuilder) {
            val data = DynamicConfig.data

            category.addEntry(
                entryBuilder.startIntSlider(
                    Component.translatable("option.caraca_customs.average_spawn_level_range"),
                    data.averageSpawnLevelRange,
                    DynamicConfig.MIN_AVERAGE_SPAWN_LEVEL_RANGE,
                    DynamicConfig.MAX_AVERAGE_SPAWN_LEVEL_RANGE
                )
                    .setDefaultValue(DEFAULTS.averageSpawnLevelRange)
                    .setTooltip(*tooltipOf("average_spawn_level_range"))
                    .setSaveConsumer { data.averageSpawnLevelRange = it }
                    .build()
            )
            category.addEntry(fraction(entryBuilder, "average_spawn_level_chance", data.averageSpawnLevelChance, DEFAULTS.averageSpawnLevelChance) {
                data.averageSpawnLevelChance = it
            })

            category.addEntry(
                entryBuilder.startFloatField(
                    Component.translatable("option.caraca_customs.tier_species_surplus"),
                    data.tierSpeciesSurplus
                )
                    .setDefaultValue(DEFAULTS.tierSpeciesSurplus)
                    .setMin(0.0f)
                    .setMax(DynamicConfig.MAX_TIER_SPECIES_SURPLUS)
                    .setTooltip(*tooltipOf("tier_species_surplus"))
                    .setSaveConsumer { data.tierSpeciesSurplus = it }
                    .build()
            )

            SpawnGroup.entries.forEach { group ->
                val entry = data.spawnGroups.getOrPut(group.id) { group.defaultConfig }
                val drawer = entryBuilder.startSubCategory(Component.translatable("spawn_group.caraca_customs.${group.id}"))
                appendSpawnGroupFields(drawer, entryBuilder, entry, group.defaultConfig)
                category.addEntry(drawer.build())
            }
        }

        /**
         * Populates the six spawn rule fields of a spawn group.
         *
         * @param drawer Sub-category being built.
         * @param entryBuilder Cloth Config's entry builder.
         * @param targetEntry Entry the fields are bound to.
         * @param resetEntry Entry providing the reset values.
         */
        private fun appendSpawnGroupFields(
            drawer: SubCategoryBuilder,
            entryBuilder: ConfigEntryBuilder,
            targetEntry: SpawnGroupConfigEntry,
            resetEntry: SpawnGroupConfigEntry
        ) {
            fun label(key: String) = Component.translatable("option.caraca_customs.spawn_group.$key")
            fun tooltip(key: String) = tooltipOf("spawn_group.$key")

            drawer.add(
                entryBuilder.startIntField(label("start_tier"), targetEntry.startTier)
                    .setDefaultValue(resetEntry.startTier)
                    .setMin(1)
                    .setMax(DynamicConfig.MAX_TIER_COUNT)
                    .setTooltip(*tooltip("start_tier"))
                    .setSaveConsumer { targetEntry.startTier = it }
                    .build()
            )
            drawer.add(
                entryBuilder.startFloatField(label("max_spawn_rate_multiplier"), targetEntry.maxSpawnRateMultiplier)
                    .setDefaultValue(resetEntry.maxSpawnRateMultiplier)
                    .setMin(DynamicConfig.MIN_SPAWN_RATE_MULTIPLIER)
                    .setMax(DynamicConfig.MAX_SPAWN_RATE_MULTIPLIER)
                    .setTooltip(*tooltip("max_spawn_rate_multiplier"))
                    .setSaveConsumer { targetEntry.maxSpawnRateMultiplier = it }
                    .build()
            )
            drawer.add(
                entryBuilder.startIntSlider(label("reduced_rate_interval"), targetEntry.reducedRateInterval, 0, DynamicConfig.MAX_REDUCED_RATE_INTERVAL)
                    .setDefaultValue(resetEntry.reducedRateInterval)
                    .setTooltip(*tooltip("reduced_rate_interval"))
                    .setSaveConsumer { targetEntry.reducedRateInterval = it }
                    .build()
            )
            drawer.add(
                entryBuilder.startFloatField(label("early_tier_spawn_rate"), targetEntry.earlyTierSpawnRate)
                    .setDefaultValue(resetEntry.earlyTierSpawnRate)
                    .setMin(DynamicConfig.MIN_SPAWN_RATE_MULTIPLIER)
                    .setMax(DynamicConfig.MAX_EARLY_TIER_SPAWN_RATE)
                    .setTooltip(*tooltip("early_tier_spawn_rate"))
                    .setSaveConsumer { targetEntry.earlyTierSpawnRate = it }
                    .build()
            )
            drawer.add(
                entryBuilder.startIntField(label("reduce_spawn_rate_tier"), targetEntry.reduceSpawnRateTier)
                    .setDefaultValue(resetEntry.reduceSpawnRateTier)
                    .setMin(0)
                    .setMax(DynamicConfig.MAX_TIER_COUNT)
                    .setTooltip(*tooltip("reduce_spawn_rate_tier"))
                    .setSaveConsumer { targetEntry.reduceSpawnRateTier = it }
                    .build()
            )
            drawer.add(
                entryBuilder.startFloatField(label("max_reduced_spawn_rate"), targetEntry.maxReducedSpawnRate)
                    .setDefaultValue(resetEntry.maxReducedSpawnRate)
                    .setMin(0.0f)
                    .setMax(DynamicConfig.MAX_REDUCED_SPAWN_RATE)
                    .setTooltip(*tooltip("max_reduced_spawn_rate"))
                    .setSaveConsumer { targetEntry.maxReducedSpawnRate = it }
                    .build()
            )
        }

        /**
         * Populates the berry yield, growth time and Fortune bonus fields of either the global settings or a single berry.
         *
         * @param add Adds a field to the tab or drawer being built.
         * @param entryBuilder Cloth Config's entry builder.
         * @param targetEntry Entry the fields are bound to.
         * @param resetEntry Entry providing the reset values.
         * @param keySuffix Translation key segment (`berry_default` or `berry`).
         */
        private fun appendBerryFields(
            add: (AbstractConfigListEntry<*>) -> Unit,
            entryBuilder: ConfigEntryBuilder,
            targetEntry: BerryConfigEntry,
            resetEntry: BerryConfigEntry,
            keySuffix: String
        ) {
            fun intField(key: String, value: Int, reset: Int, save: (Int) -> Unit) =
                entryBuilder.startIntField(Component.translatable("option.caraca_customs.$keySuffix.$key"), value)
                    .setDefaultValue(reset)
                    .setTooltip(*tooltipOf("$keySuffix.$key"))
                    .setSaveConsumer { save(it) }
                    .build()

            fun growthField(key: String, value: Float, reset: Float, lowest: Float, save: (Float) -> Unit) =
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.$keySuffix.$key"), value)
                    .setDefaultValue(reset)
                    .setMin(lowest)
                    .setMax(DynamicConfig.MAX_GROWTH_TIME)
                    .setTooltip(*tooltipOf("$keySuffix.$key", growthTimeBullets(lowest)))
                    .setSaveConsumer { save(it) }
                    .build()

            add(intField("min_yield", targetEntry.minYield, resetEntry.minYield) { targetEntry.minYield = it })
            add(intField("max_yield", targetEntry.maxYield, resetEntry.maxYield) { targetEntry.maxYield = it })
            add(growthField("min_growth_time", targetEntry.minGrowthTime, resetEntry.minGrowthTime, DynamicConfig.MIN_GROWTH_TIME) {
                targetEntry.minGrowthTime = it
            })
            add(growthField("max_growth_time", targetEntry.maxGrowthTime, resetEntry.maxGrowthTime, DynamicConfig.MIN_MAX_GROWTH_TIME) {
                targetEntry.maxGrowthTime = it
            })
            add(
                entryBuilder.startIntField(Component.translatable("option.caraca_customs.$keySuffix.fortune_bonus"), targetEntry.fortuneBonus)
                    .setDefaultValue(resetEntry.fortuneBonus)
                    .setMin(DynamicConfig.MIN_FORTUNE_BONUS)
                    .setMax(DynamicConfig.MAX_FORTUNE_BONUS)
                    .setTooltip(*tooltipOf("$keySuffix.fortune_bonus", listOf(
                        Component.translatable("tooltip.caraca_customs.fortune_bonus.range", DynamicConfig.MIN_FORTUNE_BONUS, DynamicConfig.MAX_FORTUNE_BONUS),
                        Component.translatable("tooltip.caraca_customs.fortune_bonus.example")
                    )))
                    .setSaveConsumer { targetEntry.fortuneBonus = it }
                    .build()
            )
        }

        /**
         * Lines of a growth time tooltip: the range it accepts, what the numbers mean and that decimals work.
         *
         * @param lowest Lowest value the field accepts.
         */
        private fun growthTimeBullets(lowest: Float): List<Component> = listOf(
            Component.translatable("tooltip.caraca_customs.growth_time.range", "%.2f".format(Locale.ROOT, lowest), "%.2f".format(Locale.ROOT, DynamicConfig.MAX_GROWTH_TIME)),
            Component.translatable("tooltip.caraca_customs.growth_time.example"),
            Component.translatable("tooltip.caraca_customs.growth_time.decimals")
        )

        /**
         * Appends a default Poké Ball category drawer to the Poké Balls tab.
         */
        private fun appendPokeBallCategoryDrawer(
            category: ConfigCategory,
            entryBuilder: ConfigEntryBuilder,
            drawerKey: String,
            rateKeyPrefix: String,
            targetEntry: PokeBallConfigEntry,
            resetEntry: PokeBallConfigEntry
        ) {
            val drawer = entryBuilder.startSubCategory(Component.translatable("option.caraca_customs.$drawerKey"))
            appendRateFields(drawer, entryBuilder, targetEntry, resetEntry, rateKeyPrefix)
            category.addEntry(drawer.build())
        }

        /**
         * Populates default and boosted catch rate fields.
         *
         * @param drawer Sub-category being built.
         * @param entryBuilder Cloth Config's entry builder.
         * @param targetEntry Entry the fields are bound to.
         * @param resetEntry Entry providing the reset values.
         * @param keyPrefix Translation key segment (like `ball`, `ultra_default`).
         */
        private fun appendRateFields(
            drawer: SubCategoryBuilder,
            entryBuilder: ConfigEntryBuilder,
            targetEntry: PokeBallConfigEntry,
            resetEntry: PokeBallConfigEntry,
            keyPrefix: String
        ) {
            fun floatField(key: String, value: Float, reset: Float, save: (Float) -> Unit) =
                entryBuilder.startFloatField(Component.translatable("option.caraca_customs.$keyPrefix.$key"), value)
                    .setDefaultValue(reset)
                    .setTooltip(*tooltipOf("$keyPrefix.$key"))
                    .setSaveConsumer { save(it) }
                    .build()

            drawer.add(floatField("default_rate", targetEntry.defaultCaptureRate, resetEntry.defaultCaptureRate) { targetEntry.defaultCaptureRate = it })
            drawer.add(floatField("boosted_rate", targetEntry.boostedCaptureRate, resetEntry.boostedCaptureRate) { targetEntry.boostedCaptureRate = it })
        }
    }
}
