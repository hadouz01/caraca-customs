package com.caraca.customs.conveyor

import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientGamePacketListener
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerData
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.RecipeHolder

import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.LadderBlock
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import com.cobblemon.mod.common.item.PokeBallItem

/**
 * The inside of a Belt Conveyor: the balls picked on its screen and its mode. While the container behind has the
 * materials of a picked ball's recipe and the one in front has room, it turns on and crafts that recipe every 5
 * seconds, moving the result to the container in front. Only chests, barrels and shulker boxes count, vanilla's and
 * Sophisticated Storage's.
 *
 * In the continuous mode the first picked ball (in screen order) that can be made is made again and again until its
 * materials run out, then the next one. In the intermittent mode it makes one recipe of each picked ball in turn,
 * going round again until nothing can be made.
 *
 * @author hadouz01
 * @since 1.10.10
 */
class BeltConveyorBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(BeltConveyors.BLOCK_ENTITY, pos, state), MenuProvider {

    companion object {
        /**
         * Things the screen can hold (balls and Misc items), the bits of container data they take (16 each, what a data
         * slot sends), and where the mode comes after them.
         */
        const val BITS = 16
        const val WORDS = 9
        const val PICK_LIMIT = BITS * WORDS
        const val MODE_INDEX = WORDS
        const val DATA_SIZE = WORDS + 1
        const val WORD_MASK = 0xFFFF

        private const val PICKED_KEY = "Picked"
        private const val INTERMITTENT_KEY = "Intermittent"
        private const val ENABLED_KEY = "Enabled"
        private const val CURSOR_KEY = "Cursor"
        private const val PROGRESS_KEY = "Progress"
        private const val CURRENT_KEY = "Current"
        private const val CHECK_TICKS = 10L
        private const val RECIPE_REFRESH_TICKS = 200L
        const val CRAFT_TICKS = 100
        private val TITLE: Component = Component.translatable("block.caraca_customs.belt_conveyor")

        /**
         * Crafting recipes in game that make a ball, as the recipe manager has them now, so the config's materials and
         * easy recipes count. Recipes made only of balls (like Cobblemon's ball turning into the custom one) are left out.
         * For a ladder it's every recipe whose result is any ladder block, so the wooden ladders of other mods count.
         *
         * @param level Level whose recipes are read.
         * @param ball Item of the ball, or the ladder.
         */
        fun recipesFor(level: Level, ball: Item): List<RecipeHolder<CraftingRecipe>> {
            val registries = level.registryAccess()
            return level.recipeManager.getAllRecipesFor(RecipeType.CRAFTING).filter { holder ->
                val result = holder.value.getResultItem(registries)
                val matches = if (ball === Items.LADDER) isLadder(result) else result.`is`(ball)
                matches && !onlyBalls(holder.value)
            }
        }

        private fun isLadder(stack: ItemStack): Boolean = (stack.item as? BlockItem)?.block is LadderBlock

        private fun onlyBalls(recipe: CraftingRecipe): Boolean {
            val ingredients = recipe.ingredients.filterNot { it.isEmpty }
            return ingredients.isNotEmpty() && ingredients.all { ingredient -> ingredient.items.all { it.item is PokeBallItem } }
        }
    }

    private val picked = LinkedHashSet<Item>()
    private var intermittent = false
    private var enabled = true
    private var cursor = -1
    private var progress = 0
    private val recipes = HashMap<Item, List<RecipeHolder<CraftingRecipe>>>()
    private var recipesAt = Long.MIN_VALUE
    private var current: Item? = null
    private var cycleStart = 0L
    private var startPending = false

    /**
     * Ball of the running cycle, the one the client draws going across.
     */
    val shown: Item? get() = current

    /**
     * Picked balls (a bit each, 16 to a word) and the mode, what the menu shows the client.
     */
    val data: ContainerData = object : ContainerData {
        override fun get(index: Int): Int {
            if (index == MODE_INDEX) return if (intermittent) 1 else 0
            val all = BeltConveyorBalls.picks()
            var word = 0
            for (bit in 0 until BITS) {
                val place = index * BITS + bit
                if (place < all.size && all[place] in picked) word = word or (1 shl bit)
            }
            return word
        }

        override fun set(index: Int, value: Int) = Unit

        override fun getCount(): Int = DATA_SIZE
    }

    /**
     * Picks or drops the ball in a place of the screen's grid.
     *
     * @param index Place of the ball in [BeltConveyorBalls.picks].
     */
    fun toggle(index: Int) {
        val item = BeltConveyorBalls.picks().getOrNull(index) ?: return
        if (!picked.remove(item)) picked.add(item)
        setChanged()
    }

    /**
     * Picks every item of a part of the screen's grid, or drops them all when they were all picked already.
     *
     * @param from First place, in [BeltConveyorBalls.picks].
     * @param until Place after the last one.
     */
    fun toggleAll(from: Int, until: Int) {
        val items = BeltConveyorBalls.picks().subList(from.coerceAtLeast(0), until.coerceAtMost(BeltConveyorBalls.picks().size))
        if (items.all { it in picked }) picked.removeAll(items.toSet()) else picked.addAll(items)
        setChanged()
    }

    /**
     * Switches the conveyor on or off, like a lever. An off conveyor never works, whatever the containers hold.
     *
     * @return Whether it is on now.
     */
    fun toggleEnabled(): Boolean {
        enabled = !enabled
        setChanged()
        return enabled
    }

    /**
     * Sets the mode.
     *
     * @param value `true` for intermittent, `false` for continuous.
     */
    fun setIntermittent(value: Boolean) {
        intermittent = value
        cursor = -1
        setChanged()
    }

    /**
     * Runs every tick on the server.
     *
     * @param level Level of the conveyor.
     * @param pos Its position.
     * @param state Its state.
     */
    fun serverTick(level: Level, pos: BlockPos, state: BlockState) {
        if (state.getValue(BeltConveyorBlock.ENABLED) != enabled) {
            level.setBlock(pos, state.setValue(BeltConveyorBlock.ENABLED, enabled), Block.UPDATE_ALL)
            return
        }
        val active = state.getValue(BeltConveyorBlock.ACTIVE)
        if (!enabled) {
            if (active) stop(level, pos, state)
            progress = 0
            return
        }
        val checking = level.gameTime % CHECK_TICKS == 0L
        if (!active) {
            if (!checking) return
            val place = next(level, pos, state) ?: return
            begin(level, pos, state, BeltConveyorBalls.picks()[place])
            return
        }
        if (current == null) {
            val place = next(level, pos, state)
            if (place == null) {
                stop(level, pos, state)
                return
            }
            current = BeltConveyorBalls.picks()[place]
            sync(level, pos, state)
        }
        progress++
        if (progress >= CRAFT_TICKS) {
            finishCycle(level, pos, state)
        } else if (checking && !canMake(level, pos, state, current)) {
            val place = next(level, pos, state)
            if (place == null) {
                stop(level, pos, state)
            } else {
                current = BeltConveyorBalls.picks()[place]
                sync(level, pos, state)
            }
        }
    }

    /**
     * How far the ball of the running cycle has gone, for the client to draw it: 0 when it comes out of the sending end
     * and 1 when it goes into the receiving end, exactly one craft (5 seconds) later. The client counts from the last
     * progress the server sent.
     *
     * @param level Level of the conveyor.
     * @param partialTick Part of the tick already passed.
     */
    fun cyclePhase(level: Level, partialTick: Float): Float {
        if (startPending) {
            cycleStart = level.gameTime - progress
            startPending = false
        }
        return (((level.gameTime - cycleStart).toFloat() + partialTick) / CRAFT_TICKS).coerceIn(0.0f, 1.0f)
    }

    private fun begin(level: Level, pos: BlockPos, state: BlockState, item: Item) {
        current = item
        progress = 0
        setActive(level, pos, state, true)
    }

    private fun stop(level: Level, pos: BlockPos, state: BlockState) {
        current = null
        progress = 0
        setActive(level, pos, state, false)
    }

    private fun finishCycle(level: Level, pos: BlockPos, state: BlockState) {
        val all = BeltConveyorBalls.picks()
        val item = current?.takeIf { canMake(level, pos, state, it) } ?: next(level, pos, state)?.let { all[it] }
        if (item == null) {
            stop(level, pos, state)
            return
        }
        craft(level, pos, state, item, false)
        cursor = all.indexOf(item)
        progress = 0
        val place = next(level, pos, state)
        if (place == null) {
            stop(level, pos, state)
        } else {
            current = all[place]
            sync(level, pos, state)
        }
    }

    private fun canMake(level: Level, pos: BlockPos, state: BlockState, item: Item?): Boolean =
        item != null && craft(level, pos, state, item, true)

    private fun sync(level: Level, pos: BlockPos, state: BlockState) {
        setChanged()
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS)
    }

    private fun setActive(level: Level, pos: BlockPos, state: BlockState, active: Boolean) {
        setChanged()
        level.setBlock(pos, state.setValue(BeltConveyorBlock.ACTIVE, active), Block.UPDATE_ALL)
    }

    private fun next(level: Level, pos: BlockPos, state: BlockState): Int? {
        val all = BeltConveyorBalls.picks()
        val places = all.indices.filter { all[it] in picked }
        val order = if (intermittent) places.filter { it > cursor } + places.filter { it <= cursor } else places
        return order.firstOrNull { craft(level, pos, state, all[it], true) }
    }

    private fun recipesOf(level: Level, item: Item): List<RecipeHolder<CraftingRecipe>> {
        if (level.gameTime - recipesAt !in 0..RECIPE_REFRESH_TICKS) {
            recipes.clear()
            recipesAt = level.gameTime
        }
        return recipes.getOrPut(item) { recipesFor(level, item) }
    }

    private fun craft(level: Level, pos: BlockPos, state: BlockState, item: Item, simulate: Boolean): Boolean {
        val facing = state.getValue(BeltConveyorBlock.FACING)
        val source = ConveyorInventory.at(level, pos.relative(facing.opposite), facing) ?: return false
        val target = ConveyorInventory.at(level, pos.relative(facing), facing.opposite) ?: return false
        val miscs = BeltConveyorMisc.entriesOf(item)
        if (miscs.isNotEmpty()) {
            for (misc in miscs) {
                val taken = source.pick(misc.needs) ?: continue
                val result = ItemStack(misc.result, misc.amount)
                if (!target.fits(result)) continue
                if (!simulate) {
                    source.take(taken)
                    target.insert(result)
                }
                return true
            }
            return false
        }
        for (holder in recipesOf(level, item)) {
            val taken = source.pick(holder.value) ?: continue
            val result = holder.value.getResultItem(level.registryAccess())
            if (!target.fits(result)) continue
            if (!simulate) {
                source.take(taken)
                target.insert(result.copy())
            }
            return true
        }
        return false
    }

    override fun getDisplayName(): Component = TITLE

    override fun createMenu(id: Int, inventory: Inventory, player: Player): AbstractContainerMenu =
        BeltConveyorMenu(id, inventory, this, data, ContainerLevelAccess.create(level ?: player.level(), blockPos))

    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)
        val list = ListTag()
        picked.forEach { list.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(it).toString())) }
        tag.put(PICKED_KEY, list)
        tag.putBoolean(INTERMITTENT_KEY, intermittent)
        tag.putBoolean(ENABLED_KEY, enabled)
        tag.putInt(CURSOR_KEY, cursor)
        tag.putInt(PROGRESS_KEY, progress)
        current?.let { tag.putString(CURRENT_KEY, BuiltInRegistries.ITEM.getKey(it).toString()) }
    }

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)
        if (tag.contains(PICKED_KEY)) {
            picked.clear()
            val list = tag.getList(PICKED_KEY, Tag.TAG_STRING.toInt())
            for (index in 0 until list.size) {
                ResourceLocation.tryParse(list.getString(index))?.let { id -> BuiltInRegistries.ITEM.getOptional(id).ifPresent(picked::add) }
            }
            intermittent = tag.getBoolean(INTERMITTENT_KEY)
            enabled = !tag.contains(ENABLED_KEY) || tag.getBoolean(ENABLED_KEY)
            cursor = tag.getInt(CURSOR_KEY)
            recipesAt = Long.MIN_VALUE
        }
        progress = tag.getInt(PROGRESS_KEY)
        current = ResourceLocation.tryParse(tag.getString(CURRENT_KEY))?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
        startPending = true
    }

    /**
     * What the client needs to draw the ball: the progress of the cycle and the ball it carries.
     */
    override fun getUpdateTag(registries: HolderLookup.Provider): CompoundTag {
        val tag = CompoundTag()
        tag.putInt(PROGRESS_KEY, progress)
        current?.let { tag.putString(CURRENT_KEY, BuiltInRegistries.ITEM.getKey(it).toString()) }
        return tag
    }

    override fun getUpdatePacket(): Packet<ClientGamePacketListener> = ClientboundBlockEntityDataPacket.create(this)
}
