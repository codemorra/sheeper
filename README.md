# Sheeper

Sheeper adds explosive sheep, elemental boss fights, and new uses for wool and mutton to Minecraft 1.19.2 with Forge.

## Download

Get the mod JAR from [GitHub Releases](https://github.com/codemorra/sheeper/releases) and place it in your Minecraft installation's `mods` folder.

In Creative mode, every item of the mod is in its own **Sheeper** tab.

## Sheeper

- Sheeper can replace naturally spawning sheep. You can also use a spawn egg or `/summon sheeper:sheeper`.
- Breed them with wheat. Mixed pairs of sheep and Sheeper can produce either kind.
- Adults approach when you look away. A bleat warns you before they explode. Look back or move away to stop the fuse.
- Hit an adult and it will pursue you, even while watched, and use a close-range burst.
- Babies approach even while watched, bump players, and explode when hurt.
- Shear adults for explosive wool. Adults that detonate themselves leave no wool or meat.

## Lava Sheeper

Use the Lava Sheeper Spawn Egg from the Sheeper tab or run `/summon sheeper:lava_sheeper` to spawn a sheep-sized hostile Lava Sheeper. It pursues players and is immune to fire and lava. Its base health, follow range, and movement speed are configured under `[mob]` in `<world>/serverconfig/sheeper/lava.toml`.

The Lava Sheeper pursues its target until it is in range, then circles and fires when it has a clear shot. Fire projectiles can ignite players and stop at solid blocks. Configure the attack under `[mob.attacks.projectile]`. Touching the Lava Sheeper also sets a player alight without damage. The burn duration for projectiles, sparks, and contact is the shared `mob.igniteSeconds` (`0` disables ignition by all three).

It also sprays small lava sparks at regular intervals. Most are purely visual. Occasionally a hazardous spark flies a short arc: it ignites a player it actually hits and can set fire to a block it lands on, unless `mobGriefing` is off or the terrain is protected. Configure the sparks under `[mob.sparks]`.

### Lava Core

A Lava Sheeper killed by a player rarely drops one Lava Core (`sheeper:lava_core`). The core is fire- and lava-resistant, stacks to 64, has no crafting recipe, and is available in the Sheeper tab of the Creative inventory. The base chance is `mob.drops.coreChancePercent` (default 5) and each Looting level adds `mob.drops.coreLootingBonusPercent` percentage points (default 2); the total is capped at 100 percent. Changes apply to mobs that die afterwards.

## Elemental bosses

| Boss | Summon command |
| --- | --- |
| Water | `/summon sheeper:water_sheeper` |
| Lightning | `/summon sheeper:lightning_sheeper` |

Each boss has an elemental appearance and its own health bar, size, and health settings.

### Lava arena

Build a ring of 14 Sheeper wool blocks in the Overworld, 4 blocks wide and 5 high including the corners, in any colors, and keep its opening of 2 by 3 blocks empty. Right-click a frame block with a Lava Core to activate the portal. The core is used up, except in Creative mode. If something is wrong, an action bar message says what.

A Lava Core without changes opens a random arena: a random seed, a layout drawn independently of it, and an area drawn from the seed between `arena.randomMinArea` and `arena.randomMaxArea` in `<world>/serverconfig/sheeper/lava.toml` (default 8,000–14,000 blocks²; equal values give a fixed area). Lightning and water arenas have the same keys in their own files. A configured core carries every value of its arena as an arena code, `<seed>@<area>@<layout>@<element values>`; a lava code ends with the lava share, the crater lake share, the lava forms (`l` lakes, `r` rivers, `p` puddles, `-` none) and the geyser density, for example `Vulkan@12000@island@15@5@lrp@40`. The seed can be a number or any word, the layout is its English name in lower case or `random`. Cores are configured at the [arena altar](#arena-altar). The core's tooltip lists the values, the advanced tooltip (F3+H) the code. A configured core is refused with a message if its layout is disabled on the server, its area lies outside 2,500–20,000, or it uses a lava form or geysers the server has switched off; with `arena.altar.limitToRandomRanges = true` in `arenas.toml` the area must lie within the element's random range instead. A refused core is never changed; the altar removes switched-off extras for free.

Each portal leads to its own lava arena in `sheeper:arenas`; travelling through it sounds like its element, a fire charge for lava, a thunder crack for lightning, and a splash for water. Stay in the opening while the first visit builds the arena. Players using the same entrance share their arena and return to the same spot near its Overworld portal. Visitors arrive in a portal cave, in front of a return portal that leads back, and a stairway leads down to the arena floor. A veil of fog seals the cave: players pass slowly, mobs and projectiles stay out. Operators can return stuck players with `/sheeper arena return <targets>`. An existing portal keeps its reserved layout.

Each arena is shaped by its seed: a lava crater lake in the center, rock formations, and scattered decoration on the floor, framed by one of five layouts:

- **Mountains**: a caldera enclosed by rim mountains with lavafalls; the portal cave lies in the range.
- **Island**: a hilly island with an obsidian-crusted shore in a deep lava sea that fades into fog, with floes, sea stacks, and rock islands beyond an invisible bound; the portal cave lies in a stretch of mountains on one side that sinks into the sea.
- **Cave**: a cave under a layered rock ceiling with openings, lavafalls, stalactites, and weeping vines; pillars join the floor to the ceiling. The wall opens in bays of lava sea that fade into fog.
- **Void**: a plateau of dark rock above the void with a crumbling edge and leaning or broken spires, surrounded by floating debris out of reach. Players who fall over the edge die; Sheeper mobs stop at it. The portal cave lies in a floating rock, joined to the plateau by a rock arch.
- **Rainbow**: the mountains built of wool in every color (see [Rainbow layouts](#rainbow-layouts)), with a flatter floor on three terraces around the crater lake, rock formations in rainbow bands, and geysers as wool vents with colored steam.

A random arena draws its layout among those enabled with `arena.layouts.mountainsEnabled`, `islandEnabled`, `caveEnabled`, `voidEnabled`, and `rainbowEnabled` in `lava.toml` (all on by default; if none is, the mountains are used). The void and rainbow layouts of every element are special and rarer: `arena.layouts.specialPercent` in `arenas.toml` sets the share of arenas that get one of them (default 15, `0` never, `100` always while one is enabled), and the share stays the same however many layouts are enabled. With `arena.layouts.specialShareEnabled = false` every enabled layout comes equally often instead. The same seed gives a different arena in each layout; the arena code names the layout, so it reproduces its arena on any server where that layout is enabled. Every lava pool has places where its shore is flush with the surface, so players can climb out. In `lava.toml`:

- `arena.terrain.craterLakePercent`: share of the floor covered by the crater lake (default 5).
- `arena.terrain.lavaPercent`: share of the remaining floor covered by side lakes, rivers with rock bridges, and puddles (default 15, `0` disables them).
- `arena.terrain.lakesEnabled`, `riversEnabled`, `puddlesEnabled`: which of these forms the server allows. A form switched off is left out of random arenas and of new cores at the altar, cannot be chosen there, and refuses cores that use it. Rivers run along a mountain wall, so they appear only in the mountains and along the cave's wall; elsewhere the other forms take their share.
- `arena.environment.geysers.densityPercent`: how many geysers, in percent of the densest spacing of one per 100 blocks² of floor (default 40, one per 250 blocks²; `0` places none; fewer where the floor offers no room).

New arenas capture these values; the same arena code gives a different landscape if they differ.

Geysers are vents sunken into the floor of every lava arena. Each one steams lightly and erupts in an irregular rhythm: after a stronger hiss and steam, a fountain hurts every player above it once and launches them up; Fire Resistance halves the damage. Under `[arena.environment.geysers]` in `lava.toml`, `minIntervalSeconds` and `maxIntervalSeconds` set the rest between eruptions (default 32–80), `warningSeconds` the warning (1.5, `0` for none), `eruptionSeconds` the fountain (2), `damage` its damage in health points (4), and `launchHeightBlocks` how high it launches (4.5, `0` for no launch). These apply from each geyser's next phase. `enabled = false` places no geysers in random arenas, locks the geyser density at the altar to 0, refuses cores with geysers, and stops the eruptions of existing geysers. Haze, reddish light, ash, and ambient sounds fill the arena, darker and duller in the cave; around the island the fog glows orange above the lava sea and fades into the sky. The void is silent but for a rare eerie sound, with a thin dark violet ash rain; `arenas.lava.fog.densityMultiplier` and `arenas.lava.tint.strengthMultiplier` in `config/sheeper-client.toml` adjust them locally.

A portal resists explosions, fire, pistons, and mobs even while nobody is inside, and its wool cannot be ignited. Its surface cannot be mined in Survival. Every frame block takes exactly 10 seconds to mine whatever the tool. Mining one deactivates the portal and gives up its arena: with shears the whole frame comes down and drops its wool; with anything else every block of the portal explodes as in the collapse, dropping nothing. In Creative mode, breaking any block of the portal only removes that block and the surface, like a Nether portal; the rest of the frame stays as plain Sheeper wool, and so it does when a command or another mod changes a portal block. None of this is possible while players are in the arena or after a victory until the portal has collapsed.

Inside an arena, every player can run `/sheeper seed` to see its element, seed, and an arena code that can be copied by clicking it. The code keeps the seed text the activating core carried, if any, and names the drawn layout and every value the arena was built with, so a core carrying it recreates the same arena.

An arena code keeps giving the same arena in later versions of the mod, as long as the same layouts are enabled, its settings are the same, and the update does not deliberately change its layout. A code without an area, and the settings an arena captures such as the lava or water share, follow the world's config, whose defaults may change in an update.

After a registered boss is defeated, the entrance closes and visitors have up to 90 seconds to return. The portal stays protected until its five-second collapse has finished and the arena is released. Each second a small, harmless warning blast pushes nearby players back. At the end every block of the portal explodes: each nearby player or mob is hurt and pushed once, as if the portal block closest to it had been mined without shears (`wool.unsafeMiningExplosionStrength`, `0` disables damage and push). The explosion breaks no other blocks and drops nothing.

### Lightning arena

A Lightning Core (`sheeper:lightning_core`) opens a lightning arena through the same wool portal as the Lava Core. For now the core is only available in the Sheeper tab of the Creative inventory and by command, for example `/give @s sheeper:lightning_core`. The portal turns into a dark violet storm surface, struck by a harmless bolt. Arena codes (ending with the water share, for example `Blitz@12000@desert@15`), the portal's protection and collapse, `/sheeper seed`, and `/sheeper arena return` work as for the lava arena; area and layout settings live under `[arena]` in `<world>/serverconfig/sheeper/lightning.toml` with the same meaning as in `lava.toml`.

Each lightning arena is one of five layouts, drawn from the seed among those enabled with `arena.layouts.forestEnabled`, `islandEnabled`, `desertEnabled`, `voidEnabled`, and `rainbowEnabled` (all on by default; if none is, the forest is used):

- **Forest**: an alpine valley enclosed by mountains, with a spruce forest around a clearing with a stone circle.
- **Island**: an island alone in the open sea that fades into fog, with the portal cave in a rock standing in the sea.
- **Desert**: a sand desert with oases and sandstone pillars, surrounded by quicksand up to the fog, with the portal in a sandstone temple ruin in the quicksand.
- **Void**: a devastated plateau above the void with obsidian pillars and dark trees; whoever falls over the edge dies.
- **Rainbow**: a valley of wool in every color (see [Rainbow layouts](#rainbow-layouts)) on three low levels, with round trees, flowers, fallen logs, scattered stones, and a stone circle of concrete monoliths around a clearing, crossed by bright blue rivers. Plateaus with trees ring the valley behind invisible barrier blocks that nobody can pass; the portal hall lies in the wall behind them, reached through a cut in the ring.

Rivers and lakes cover `arena.terrain.waterPercent` of the interior (default 15, `0` disables them); in the desert they form oases, always at least two blocks of sand away from the quicksand. New arenas capture these values like lava arenas.

Quicksand has no collision: whoever steps in sinks to its bed and walks on it slowly. Near the shore the head stays free; further out it is submerged, and air runs out as when drowning. To get out, push against the side of the next shallower row or the shore while holding jump. Mobs avoid quicksand. Under `[arena.environment.quicksand]` in `lightning.toml`, `walkSpeedPercent` sets the walking speed on the bed (default 25), `sinkSpeedBlocksPerSecond` how fast entities sink (1.0), and `climbSpeedBlocksPerSecond` how fast they climb out (1.0).

A lightning arena has a weather stage that only changes its look and sound. New arenas are sunny, and the stage is saved with the arena. Operators standing in a lightning arena can see its stage with `/sheeper arena weather` and set it with `/sheeper arena weather <sunny|wind|darkened|rain|storm>`; each change blends in over about ten seconds. Each stage adds to the ones before: `wind` brings the sound of wind; `darkened` adds a cloud cover, darker light, and denser haze; `rain` adds rain; `storm` adds harmless lightning with thunder outside the playable area (on the forest's peaks, on the rainbow's wall, in the desert's quicksand, and into the void). In the desert, a sandstorm haze replaces the rain; in the void, `darkened` and `rain` add nothing to the wind. Each layout has its own haze, from bluish in the forest and on the island to sandy in the desert and pitch black in the void, and a ground mist gathers in the forest's valley, densest at its bottom and thinner up to its highest level. While the sky is clear, a morning sun shines over the island, an afternoon sun over the desert, and an early afternoon sun over the forest; the cloud cover and the sandstorm hide them. Over the rainbow the colored sky stays behind the clouds, the rain falls in rainbow bands, and every bolt has a bright color of its own. Each layout has a quiet soundscape of wind under the weather's sounds; the void is silent like the lava void, with the same dark violet ash rain and only a rare eerie sound. At the edge, the fog takes the sea's deep blue or the quicksand's brown near the ground and reaches through the island's clear sea to its floor. `arenas.lightning.fog.hazeDensityMultiplier` and `arenas.lightning.tint.strengthMultiplier` in `config/sheeper-client.toml` adjust them locally.

### Water arena

A Water Core (`sheeper:water_core`) opens a water arena through the same wool portal as the Lava Core. For now the core is only available in the Sheeper tab of the Creative inventory and by command, for example `/give @s sheeper:water_core`. The portal turns into a translucent blue-green surface with a splash of water and bubbles. The portal's protection and collapse, `/sheeper seed`, and `/sheeper arena return` work as for the lava arena; area and layout settings live under `[arena]` in `<world>/serverconfig/sheeper/water.toml` with the same meaning as in `lava.toml`.

A water arena is flooded with real water down to its depth, the blocks from the surface down to the deepest point of the floor: each new arena draws it from `arena.randomMinWaterDepthBlocks` to `arena.randomMaxWaterDepthBlocks` (20–32, default 20–32; equal values give a fixed depth). Water arena codes end with the depth and the air vent density, for example `Riff@12000@reef@24@50`; with `arena.altar.limitToRandomRanges = true` the depth must lie within the random range.

Each water arena is one of five closed layouts, drawn from the seed among those enabled with `arena.layouts.reefEnabled`, `hallEnabled`, `grottoEnabled`, `voidEnabled`, and `rainbowEnabled` (all on by default; if none is, the reef is used):

- **Reef**: a lagoon in a rock shell under a vaulted roof on a few pillars, open to the sky in a few holes, with corals, kelp, and seagrass around a sandy clearing in a low ring of reef rock. A stone-brick tunnel leads down from the portal hall to a landing at the water.
- **Sunken hall**: a flooded ruin of stone bricks, calcite, and aged copper, with pillars on a grid of bays, fallen pillars, a few pockets of air under the ceiling, and a sunken fountain ring in the middle. The portal hall lies halfway down the water behind a dry opening in the end wall.
- **Grotto**: a flooded cave of chambers under a rock ceiling that hangs into the water, with pillars, dripstone, a few domes of air, and a ring of boulders and dripstone around the middle, lit only by glow lichen, sea pickles, and glow berries. The portal hall lies halfway down the water behind a dry opening in the cave wall, framed by sea lanterns.
- **Void**: a round arena of open water with no surface, where small floating plateaus of dark rock drift at different heights in its lower half, their tops a seabed of sand, gravel, and clay with corals, kelp, and seagrass, lit by sea pickles and sea lanterns. Around the arena a ring of water darkens into pitch black; in its outer five blocks players in Survival or Adventure mode drown at once, whatever protects their breath, and an invisible wall closes it off. Sheeper mobs stop at the arena's edge. The portal hall lies in a floating rock at the edge, halfway down the water, and a flooded stairway leads into the open water.
- **Rainbow**: the grotto built of wool in every color (see [Rainbow layouts](#rainbow-layouts)), with bright blue water, pillars and boulders in rainbow bands, and wool posts in place of dripstone; its glow lichen, sea pickles, and glow berries stay, its plants do not.

Nobody can climb out of the water except by the way to the portal; the fog veil lies one block of dry ground before the water. Under water every player sees 64 blocks from the moment of diving in; in the void, as far as the render distance under a light haze. A full air bar lasts `arena.environment.airSupplySeconds` under water (default 40, vanilla 15; applies at once). Air vents buried in the floor send up a constant column of bubbles: a player in it regains air quickly and rises gently. `arena.environment.airVents.densityPercent` sets how many vents new arenas get (default 50; `0` places none, `100` one per 300 blocks² of floor, fewer where the floor offers no room). The void has no air but its vents: each plateau gets at least one, and its density is at least 10, also in codes and at the altar.

The reef is clear and blue-green, with a late afternoon sun over its roof and shafts of daylight falling through its holes; the sunken hall is dimmer and greenish; the grotto is dark; the void lies in a black-blue haze. Under water each layout has its own sounds, from the reef's soft current to the hall's distant metal and the grotto's hollow rumble, while the void is silent but for a rare eerie sound; above the water drops and lapping waves sound, on the reef also wind, and the portal hall only hears muffled water. `arenas.water.fog.hazeDensityMultiplier` (the haze in the air and the shafts of light) and `arenas.water.tint.strengthMultiplier` (light and haze colour) in `config/sheeper-client.toml` adjust them locally.

### Rainbow layouts

Every element has a rainbow layout among its own. It builds on one of the element's layouts, but every surface is arena wool in large, soft patches of all sixteen colors, while generated forms such as rock formations, pillars, and boulders are stacked in rainbow bands; bridges, stairs, and railings are wool slabs, stairs, and walls. Arena wool looks and sounds like wool but never burns and cannot be mined or obtained. Lava, water, geysers, air vents, light sources, and the portal keep their look, and all three share one portal hall of colored wool behind a white barrier.

Rainbow arenas are brighter than the others: liquid color streaks keep reshaping across a cloudless sky, a sheep's head in shifting wool colors takes the sun's place, and the haze cycles through the rainbow, as does the water fog under water, also with shader packs. `arenas.rainbow.colors.animated = false` in `config/sheeper-client.toml` shows them in fixed colors. Instead of an ambience a cheerful note block melody plays in the arena and a calmer waiting tune in the portal hall, quieter under water; lightning arenas add their weather sounds, lava arenas only the sounds of their lava and geysers. The melody plays in the ambient sound category and pauses the game's music meanwhile; `arenas.rainbow.sound.musicEnabled = false` silences it and lets the game's music play there as in other arenas.

### Arena altar

Craft an Arena Altar (`sheeper:arena_altar`) from any elemental core above three Sheeper wool above three obsidian. Right-click it and place a core in its slot to see and change the arena the core opens:

- **Seed**: a number or any text. A core without a code shows the server's defaults with a freshly drawn seed.
- **Area**: 2,500–20,000 blocks² in steps of 500, or only the element's random range with `arena.altar.limitToRandomRanges = true`. A value outside the random range is marked yellow: such arenas come only from configured cores.
- **Layout**: `Random` or a layout the player has unlocked.
- **Element values**: for lava the lava share, the lava forms, and the geyser density; for lightning the water share; for water the depth (marked like the area) and the air vent density. The crater lake share comes only with a pasted code.
- **Code**: the full arena code. The icon next to it copies it; pasting a code takes all its values.

Hovering a value's label explains it, the `?` button briefly explains how the altar works, and the line below the values lists the pending changes. Applying costs one experience level per changed value, the lava forms together count as one, and nothing in Creative mode. The altar keeps no cores: closing the screen returns the core to the inventory. Several players can use one altar at once, each with their own core; the altar shows the core of the player who has used it longest. If the server has switched off a lava form or geysers that a core uses, the altar says so and removes them for free when applying.

A player unlocks a layout by entering an arena of it, whoever opened it. A core keeps a locked layout it already carries, but cannot be switched to one. The unlocks are hidden advancements in the **Arena Layouts** tab. Operators can manage them with `/sheeper layouts unlock <targets> <lava|lightning|water> <layout|all>`, `/sheeper layouts lock …` with the same arguments, and `/sheeper layouts list <target>`. With `arena.layouts.unlockRequired = false` in `arenas.toml` every player can choose every enabled layout. Layouts disabled on the server cannot be chosen.

### Shared arena rules

Water and Lightning both build a local arena. An opening wave pushes players outward without dealing damage. The sides slow players crossing in either direction, and the arena recedes after defeat.

- Combat begins after crossing the inner edge. Leaving the arena ends participation.
- Indirect attacks use their owner's current arena permission. Creative players can hurt the boss without joining the fight.
- Maximum health scales with peak simultaneous participation while preserving the boss's remaining health percentage.
- With recovery enabled, an empty arena lets the boss heal after a grace period. Full healing resets the fight.
- Both bosses can dodge incoming projectiles when they have time and room to react.

### Water Sheeper

- Swim in a virtual underwater arena that leaves terrain intact. Enter from above or from the sides, and leave through the sides.
- Air drains more slowly than in ordinary water. Bubble fountains restore air and give a gentle lift.
- The boss circles players, fires water projectiles, and pushes players who stay too close. It uses bubble form to dodge or slip through narrow openings.
- A warned water beam tracks its target. Staggered mines burst and send out pushing waves.
- **Maelstrom** pulls swimmers inward, then sends a damaging wave outward. The outer rim offers safety, and the boss is vulnerable after impact.

### Lightning Sheeper

- Rain, wind, and thunder fill a storm arena. Warned lightning strikes can electrify connected water and ignite leaves.
- The boss moves and dodges in lightning form. Melee hits while it crackles or charges can shock the attacker.
- Lightning rows, expanding ground rings, roaming tornadoes, and tracking fans force players to keep moving.
- **Lightning Rod** electrifies the ground during its final barrage. Glowing spheres intercept lightning and shelter players until the charge fades.

## Explosive wool and carpets

- Shears safely harvest placed Sheeper wool and carpets. Other tools can trigger a blast and destroy the block.
- Fire, redstone, and explosions can prime Sheeper wool. Primed wool can set off nearby TNT and other wool.
- Grounded creatures trigger explosive carpets. Sneaking lets players cross safely.

## Sheeper mutton

- Adult Sheeper can drop raw mutton. Cook it in a smoker. Fire, furnaces, and campfires can make it explode.
- Eating it raw causes damage and knockback. Cooked meat grants speed while still dealing periodic damage.
- Both effects can be lethal. Milk clears them.

## Configuration

| File | What it controls |
| --- | --- |
| `<world>/serverconfig/sheeper/general.toml` | Regular Sheeper, spawning, breeding, wool, carpets, and mutton |
| `<world>/serverconfig/sheeper/arenas.toml` | Rules shared by all arenas, such as the share of special layouts, whether layouts must be unlocked, and whether configured cores are limited to the random ranges |
| `<world>/serverconfig/sheeper/lava.toml` | Lava Sheeper, lava arena area, layouts, lava forms, and geysers |
| `<world>/serverconfig/sheeper/water.toml` | Water boss settings, arena rules, attacks, and their enable switches; water arena area, depth, layouts, air vents, and air supply |
| `<world>/serverconfig/sheeper/lightning.toml` | Lightning boss settings, attacks, and their enable switches; lightning arena area, layouts, water share, and quicksand |
| `config/sheeper-client.toml` | Local fog, visuals, particles, sound volumes, and the rainbow layouts' sky animation and melody |

The client settings can also be changed in game: the Config button of Sheeper in the Mods list opens a screen with every option of `config/sheeper-client.toml`, its explanation on hovering the label; changes apply at once as each option describes and are saved when the screen closes. In multiplayer, the server controls gameplay settings and each client controls its presentation. Durations use seconds and damage uses health points.

Each world loads its gameplay files on startup. Forge also applies file changes it detects while the world is running. Reopen the world or restart the server to ensure saved edits are loaded. Boss size and maximum health update on subsequent server ticks. Arenas retain the layout they captured, and timers captured when an action starts keep their current countdown. Clients receive live arena and boss updates through the game's existing synchronization.

## Development

Use JDK 17 and the included Gradle wrapper.

| Command | Purpose |
| --- | --- |
| `./gradlew build` | Build the mod JAR in `build/libs/` |
| `./gradlew verifyMod` | Build, validate resources and the release JAR, check the GameTest tooling, and run all JUnit tests and GameTests |
| `./gradlew verifyPullRequest` | Run the same checks as `verifyMod`, but only a fixed core set of GameTests |
| `./gradlew test` | Run the JUnit tests for isolated logic (no server is started) |
| `./gradlew listGameTests` | List all GameTests with their groups (no server is started) |
| `./gradlew verifySelectedGameTests -PgameTest=<tests> -PgameTestGroups=<groups>` | Run only the selected GameTests; either parameter may be omitted |
| `./gradlew runClient` | Launch the development client |

Tests are split by what they need: JUnit tests in `src/test/java` cover isolated logic such as codecs, arena grid allocation and encounter state without a server; GameTests in `src/gameTest/java` cover behavior that needs a running Minecraft server. Visuals, sound, game feel and balancing are checked manually. The `test` task fails if no JUnit test was executed, and `verifyMod` checks that neither test code nor test libraries end up in the release JAR.

Pull requests run `verifyPullRequest`. The full suite (`verifyMod`) runs in a manually started workflow and before every release draft; run `./gradlew verifyMod` locally before opening a pull request. The core GameTests of `verifyPullRequest` are listed in `gradle/verification.gradle`.

GameTests use a fresh, controlled test world: a flat world with seed 0 and no structures, defined by the `server.properties` that the Gradle tasks write into the run directory (`gradle/verification.gradle`). Results are written to `build/reports/gametest/results.xml`; targeted runs and `verifyPullRequest` write to `build/reports/gametest-selected/` instead and never replace `verifyMod`.

Fingerprint GameTests (`lava_layouts_match_their_fingerprints`, `lightning_…`, `water_…`) compare every arena layout's blocks, biomes and gameplay data at fixed seeds with the references in `src/gameTest/resources/arena_fingerprints/`, so any change to a layout's output fails them and names the layout, sample and region. On a failure they write the actual fingerprints to `build/reports/gametest-selected/arena-fingerprints/`; a deliberate change is accepted by copying the lines of the changed layouts over their references.

Scheduled test actions run in a fixed order: by tick, and in registration order within a tick (`TickScheduler`). `GameTestContext.awaitCondition` waits for a condition within an explicit tick window and reports the condition, window and state on timeout. `./gradlew checkGameTestTooling` verifies selection, scheduler and test world setup without starting a server.

A run does not stop at the first failed test: every scheduled test is executed, then the Gradle task evaluates the complete report and fails if any required test failed, is missing or did not finish. The failure message lists the expected, executed, passed, failed, skipped and not executed counts and the name and message of each failed test; full details remain in the report and in the server logs (`build/gametest/run/logs/`, or `build/gametest-selected/run/logs/` for targeted runs). An unexpected exception in a test counts as a failure of that test. Only a server crash, an infrastructure error or the task timeout abort the run, and then the missing report fails the task.

Each test ends by restoring the settings it changed, including the weather, and by releasing every arena it reserved. Tests of the `arena` and `portal` groups start only after the arenas of earlier tests have been cleaned up and with an empty arena registry, so their results do not depend on the execution order.

## License

See [LICENSE](LICENSE) for the MIT license and [FORGE_LICENSE.txt](FORGE_LICENSE.txt) for the Forge license and third-party notices.
