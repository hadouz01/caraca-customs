package com.caraca.customs.radar

import com.caraca.customs.network.RadarClearPayload
import com.caraca.customs.network.RadarSyncPayload
import com.caraca.customs.network.RadarTogglePayload
import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.MinecraftServer
import net.minecraft.world.phys.AABB
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * The Caracatron's radar: a player tracks up to [MAX_TRACKED] species from the Progression page. When a wild Pokémon of one
 * of them is inside the 5 × 5 chunks around the player, the player gets a message with its direction and altitude and a
 * beam rises from the Pokémon until they battle it or throw a Poké Ball at it, which ends the radar of that species.
 * If the Pokémon is gone before that (it despawned or left the loaded chunks), the radar goes back to searching.
 *
 * Clicking a tracked species again makes its radar infinite: it never ends, and every wild Pokémon of the species around
 * the player gets a beam, even after a capture. Only a third click stops it.
 *
 * Kept in memory only, so a server restart clears it.
 *
 * @author hadouz01
 * @since 1.10.11
 */
object Radar {

    /**
     * Species a player can track at once.
     */
    const val MAX_TRACKED = 3

    private const val CHECK_TICKS = 10
    private const val CHUNK_RADIUS = 2
    private const val CHUNK_SIZE = 16
    private const val SECTORS = 8
    private const val SECTOR_DEGREES = 360.0 / SECTORS

    private val DIRECTIONS = listOf("north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest")

    private val COLORS = listOf(0xFF5555, 0x55FF55, 0xFF55FF)

    private val tracking = HashMap<UUID, LinkedHashSet<ResourceLocation>>()
    private val infinite = HashMap<UUID, LinkedHashSet<ResourceLocation>>()
    private val found = HashMap<UUID, MutableMap<ResourceLocation, UUID>>()
    private val announced = HashMap<UUID, MutableMap<ResourceLocation, MutableSet<UUID>>>()
    private val colors = HashMap<UUID, MutableMap<ResourceLocation, Int>>()

    /**
     * Binds the toggle packet, the search every half second, the Poké Ball hit that ends a radar and the join sync.
     */
    fun register() {
        ServerPlayNetworking.registerGlobalReceiver(RadarTogglePayload.TYPE) { payload, context ->
            context.server().execute { toggle(context.player(), payload.species) }
        }
        ServerPlayNetworking.registerGlobalReceiver(RadarClearPayload.TYPE) { _, context ->
            context.server().execute { clear(context.player()) }
        }
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ -> sync(handler.player) }
        ServerTickEvents.END_SERVER_TICK.register { server ->
            if (server.tickCount % CHECK_TICKS == 0) search(server)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            tracking.clear()
            infinite.clear()
            found.clear()
            announced.clear()
            colors.clear()
        }
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.LOWEST) { event ->
            val player = event.pokeBall.owner as? ServerPlayer ?: return@subscribe
            val species = event.pokemon.pokemon.species.resourceIdentifier
            if (found[player.uuid]?.get(species) == event.pokemon.uuid) stopTracking(player, species)
        }
    }

    private fun toggle(player: ServerPlayer, species: ResourceLocation) {
        val tracked = tracking.getOrPut(player.uuid) { LinkedHashSet() }
        if (species in tracked) {
            val endless = infinite.getOrPut(player.uuid) { LinkedHashSet() }
            if (endless.add(species)) {
                found[player.uuid]?.remove(species)
            } else {
                tracked.remove(species)
                endless.remove(species)
                announced[player.uuid]?.remove(species)
            }
        } else if (tracked.size >= MAX_TRACKED) {
            player.displayClientMessage(Component.translatable("text.caraca_customs.radar.limit", MAX_TRACKED), true)
            return
        } else {
            tracked.add(species)
        }
        sync(player)
    }

    private fun clear(player: ServerPlayer) {
        tracking[player.uuid]?.clear()
        infinite[player.uuid]?.clear()
        found[player.uuid]?.clear()
        announced[player.uuid]?.clear()
        colors[player.uuid]?.clear()
        sync(player)
    }

    private fun stopTracking(player: ServerPlayer, species: ResourceLocation) {
        tracking[player.uuid]?.remove(species)
        infinite[player.uuid]?.remove(species)
        found[player.uuid]?.remove(species)
        announced[player.uuid]?.remove(species)
        sync(player)
    }

    /**
     * Color of a tracked species, the same for its beam and its name in the chat. The first free color of [COLORS] is
     * given when the species starts being tracked, so the other two keep theirs when one stops.
     */
    private fun colorOf(player: ServerPlayer, species: ResourceLocation): Int {
        val own = colors.getOrPut(player.uuid) { HashMap() }
        own.keys.retainAll(tracking[player.uuid].orEmpty())
        return own.getOrPut(species) { COLORS.firstOrNull { it !in own.values } ?: COLORS.first() }
    }

    private fun search(server: MinecraftServer) {
        for (player in server.playerList.players) {
            val tracked = tracking[player.uuid]?.takeIf { it.isNotEmpty() } ?: continue
            val locked = found.getOrPut(player.uuid) { HashMap() }
            val endless = infinite[player.uuid].orEmpty()
            var changed = false

            val wild = wildPokemonAround(player)
            for (species in tracked.toList()) {
                if (species in endless) {
                    changed = announceNew(player, species, wild) || changed
                    continue
                }
                val lockedId = locked[species]
                if (lockedId != null) {
                    val entity = wild.firstOrNull { it.uuid == lockedId }
                    val battling = (player.serverLevel().getEntity(lockedId) as? PokemonEntity)?.isBattling == true
                    if (battling) {
                        tracked.remove(species)
                        locked.remove(species)
                        changed = true
                    } else if (entity == null) {
                        locked.remove(species)
                        changed = true
                    }
                    continue
                }

                val target = wild.filter { it.pokemon.species.resourceIdentifier == species && !it.isBattling }
                    .minByOrNull { it.distanceToSqr(player) } ?: continue
                locked[species] = target.uuid
                announce(player, target)
                changed = true
            }

            if (changed || locked.isNotEmpty() || endless.isNotEmpty()) sync(player, wild)
        }
    }

    /**
     * Announces the Pokémon of an infinite radar that weren't there on the last check. One that leaves and comes back is
     * announced again.
     *
     * @return Whether the set of Pokémon changed.
     */
    private fun announceNew(player: ServerPlayer, species: ResourceLocation, wild: List<PokemonEntity>): Boolean {
        val targets = wild.filter { it.pokemon.species.resourceIdentifier == species && !it.isBattling }
        val before = announced.getOrPut(player.uuid) { HashMap() }.getOrPut(species) { HashSet() }
        val now = targets.mapTo(HashSet()) { it.uuid }
        targets.filter { it.uuid !in before }.forEach { announce(player, it) }
        val changed = now != before
        before.clear()
        before.addAll(now)
        return changed
    }

    private fun wildPokemonAround(player: ServerPlayer): List<PokemonEntity> {
        val level = player.serverLevel()
        val minX = (floor(player.x / CHUNK_SIZE).toInt() - CHUNK_RADIUS) * CHUNK_SIZE.toDouble()
        val minZ = (floor(player.z / CHUNK_SIZE).toInt() - CHUNK_RADIUS) * CHUNK_SIZE.toDouble()
        val side = (CHUNK_RADIUS * 2 + 1) * CHUNK_SIZE.toDouble()
        val box = AABB(minX, level.minBuildHeight.toDouble(), minZ, minX + side, level.maxBuildHeight.toDouble(), minZ + side)
        return level.getEntitiesOfClass(PokemonEntity::class.java, box) { entity ->
            entity.pokemon.isWild() && entity.ownerUUID == null && !entity.pokemon.isNPCOwned() && entity.isAlive
        }
    }

    private fun announce(player: ServerPlayer, target: PokemonEntity) {
        val dx = target.x - player.x
        val dz = target.z - player.z
        val degrees = (Math.toDegrees(atan2(dx, -dz)) + 360.0) % 360.0
        val sector = ((degrees + SECTOR_DEGREES / 2) / SECTOR_DEGREES).toInt() % SECTORS
        val name = target.pokemon.species.translatedName.copy()
            .withStyle(Style.EMPTY.withColor(colorOf(player, target.pokemon.species.resourceIdentifier)))
        val radar = Component.translatable("text.caraca_customs.radar.tag").withStyle(ChatFormatting.AQUA)
        val direction = Component.translatable("text.caraca_customs.radar.${DIRECTIONS[sector]}")
        val altitude = target.y.roundToInt()
        player.sendSystemMessage(
            Component.translatable("text.caraca_customs.radar.seen", radar, name, direction, altitude).withStyle(ChatFormatting.BOLD)
        )
    }

    private fun sync(player: ServerPlayer, wild: List<PokemonEntity>? = null) {
        if (!ServerPlayNetworking.canSend(player, RadarSyncPayload.TYPE)) return
        val locked = found[player.uuid].orEmpty()
        val endless = infinite[player.uuid].orEmpty()
        val around = if (locked.isEmpty() && endless.isEmpty()) emptyList() else wild ?: wildPokemonAround(player)
        val beams = locked.mapNotNull { (species, id) ->
            val entity = around.firstOrNull { it.uuid == id } ?: return@mapNotNull null
            RadarSyncPayload.Beam(entity.position(), colorOf(player, species))
        } + around.filter { it.pokemon.species.resourceIdentifier in endless && !it.isBattling }.map {
            RadarSyncPayload.Beam(it.position(), colorOf(player, it.pokemon.species.resourceIdentifier))
        }
        ServerPlayNetworking.send(
            player, RadarSyncPayload(tracking[player.uuid].orEmpty().toList(), endless.toList(), beams)
        )
    }
}
