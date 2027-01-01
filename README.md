<img src="src/main/resources/icon.png" width="96" align="left" alt="">

# Sadecebar's Mod

A client-side Fabric mod for Hypixel SkyBlock: pop-ups and cutscenes for rare drops, and lists that tell you what to make next.

<br clear="left">

## Why I made it

I made this mod for features I wanted in the game that other mods don't have, or don't do the way I like. It only has what I need when I play, plus cutscenes, because they make the grind fun.

It isn't trying to be an everything mod for SkyBlock. That's why it's called Sadecebar's Mod.

## What it does

- **Drop Pop-up** – a pop-up for the rare drops you pick, and flying gems when Pristine triggers.
- **Cutscenes** – the loot of a Crystal Nucleus run and of Frozen Corpses on your screen, with cutscenes for the rarest drops. Hold Backspace to skip one.
- **Forge** – a to-do list beside the forge menus: what you still need and what you can start now.
- **Shards** – a to-do list beside the Hunting Box, Attribute and Fusion menus, with the quickest way to each shard.
- **Accessories** – shows which accessories you are missing beside the Accessory Bag, and tells you when you can craft or buy one.
- **Glacite Tunnels** – a tracker for your items and profit in the tunnels and mineshafts.

Every part can be switched off. Open the settings with `/sadecebar` or `/sbmod`, or through Mod Menu.

## Download

Get the newest `sadecebar-mod-….jar` from [Releases](https://github.com/sadecebar/sadecebars-mod/releases) and put it in your `mods` folder.

## What you need

- Minecraft 26.2 and Java 25
- Fabric Loader 0.18.0 or newer
- Fabric API

Mod Menu and Roughly Enough Items are supported, but not needed.

## What it sends

The mod only shows things. It never clicks, moves items, runs commands or sends anything to the game server.

It reads these public pages. No key is used and nothing about you is sent:

| Page | When |
| --- | --- |
| Hypixel bazaar prices | In the Glacite Tunnels, mineshafts and Crystal Hollows, every ten minutes |
| Hypixel mayor election | While the forge or its settings are open, at most every half hour |
| GitHub | Only when you press an update button for forge or shard data |
| Minecraft's texture server | For the pictures of pets and heads |

Settings and lists are saved as `sadecebar-*.json` in your config folder. Some parts also write a `sadecebar-*-debug.log` in your logs folder. Those can contain chat lines, so look through them before you share one.

## Source

The code is in `src/main/java`, and the data, sounds and shaders are in `src/main/resources`.

There is no Gradle build yet. The mod is compiled with Java 25 against Minecraft 26.2, Fabric Loader, Fabric API, Mod Menu and Roughly Enough Items.

## Who made it

I came up with the mod, decided what every part does and how it looks, and I test it in the game.

The code, animations, pictures and sounds were made with Claude, an AI assistant by Anthropic, from my ideas and feedback.

## Credits

- [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT) – recipes, accessories and item data
- [SkyShards](https://github.com/Campionnn/SkyShards) by Campion (MIT) – shard data and the fusion calculation
- [Hypixel SkyBlock Wiki](https://hypixelskyblock.minecraft.wiki) – facts about shops and changed recipes

Their license texts are in `src/main/resources`.

## License

[MIT](LICENSE). Not an official Minecraft product, and not connected to Mojang, Microsoft or Hypixel.
