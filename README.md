# Caraca Customs

**English** | [Português (Brasil)](README.pt-BR.md)

A Fabric add-on for **Cobblemon** 1.8.4 on Minecraft 1.21.1. It works in singleplayer and on dedicated servers, and every mechanic can be turned on or off and tuned in-game (Mod Menu) or through a single JSON file.

Full explanations of every mechanic live in the [Wiki](https://github.com/hadouz01/caraca-customs/wiki).

## What it adds

- **[Poké Balls](https://github.com/hadouz01/caraca-customs/wiki/Poke-Balls):** 58 type-based balls in Regular, Ultra, Ancient and Ancient Ultra versions, plus the Caraca Ball, with color mixing recipes, configurable materials and loot across the world. Paint your own Colourful Balls and move any Pokémon into another ball.
- **[Berries](https://github.com/hadouz01/caraca-customs/wiki/Berries):** yield and growth time per berry, Fortune hoes, mulch that runs out after 4 harvests and more Apricorns per harvest.
- **[Player tiers](https://github.com/hadouz01/caraca-customs/wiki/Player-Tiers):** the more species you catch, the higher your tier, which raises your Pokémon's level cap, unlocks stronger spawns and sets the level of wild Pokémon. Tiers can be shared between players.
- **[Exp. Share All](https://github.com/hadouz01/caraca-customs/wiki/Exp-Share-All):** the whole party earns battle experience, multiplied or shared.
- **[Caracatron 3000](https://github.com/hadouz01/caraca-customs/wiki/Caracatron-3000):** a handheld device showing your tier, which Pokémon you can find and where, how they evolve, how to attract them, what they drop and where every block and item comes from. It also scans Pokémon faster than a Pokédex.
- **[Following Pokémon](https://github.com/hadouz01/caraca-customs/wiki/Following-Pokemon):** sent out Pokémon follow at a distance based on their size and keep up with you.
- **[Pokémon endurance](https://github.com/hadouz01/caraca-customs/wiki/Pokemon-Endurance):** Pokémon stop at 1 HP instead of fainting from monsters and the world, and can hide in their ball when weakened.
- **[Portable Pasture](https://github.com/hadouz01/caraca-customs/wiki/Portable-Pasture):** a pasture that keeps its Pokémon inside the block, with a two-chest compartment for Pasture Loot drops and Cobbreeding eggs.
- **[Pokémon in the Inventory](https://github.com/hadouz01/caraca-customs/wiki/Pokemon-in-the-Inventory):** send a Pokémon from the PC to your inventory in its own ball, and crouch and use it to let it out anywhere. It counts as a trade, so trade evolutions happen.
- **[Evolution stone armor](https://github.com/hadouz01/caraca-customs/wiki/Evolution-Stone-Armor):** seven netherite armor sets with the powers of Fire, Leaf, Water, Moon, Ice, Dusk and Dawn Stones.
- **[Upgraded furnaces](https://github.com/hadouz01/caraca-customs/wiki/Upgraded-Furnaces):** Copper, Iron, Gold, Diamond and Nethermond Furnaces, up to 8× faster, and upgraders that turn a placed furnace into the next tier.
- **[Carpet Pressure Plates](https://github.com/hadouz01/caraca-customs/wiki/Carpet-Pressure-Plates):** carpets in all 16 colors that work as pressure plates only players can press.
- **[Mob griefing](https://github.com/hadouz01/caraca-customs/wiki/Configuration):** turn off Creeper, Enderman and Ghast griefing one by one, without touching the `mobGriefing` rule.
- **[Configuration](https://github.com/hadouz01/caraca-customs/wiki/Configuration):** everything synced from the server and reloadable with `/caraca reload`.

Translated into **English** and **Brazilian Portuguese**, also used for **European Portuguese**.

## Requirements

| | Version |
|---|---|
| Minecraft | 1.21.1 |
| Fabric Loader | 0.19.3+ |
| Fabric API | any |
| Fabric Language Kotlin | any |
| Cobblemon | 1.8.4+ |
| Catch Rate Display | 2.12.3+ (optional) |
| Mod Menu + Cloth Config | optional, for the in-game config screen |

## Building

You need a **JDK 21** (Cobblemon 1.8.4 requires exactly Java 21). Then run:

```sh
./gradlew build
```

The jar is written to `build/libs/caraca_customs.jar` (and a copy with the version in its name). Cobblemon and Catch Rate Display are downloaded from the Modrinth Maven, so the first build needs internet.

To run the game in development, use `./gradlew runClient` or `./gradlew runServer`.

<details>
<summary><b>If the build fails</b></summary>

- **"Unsupported Java" or "No matching toolchains found":** Gradle is running on another Java version. Point `JAVA_HOME` to a JDK 21 before building:
  ```sh
  # Linux / macOS / Git Bash
  export JAVA_HOME="/path/to/jdk-21"
  # Windows PowerShell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
  ```
- **On Windows `cmd` or PowerShell:** use `gradlew.bat build` (or `.\gradlew build`) instead of `./gradlew build`.
- **"Failed to compute checksum" or "Could not resolve maven.modrinth:...":** the dependencies couldn't be downloaded. Check your connection and run `./gradlew build --refresh-dependencies`.
- **"Failed to setup Minecraft" after an interrupted build:** Loom's cache may be broken. Stop Gradle with `./gradlew --stop`, delete `~/.gradle/caches/fabric-loom` and build again.
- **Strange errors after switching branches or versions:** `./gradlew clean build`.
- **`runClient` hangs while loading Cobblemon:** Showdown didn't start, usually because the Gradle run used another Java version. Build and run with JDK 21.

</details>

## License

Licensed under **CC0 1.0 Universal**. See [LICENSE](LICENSE).

The Caracatron 3000 item models and textures (`assets/caraca_customs/models/item/caracatron_3000_model*.json` and `assets/caraca_customs/textures/item/caracatrons/`) are adapted from [Cobblemon](https://gitlab.com/cable-mc/cobblemon)'s Pokédex, and the small caught icon of the Caracatron's slots (`caught_seen_icon_slot_small.png`) follows the shape of Cobblemon's small caught icon, and the Evolution Tree tab icon (`icons/evolution_icon.png`) is Cobblemon's own evolution tree tab icon, recolored; these files stay under the **Mozilla Public License 2.0**, like the rest of Cobblemon.

The Portable Pasture's models (`assets/caraca_customs/models/block/portable_pasture/`) and texture (`assets/caraca_customs/textures/block/portable_pasture/`) are recolored copies of Cobblemon's Pasture Block, also under the **Mozilla Public License 2.0**.

The spawn alert beam textures (`assets/caraca_customs/textures/entity/spawn_beam*.png`) are copies of [Cobblemon Raid Dens](https://github.com/necro50n3/cobblemon-raiddens)' raid crystal beam and stay under that mod's license (**MIT**, Copyright (c) 2026 necro50n3).

The evolution stone armor textures (`assets/caraca_customs/textures/item/stone_armor/` and `assets/caraca_customs/textures/models/armor/*_stone_layer_*.png`) are recolored from [Advanced Netherite](https://github.com/Autovw/AdvancedNetherite)'s armor textures and stay under that mod's license (**GPL-3.0**).
