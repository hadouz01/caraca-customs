package com.caraca.customs.painting

import com.caraca.customs.network.PokeBallChangerTargetsPayload
import com.cobblemon.mod.common.api.storage.pc.POKEMON_PER_BOX
import com.cobblemon.mod.common.item.PokeBallItem
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import com.cobblemon.mod.common.util.pc
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import java.util.UUID

/**
 * Server side of the Poké Ball Changer: lists the player's Pokémon for the screen and moves one into a new ball. A
 * Colourful Ball's paint goes with it as an aspect ([BallPaint.aspect]), so the ball keeps its colors and sparkle when
 * the Pokémon is sent out; any other ball takes the old paint away.
 *
 * @author hadouz01
 * @since 1.9.0
 */
object PokeBallChanger {

    private const val PARTY_BOX = -1

    /**
     * Sends the player the Pokémon they can change, party first, then the PC.
     *
     * @param player Player using the changer.
     */
    fun sendTargets(player: ServerPlayer) {
        if (!ServerPlayNetworking.canSend(player, PokeBallChangerTargetsPayload.TYPE)) return
        val targets = ArrayList<PokeBallChangerTargetsPayload.Target>()
        val party = player.party()
        for (slot in 0 until party.size()) party.get(slot)?.let { targets += targetOf(it, PARTY_BOX, slot) }
        val pc = player.pc()
        pc.boxes.forEachIndexed { box, pcBox ->
            for (slot in 0 until POKEMON_PER_BOX) pcBox[slot]?.let { targets += targetOf(it, box, slot) }
        }
        ServerPlayNetworking.send(player, PokeBallChangerTargetsPayload(targets, pc.boxes.size))
    }

    /**
     * Moves one of the player's Pokémon into the ball of the open changer, taking that ball.
     *
     * @param player Player using the changer.
     * @param id Id of the Pokémon.
     */
    fun apply(player: ServerPlayer, id: UUID) {
        val menu = player.containerMenu as? PokeBallChangerMenu ?: return
        val pokemon = find(player, id) ?: return
        if (menu.ball.item !is PokeBallItem) return
        val ball = menu.takeBall()
        val pokeBall = (ball.item as? PokeBallItem)?.pokeBall ?: return

        pokemon.caughtBall = pokeBall
        val paint = ball.get(BallPainting.PAINT)
        val aspects = pokemon.forcedAspects.filterNot { it.startsWith(BallPaint.ASPECT_PREFIX) }.toMutableSet()
        if (paint != null) aspects += paint.aspect()
        pokemon.forcedAspects = aspects

        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f)
        sendTargets(player)
    }

    private fun find(player: ServerPlayer, id: UUID): Pokemon? = player.party()[id] ?: player.pc()[id]

    private fun targetOf(pokemon: Pokemon, box: Int, slot: Int) = PokeBallChangerTargetsPayload.Target(
        pokemon.uuid,
        pokemon.getDisplayName(),
        pokemon.species.resourceIdentifier,
        pokemon.aspects,
        pokemon.level,
        pokemon.caughtBall.name,
        pokemon.gender.name.lowercase(),
        box,
        slot
    )
}
