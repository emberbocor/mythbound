# Mythbound

A character system for Minecraft: pick an origin and a combat class, level both separately, grow them in their own skill trees and use active skills from keybound slots. Everything is defined in datapacks and the important numbers are configurable.

Available for NeoForge, Forge and Fabric.

This version ships six origins (Human, Elf, Dwarf, Beastkin, Draconian, Revenant) and four classes (Warrior, Ranger, Rogue, Mage), each with a full skill tree and a choice at level 30. The numbers may still be balanced.

## Features

- **Character creation.** On first join every player goes through a short wizard: origin, class, confirm. It shows a rotating model of your character, the lore of each choice, its abilities, weaknesses, active skills, the evolution path and the starter kits, and it cannot be closed before you finish.
- **Two separate paths.** Origin and class each have their own level (up to 50 by default), XP and skill points. Character XP is separate from vanilla experience.
- **Skill trees.** Each origin and class has a branching tree with keystone nodes, active skills and small stat steps. Nodes can require a level and earlier nodes.
- **Abilities.** Passive abilities change attributes, damage, critical hits, food, trades, fall damage, swimming, bow draw speed, how far mobs notice you, Looting and smithing, or react to hits, kills, shield blocks, nearby deaths and low health; others give wings, sunlight weakness, inverted potions, neutral or hostile mobs, lava swimming, a second chance at death or damage paid from Mana. Active skills dash, leap, dive, glide, burst, cast homing and falling spell projectiles, fire beams and lines of spikes, raise walls, leave zones and traps, summon allies, decoys and floating blades, empower the next hit or arrow, fire volleys, mark targets or take damage for allies. All of them are combined from data.
- **Evolution.** Origins can evolve inside their tree: not at all, in stages at set levels, or along a branch choice. Classes use the same mechanic for a specialization. An evolution can change the name (or add a label, such as `Warrior · Guardian`), the abilities, the resource bar and which part of the tree is open.
- **Active skills in slots.** Three origin slots and two class slots by default, each with a keybind, a cooldown and a resource cost. When you unlock more skills than slots, you choose which ones are equipped.
- **Resource bars.** Origins and classes can have their own bar (Resolve, Spirit, Grit, Instinct, Heat, Soul; Rage, Focus, Energy, Mana) that fills, drains and regenerates as its data says.
- **Changing your mind.** Scrolls let you change origin, change class or reset your skill points. Each scroll can be turned off in the config, and admins can change everything with commands.
- **HUD.** Resource bars in the style of the experience bar and skill slots in the style of hotbar slots, with cooldown countdowns and keybinds, in the bottom right corner; the position is configurable.
- **Character screen.** Opened with **K** or with the small button in the inventory: an Overview tab (origin and class, your model, lore, passives and skill slots) and a skill tree tab for the origin and one for the class.
- **Data-driven.** Origins, classes, skill trees, evolution, starter kits, resource bars and XP sources are JSON files in datapacks, so modpacks can add and change content without code.

## How it works

### Origins and classes

- **Human** (origin): the all-rounder. No weaknesses, a Resolve bar that refills slowly (faster with a full food bar). Starts with bread and a compass. Gains origin XP from killing monsters, mining ores, trading with villagers and harvesting grown crops.
  - Tree: Second Wind (heal), Barter (cheaper trades), Rally Cry (Strength and Speed for you and your allies), Adaptive Hide (less damage from a type that just hit you), Hearty Appetite (more from food), Last Stand (more damage at low health).
  - At level 30 the Human evolves into a **Champion** (Banner of Valor zone, Hero's Bargain with villager gifts, Guardian's Call iron golem, Unbreakable) or a **Pathfinder** (Swift Stride, Dash, Keen Eye, Endless Road).
- **Warrior** (class): +1 attack damage; bows and crossbows draw 30% slower. Rage fills when you hit or get hit and drains out of combat. Starts with an iron sword, a shield and cooked beef. Gains class XP from killing monsters, using skills and blocking with a shield.
  - Tree: Charge, Iron Grip (Rage from shield blocks, faster recovery from a disabled shield), Battle Shout, Cleave (stronger sweeps), Endurance (regeneration above half Rage), Ground Slam.
  - At level 30 the Warrior specializes as a **Guardian** (Taunt, Shield Bash with a stun, Bulwark, Last Bastion) or a **Berserker** (Bloodrage, Whirlwind, Reckless Strike, Carnage). The name becomes `Warrior · Guardian` or `Warrior · Berserker`.

- **Elf** (origin, "Forest wanderer"): never tramples farmland, takes less fall damage, steps do not set off sculk; one heart less and meat restores half. Spirit refills faster under the open sky. Starts with apples and oak saplings. Origin XP from planting trees, breeding, taming and killing monsters.
  - Tree: Nature's Touch (bone meal around you and a small heal), Light Step (mobs notice you later), Entangle, Forest Kin (Regeneration and Speed in forests), Night Sight, Bloom Shield (absorption at low health).
  - At level 30 the Elf evolves into a **Grovekeeper** (Thornwall, Beast Bond for wolves and cats, Call of the Wild, Heartwood) or a **Starseer** (Moonbeam, Lunar Tide by moon phase, Starfall, Astral Drift).
- **Dwarf** (origin, "Miner and smith"): harder to knock back, less explosion damage, faster mining; walks and swims slower. Grit refills faster underground. Starts with a stone pickaxe and torches. Origin XP from mining ores (rare ores more) and using work stations.
  - Tree: Stone Sense (ores glow, only for you), Master Builder (longer block reach), Earthshaker, Stoneskin, Dwarven Forging, Unyielding (no knockback and Resistance at low health).
  - At level 30 the Dwarf evolves into a **Runesmith** (Rune of Warding, Masterwork, Rune Trap, Runic Edge) or a **Geomancer** (Stone Spikes, Earthen Wall, Bedrock Body, Quake).
  - Dwarven Forging: armor, weapons and tools the Dwarf crafts or upgrades at a smithing table (also with shift-click) are **Dwarf-forged**: armor gets extra toughness, weapons and tools extra attack damage, on top of the item's own values and for whoever uses it. The bonus is fixed when the item is made and never stacks; Masterwork doubles it for items made after unlocking it.
- **Beastkin** (origin, "Feral hunter"): faster sprinting, higher jumps, raw meat is safe and filling; food other than meat restores half and hunger drains faster. Instinct rises with hits and sprinting and drains while standing still. Starts with raw beef and a lead. Origin XP from hunting animals and killing monsters.
  - Tree: Pounce, Thick Hide, Howl (weakens mobs, strengthens your wolves), Predator's Sense (mobs glow while you sneak, only for you), Bloodlust (heal and speed on kill), Feral Rush (faster attacks and movement at low health).
  - At level 30 the Beastkin evolves into a **Sabrefang** (Rending Claws with bleeding, Stalker, Savage Leap, Apex Predator) or a **Skyborn** (Gust, Dive Strike, Featherfall, Sky Launch). Skyborn gain **Natural Wings** on evolution. At level 47, **Sky Launch** spends all Instinct (at least 25%) to launch you upward. More Instinct launches you higher. You cannot launch while gliding. The launch cooldown starts when the glide ends, even if interrupted.
- **Ranger** (class, "Marksman"): arrows deal more damage, melee hits less. Focus fills while aiming still or sneaking and with hit streaks, and drops when you are hit. Starts with a bow, arrows and a leather cap. Class XP from projectile kills and using skills.
  - Tree: Power Shot (piercing), Steady Aim (faster draw), Volley (five arrows for one), Hunter's Mark, Arrow Recovery, Disengage.
  - At level 30 the Ranger specializes as a **Sharpshooter** (Deadeye by distance, Piercing Bolt, Still Breath, Killshot) or a **Storm Archer** (Frost Arrow, Chain Lightning without a real lightning strike, Elemental Quiver, Arrow Storm).
- **Rogue** (class, "Shadow striker"): faster attacks and stronger critical hits; takes more melee and much more projectile damage. Energy regenerates quickly and steadily. Starts with an iron sword and a Swiftness potion. Class XP from melee kills, using skills and opening loot chests.
  - Tree: Backstab, Quick Hands, Smoke Bomb, Evasion, Envenom, Tumble.
  - At level 30 the Rogue specializes as an **Assassin** (Vanish, Death Mark, Lethality, Toxic Mastery) or a **Trickster** (Decoy, Fan of Knives, Mirror Escape, Pickpocket: one more level of Looting, also on top of Looting III).

- **Draconian** (origin, "Dragon-blooded"): +2 armor, half damage from fire (not from lava); cold lands slow you and powder snow freezes you faster, diving weakens you. Heat rises in hot lands, near fire or lava and in combat, and drains in cold lands and water. Starts with flint and steel and coal. Origin XP from killing monsters and smelting.
  - Tree: Fire Breath, Heatproof Scales, Wing Buffet, Draconic Presence (creepers and phantoms keep away), Hoard Instinct (piglins stay neutral without gold; gold armor lasts longer and protects more), Molten Core (burning retaliation at low health).
  - At level 30 the Draconian evolves into an **Infernal** or a **Voidscale**. Both branches gain **Natural Wings** on evolution. With **Dragon Flight** (level 31), hold forward and look up while gliding to climb using Heat. Look too steeply and you stall. You can still glide with no Heat. Infernal: Inferno Breath (leaves the ground burning, never real fire blocks), Magma Skin (immune to fire and lava, swims in lava, clearer view in lava), Meteor, Blazing Wrath. Voidscale: Blink, Dragon's Breath, Void Beam, End Ward (endermen ignore your gaze; the void takes you back to safe ground).
- **Revenant** (origin, "Risen undead"): never drowns, immune to poison, undead mobs leave you alone until you attack them (not bosses such as the Wither); burns in sunlight like a zombie unless wearing a helmet (which slowly wears), Healing and Harming potions are swapped, Smite hurts you and iron golems attack you. Soul comes from kills and slowly at night. Starts with a leather helmet. Origin XP from killing living creatures that are not undead.
  - Tree: Soul Harvest (deaths nearby give Soul and health for a while), Night Stalker, Grave Chill (slowing aura), Bone Armor, Sunward Veil, Death's Door (survive a killing blow once in a while; a Totem of Undying in hand is used first).
  - At level 30 the Revenant evolves into a **Lich** (Soul Bolt, Wither Field, Soul Siphon, Raise Dead: two sword and two bow skeletons in armor that drop nothing) or a **Death Knight** (Death Grip, Unholy Strike, Dread Aura, Army of One).
- **Mage** (class, "Arcane caster"): enchanting costs one level less and Mana returns faster out of combat; takes more melee damage. Casts from the skill slots without any item. Starts with a purple leather chestplate and two healing potions. Class XP from skill kills, enchanting and brewing.
  - Tree: Arcane Bolt, Mana Flow, Arcane Shield (Mana into absorption), Spell Echo (sometimes free), Mana Barrier (part of the damage taken drains Mana instead), Arcane Missiles (homing).
  - At level 30 the Mage specializes as an **Elementalist** (Fireball, Frost Nova, Thunderstrike without a real lightning strike, Elemental Mastery: each element leaves its effect and switching elements hits harder) or a **Spellblade** (Arcane Blade with a shockwave behind the target, Mana Strike, Spectral Blades: up to three floating swords, Spellsurge).

Monsters that give kill XP are in the entity type tag `mythbound:aggressive_mobs`, hunted animals in `mythbound:animals`; baby animals give none. Meat for the Elf and Beastkin is the item tag `mythbound:meat`. Skill explosions, traps and temporary blocks never break blocks, skill fire never places fire blocks and skill lightning never spawns a lightning bolt; summons drop nothing, never attack their owner and disappear on logout, dimension change or when their time is up, and their kills give half the kill XP of the path (origin or class) the summoning skill belongs to. Cold and hot lands are the biome tags `mythbound:cold_biomes` and `mythbound:hot_biomes`, heat sources the block tag `mythbound:heat_sources`, and mobs that ignore neutrality the entity type tag `mythbound:bosses` (each also takes the `c:` tag where a loader has one).

### Registered content

- Mob effects: `mythbound:bleeding` (damage over time that ignores armor), `mythbound:marked` (takes more damage), `mythbound:concealed` (mobs cannot see you).
- Blocks (temporary, no item, no drops): `mythbound:thornwall` and `mythbound:earthen_wall`; they remove themselves when their time is up, also after a restart.
- Damage types: `mythbound:bleeding` and `mythbound:skill`.
- No entity types: spell projectiles and spectral blades are display entities moved by the server (or invisible markers), so they cannot be hit and drop nothing.

### Levels and skill points

- XP needed for the next level: `base + scale * (level - 1) ^ exponent`, separately for origin and class (config).
- Skill points: a starting amount plus a number per level, per path (config): one per level by default, so 50 at level 50. Unspent points are the points earned minus the cost of the unlocked nodes.
- In the shipped origins and classes, keystones cost 1 to 6 points by level and the level 30 choice costs nothing; after most keystones come four stat steps (+1 max health, +1 armor, +0.5 attack damage, +2% speed) for 1 point each. 50 points do not buy everything, so every character is a choice.
- Dying loses a part of the XP of the current level (25% by default), never a level. It can be changed or turned off.

### Character creation

- The wizard has three steps. In the origin and class steps the choices are a row of buttons on top (with arrows or the mouse wheel when there are more than fit), the rotating model is on the left and the details are on the right in tabs: Overview (the lore, the abilities and weaknesses with their icons, the starter kit), Skills (the skills of the base tree by level) and Evolution or Specialization (each branch with its lore and skills; "Spec." on narrow screens). The confirm step shows the chosen origin and class on top and their overviews in tabs. The selected choice has a yellow border.
- After Confirm the wizard waits for the server and then closes; it opens once in every game mode.

### Skill trees and evolution

- Open the character screen with **K** or with the button next to the recipe book in the inventory (on the inventory tab of the creative inventory). The button only appears once your character exists. The screen always opens on the Overview tab; the tabs above the window are Overview (your face), the origin tree (origin logo) and the class tree (class logo).
- **Overview**: origin and class with their branch (for example `Draconian · Infernal`) and level, your slowly rotating model (as in the creation wizard), and a scrolled panel with the lore of both, the passives (every unlocked passive node and the origin and class resource bars, with where they come from; hover a row for the full text) and the active skill slots with their current keybind, cooldown and cost.
- **Skill slots** are changed only on the Overview: click a slot row to open a list of the unlocked active skills of the same group (origin slots take origin skills, class slots class skills). Picking a skill that sits in another slot swaps the two slots; Clear slot empties it, Cancel or Esc closes the list. A newly unlocked skill goes into a free slot.
- **Tree tabs**: a header with level, experience bar and skill points, the tree (drag it with the left mouse button) and the details of the selected node. Click a node to select it; its kind, description, required level, cost, cooldown, resource cost, requirements and state are shown on the right, and the **Unlock** button there unlocks it when you have the level, the earlier nodes and the points. Unlocked nodes have a gold frame, available ones a yellow glow, locked ones are grey, and the branch you did not choose is dimmed with a "not chosen" label. Large frames are keystones, rounded frames active skills, spiked frames evolutions; small frames are stat steps.
- Nodes in an exclusive group exclude each other; the choice stays until you use a Scroll of Unlearning. The Unlock button of such a node (an evolution or specialization choice) opens a dialog over the character screen: one card per branch side by side, each with its emblem, its name in the branch colour, its lore and the large nodes that open along it with their level. Click a card to choose it (the chosen one has a yellow border), read the warning, and **hold** the "Hold to evolve into ..." (or "Hold to specialize as ...") button, or hold Enter, for 1.5 seconds by default. The Elytra sacrifice described below has its own fixed three-second minimum. Letting go early empties the bar. Cancel or Esc closes the dialog before confirmation. Once an Elytra sacrifice has been submitted, wait for the server to confirm the result. If the server no longer allows the choice (points or level changed), a short message says why.
- When an evolution or specialization goes through, the server plays it for everyone: you see a short animation at the top of the screen (the branch emblem bouncing in with turning rays, then "Evolved into ..." or "Specialized as ..."; about 4.8 seconds for an origin with a warm flash first, 3.6 seconds for a class) while you keep playing; an open character screen is closed first so you see it; players nearby see a swirl of particles in the branch colour around you (a smaller ring for a class) and hear it, and the other players are told in chat ("Steve has evolved into an Infernal"). A respec never plays any of it.
- Evolution nodes in stages unlock by themselves at their level. Evolution nodes cost no points.

### HUD

- The resource bars of origin and class sit above the skill slots, with the value in the middle of the bar. A path without a bar takes no room.
- Each slot shows the skill icon, its keybind, a dark overlay that shrinks during the cooldown with the seconds left, and a dark icon when you do not have enough of the resource.
- By default the HUD sits in the bottom right corner of the screen, 4 GUI pixels from the right and bottom edges, apart from the hotbar. In the bottom anchors it only moves up above the hotbar and the health and food rows when it would overlap the hotbar, the offhand slot or the attack indicator (on narrow screens or a large GUI scale). It is hidden with F1.
- Vanilla subtitles (off by default) are drawn in the same corner and can cover the HUD; move it with `hudAnchor` or `hudOffsetY` if you use them.

### Scrolls

| Scroll | Use | Recipe (shapeless) |
|---|---|---|
| Scroll of Rebirth | Choose a new origin. All progress on the old origin is lost, evolution included. | Paper, diamond, emerald, eye of ender |
| Scroll of Reforging | Choose a new class. The class starts again at level 1. | Paper, diamond, iron ingot, amethyst shard |
| Scroll of Unlearning | Reset the points of the origin tree or the class tree, the evolution or specialization choice included. Slots are emptied. | Paper, lapis lazuli, lapis lazuli, amethyst shard |

The scroll is used up only when the change is confirmed. No starter kit is given for a change (config). A disabled scroll does nothing.

### Limits

- Six slot keybinds are registered per path, so the config allows up to 6 origin slots and 6 class slots. The number of slots in use is read when the server starts.
- Until a player has finished character creation they take no damage (config).
- Summons and zone markers disappear when their owner leaves, changes dimension or the server stops; a summon that dies drops nothing.
- Skill explosions and temporary effects never break blocks.

## Requirements

| | NeoForge | Forge | Fabric |
|---|---|---|---|
| Minecraft | 26.1 to 26.1.2 | 26.1 to 26.1.2 | 26.1 to 26.1.2 |
| Loader | NeoForge 26.1.0.1-beta or newer | Forge 62.0.3+ for 26.1, 63.0.0+ for 26.1.1, 64.0.0+ for 26.1.2 | Fabric Loader 0.18.4 or newer |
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
| `abilities.combatTimeout` | 100 | Ticks after dealing or taking damage from a living entity that count as "in combat" |
| `messages.announceEvolution` | true | Tells the other players in chat when a player evolves or specializes |
| `abilities.allyMode` | `all_players` | Who counts as an ally for skills: `all_players` (every other player, your tamed animals, your summons and iron golems) or `team_only` (players on your scoreboard team, your tamed animals and your summons) |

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
| `evolutionAnimation` | true | The evolution animation on your screen (the world effect, sound and chat line are not affected) |
| `confirmHoldTicks` | 30 | How long the evolve button (or Enter) must be held in the evolution dialog, in ticks (1-200; 20 ticks = 1 second) |

A file written by an older version keeps its values; options it does not have use their defaults. A file without `configVersion` (from before the HUD moved to the screen corner) that still has the old default `hotbar_right` is changed to `bottom_right` once, with a line in the log; the file is then written again with `configVersion`, so choosing `hotbar_right` afterwards stays.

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
| `/mythbound origin\|class <targets> node <node> unlock\|lock` | Unlocks an existing node on each target’s tree without level or point requirements. Reports new unlocks and failures per command. Lock can also clear an orphaned node ID. Unlocking an evolution or specialization plays the animation, world effect and chat line |
| `/mythbound origin\|class <targets> node <node> unlock silent` | The same checks and command feedback without the animation, effect or announcement |

## Datapacks

Content lives in `data/<namespace>/mythbound/`:

| Folder | Content |
|---|---|
| `origin/<id>.json` | An origin: `name`, `subtitle` (a short line under the name), `description`, `icon` (see icons below, a book when left out), `order`, `resource`, `tree`, `abilities`, `weaknesses` (each with an optional `icon` (an item id, a book when left out), `name` and `description` for the wizard), `starter_kit`, `xp_sources` |
| `class/<id>.json` | A class, same format |
| `skill_tree/<path>.json` | A skill tree: `nodes` with `name`, `description`, `icon`, `position` (`[column, row]`, decimals allowed), `size` (`large` or `small`, default `large`), `level`, `cost`, `requires`, `auto`, `exclusive_group`, `abilities`, `skill`, `evolution`, `revokes` |
| `resource/<id>.json` | A resource bar: `name`, `description` (how it fills and drains, a text component shown with the passives on the character screen; only the name is shown when left out), `color` (fill colour of the bar and of its icon, `#RRGGBB`), `max`, `start`, `combat_timeout`, `gain`, `regen` |

The sample files in the mod jar (`data/mythbound/mythbound/`) show every field. Types available in this version:

| Kind | Types |
|---|---|
| Passive abilities | `attribute_modifier`, `effect`, `info`, `xp_multiplier`, `skill_points`, `damage_modifier`, `trigger`, `trade_modifier`, `food_modifier`, `fall_damage_modifier`, `ranged_modifier`, `detection_modifier`, `silent_steps`, `no_trample`, `night_sight`, `swim_speed`, `ammo_saver`, `projectile_accuracy`, `critical_modifier`, `looting_bonus`, `forging`, `anvil_modifier`, `pet_modifier`, `reveal`, `resource_regen`, `natural_wings`, `wings`, `sunlight_burn`, `sunlight_tolerance`, `effect_immunity`, `inverted_healing`, `piglin_neutral`, `stare_immunity`, `enchantment_vulnerability`, `mob_neutrality`, `mob_hostility`, `mob_fear`, `armor_affinity`, `void_rescue`, `burn_duration`, `freeze_modifier`, `lava_swim`, `enchant_cost`, `resource_barrier`, `free_cast`, `death_prevention`, `aura`, `element_mastery` |
| Active skills | `movement` (`dash`, `leap`, `teleport`, `pull`, `behind_target`, `back`, `dive`), `area_burst`, `zone`, `summon`, `self_buff`, `reveal`, `taunt`, `weapon_imbue`, `damage_redirect`, `place_blocks`, `beam`, `glide`, `projectile_imbue`, `volley`, `target`, `line`, `projectile`, `temporary_ability`, `spectral_weapon` (plus `cooldown`, `cost`, `particles`, `sound`, `element`) |
| Conditions (`condition`) | `all_of`, `any_of`, `not`, `health_below`, `health_above`, `resource_below`, `resource_above`, `in_combat`, `out_of_combat`, `blocking`, `in_water`, `sky_visible`, `sprinting`, `sneaking`, `skill_damage`, `standing_still`, `using_item`, `on_block`, `moon_phase`, `skill_active`, `time`, `biome`, `y`, `holding`, `damage_type`, `attack_direction`, `repeat_damage_type`, `target_health_below`, `target_has_effect`, `target_is_targeting_player`, `target_burning`, `underwater`, `in_sunlight`, `near_blocks` |
| Actions (`actions`, `on_hit`) | `apply_effect`, `remove_effect`, `heal`, `damage`, `knockback`, `stun`, `timed_damage_modifier`, `timed_attribute_modifier`, `resource`, `reduce_cooldown`, `shield_cooldown`, `grow_plants`, `ignite`, `launch`, `explode`, `drop_aggro`, `conceal`, `chain`, `area`, `delayed`, `conditional`, `summon`, `rain_projectiles`, `item_spray`, `zone`, `absorb_resource`, `shockwave_behind`, `particles`, `sound` |
| Triggers (`trigger` `on`) | `on_hit`, `on_hurt`, `on_kill`, `on_skill_use`, `on_shield_block`, `on_shield_disabled`, `on_low_health` (with `threshold`), `on_nearby_death` (with `radius`) |
| XP sources (`xp_sources`) | `kill`, `mine_block`, `in_biome`, `skill_use`, `trade`, `harvest`, `plant_tree`, `breed`, `tame`, `smelt`, `use_station`, `enchant`, `brew`, `loot_chest`, `shield_block` |
| Resource gain (`on`) | `deal_damage`, `take_damage`, `kill`, `projectile_hit` |
| Resource regen (`when`) | `always`, `in_combat`, `out_of_combat`, `food_full`, `condition` (any ability condition) |

All types are in the `mythbound` namespace (`mythbound:area_burst`); the namespace may be left out. A condition without fields can be written as its id alone (`"condition": "mythbound:blocking"`).

- **Natural Wings.** Add `{"type":"mythbound:natural_wings"}` to the evolution node's `abilities`. Press jump again in midair to glide, even while rising. A chestplate and firework rockets work as usual. Natural gliding uses no durability or resource and has no cooldown. Losing the passive lets you finish the current glide in the same session.
- **Natural Wings equipment.** The wearer's passive blocks gliders, even broken ones, in the head, chest, legs and feet slots. This applies to right-click equipping (including another player), the Survival and Adventure player inventory, the Survival Inventory tab in Creative, and dispensers. A dispenser keeps the item if the selected player cannot wear it because of Natural Wings. Hands and storage are unrestricted. The server confirms right-click armor swaps. Both sides need Creative transaction support for armor placement in that tab. The server checks the entire gesture before applying slot changes.
- **Equipment recovery.** With Natural Wings active, the server checks worn armor at the end of each tick, including items equipped by commands or carried over from an older world. It returns whole stacks to ordinary inventory slots and the hotbar, in chest, head, legs and feet order. Curse of Binding stays on the item. If a stack does not fit, it stays equipped with its normal effects until space is available. Other stacks can still move.
- **Unlocking Natural Wings.** To keep your Elytra, remove it before evolving. If a manual evolution or specialization directly grants Natural Wings and the only incompatible armor is one vanilla Elytra in the chest slot, the choice dialog shows that item and a red warning. Hold the red button with the left mouse button or hold Enter for at least three seconds, until the server is ready, to permanently destroy the equipped Elytra on success. This also works with broken Elytra and Curse of Binding. Release before confirmation to stop. Changing armor or switching branches resets consent. Exempt items are never sacrificed.
- Remove other incompatible equipment first. Non-exclusive unlocks and admin unlocks (including silent ones) cannot sacrifice equipment. Automatic unlocks use equipment recovery instead.
- **Item tags.** `mythbound:natural_wings_exempt` takes priority over `mythbound:natural_wings_incompatible`, which also blocks items without `minecraft:glider`. For untagged items the stack's glider component decides. Both tags start empty. After a successful datapack reload, equipped items are checked again. Incompatible equipment is returned to the inventory when enough space is available.
- **Flight modes.** The passive `{"type":"mythbound:wings","mode":"thrust"}` adds climbing and stalling only with Natural Wings. The active `skill` object `{"type":"mythbound:glide","mode":"launch","min_fraction":0.25,"launch":1.6,"cooldown":200}` requires Natural Wings and spends the skill path's resource. The first effective climbing passive supplies the settings and pays the cost.
- **Existing packs and characters.** Leaving out `mode` or using `"mode":"legacy"` keeps the original behavior. `wings` grants gliding and climbing by itself. `glide` grants a glide for the launch. Packs that replace a tree must opt in to Natural Wings. Built-in node IDs, skill slots and saved progress stay the same.

- XP sources: `kill` takes `entities` (ids or `#tags`, all when left out), `exclude`, `damage_types`, `xp` and `xp_per_health`; players and baby animals never count. `mine_block` takes `blocks` and `xp`, so each entry can be worth a different amount (rare ores more). Mining XP is only given for a block that drops its items: not in creative, not with a tool that cannot harvest it. The same rule applies on NeoForge, Forge and Fabric. Activity XP is never given in creative or spectator. Brewing XP goes to the last player who put an ingredient into the brewing stand, when the brew finishes. Renamed types (`kill_entity` → `kill`, `use_skill` → `skill_use`, `attribute` → `attribute_modifier`, `dash` → `movement`, `area_effect` → `area_burst`, `heal` → `self_buff`) make the file be skipped with that message in the log.
- `evolution` (on a node) takes `name`, `display` (`replace`, or `label` for `Class · Specialization`), `resource` (another resource bar) and `accent_color` (`#RRGGBB`): the branch colour in the evolution dialog, the animation and the particles. Without it the colour of the branch's resource bar (or the path's) is used. The chat line uses the key `<name key>.indefinite` (for example `"mythbound.evolution.infernal.indefinite": "an %s"`) for the article; without it the name stands alone. The animation's first line can be set per origin or class with `mythbound.evolution_intro.<namespace>.<id>` (default "Your blood answers the call" for origins, "Your training takes shape" for classes).
- `name`, `subtitle` and `description` are text components (`{"translate": "key"}` or `{"text": "..."}`) and may be left out. The wizard shows the `description` of large nodes in the Skills and Evolution tabs, and that of an evolution node as the description of its branch; the character screen shows it in the node details and, for passive nodes, in the Overview passives.
- Icons of origins, classes and skill tree nodes (evolution and specialization nodes included) take two forms: an item id (`"icon": "minecraft:blaze_powder"`) or a GUI sprite (`"icon": {"sprite": "mythbound:icon/ref_fire_breath"}`). A sprite names only the base: put one PNG per pixel size in a resource pack at `assets/<namespace>/textures/gui/sprites/<path>/<size>.png` (for example `16.png`, `32.png`, `48.png`, `64.png`). The mod picks the size from the size on screen in real pixels (the size in GUI units times the GUI scale): the same size, else the largest size that divides it (drawn 2, 3, ... times larger), else the largest smaller size drawn at its own size in the middle, else the smallest size; never blurred or scaled by a fraction. Tree nodes show 16 units (small nodes 12), so 16 / 32 / 48 / 64 (and 12 / 24 / 36 / 48 for small nodes) cover GUI scale 1 to 4. A sprite that does not exist shows a barrier and is logged once. Ability and weakness `icon` fields are item ids only.
- A file that does not parse is skipped and the error is written to the server log; the rest still loads. An origin or class whose skill tree does not exist is skipped; references to missing nodes or resource bars are reported.
- `/reload` applies changes right away and sends them to every player.
- If an origin or class a player has is removed, their progress stays saved but does nothing; they are told and can choose a new one from the character screen without a scroll. If the file comes back, the old progress is active again.

## Saved data

Each player's character (origin, class, levels, XP, nodes, slots, resource values and cooldowns) is saved with the player data: as a NeoForge data attachment, a Forge capability or a Fabric API attachment. It is kept on death and when changing dimensions. Unknown ids are kept as they are.

## Compatibility

- **Other loaders' worlds.** Each loader saves the character in its own way, so a world moved between NeoForge, Forge and Fabric starts every character again.
- **Inventory buttons of other mods.** The character screen button sits right of the recipe book button (top right of the creative inventory tab). If another mod puts a button there, move it with `inventoryButtonOffsetX` and `inventoryButtonOffsetY`.
- **Mixins.** Mythbound uses small mixins where a loader has no event: on every loader hunger exhaustion, gliding without an elytra, Natural Wings equipment checks, Looting, anvil results, crafting and smithing results (Dwarven Forging), inverted healing potions, lava swimming, piglin neutrality and the lightmap (Night Sight); on Fabric only damage amounts, bow draw time, breeding, brewing, mob detection range, step vibrations, farmland trampling, swimming speed, critical hits, mob effect immunity and the enderman stare.
- **Night Sight with renderer mods.** Mods that replace the vanilla lightmap (such as Sodium or Iris) can turn Night Sight off; the game keeps working and the log says once that it is inactive.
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
