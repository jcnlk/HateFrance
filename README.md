# HateFrance

![Minecraft 26.2 and 26.3](https://img.shields.io/badge/Minecraft-26.2%20%7C%2026.3-6BAA57?style=for-the-badge&logoColor=white)
[![GitHub downloads](https://img.shields.io/github/downloads/jcnlk/HateFrance/total?label=downloads&color=6BAA57&logo=github&logoColor=white&style=for-the-badge)](https://github.com/jcnlk/HateFrance/releases)

HateFrance is a client-side Fabric add-on for NoammAddons that automates tasks in Hypixel SkyBlock.
The project was formerly called **DancingSquared**.

## Installation

1. Use Minecraft **26.2** or **26.3** with Java **25 or later** and [Fabric Loader **0.19.5 or later**](https://fabricmc.net/use/installer/).
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for your Minecraft version and [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) **1.14.4+kotlin.2.5.0 or later** in your `mods` folder.
3. Add the HateFrance JAR ending in `+26.2.jar` or `+26.3.jar` and the NoammAddons **1.3.8 or later** Cheat JAR for the same Minecraft version.
    [Download HateFrance](https://github.com/jcnlk/HateFrance/releases) · [Download NoammAddons](https://github.com/Noamm9/NoammAddons/releases)
4. Remove the old standalone DancingSquared mod, ADM, and EngineerClient from `mods`, because HateFrance does not load alongside them.
5. Launch Minecraft and open the configuration with `/hf` or the HateFrance entry in [Mod Menu](https://modrinth.com/mod/modmenu).

You can use [NoammAddons Loader 1.0.2](https://github.com/Noamm9/NoammAddons-Loader/releases/tag/1.0.2) in place of the NoammAddons JAR, as long as it loads NoammAddons 1.3.8 or later.

## Features

- **DancingSquared** completes the Dance Room sequence in the Rift Mirrorverse.
- **Auto Experiments** solves Chronomatron and Ultrasequencer, can also play Superpairs, and claims rewards at the Experimentation Table.
- **Auto Clicker** repeats left or right clicks while you hold the configured key or mouse button.
- **Auto Book Combine** combines matching enchanted books in the SkyBlock Anvil.
- **Auto Harp** plays the selected song on Melody's Harp or a Personal Harp.

## Commands

- `/hf` or `/hatefrance` opens the configuration.
- `/na`, `/noamm`, or `/noammaddons` opens the same configuration through NoammAddons.
- `/hf ac <add|remove|clear> <left|right>` manages the Auto Clicker whitelist. The full command is `/hatefrance autoclicker`.

Use `add` or `remove` for the item you're holding. Use `clear` to empty the selected left or right whitelist.

## Dance Room setup

> [!IMPORTANT]
> Turn off **Play music** in the SkyBlock settings before starting the Dance Room. If you use Sodium, turn off its FPS limiter and set **Reduce FPS when** to **Minimized**.

[Watch the Dance Room demonstration](https://www.youtube.com/watch?v=5fQQJVvan1g)

## Support and credits

For help, contact `jcnlk` on Discord or [open an issue](https://github.com/jcnlk/HateFrance/issues).

The original DancingSquared implementation was created by [Noamm](https://github.com/Noamm9).
HateFrance is released under the [GNU General Public License v3.0](LICENSE).
