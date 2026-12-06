package com.caraca.customs.stored

import com.caraca.CaracaCustoms
import com.caraca.customs.config.Feature
import com.caraca.customs.network.StoredPokemonSendPayload
import com.caraca.customs.painting.BallPaint
import com.caraca.customs.painting.BallPainting
import com.cobblemon.mod.common.CobblemonSounds
import com.cobblemon.mod.common.api.storage.pc.PCPosition
import com.cobblemon.mod.common.api.storage.pc.link.PCLinkManager
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.evolution.variants.TradeEvolution
import com.cobblemon.mod.common.util.isInBattle
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.pc
import com.cobblemon.mod.common.util.server
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.core.Registry
import net.minecraft.core.RegistryAccess
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundSource
import net.minecraft.util.Unit
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import org.slf4j.LoggerFactory
import java.util.UUID

/**
 * Pokémon carried as items. The PC's "Send to Inventory" button puts a Pokémon in its own Poké Ball, as an item holding
 * the whole Pokémon ([STORED]). Crouching and using that ball sends the Pokémon to the party, or to the PC when the
 * party is full, and counts as a trade: trade evolutions that need no partner happen, held item included. A Pokémon
 * going into its ball keeps at most 125 friendship.
 *
 * A ball holding a Pokémon is never thrown, never used in recipes or in the painter and changer, and its dropped item
 * never despawns or burns.
 *
 * @author hadouz01
 * @since 1.10.5
 */
object StoredPokemonBalls {

    private const val MESSAGE_PREFIX = "text.caraca_customs.stored_pokemon."
    private const val NAME_CACHE_SIZE = 16
    private const val MAX_FRIENDSHIP = 125
    private val LOGGER = LoggerFactory.getLogger("caraca_customs/stored_pokemon")
    private val names = ArrayDeque<Pair<CompoundTag, Component>>()

    /**
     * Registries the client reads Pokémon names with, set by the client entrypoint. Servers use their own.
     */
    @JvmField
    var clientRegistries: () -> RegistryAccess? = { null }

    /**
     * The Pokémon a ball item holds.
     */
    val STORED: DataComponentType<StoredPokemon> = DataComponentType.builder<StoredPokemon>()
        .persistent(StoredPokemon.CODEC)
        .networkSynchronized(StoredPokemon.STREAM_CODEC)
        .build()

    /**
     * Registers the component, the PC button's packet, the ball's use and the protection of dropped balls.
     */
    fun register() {
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CaracaCustoms.id("stored_pokemon"), STORED)

        ServerPlayNetworking.registerGlobalReceiver(StoredPokemonSendPayload.TYPE) { payload, context ->
            context.server().execute { send(context.player(), payload) }
        }

        UseItemCallback.EVENT.register { player, level, hand ->
            val stack = player.getItemInHand(hand)
            if (!holdsPokemon(stack)) return@register InteractionResultHolder.pass(stack)
            if (player !is ServerPlayer) return@register InteractionResultHolder.success(stack)
            if (!player.isShiftKeyDown) {
                player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "crouch"), true)
                return@register InteractionResultHolder.fail(stack)
            }
            if (release(player, stack)) InteractionResultHolder.success(stack) else InteractionResultHolder.fail(stack)
        }

        ServerEntityEvents.ENTITY_LOAD.register { entity, _ ->
            if (entity is ItemEntity && holdsPokemon(entity.item)) {
                entity.setUnlimitedLifetime()
                entity.isInvulnerable = true
            }
        }
    }

    /**
     * Whether a stack is a ball holding a Pokémon.
     *
     * @param stack Stack to check.
     */
    @JvmStatic
    fun holdsPokemon(stack: ItemStack?): Boolean = stack != null && !stack.isEmpty && stack.has(STORED)

    /**
     * Name of a ball holding a Pokémon, like "Poké Ball (Bulbasaur)", with the Pokémon's part in aqua. Other
     * stacks keep [name].
     *
     * @param stack Stack named.
     * @param name Name the ball would have.
     */
    @JvmStatic
    fun nameOf(stack: ItemStack, name: Component): Component {
        val tag = stack.get(STORED)?.pokemon ?: return name
        val pokemon = pokemonNameOf(tag) ?: return name
        val suffix = Component.literal(" (").append(pokemon).append(")").withStyle(ChatFormatting.AQUA)
        return Component.empty().append(name).append(suffix)
    }

    private fun pokemonNameOf(tag: CompoundTag): Component? = synchronized(names) {
        names.firstOrNull { it.first === tag }?.let { return it.second }
        val registries = clientRegistries() ?: server()?.registryAccess() ?: return null
        val name = runCatching { Pokemon.loadFromNBT(registries, tag).getDisplayName() }.getOrNull() ?: return null
        names.addFirst(tag to name)
        if (names.size > NAME_CACHE_SIZE) names.removeLast()
        name
    }

    /**
     * Puts a Pokémon from the player's party or PC in its ball, in the inventory. Needs the PC open, no battle, a free
     * inventory slot, and the Pokémon out of any pasture; the party never gets empty.
     *
     * @param player Player at the PC.
     * @param payload Pokémon picked and where it is.
     */
    private fun send(player: ServerPlayer, payload: StoredPokemonSendPayload) {
        if (!Feature.POKEMON_TO_INVENTORY.isEnabled) return
        val pc = PCLinkManager.getPC(player) ?: return
        val party = player.party()
        val inParty = payload.box == StoredPokemonSendPayload.PARTY_BOX
        val pokemon = (if (inParty) party.get(payload.slot) else pc[PCPosition(payload.box, payload.slot)]) ?: return
        if (pokemon.uuid != payload.pokemon) return

        val refusal = when {
            player.isInBattle() -> "in_battle"
            pokemon.tetheringId != null -> "pastured"
            inParty && party.occupied() <= 1 -> "last"
            player.inventory.freeSlot == -1 -> "full"
            else -> null
        }
        if (refusal != null) {
            player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + refusal), true)
            return
        }

        if (pokemon.entity != null) pokemon.recall()
        val removed = if (inParty) party.remove(pokemon) else pc.remove(pokemon)
        if (!removed) return

        if (pokemon.friendship > MAX_FRIENDSHIP) pokemon.setFriendship(MAX_FRIENDSHIP)
        player.inventory.add(ballOf(pokemon, player))
        player.level().playSound(null, player.blockPosition(), CobblemonSounds.PC_DROP, SoundSource.PLAYERS, 1.0f, 1.0f)
        player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "sent", pokemon.getDisplayName()), true)
    }

    /**
     * Lets the Pokémon of a ball out into the player's party, or PC when the party is full, and takes the ball. In
     * someone else's hands its friendship goes back to what it had with them, or to its species' base, like a trade.
     *
     * @param player Player opening the ball.
     * @param stack The ball.
     * @return Whether the Pokémon came out.
     */
    private fun release(player: ServerPlayer, stack: ItemStack): Boolean {
        val stored = stack.get(STORED) ?: return false
        val pokemon = try {
            Pokemon.loadFromNBT(player.registryAccess(), stored.pokemon)
        } catch (exception: Exception) {
            LOGGER.error("Couldn't read the Pokémon held by {}'s ball", player.name.string, exception)
            player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "broken"), true)
            return false
        }

        val party = player.party()
        if (party[pokemon.uuid] != null || player.pc()[pokemon.uuid] != null) pokemon.uuid = UUID.randomUUID()
        if (stored.sender != player.uuid) {
            pokemon.cacheFriendship(stored.sender)
            if (!pokemon.restoreFriendship(player.uuid)) pokemon.setFriendship(pokemon.form.baseFriendship)
        }
        if (!party.add(pokemon)) return false

        stack.shrink(1)
        player.level().playSound(null, player.blockPosition(), CobblemonSounds.POKE_BALL_SEND_OUT, SoundSource.PLAYERS, 0.6f, 1.0f)
        player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "released", pokemon.getDisplayName()), true)
        evolveByTrade(pokemon)
        return true
    }

    /**
     * Runs the Pokémon's trade evolutions like Cobblemon's Link Cable: the first one whose requirements pass, held item
     * included. Those asking for a trade partner (Karrablast and Shelmet) are left out, there's none.
     *
     * @param pokemon Pokémon just let out.
     */
    private fun evolveByTrade(pokemon: Pokemon) {
        pokemon.lockedEvolutions.filterIsInstance<TradeEvolution>()
            .filter { it.requiredContext.originalString.isEmpty() }
            .firstOrNull { it.test(pokemon) && it.evolve(pokemon) }
    }

    /**
     * Makes the ball item of a Pokémon: its own ball (with its paint, for Colourful Balls) holding it, one per stack and
     * safe from fire and lava.
     *
     * @param pokemon Pokémon going in.
     * @param player Player sending it.
     */
    private fun ballOf(pokemon: Pokemon, player: ServerPlayer): ItemStack {
        val stack = pokemon.caughtBall.stack()
        if (BallPainting.isColourful(pokemon.caughtBall)) {
            BallPaint.fromAspects(pokemon.forcedAspects)?.let { stack.set(BallPainting.PAINT, it) }
        }
        stack.set(STORED, StoredPokemon(pokemon.saveToNBT(player.registryAccess()), player.uuid))
        stack.set(DataComponents.MAX_STACK_SIZE, 1)
        stack.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE)
        return stack
    }
}
