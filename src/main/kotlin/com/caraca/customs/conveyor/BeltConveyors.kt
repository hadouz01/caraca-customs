package com.caraca.customs.conveyor

import com.caraca.CaracaCustoms
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.core.BlockPos
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.sounds.SoundEvent
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.CreativeModeTabs
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour

/**
 * Belt Conveyor: a block placed between two containers that crafts the Poké Ball picked on it from what the container
 * behind has and puts the balls in the one in front ([BeltConveyorBlockEntity]).
 *
 * @author hadouz01
 * @since 1.10.10
 */
object BeltConveyors {

    private const val LIGHT_LEVEL = 9

    /**
     * The Belt Conveyor block.
     */
    val BLOCK: Block = BeltConveyorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.HOPPER).lightLevel { LIGHT_LEVEL })

    /**
     * Block entity of the Belt Conveyor.
     */
    val BLOCK_ENTITY: BlockEntityType<BeltConveyorBlockEntity> =
        BlockEntityType.Builder.of(::BeltConveyorBlockEntity, BLOCK).build(null)

    /**
     * Menu of the conveyor, where its balls and mode are picked.
     */
    val MENU: MenuType<BeltConveyorMenu> = MenuType(::BeltConveyorMenu, FeatureFlags.VANILLA_SET)

    /**
     * Sound of a working conveyor, a loop played by the client ([workingHook]).
     */
    val WORKING_SOUND: SoundEvent = SoundEvent.createVariableRangeEvent(CaracaCustoms.id("belt_conveyor.working"))

    /**
     * Told about every working conveyor each tick, set by the client to play [WORKING_SOUND]. `null` on dedicated servers.
     */
    var workingHook: ((Level, BlockPos) -> Unit)? = null

    /**
     * Registers the block, its item, its block entity and its sound, and adds the item to the redstone tab after the Hopper.
     */
    fun register() {
        val id = CaracaCustoms.id("belt_conveyor")
        Registry.register(BuiltInRegistries.SOUND_EVENT, WORKING_SOUND.location, WORKING_SOUND)
        Registry.register(BuiltInRegistries.MENU, id, MENU)
        Registry.register(BuiltInRegistries.BLOCK, id, BLOCK)
        val item = Registry.register(BuiltInRegistries.ITEM, id, BlockItem(BLOCK, Item.Properties()))
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, BLOCK_ENTITY)
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS).register { entries ->
            entries.addAfter(Items.HOPPER, item)
        }
    }
}
