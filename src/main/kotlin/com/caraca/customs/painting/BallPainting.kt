package com.caraca.customs.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.balls.CustomBallRegistry
import com.caraca.customs.balls.modules.BallTier
import com.caraca.customs.network.PokeBallChangePayload
import com.caraca.customs.network.PokeBallPaintPayload
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.api.pokeball.catching.modifiers.MultiplierModifier
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity
import com.cobblemon.mod.common.item.PokeBallItem
import com.cobblemon.mod.common.item.group.CobblemonItemGroups
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.pokemon.Pokemon
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.core.Registry
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.MapColor

/**
 * Poké Ball painting: the Colourful Ball and its ancient version, the Poké Ball Painter that makes them and the Poké Ball
 * Changer that moves a Pokémon into another ball. Both Colourful Balls always catch at 1×, they're made to show off with
 * the changer. Painting an ancient ball gives the Ancient Colourful Ball, anything else the regular one.
 *
 * Its paint ([BallPaint]) lives on the item as the [PAINT] component. Thrown balls carry it as an aspect, set here when
 * the ball enters the world, and a Pokémon caught with one keeps that aspect, so the client can color the ball and pick
 * its sparkle wherever Cobblemon draws it.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object BallPainting {

    private const val BLOCK_HARDNESS = 2.5f
    private const val SCREEN_LIGHT = 9
    private const val ANCIENT_PREFIX = "ancient_"

    /**
     * Paint of a Colourful Ball.
     */
    val PAINT: DataComponentType<BallPaint> = DataComponentType.builder<BallPaint>()
        .persistent(BallPaint.CODEC)
        .networkSynchronized(BallPaint.STREAM_CODEC)
        .build()

    /**
     * The Colourful Ball as Cobblemon sees it.
     */
    val COLOURFUL_BALL: PokeBall = PokeBall(
        name = CaracaCustoms.id("colourful_ball"),
        catchRateModifier = MultiplierModifier(1.0f),
        effects = emptyList(),
        waterDragValue = 1.0f,
        model2d = CaracaCustoms.id("colourful_ball"),
        model3d = CaracaCustoms.id("item/colourful_ball_model"),
        throwPower = 1.0f,
        ancient = false
    )

    /**
     * The Colourful Ball's item.
     */
    val COLOURFUL_BALL_ITEM: PokeBallItem = PokeBallItem(COLOURFUL_BALL)

    /**
     * The Ancient Colourful Ball as Cobblemon sees it, painted the same way as the regular one.
     */
    val ANCIENT_COLOURFUL_BALL: PokeBall = PokeBall(
        name = CaracaCustoms.id("ancient_colourful_ball"),
        catchRateModifier = MultiplierModifier(1.0f),
        effects = emptyList(),
        waterDragValue = 1.0f,
        model2d = CaracaCustoms.id("ancient_colourful_ball"),
        model3d = CaracaCustoms.id("item/ancient_colourful_ball_model"),
        throwPower = 1.0f,
        ancient = false
    )

    /**
     * The Ancient Colourful Ball's item.
     */
    val ANCIENT_COLOURFUL_BALL_ITEM: PokeBallItem = PokeBallItem(ANCIENT_COLOURFUL_BALL)

    /**
     * Both Colourful Balls, regular first.
     */
    val COLOURFUL_BALLS: List<PokeBall> = listOf(COLOURFUL_BALL, ANCIENT_COLOURFUL_BALL)

    /**
     * The Poké Ball Painter placed in the world.
     */
    val PAINTER_BLOCK: Block = PokeBallPainterBlock(
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(BLOCK_HARDNESS).sound(SoundType.WOOD)
            .lightLevel { SCREEN_LIGHT }
    )

    /**
     * The Poké Ball Changer placed in the world.
     */
    val CHANGER_BLOCK: Block = PokeBallChangerBlock(
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(BLOCK_HARDNESS).sound(SoundType.METAL).noOcclusion()
            .lightLevel { SCREEN_LIGHT }
    )

    /**
     * Block entity of the changer, drawn by `PokeBallChangerRenderer`.
     */
    val CHANGER_BLOCK_ENTITY: BlockEntityType<PokeBallChangerBlockEntity> =
        BlockEntityType.Builder.of(::PokeBallChangerBlockEntity, CHANGER_BLOCK).build(null)

    /**
     * Menu of the painter.
     */
    val PAINTER_MENU: MenuType<PokeBallPainterMenu> = MenuType(::PokeBallPainterMenu, FeatureFlags.VANILLA_SET)

    /**
     * Menu of the changer.
     */
    val CHANGER_MENU: MenuType<PokeBallChangerMenu> = MenuType(::PokeBallChangerMenu, FeatureFlags.VANILLA_SET)

    private val PAINTER_ITEM: Item = BlockItem(PAINTER_BLOCK, Item.Properties())
    private val CHANGER_ITEM: Item = BlockItem(CHANGER_BLOCK, Item.Properties())

    private val throwing = ThreadLocal<BallPaint?>()

    /**
     * Registers the component, the ball, both blocks and their menus, adds the items to Cobblemon's utility tab, and
     * hooks the throw, the capture and both screens' packets.
     */
    fun register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CaracaCustoms.id("ball_paint"), PAINT)
        CustomBallRegistry.addToCobblemon(COLOURFUL_BALL.name, COLOURFUL_BALL, COLOURFUL_BALL_ITEM)
        CustomBallRegistry.addToCobblemon(ANCIENT_COLOURFUL_BALL.name, ANCIENT_COLOURFUL_BALL, ANCIENT_COLOURFUL_BALL_ITEM)
        Registry.register(BuiltInRegistries.BLOCK, CaracaCustoms.id("poke_ball_painter"), PAINTER_BLOCK)
        Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("poke_ball_painter"), PAINTER_ITEM)
        Registry.register(BuiltInRegistries.BLOCK, CaracaCustoms.id("poke_ball_changer"), CHANGER_BLOCK)
        Registry.register(BuiltInRegistries.ITEM, CaracaCustoms.id("poke_ball_changer"), CHANGER_ITEM)
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, CaracaCustoms.id("poke_ball_changer"), CHANGER_BLOCK_ENTITY)
        Registry.register(BuiltInRegistries.MENU, CaracaCustoms.id("poke_ball_painter"), PAINTER_MENU)
        Registry.register(BuiltInRegistries.MENU, CaracaCustoms.id("poke_ball_changer"), CHANGER_MENU)

        ItemGroupEvents.modifyEntriesEvent(CobblemonItemGroups.UTILITY_ITEMS_KEY).register { entries ->
            entries.accept(COLOURFUL_BALL_ITEM)
            entries.accept(ANCIENT_COLOURFUL_BALL_ITEM)
            entries.accept(PAINTER_ITEM)
            entries.accept(CHANGER_ITEM)
        }

        ServerPlayNetworking.registerGlobalReceiver(PokeBallPaintPayload.TYPE) { payload, context ->
            context.server().execute {
                val player = context.player()
                val sparkle = payload.sparkle.takeIf { it.isNotEmpty() && BallPaint.isValidSparkle(it) }
                (player.containerMenu as? PokeBallPainterMenu)?.paint(player, sparkle)
            }
        }
        ServerPlayNetworking.registerGlobalReceiver(PokeBallChangePayload.TYPE) { payload, context ->
            context.server().execute { PokeBallChanger.apply(context.player(), payload.pokemon) }
        }

        ServerEntityEvents.ENTITY_LOAD.register { entity, _ ->
            val paint = throwing.get() ?: return@register
            if (entity is EmptyPokeBallEntity && isColourful(entity.pokeBall)) entity.aspects = entity.aspects + paint.aspect()
        }
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL) { event ->
            val paint = BallPaint.fromAspects(event.pokeBallEntity.aspects) ?: return@subscribe
            event.pokemon.forcedAspects = event.pokemon.forcedAspects.filterNot { it.startsWith(BallPaint.ASPECT_PREFIX) }.toSet() + paint.aspect()
        }
    }

    /**
     * Whether a ball is one of the Colourful Balls.
     */
    @JvmStatic
    fun isColourful(ball: PokeBall): Boolean = COLOURFUL_BALLS.any { it === ball }

    /**
     * Whether a stack is one of the Colourful Balls.
     */
    fun isColourful(stack: ItemStack): Boolean = stack.`is`(COLOURFUL_BALL_ITEM) || stack.`is`(ANCIENT_COLOURFUL_BALL_ITEM)

    /**
     * Whether a ball can be painted (user rule): regular tier balls only, plain or ancient, Cobblemon's own with a
     * regular ball's name included (its Poké Ball, Azure Ball, Ancient Poké Ball...), and the Colourful Balls, so they can
     * be painted again. Ultra and Caraca balls and Cobblemon's special balls (Great Ball, Heavy Ball...) can't.
     *
     * @param stack Stack to check.
     */
    fun isPaintable(stack: ItemStack): Boolean {
        if (isColourful(stack)) return true
        val ball = (stack.item as? PokeBallItem)?.pokeBall ?: return false
        return CustomBallRegistry.getBallByName(ball.name.path)?.props?.tier == BallTier.REGULAR
    }

    /**
     * Name of a Colourful Ball whose lids were painted with 4 Apricorns of one color, like "Rosy Ball" for pink (user
     * rule); balls without one keep the plain Colourful Ball name.
     *
     * @param stack Stack to name.
     * @return The name, or `null` to keep the item's own.
     */
    @JvmStatic
    fun nameOf(stack: ItemStack): Component? {
        if (!isColourful(stack)) return null
        val named = stack.get(PAINT)?.named ?: return null
        val item = if (stack.`is`(ANCIENT_COLOURFUL_BALL_ITEM)) ANCIENT_COLOURFUL_BALL.name.path else COLOURFUL_BALL.name.path
        return Component.translatable("item.${CaracaCustoms.MOD_ID}.$item.${named.key}")
    }

    /**
     * Colourful Ball a ball turns into when painted: the ancient one for ancient balls (Cobblemon's and this mod's
     * `ancient_` balls), the regular one for the rest.
     *
     * @param ball Ball being painted.
     */
    fun colourfulItemFor(ball: PokeBall): PokeBallItem = if (isAncient(ball)) ANCIENT_COLOURFUL_BALL_ITEM else COLOURFUL_BALL_ITEM

    /**
     * Whether a ball is an ancient one, Cobblemon's or this mod's `ancient_` balls.
     *
     * @param ball Ball to check.
     */
    fun isAncient(ball: PokeBall): Boolean = ball.ancient || ball.name.path.startsWith(ANCIENT_PREFIX)

    /**
     * Remembers the paint of a ball about to be thrown, so the thrown ball gets it when it enters the world.
     *
     * @param stack Ball being thrown.
     */
    @JvmStatic
    fun startThrow(stack: ItemStack) {
        throwing.set(stack.get(PAINT))
    }

    /**
     * Puts the paint of a thrown ball on the item it drops (a miss, or a fall into lava), since Cobblemon drops the plain ball.
     * Anything else, or a stack that already has paint, comes back as it is.
     *
     * @param entity Entity dropping the stack.
     * @param stack Stack being dropped.
     * @return The stack to drop.
     */
    @JvmStatic
    fun paintedDrop(entity: Entity, stack: ItemStack): ItemStack {
        if (entity !is EmptyPokeBallEntity || !isColourful(stack) || stack.has(PAINT)) return stack
        val paint = BallPaint.fromAspects(entity.aspects) ?: return stack
        val painted = stack.copy()
        painted.set(PAINT, paint)
        return painted
    }

    /**
     * Forgets the ball that was thrown.
     */
    @JvmStatic
    fun endThrow() {
        throwing.remove()
    }

    /**
     * Told about every Pokémon in a Colourful Ball (regular or ancient) whose ball is read, set by the client to draw that Pokémon's own
     * ball icon on Cobblemon's screens. `null` on dedicated servers.
     */
    var caughtBallReader: ((Pokemon) -> Unit)? = null

    /**
     * Passes a Pokémon whose ball was read to [caughtBallReader] when the ball is one of the Colourful Balls.
     *
     * @param pokemon Pokémon whose ball was read.
     * @param ball Its ball.
     */
    @JvmStatic
    fun onCaughtBallRead(pokemon: Pokemon, ball: PokeBall) {
        if (isColourful(ball)) caughtBallReader?.invoke(pokemon)
    }
}
