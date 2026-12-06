package com.caraca.customs.balls

import com.cobblemon.mod.common.item.PokeBallItem
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents
import net.minecraft.core.component.DataComponents
import net.minecraft.util.Unit

/**
 * Makes every Poké Ball item fire resistant, Cobblemon's, this mod's and the Colourful ones: dropped balls survive lava
 * and fire and float on lava like Netherite items.
 *
 * @author hadouz01
 * @since 1.10.10
 */
object BallFireResistance {

    /**
     * Adds the fire resistant component to every [PokeBallItem] once the items are registered.
     */
    fun register() {
        DefaultItemComponentEvents.MODIFY.register { context ->
            context.modify({ it is PokeBallItem }) { builder, _ ->
                builder.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE)
            }
        }
    }
}
