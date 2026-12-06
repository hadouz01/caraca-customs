package com.caraca.customs.plate

import com.caraca.CaracaCustoms
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.PushReaction
import java.util.EnumMap

/**
 * Carpet Pressure Plates: one for each of the 16 carpet colors, pressed only by players ([CarpetPressurePlateBlock]).
 * Crafted from a carpet and a Stone Pressure Plate.
 *
 * @author hadouz01
 * @since 1.10.9
 */
object CarpetPressurePlates {

    private val blocks = EnumMap<DyeColor, CarpetPressurePlateBlock>(DyeColor::class.java)

    init {
        for (color in DyeColor.entries) {
            val carpet = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace("${color.serializedName}_carpet"))
            val properties = BlockBehaviour.Properties.ofFullCopy(carpet).noCollission().pushReaction(PushReaction.DESTROY)
            blocks[color] = CarpetPressurePlateBlock(color, properties)
        }
    }

    /**
     * Registers the plates and their items, and adds them to the redstone tab after the Heavy Weighted Pressure Plate.
     */
    fun register() {
        val items = blocks.map { (color, block) ->
            val id = CaracaCustoms.id("${color.serializedName}_carpet_pressure_plate")
            Registry.register(BuiltInRegistries.BLOCK, id, block)
            Registry.register(BuiltInRegistries.ITEM, id, BlockItem(block, Item.Properties()))
        }
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS).register { entries ->
            entries.addAfter(Items.HEAVY_WEIGHTED_PRESSURE_PLATE, *items.toTypedArray())
        }
    }
}
