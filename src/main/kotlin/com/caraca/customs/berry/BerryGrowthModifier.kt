package com.caraca.customs.berry

import com.caraca.customs.config.DynamicConfig
import com.caraca.customs.config.Feature
import com.cobblemon.mod.common.api.berry.Berries
import com.cobblemon.mod.common.api.berry.Berry
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import org.slf4j.LoggerFactory
import java.lang.reflect.Field
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Writes the configured growth range (in minutes, like Cobblemon) into each berry's `growthTime` through reflection.
 * Cobblemon's range only holds whole minutes, so decimals are rounded outwards. Stage times themselves come from
 * `BerryBlockEntityGrowthMixin`, with the decimals.
 *
 * Berries come from datapacks, so this runs again after every server start and datapack reload. A berry's original
 * range is kept the first time it changes, so it can be put back while [Feature.BERRY_MECHANICS] is off.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object BerryGrowthModifier {

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/berry_growth")

    private val growthTimeField: Field by lazy {
        Berry::class.java.getDeclaredField("growthTime").apply { isAccessible = true }
    }

    private val originalGrowthTimes = WeakHashMap<Berry, IntRange>()

    /**
     * Registers server lifecycle listeners re-applying berry parameters whenever berries are (re)loaded.
     */
    fun register() {
        ServerLifecycleEvents.SERVER_STARTED.register { applyGrowthConfigurations() }
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register { _, _, success ->
            if (success) applyGrowthConfigurations()
        }
    }

    /**
     * Updates the growth range of every registered berry using its resolved configuration, or restores Cobblemon's own
     * ranges while [Feature.BERRY_MECHANICS] is disabled.
     */
    fun applyGrowthConfigurations() {
        Berries.all().forEach { berry ->
            @Suppress("UNCHECKED_CAST")
            val original = originalGrowthTimes.getOrPut(berry) { growthTimeField.get(berry) as IntRange }
            if (!Feature.BERRY_MECHANICS.isEnabled) {
                updateGrowthTime(berry, original)
                return@forEach
            }

            val config = DynamicConfig.getConfigFor(berry.identifier.toString())
            val minMinutes = floor(config.minGrowthTime).toInt()
            val maxMinutes = ceil(config.maxGrowthTime).toInt().coerceAtLeast(minMinutes)

            updateGrowthTime(berry, minMinutes..maxMinutes)
        }
    }

    private fun updateGrowthTime(berry: Berry, newRange: IntRange) {
        runCatching {
            growthTimeField.set(berry, newRange)
        }.onFailure { exception ->
            LOGGER.error("Failed to inject dynamic growth time range for berry '${berry.identifier}': ${exception.message}")
        }
    }
}
