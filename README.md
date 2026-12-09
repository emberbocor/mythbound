# Mythbound

A character system for Minecraft: pick an origin and a combat class, level both separately, grow them in their own skill trees and use active skills from keybound slots. Everything is defined in datapacks and the important numbers are configurable.

Available for NeoForge, Forge and Fabric.

This is the first framework version. It ships one sample origin (Human) and one sample class (Warrior) to show how everything fits together; more origins and classes, and their final numbers, come in later versions.

## Features

- **Character creation.** On first join every player goes through a short wizard: origin, class, confirm. It shows a rotating model of your character, how the choice changes your stats, abilities, weaknesses, active skills, the evolution path and the starter kits, and it cannot be closed before you finish.
- **Two separate paths.** Origin and class each have their own level (up to 50 by default), XP and skill points. Character XP is separate from vanilla experience.
- **Skill trees.** Each origin and class has a small branching tree with passive nodes and active skills. Nodes can require a level and earlier nodes.
- **Evolution.** Origins can evolve inside their tree: not at all, in stages at set levels, or along a permanent branch choice. An evolution can change the name, the abilities, the resource bar and which part of the tree is open.
- **Active skills in slots.** Three origin slots and two class slots by default, each with a keybind, a cooldown and a resource cost. When you unlock more skills than slots, you choose which ones are equipped.
- **Resource bars.** Origins and classes can have their own bar (the sample Warrior has Rage) that fills, drains and regenerates as its data says.
- **Changing your mind.** Scrolls let you change origin, change class or reset your skill points. Each scroll can be turned off in the config, and admins can change everything with commands.
- **HUD.** Resource bars in the style of the experience bar and skill slots in the style of hotbar slots, with cooldown countdowns and keybinds, in the bottom right corner; the position is configurable.
- **Character screen.** Opened with **K** or with the small button in the inventory: a window with an Origin and a Class tab, a skill tree you move by dragging, and your origin and class skill slots.
- **Data-driven.** Origins, classes, skill trees, evolution, starter kits, resource bars and XP sources are JSON files in datapacks, so modpacks can add and change content without code.

## How it works

### Sample content

The sample content exists to show the framework working. Its numbers will change in later versions.

- **Human** (origin): +10% origin and class XP, one extra skill point in both trees, no resource bar and no evolution. Active skill Second Wind (a heal). Starts with bread and torches. Gains origin XP from mining ores (more for gold, diamond and emerald ores) and logs and from kills, in small amounts.
- **Warrior** (class): +1 attack damage, 5% slower movement. Rage fills when you hit or get hit and drains slowly out of combat. Active skills Charge (a dash that hits and knocks back monsters in your path) and Battle Shout (Strength and Speed for you and nearby players). Starts with an iron sword, a shield and cooked beef. Gains class XP from kills and from using its skills.

### Levels and skill points

- XP needed for the next level: `base + scale * (level - 1) ^ exponent`, separately for origin and class (config).
- Skill points: a starting amount plus a number per level, per path (config), plus bonuses from abilities. Unspent points are the points earned minus the cost of the unlocked nodes.
- Dying loses a part of the XP of the current level (25% by default), never a level. It can be changed or turned off.

### Character creation

- The wizard has three steps. In the origin and class steps the list is on the left, the rotating model and the stats in the middle, the details on the right. The confirm step shows the model and the stats of origin and class together, with a summary.
- The stats show Max Health, Armor, Armor Toughness, Attack Damage, Attack Speed, Movement Speed (in percent of vanilla) and Knockback Resistance at level 1: white when they are the same as vanilla, green with + when higher, red with − when lower.
- After Confirm the wizard waits for the server and then closes; it opens once in every game mode.

### Skill trees and evolution

- Open the character screen with **K** or with the button next to the recipe book in the inventory (on the inventory tab of the creative inventory). The button only appears once your character exists.
- Drag the tree with the left mouse button. Click a node to unlock it when you have the level, the earlier nodes and the points. Large frames are keystones, rounded frames active skills, spiked frames evolutions; small frames are stat steps.
- Nodes in an exclusive group exclude each other; choosing one is permanent and the screen asks for confirmation.
- Evolution nodes in stages unlock by themselves at their level. Evolution nodes cost no points.
- The origin and class slots are always shown at the bottom of the window. Right-click an unlocked active skill, then click a slot of the same group to equip it (an origin skill only goes in an origin slot, a class skill only in a class slot). Right-click a slot to empty it. A newly unlocked skill goes into a free slot.

### HUD

- The resource bars of origin and class sit above the skill slots, with the value in the middle of the bar. A path without a bar takes no room.
- Each slot shows the skill icon, its keybind, a dark overlay that shrinks during the cooldown with the seconds left, and a dark icon when you do not have enough of the resource.
- In the bottom anchors the HUD moves up above the hotbar and the health and food rows when the screen is too narrow for both side by side. It is hidden with F1.

### Scrolls

| Scroll | Use | Recipe (shapeless) |
|---|---|---|
| Scroll of Rebirth | Choose a new origin. All progress on the old origin is lost, evolution included. | Paper, diamond, emerald, eye of ender |
| Scroll of Reforging | Choose a new class. The class starts again at level 1. | Paper, diamond, iron ingot, amethyst shard |
| Scroll of Unlearning | Reset the points of the origin tree or the class tree. Evolution stays, slots are emptied. | Paper, lapis lazuli, lapis lazuli, amethyst shard |

The scroll is used up only when the change is confirmed. No starter kit is given for a change (config). A disabled scroll does nothing.

### Limits

- Six slot keybinds are registered per path, so the config allows up to 6 origin slots and 6 class slots. The number of slots in use is read when the server starts.
- Until a player has finished character creation they take no damage (config).

## Requirements

| | NeoForge | Forge | Fabric |
|---|---|---|---|
| Minecraft | 26.1 to 26.1.2 | 26.1 to 26.1.2 | 26.1 to 26.1.2 |
| Loader | NeoForge 26.1.0.1-beta or newer | Forge 62.0.0+ for 26.1, 63.0.0+ for 26.1.1, 64.0.0+ for 26.1.2 | Fabric Loader 0.18.4 or newer |
| Java | 25 | 25 | 25 |
| Other | | | Fabric API 0.144.0 or newer |
| Jar | `mythbound-neoforge-26.1-26.1.2-<version>.jar` | `mythbound-forge-26.1-26.1.2-<version>.jar` | `mythbound-fabric-26.1-26.1.2-<version>.jar` |

On Minecraft 26.1 to 26.1.2, NeoForge and Forge are separate loaders that do not run each other's mods, so each has its own jar. Pick the jar that matches your loader.

### Client and server

The mod adds items, network messages, keybinds and screens, so it must be installed on both the server and every client. Clients without the mod cannot join a server that has it.

In singleplayer, install it in your own game.

## Configuration

### Server: `config/mythbound-server.toml`

Created on the first server (or world) start and read every time a server or world starts. A missing or invalid value uses its default and is reported in the log.

| Option | Default | Meaning |
|---|---|---|
| `levels.originMaxLevel`, `levels.classMaxLevel` | 50, 50 | Highest level per path (1-1000) |
| `xp.originBase`, `xp.originScale`, `xp.originExponent` (and `class...`) | 100, 20, 1.3 | XP curve per path |
| `xp.originMultiplier`, `xp.classMultiplier` | 1.0 | Multiplies all XP gained (0 stops XP) |
| `points.originStartingPoints`, `points.classStartingPoints` | 1 | Skill points at level 1 |
| `points.originPointsPerLevel`, `points.classPointsPerLevel` | 1 | Skill points per level |
| `slots.originSlots`, `slots.classSlots` | 3, 2 | Active skill slots (0-6) |
| `skills.cooldownMultiplier`, `skills.costMultiplier` | 1.0 | Multiplies every cooldown and resource cost |
| `death.penaltyEnabled` | true | XP loss on death |
| `death.originPenaltyPercent`, `death.classPenaltyPercent` | 25 | Percentage of the current level's XP lost |
| `items.changeOriginItem`, `items.changeClassItem`, `items.respecItem` | true | Turns each scroll on or off |
| `creation.starterKits` | true | Starter kits after character creation |
| `creation.starterKitOnChange` | false | Also give the new kit when changing origin or class with a scroll |
| `creation.invulnerableUntilCreated` | true | No damage until character creation is finished |

### Client: `config/mythbound-client.json`

| Option | Default | Meaning |
|---|---|---|
| `hudEnabled` | true | Shows the HUD |
| `hudAnchor` | `bottom_right` | `bottom_right`, `bottom_left`, `hotbar_right`, `hotbar_left`, `top_left` or `top_right` |
| `hudOffsetX`, `hudOffsetY` | 0 | Moves the HUD from its anchor, in GUI pixels |
| `showKeyLabels` | true | Keybind labels on the slots |
| `showResourceNumbers` | true | Values in the middle of the resource bars |
| `inventoryButton` | true | The character screen button in the inventory |
| `inventoryButtonOffsetX`, `inventoryButtonOffsetY` | 0 | Moves that button, in GUI pixels (for example away from a button of another mod) |

A file written by an older version keeps its values; options it does not have use their defaults.

Keybinds are in the vanilla controls screen under Mythbound: origin skills 1-6 (R, G, H, rest unbound), class skills 1-6 (Z, N, rest unbound) and the character screen (K).

### Commands

`/mythbound` needs permission level 2 and ignores the scroll settings.

| Command | Effect |
|---|---|
| `/mythbound info <player>` | Shows origin, class, levels, XP, points, form and nodes |
| `/mythbound reset <targets>` | Resets the whole character and opens character creation again |
| `/mythbound origin\|class <targets> set <id>` | Sets the origin or class (starts it at level 1) |
| `/mythbound origin\|class <targets> level <level>` | Sets the level |
| `/mythbound origin\|class <targets> xp <amount>` | Adds XP (no multipliers) |
| `/mythbound origin\|class <targets> points <amount>` | Adds (or removes) bonus skill points |
| `/mythbound origin\|class <targets> respec` | Resets the skill points of that tree |
| `/mythbound origin\|class <targets> node <node> unlock\|lock` | Unlocks or locks a node without checks, evolution nodes included |

## Datapacks

Content lives in `data/<namespace>/mythbound/`:

| Folder | Content |
|---|---|
| `origin/<id>.json` | An origin: name, description, icon, `order`, `resource`, `tree`, `abilities`, `weaknesses`, `starter_kit`, `xp_sources` |
| `class/<id>.json` | A class, same format |
| `skill_tree/<path>.json` | A skill tree: `nodes` with `name`, `description`, `icon`, `position` (`[column, row]`, decimals allowed), `size` (`large` or `small`, default `large`), `level`, `cost`, `requires`, `auto`, `exclusive_group`, `abilities`, `skill`, `evolution`, `revokes` |
| `resource/<id>.json` | A resource bar: `name`, `color` (fill colour of the bar, `#RRGGBB`), `max`, `start`, `combat_timeout`, `gain`, `regen` |

The sample files in the mod jar (`data/mythbound/mythbound/`) show every field. Types available in this version:

| Kind | Types |
|---|---|
| Passive abilities | `mythbound:attribute`, `mythbound:effect`, `mythbound:xp_multiplier`, `mythbound:skill_points` |
| Active skills | `mythbound:dash`, `mythbound:area_effect`, `mythbound:heal` (plus `cooldown`, `cost`, `particles`, `sound`) |
| XP sources (`xp_sources`) | `mythbound:kill`, `mythbound:mine_block`, `mythbound:in_biome`, `mythbound:use_skill` |
| Resource gain (`on`) | `mythbound:deal_damage`, `mythbound:take_damage`, `mythbound:kill` |
| Resource regen (`when`) | `mythbound:always`, `mythbound:in_combat`, `mythbound:out_of_combat` |

- XP sources: `kill` takes `entities` (ids or `#tags`, all when left out), `exclude`, `xp` and `xp_per_health`; players never count. `mine_block` takes `blocks` and `xp`, so each entry can be worth a different amount (rare ores more). Mining XP is only given for a block that drops its items: not in creative, not with a tool that cannot harvest it. The same rule applies on NeoForge, Forge and Fabric. The old type `mythbound:kill_entity` was renamed to `mythbound:kill`; a file that still uses it is skipped with that message in the log.
- A file that does not parse is skipped and the error is written to the server log; the rest still loads. An origin or class whose skill tree does not exist is skipped; references to missing nodes or resource bars are reported.
- `/reload` applies changes right away and sends them to every player.
- If an origin or class a player has is removed, their progress stays saved but does nothing; they are told and can choose a new one from the character screen without a scroll. If the file comes back, the old progress is active again.

## Saved data

Each player's character (origin, class, levels, XP, nodes, slots, resource values and cooldowns) is saved with the player data: as a NeoForge data attachment, a Forge capability or a Fabric API attachment. It is kept on death and when changing dimensions. Unknown ids are kept as they are.

## Compatibility

- **Other loaders' worlds.** Each loader saves the character in its own way, so a world moved between NeoForge, Forge and Fabric starts every character again.
- **Inventory buttons of other mods.** The character screen button sits right of the recipe book button (top right of the creative inventory tab). If another mod puts a button there, move it with `inventoryButtonOffsetX` and `inventoryButtonOffsetY`.
- **Datapacks** can add origins, classes, trees and resource bars in their own namespace, and replace the sample files by using the same paths.

## Building from source

Use JDK 25.

```
./gradlew build
```

The jars are written to `neoforge/build/libs/`, `forge/build/libs/` and `fabric/build/libs/`.

Development run profiles use `runs/26.1/neoforge`, `runs/26.1/forge-client`, `runs/26.1/forge-server`, `runs/26.1/fabric-client` and `runs/26.1/fabric-server`.

## License

All Rights Reserved. See [LICENSE](LICENSE).
