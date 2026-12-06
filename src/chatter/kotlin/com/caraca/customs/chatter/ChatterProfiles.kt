package com.caraca.customs.chatter

import com.caraca.CaracaCustoms
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * How each trainer wants their Pokémon to talk to them: the gender used for them, the name Pokémon call them by and a
 * nickname for the close ones. Picked in the Caracatron's side panel and sent by the client when joining and on every
 * change; players who never picked get the neutral gender, their player name ([nameOf]) and a nickname cut from it
 * ([nicknameOf]). The client also says whether it shows clouds, so Pokémon only talk about a cloudless sky when the trainer really sees one ([cloudsOf]).
 *
 * @author hadouz01
 * @since 1.8.0
 */
object ChatterProfiles {

    /**
     * Genders a trainer can pick.
     */
    val GENDERS = listOf(MASCULINE, FEMININE, NEUTRAL)

    const val MASCULINE = "masculine"
    const val FEMININE = "feminine"
    const val NEUTRAL = "neutral"

    private const val MAX_NAME = 24
    private const val VOWELS = "aeiouy"

    /**
     * A trainer's choices.
     *
     * @property gender One of [GENDERS].
     * @property name Name they picked, empty to use [nameOf].
     * @property nickname Nickname they picked, empty to use [nicknameOf].
     * @property clouds Whether their game shows clouds.
     */
    data class Profile(val gender: String, val name: String, val nickname: String, val clouds: Boolean)

    private val profiles = HashMap<UUID, Profile>()

    /**
     * Keeps a trainer's choices, cleaned up.
     *
     * @param player Trainer.
     * @param gender Gender picked.
     * @param name Name picked.
     * @param nickname Nickname picked.
     * @param clouds Whether their game shows clouds.
     */
    fun update(player: ServerPlayer, gender: String, name: String, nickname: String, clouds: Boolean) {
        val picked = gender.takeIf { it in GENDERS } ?: NEUTRAL
        profiles[player.uuid] = Profile(picked, name.trim().take(MAX_NAME), nickname.trim().take(MAX_NAME), clouds)
    }

    /**
     * Forgets a trainer who left.
     *
     * @param player Trainer.
     */
    fun forget(player: ServerPlayer) {
        profiles -= player.uuid
    }

    /**
     * Gender used for a trainer.
     *
     * @param player Trainer.
     */
    fun genderOf(player: ServerPlayer): String = profiles[player.uuid]?.gender ?: NEUTRAL

    /**
     * Whether a trainer's game shows clouds, `true` until their client says otherwise.
     *
     * @param player Trainer.
     */
    fun cloudsOf(player: ServerPlayer): Boolean = profiles[player.uuid]?.clouds ?: true

    /**
     * Name Pokémon that aren't close to the trainer yet use: the one picked, or their player name.
     *
     * @param player Trainer.
     */
    fun nameOf(player: ServerPlayer): String =
        profiles[player.uuid]?.name?.takeIf { it.isNotBlank() } ?: player.gameProfile.name

    /**
     * Nickname close Pokémon use: the one picked, or the start of the trainer's name up to its first vowels, like
     * "Thay" for Thayvenusx.
     *
     * @param player Trainer.
     */
    fun nicknameOf(player: ServerPlayer): String {
        profiles[player.uuid]?.nickname?.takeIf { it.isNotBlank() }?.let { return it }
        return shorten(player.gameProfile.name)
    }

    /**
     * Start of a name up to the end of its first group of vowels, at least 3 letters.
     *
     * @param name Name to shorten.
     */
    fun shorten(name: String): String {
        val letters = name.takeWhile { it.isLetter() }.ifEmpty { return name }
        val firstVowel = letters.indexOfFirst { it.lowercaseChar() in VOWELS }
        if (firstVowel < 0) return letters.take(4)
        var end = firstVowel
        while (end < letters.length && letters[end].lowercaseChar() in VOWELS) end++
        return letters.take(end.coerceAtLeast(3).coerceAtMost(letters.length))
    }
}

/**
 * Client → server packet with the trainer's chatter choices.
 *
 * @property gender Gender picked ([ChatterProfiles.GENDERS]).
 * @property name Name picked, empty for the player name.
 * @property nickname Nickname picked, empty for the default.
 * @property clouds Whether the game shows clouds (the Clouds video setting isn't off).
 *
 * @author hadouz01
 * @since 1.8.0
 */
data class ChatterProfilePayload(val gender: String, val name: String, val nickname: String, val clouds: Boolean) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<ChatterProfilePayload> = TYPE

    companion object {
        private const val MAX_LENGTH = 64

        /**
         * Network id of this packet.
         */
        val ID: ResourceLocation = CaracaCustoms.id("chatter_profile")

        /**
         * Payload type used by Fabric to route the packet.
         */
        val TYPE: CustomPacketPayload.Type<ChatterProfilePayload> = CustomPacketPayload.Type(ID)

        /**
         * Codec carrying the gender, name, nickname and clouds.
         */
        val CODEC: StreamCodec<RegistryFriendlyByteBuf, ChatterProfilePayload> = StreamCodec.ofMember(
            { payload, buf ->
                buf.writeUtf(payload.gender, MAX_LENGTH)
                buf.writeUtf(payload.name, MAX_LENGTH)
                buf.writeUtf(payload.nickname, MAX_LENGTH)
                buf.writeBoolean(payload.clouds)
            },
            { buf -> ChatterProfilePayload(buf.readUtf(MAX_LENGTH), buf.readUtf(MAX_LENGTH), buf.readUtf(MAX_LENGTH), buf.readBoolean()) }
        )
    }
}
