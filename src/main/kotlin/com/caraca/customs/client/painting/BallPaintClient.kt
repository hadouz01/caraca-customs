package com.caraca.customs.client.painting

import com.caraca.CaracaCustoms
import com.caraca.customs.client.gui.painting.PokeBallChangerScreen
import com.caraca.customs.client.gui.painting.PokeBallPainterScreen
import com.caraca.customs.client.render.PokeBallChangerRenderer
import com.caraca.customs.network.PokeBallChangerTargetsPayload
import com.caraca.customs.painting.BallPaint
import com.caraca.customs.painting.BallPainting
import com.caraca.customs.painting.HealingMachinePaints
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.render.ModelLayer
import com.cobblemon.mod.common.client.render.ModelTextureSupplier
import com.cobblemon.mod.common.client.render.StaticModelTextureSupplier
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext
import com.cobblemon.mod.common.entity.pokeball.EmptyPokeBallEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokeball.PokeBall
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.asIdentifierDefaultingNamespace
import com.cobblemon.mod.common.util.cobblemonResource
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.resource.ResourceManagerHelper
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.MenuScreens
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.entity.BlockEntity

/**
 * Client side of Poké Ball painting. Both Colourful Balls, regular and ancient, are always drawn from drawn parts, one
 * texture per part and color, never tinted:
 *
 * - its items through [ColourfulBallModels];
 * - its bedrock model (thrown ball, send out) through the layers named `caraca_paint_top`, `_band` and `_bottom`,
 *   whose texture is swapped for the part in the paint's color ([textureOf]). A thrown ball carries its paint in its
 *   aspects; the ball drawn while a Pokémon comes out has none, so the Pokémon's own are used ([beginSendOut]);
 * - the party, PC, summary, trade and item giving icons, which Cobblemon reads by ball name: the aspects of the Pokémon
 *   whose ball was just read are remembered ([onCaughtBallRead], or [rememberShown] where there's no [Pokemon]) and the
 *   icon path asked right after is swapped for its put together icon ([assetPathOf]).
 *
 * The sparkle of a send out is read from the Pokémon coming out when Cobblemon asks for the Colourful Ball's effects
 * ([effectFor]), since those are looked up by the ball's name. Also opens both screens and draws the changer's screen.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object BallPaintClient {

    private const val LAYER_PREFIX = "caraca_paint_"
    private const val SENDING_OUT = 1
    private const val DEFAULT_SPARKLE = "pokeball"
    private const val SENDFLASH = "/sendflash"
    private const val ICON_PATH = "textures/gui/ball/"
    private const val SPRITE_PATH = "textures/item/poke_balls/"

    private const val ANCIENT_LAYER = "ancient_"

    private val EFFECT_PREFIXES = BallPainting.COLOURFUL_BALLS.map { it.name.path.replace("_", "") + "/" }
    private val SEND_OUT_BASE = CaracaCustoms.id("textures/item/poke_balls/models/colourful/details.png")
    private val ANCIENT_SEND_OUT_BASE = CaracaCustoms.id("textures/item/poke_balls/models/colourful_ancient/details.png")

    private var sendOutPaint: BallPaint? = null
    private var sendingOut = false
    private val flashed = HashSet<Int>()
    private var activeSparkle = DEFAULT_SPARKLE
    private var lastAspects: Set<String>? = null
    private val suppliers = HashMap<ResourceLocation, ModelTextureSupplier>()

    /**
     * Registers the models, the tooltip, both screens, the changer's renderer and the changer's list packet.
     */
    fun register() {
        ColourfulBallModels.register()
        BallPainting.caughtBallReader = ::onCaughtBallRead

        ItemTooltipCallback.EVENT.register { stack, _, _, lines ->
            if (!BallPainting.isColourful(stack)) return@register
            val paint = stack.get(BallPainting.PAINT)
            val colors = BallPaintColors.colorsOf(paint)
            ColourfulBallModels.PARTS.forEachIndexed { index, part ->
                lines += Component.translatable("text.caraca_customs.paint.$part", colors[index].displayName()).withStyle(ChatFormatting.GRAY)
            }
            paint?.sparkle?.let { sparkle ->
                val name = PaintSparkles.byId(sparkle)?.name ?: Component.literal(sparkle)
                lines += Component.translatable("text.caraca_customs.paint.sparkle", name).withStyle(ChatFormatting.GRAY)
            }
        }

        MenuScreens.register(BallPainting.PAINTER_MENU, ::PokeBallPainterScreen)
        MenuScreens.register(BallPainting.CHANGER_MENU, ::PokeBallChangerScreen)
        BlockEntityRenderers.register(BallPainting.CHANGER_BLOCK_ENTITY, ::PokeBallChangerRenderer)
        PokeBallChangerRenderer.registerModels()

        ClientPlayNetworking.registerGlobalReceiver(PokeBallChangerTargetsPayload.TYPE) { payload, context ->
            context.client().execute { (Minecraft.getInstance().screen as? PokeBallChangerScreen)?.receive(payload.targets, payload.boxes) }
        }

        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(object : SimpleSynchronousResourceReloadListener {
            override fun getFabricId(): ResourceLocation = CaracaCustoms.id("ball_paint")

            override fun onResourceManagerReload(manager: ResourceManager) {
                BallPaintColors.clear()
                PaintSparkles.clear()
                PaintTextures.clear()
            }
        })
    }

    /**
     * Texture of a bedrock model layer: the part in the paint's color for the Colourful Balls' painted layers (the
     * ancient one's are named `caraca_paint_ancient_<part>`), the layer's own texture for everything else.
     *
     * @param layer Layer being drawn.
     * @param texture Its own texture.
     * @param context Render context of the model, whose aspects carry a thrown ball's paint.
     */
    @JvmStatic
    fun textureOf(layer: ModelLayer, texture: ModelTextureSupplier?, context: RenderContext): ModelTextureSupplier? {
        if (!layer.name.startsWith(LAYER_PREFIX)) return texture
        val name = layer.name.removePrefix(LAYER_PREFIX)
        val ancient = name.startsWith(ANCIENT_LAYER)
        val part = ColourfulBallModels.PARTS.indexOf(name.removePrefix(ANCIENT_LAYER))
        if (part < 0) return texture
        val paint = context.request(RenderContext.ASPECTS)?.let(BallPaint::fromAspects) ?: sendOutPaint.takeIf { sendingOut }
        val id = PaintTextures.part(PaintTextures.Kind.MODEL, part, BallPaintColors.colorsOf(paint)[part], ancient)
        return suppliers.getOrPut(id) { StaticModelTextureSupplier(id) }
    }

    /**
     * Starts drawing a Pokémon's send out, whose ball uses the Pokémon's paint.
     *
     * @param entity Pokémon being sent out.
     */
    @JvmStatic
    fun beginSendOut(entity: PokemonEntity) {
        sendOutPaint = BallPaint.fromAspects(entity.pokemon.aspects)
        sendingOut = true
    }

    /**
     * Texture of the ball a Pokémon comes out of. Cobblemon draws that ball without its layers, so a Colourful Ball,
     * regular or ancient, gets the whole ball put together in the Pokémon's colors instead of its details-only texture.
     *
     * @param texture Texture Cobblemon picked.
     * @return The texture to draw.
     */
    @JvmStatic
    fun sendOutTexture(texture: ResourceLocation): ResourceLocation {
        if (!sendingOut || (texture != SEND_OUT_BASE && texture != ANCIENT_SEND_OUT_BASE)) return texture
        val ancient = texture == ANCIENT_SEND_OUT_BASE
        return PaintTextures.composed(PaintTextures.Kind.MODEL, BallPaintColors.colorsOf(sendOutPaint), ancient) ?: texture
    }

    /**
     * Ends drawing a send out.
     */
    @JvmStatic
    fun endSendOut() {
        sendOutPaint = null
        sendingOut = false
    }

    /**
     * Remembers the Pokémon in a Colourful Ball whose ball was just read on the render thread, for [assetPathOf].
     *
     * @param pokemon Pokémon whose ball was read.
     */
    private fun onCaughtBallRead(pokemon: Pokemon) {
        if (Minecraft.getInstance().isSameThread) lastAspects = pokemon.aspects
    }

    /**
     * Remembers the aspects of a Pokémon in a Colourful Ball shown without a [Pokemon] of its own, like on the screen
     * that picks who gets an item, for [assetPathOf].
     *
     * @param pokeball Ball of the Pokémon, as written in its properties.
     * @param aspects Its aspects.
     */
    @JvmStatic
    fun rememberShown(pokeball: String?, aspects: Set<String>) {
        val ball = pokeball?.asIdentifierDefaultingNamespace() ?: return
        if (BallPainting.COLOURFUL_BALLS.any { it.name == ball }) lastAspects = aspects
    }

    /**
     * Swaps a Colourful Ball's party or PC icon for the one in the colors of the Pokémon whose ball was just read.
     *
     * @param ball Ball whose icon is asked for.
     * @param prefix Folder of the icon.
     * @param original Icon Cobblemon would use.
     * @return The icon to use.
     */
    @JvmStatic
    fun assetPathOf(ball: ResourceLocation, prefix: String, original: ResourceLocation): ResourceLocation {
        if (BallPainting.COLOURFUL_BALLS.none { it.name == ball }) return original
        val aspects = lastAspects ?: return original
        lastAspects = null
        val kind = when (prefix) {
            ICON_PATH -> PaintTextures.Kind.ICON
            SPRITE_PATH -> PaintTextures.Kind.SPRITE
            else -> return original
        }
        return composedOf(kind, ball, aspects) ?: original
    }

    /**
     * Party icon of a Pokémon's ball for mods that build the icon's path by hand instead of asking Cobblemon, like the
     * party strip of Cobblemon Battle Extras. Pokémon in a Colourful Ball get theirs in its colors. The paint is looked for in
     * the Pokémon's aspects, its forced ones and those of the same Pokémon in the client's party, since other mods may
     * hold a copy.
     *
     * @param pokemon Pokémon whose ball is shown.
     * @param original Icon the other mod would use.
     * @return The icon to use.
     */
    @JvmStatic
    fun partyIconOf(pokemon: Pokemon, original: ResourceLocation): ResourceLocation {
        lastAspects = null
        return composedOf(PaintTextures.Kind.ICON, pokemon.caughtBall.name, paintedAspectsOf(pokemon)) ?: original
    }

    /**
     * Ball drawn on a Healing Machine slot: a Colourful Ball gets the paint the machine keeps for that slot.
     *
     * @param machine Block entity of the machine.
     * @param index Party slot of the ball.
     * @param stack Ball item Cobblemon would draw.
     * @return The painted ball, or [stack] when there's no paint.
     */
    @JvmStatic
    fun healingMachineStack(machine: BlockEntity, index: Int, stack: ItemStack): ItemStack {
        if (BallPainting.COLOURFUL_BALLS.none { stack.`is`(it.item()) }) return stack
        val paint = (machine as? HealingMachinePaints)?.`caraca$paintAt`(index) ?: return stack
        return stack.copy().also { it.set(BallPainting.PAINT, paint) }
    }

    private fun paintedAspectsOf(pokemon: Pokemon): Set<String> {
        val own = pokemon.aspects + pokemon.forcedAspects
        if (BallPaint.fromAspects(own) != null) return own
        val inParty = CobblemonClient.storage.party.findByUUID(pokemon.uuid) ?: return own
        return inParty.aspects + inParty.forcedAspects
    }

    private fun composedOf(kind: PaintTextures.Kind, ball: ResourceLocation, aspects: Set<String>): ResourceLocation? {
        if (BallPainting.COLOURFUL_BALLS.none { it.name == ball }) return null
        val ancient = ball == BallPainting.ANCIENT_COLOURFUL_BALL.name
        return PaintTextures.composed(kind, BallPaintColors.colorsOf(BallPaint.fromAspects(aspects)), ancient)
    }

    /**
     * Particle effect to use instead of one of the Colourful Balls', which have none of their own: the sparkle of the
     * Pokémon coming out, or the Poké Ball's. The sparkle is picked when the flash is asked for, the moment the ball
     * opens, and the effects asked right after it (the sparks) use the same one.
     *
     * @param id Effect Cobblemon asked for.
     * @return The effect to use, or `null` to keep [id].
     */
    @JvmStatic
    fun effectFor(id: ResourceLocation): ResourceLocation? {
        val index = EFFECT_PREFIXES.indexOfFirst { id.path.startsWith(it) }
        if (index < 0) return null
        val rest = id.path.removePrefix(EFFECT_PREFIXES[index])
        if (rest.endsWith(SENDFLASH)) activeSparkle = openingSparkle(BallPainting.COLOURFUL_BALLS[index]) ?: DEFAULT_SPARKLE
        return cobblemonResource("$activeSparkle/$rest")
    }

    /**
     * Sparkle of the Colourful Ball opening now: a Pokémon in that ball being sent out that hasn't flashed yet, or else
     * a thrown ball of that kind (one breaking open after a failed catch). Read from their aspects at that moment, since
     * they may not be synced yet when the send out starts.
     *
     * @param ball Colourful Ball whose effect was asked for.
     */
    private fun openingSparkle(ball: PokeBall): String? {
        val entities = Minecraft.getInstance().level?.entitiesForRendering() ?: return null
        val sending = entities.filterIsInstance<PokemonEntity>().filter { it.beamMode == SENDING_OUT && it.pokemon.caughtBall === ball }
        flashed.retainAll(sending.map { it.id }.toSet())
        val pokemon = sending.firstOrNull { it.id !in flashed }
        if (pokemon != null) {
            flashed += pokemon.id
            return BallPaint.fromAspects(pokemon.pokemon.aspects)?.sparkle
        }
        val thrown = entities.filterIsInstance<EmptyPokeBallEntity>().filter { it.pokeBall === ball }.maxByOrNull { it.id }
        return thrown?.let { BallPaint.fromAspects(it.aspects)?.sparkle }
    }
}
