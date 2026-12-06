package com.caraca.customs.config

import com.caraca.customs.constants.TramplingProtection
import com.caraca.customs.util.Names
import net.fabricmc.api.EnvType
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.LoggerFactory

/**
 * Finds mechanics that other installed mods also do, like Radical Cobblemon Trainers' level cap next to the tier level
 * caps, so both don't apply at once. Nothing is turned off on its own: the client asks the player which mod keeps the
 * mechanic ([com.caraca.customs.client.gui.ModConflictScreen]) and [choose] turns off the other one, in this mod's
 * config or in the other mod's own config file ([ModSwitch]). Mods never get disabled, only that one mechanic.
 *
 * A dedicated server can't ask anyone, so there this mod's mechanic is turned off like before, unless the pair is in
 * [ConfigData.modConflictsKept].
 *
 * @author hadouz01
 * @since 1.7.11
 */
object ModConflicts {

    /**
     * Another mod doing one of this mod's mechanics.
     *
     * @property id Mod id.
     * @property switch How to turn its version off, or `null` when it has no option for that.
     */
    class OtherMod(val id: String, val switch: ModSwitch? = null) {

        /**
         * The mod's name, from its metadata.
         */
        val name: String get() = Names.modName(id)

        /**
         * Whether its version of the mechanic is on right now. Mods without a [switch] always are.
         */
        val isOn: Boolean get() = switch?.isOn() ?: true
    }

    /**
     * One of this mod's mechanics and the mods that also do it.
     *
     * @property optionKey Key of the mechanic's option, its name being `option.caraca_customs.<optionKey>`.
     * @property mods Mods doing the same.
     * @property isOn Whether this mod's version is on.
     * @property turnOff Turns this mod's version off.
     */
    class Mechanic(
        val optionKey: String,
        val mods: List<OtherMod>,
        val isOn: (ConfigData) -> Boolean,
        val turnOff: (ConfigData) -> Unit
    )

    /**
     * A mechanic that's on here and in other installed mods, waiting for the player to pick one.
     *
     * @property mechanic This mod's mechanic.
     * @property mods Installed mods that have it on too.
     */
    class Conflict(val mechanic: Mechanic, val mods: List<OtherMod>)

    private val LOGGER = LoggerFactory.getLogger("caraca_customs/mod_conflicts")

    private val UCP_LEVEL_CAP = ModSwitch.Json("ultimate-cobblemon-progression/ucp-common.json", listOf("doLevelCap"))
    private val UCP_SPAWN_CAP = ModSwitch.Json("ultimate-cobblemon-progression/ucp-spawn.json", listOf("doSpeciesBlocking", "doWeightScaling"))
    private val RCT_LEVEL_CAP = ModSwitch.Toml("rctmod-server.toml", "Players", "allowOverLeveling", "true")

    private val TRAMPLING_MODS = listOf(
        "tramplenomore", "nofeathertrample", "mr_no_croptrample", "nocroptrample", "trampleless",
        "safetrample", "securecrops", "disablecroptrampling", "wills-farming-tweaks"
    )

    /**
     * Every mechanic another mod can also do, with those mods.
     */
    val MECHANICS: List<Mechanic> = listOf(
        Mechanic(
            "exp_share_all_enabled",
            listOf(OtherMod("cobblemonexpall"), OtherMod("expall"), OtherMod("playerxp"), OtherMod("capture_xp")),
            { it.expShareAllEnabled }, { it.expShareAllEnabled = false }
        ),
        Mechanic(
            "level_cap_enabled",
            listOf(
                OtherMod("rctmod", RCT_LEVEL_CAP),
                OtherMod("ultimate_cobblemon_progression", UCP_LEVEL_CAP),
                OtherMod("cobblelvlcap"),
                OtherMod("cobbleregions")
            ),
            { it.levelCapEnabled }, { it.levelCapEnabled = false }
        ),
        Mechanic(
            "spawn_cap_enabled", listOf(OtherMod("ultimate_cobblemon_progression", UCP_SPAWN_CAP)),
            { it.spawnCapEnabled }, { it.spawnCapEnabled = false }
        ),
        Mechanic(
            "trampling_protection", TRAMPLING_MODS.map(::OtherMod),
            { it.tramplingProtection != TramplingProtection.NEVER }, { it.tramplingProtection = TramplingProtection.NEVER }
        )
    )

    /**
     * Conflicts found on startup that the player hasn't answered yet.
     */
    var pending: List<Conflict> = emptyList()
        private set

    /**
     * Looks for conflicts after the config loads. On a dedicated server they're settled right away by turning this
     * mod's mechanics off; on a client they wait for the conflict window.
     */
    fun apply() {
        pending = find()
        if (pending.isEmpty() || FabricLoader.getInstance().environmentType != EnvType.SERVER) return
        pending.forEach { conflict ->
            conflict.mechanic.turnOff(DynamicConfig.data)
            LOGGER.warn(
                "Turned off {} because these mods do the same: {}. To keep both, add \"{}/<mod id>\" to modConflictsKept.",
                conflict.mechanic.optionKey, conflict.mods.joinToString { it.name }, conflict.mechanic.optionKey
            )
        }
        DynamicConfig.save()
        pending = emptyList()
    }

    /**
     * Mechanics on in this mod and in at least one installed mod, leaving out the pairs the player chose to keep.
     */
    fun find(): List<Conflict> {
        val data = DynamicConfig.data
        return MECHANICS.filter { it.isOn(data) }.mapNotNull { mechanic ->
            val mods = mechanic.mods.filter { mod ->
                FabricLoader.getInstance().isModLoaded(mod.id) && keptKey(mechanic, mod) !in data.modConflictsKept && mod.isOn
            }
            mods.takeIf { it.isNotEmpty() }?.let { Conflict(mechanic, it) }
        }
    }

    /**
     * Settles a conflict with the player's pick. Keeping this mod's turns off every other mod's version that has an
     * option for it, and remembers the ones that don't, so they're not asked about again. Keeping another mod's turns
     * this mod's off. Saves the config.
     *
     * @param conflict Conflict being answered.
     * @param kept Mod whose version stays on, or `null` for this mod.
     * @return Mods whose config files were changed, which may only read them after a restart.
     */
    fun choose(conflict: Conflict, kept: OtherMod?): List<OtherMod> {
        val data = DynamicConfig.data
        val changed = mutableListOf<OtherMod>()
        if (kept == null) {
            conflict.mods.forEach { mod ->
                val switch = mod.switch
                if (switch != null && runCatching { switch.turnOff() }.onFailure { LOGGER.error("Couldn't change {}'s config", mod.id, it) }.isSuccess) {
                    changed += mod
                } else {
                    data.modConflictsKept.add(keptKey(conflict.mechanic, mod))
                }
            }
        } else {
            conflict.mechanic.turnOff(data)
        }
        DynamicConfig.save()
        pending = pending - conflict
        return changed
    }

    /**
     * Forgets the conflicts for this session, so the window doesn't come back until the next startup.
     */
    fun postpone() {
        pending = emptyList()
    }

    private fun keptKey(mechanic: Mechanic, mod: OtherMod): String = "${mechanic.optionKey}/${mod.id}"
}
