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

- Spawn it with its spawn egg or `/summon sheeper:lava_sheeper`. It is hostile, sheep-sized, and immune to fire and lava.
- It pursues players, then circles and fires when it has a clear shot. Its fire projectiles ignite players and stop at solid blocks.
- Touching it sets players alight without damage.
- It sprays lava sparks. Most are visual; an occasional hazardous spark ignites a player it hits and can set fire to the block it lands on, unless `mobGriefing` is off or the terrain is protected.

Settings in `lava.toml`: health, follow range, and speed under `[mob]`, the attack under `[mob.attacks.projectile]`, the sparks under `[mob.sparks]`. `mob.igniteSeconds` sets the burn duration of projectiles, sparks, and contact (`0` disables all three).

### Lava Core

A Lava Sheeper killed by a player rarely drops a Lava Core (`sheeper:lava_core`), which opens a [lava arena](#arenas). The chance is `mob.drops.coreChancePercent` (default 5) plus `mob.drops.coreLootingBonusPercent` per Looting level (default 2), at most 100 percent, for mobs that die afterwards. The core is fire- and lava-resistant, stacks to 64, and has no recipe.

## Water Sheeper

- Spawn it with its spawn egg or `/summon sheeper:water_sheeper`. It is hostile, sheep-sized, never drowns, and swims as freely as it walks on land. A fresh [water arena](#water-arenas) starts with a round of them.
- It pursues players, then circles and fires weak water shots with a slight knockback when it has a clear line.
- It does not back away. If you stay right beside it, it pushes you away without damage.
- In void and rainbow arenas it takes on their colors.

Settings in `water.toml`: health, follow range, and speed under `[mob]`, the shot under `[mob.attacks.projectile]`, the push under `[mob.attacks.pushback]` (`radiusBlocks = 0` disables it).

### Water Core

A Water Sheeper killed by a player rarely drops a Water Core (`sheeper:water_core`), which opens a [water arena](#arenas). The chance settings and defaults are those of the [Lava Core](#lava-core), in `water.toml`. The Water Sheepers that a water arena starts with never drop one.

## Elemental bosses

| Boss | Summon command | Where |
| --- | --- | --- |
| Water: [Leviaram, King of the Abyss](#leviaram-king-of-the-abyss) | `/summon sheeper:leviaram`; comes by itself in a fresh water arena | Only inside a ready [water arena](#arenas) |
| Lightning | `/summon sheeper:lightning_sheeper` | Anywhere; builds a local arena |

Each boss has an elemental appearance and its own health bar, size, and health settings. Shared fight rules:

- Indirect attacks use their owner's current arena permission. Creative players can hurt the boss without joining the fight.
- Maximum health scales with the number of players and keeps the boss's remaining health percentage.
- With recovery enabled, an empty fight lets the boss heal. Full healing resets the fight.
- Both bosses dodge incoming projectiles when they have time and room to react.
- The boss bar is purple in void layouts and pink in rainbow layouts, otherwise in the boss's own color.

Leviaram fights in an arena of its element. Summoned in a water arena that is ready and has no living boss, it starts that arena's encounter and its fight at once; anywhere else, also in the portal temple, it is removed at once, and nearby operators see the reason in the chat. With nobody to fight, for example only players in Creative, it waits for its next fight instead. Defeating it wins the arena; until the portal then collapses, another summon starts a new encounter there.

A fresh water arena brings Leviaram by itself, once:

1. **Water Sheepers:** when the first player arrives, six Water Sheepers (`boss.preRound.mobCount` in `water.toml`, 0–20) are spread over the arena. No fight runs yet, so everyone may come and go.
2. **Vortex:** with every one gone, a harmless vortex of bubbles in the middle grows. After every kill Leviaram screams in the distance, louder each time.
3. **Appearance:** once all are gone and a player is outside the portal temple, the vortex swells, fills the players' air, pulls them to the middle, and turns them around the boss as it takes shape. Then it bursts and pushes them away. None of this hurts, and the boss is invulnerable until it is over. The entry window already runs.

Summoning Leviaram during the round ends it and skips the appearance.

The rules of its fight:

- **Rest zone:** the portal temple behind the barrier. Players there are safe and not in the fight; a player still touching the barrier is.
- **Entry window:** for 30 seconds from the fight start new players may join. Afterwards only the players in the fight stay in, and nobody else can enter. A player who leaves the running fight, by the barrier, the return portal, logging out, or a [rescue](#rescue-instead-of-death), stays out until it ends.
- **Barrier:** invisible and without effect while no fight runs. During a fight it shows as fog: lighter to players who may still join, denser to everyone else. Fighters pass outwards slowed; players shut out cannot pass inwards. Near the barrier a fighter is warned that leaving locks them out.
- **Recovery:** when every fighter has left, entry locks at once. The boss swims back to its home zone, the middle of its layout, and heals. Entry reopens once it is there and fully healed, at least 5 seconds later.
- **Next fight:** the boss then waits in its home zone. A hit, an approach to 16 blocks, or 10 seconds of a player in the arena start the next fight.
- **Health:** every distinct player who joins the fight adds `boss.healthScaling.additionalPlayerPercent` of the base health, also one replacing a player who left, until the boss has fully recovered. Scaled health may exceed Minecraft's limit of 1024; the boss then takes damage and healing in proportion, so its bar shows the true percentage.

The Lightning Sheeper still builds a local arena around itself:

- An opening wave pushes players outward without damage. The sides slow players crossing in either direction, and the arena recedes after defeat.
- Combat begins after crossing the inner edge. Leaving the arena ends participation.
- Health scales with the peak number of simultaneous players; an empty fight heals after a grace period.

### Leviaram, King of the Abyss

An underwater serpent and sunken king: an upright upper body with a collar of wet wool and a golden shoulder guard, a ram's head with overgrown horns and a broken crown, a trident, and a tail of five segments with a crest, gold rings, and a fin.

- Swims only in the arena's water, but targets players at the surface, on land, and in the air. The arena's air vents restore air and give a lift.
- The boss circles players while it attacks and slips through narrow openings as a cloud of bubbles.
- **Attacks:** volleys of four to six water projectiles alternate with a water beam. Chance decides which comes first, at the start of the fight and after each special attack. After four to six of these attacks it uses a special attack. A volley goes at one player; the beam picks a different player if it can. Both need a clear line, so terrain gives cover. When it finds no player it can hit for 10 seconds, that counts as two attacks, so hiding does not hold back the special attacks.
- **Projectiles:** its left arm stretches out to the side before every throw, while the projectile forms in its hand.
- **Water beam:** a ball of water grows at the trident's tip for a second. Then the beam follows its target for 4 to 6 seconds, while the boss swims at half speed and does not dodge.
- **Tail:** every part of the body can be hit. Hits on the last remaining segment sever it once they have removed 6 percent of the boss's maximum health. Each lost segment slows the boss, lengthens the pause between its dodges, and weakens its tail spin. The tail regrows only when the boss fully recovers.
- **Dodge:** it slithers out of a projectile's way and takes no damage meanwhile.
- **Tail spin:** staying within 5.5 blocks of its body or tail for 2 seconds triggers a spin that damages and knocks away everyone in reach, downward if they are below it. Leaving or taking cover resets the time.
- **Trident strike:** without a tail it strikes with its trident instead, only at the player who has stayed close the longest. Getting out of reach or behind cover before the thrust avoids it.

Special attacks come in random order, never the same one twice in a row:

- **Mines** appear around the arena one after another, burst, and send out pushing waves.
- **Water orb:** the boss stands still and forms an orb above its raised trident for 2 seconds. Then 16 beams wander from it through the arena for 10 seconds without aiming at anyone. Terrain gives cover. The boss does not dodge until the beams end.
- **Maelstrom:** the boss swims to the arena's center, circles there, and rises while its vortex pulls swimmers inward, taking no damage. Then it tips over, dives, and rams its trident into the ground, which sends a damaging wave outward. From the impact on it can be hurt again, and it stays in place until it has pulled the trident out.

**Death:** the arena is won with the last hit. The body slumps, sinks to the ground, and lies there for about 2 seconds before it dissolves into bubbles from tail to head.

**Special layouts** change only its look and voice; hitboxes, damage, and warnings stay the same:

- **Void:** scales, glow, and everything its attacks show are purple. Its voice echoes.
- **Rainbow:** colorful scales, a friendly face, and an unbroken crown. Every projectile, mine, and orb beam has its own color, and the colors run through the water beam and the maelstrom. Its voice is high and bright.

### Lightning Sheeper

- Rain, wind, and thunder fill a storm arena. Warned lightning strikes can electrify connected water and ignite leaves.
- The boss moves and dodges in lightning form. Melee hits while it crackles or charges can shock the attacker.
- Lightning rows, expanding ground rings, roaming tornadoes, and tracking fans force players to keep moving.
- **Lightning Rod** electrifies the ground during its final barrage. Glowing spheres intercept lightning and shelter players until the charge fades.

## Arenas

An elemental core opens an arena of its element in the dimension `sheeper:arenas`. Each arena has a seed, an area, and a layout.

### Opening an arena

1. Build a ring of 14 Sheeper wool blocks in the Overworld: 4 wide and 5 high including the corners, in any colors, with an empty opening of 2 by 3 blocks.
2. Right-click a frame block with a core. The core is used up, except in Creative mode. If something is wrong, an action bar message says what.
3. Stay in the opening while the first visit builds the arena.

| Core | Portal surface and sound |
| --- | --- |
| Lava Core | fire charge |
| Lightning Core (`sheeper:lightning_core`) | dark violet storm surface struck by a harmless bolt, thunder crack |
| Water Core (`sheeper:water_core`) | blue-green surface with bubbles, splash |

The surfaces are translucent.

Lava and Water Cores drop from [Lava](#lava-core) and [Water Sheepers](#water-core). Lightning Cores are for now only in the Creative tab or by command, for example `/give @s sheeper:lightning_core`.

Players using the same portal share its arena and return next to it. They arrive in a portal cave in front of a return portal. A fog veil seals the cave: players pass slowly, mobs and projectiles stay out. Operators can return stuck players with `/sheeper arena return <targets>`.

#### Rescue instead of death

Nobody dies in an arena behind a portal (not in the Lightning Sheeper's local arena). A deadly hit of any kind, a fall into the void, or `/kill` carries the player to the arrival in front of the return portal instead, and nothing is dropped. The rescued player has half health, no harmful effects, no fire, frost or lack of air, at least three shanks of food, and takes no damage for 3 seconds. A Totem of Undying in hand is used first, as usual, and keeps the player where they are. A player rescued from a running boss fight is out of it. The death message, followed by the rescue, goes to the players in the same arena only, portal cave included, as long as `showDeathMessages` is on.

In `arenas.toml`, `arena.rescue.hardcoreEnabled` (default `false`) decides whether players in hardcore worlds are rescued or die as hardcore intends; `arena.rescue.killCommandEnabled = false` (default `true`) lets `/kill` kill.

### Random arenas and arena codes

- A core without changes opens a random arena: a random seed, an independently drawn layout, and an area from the seed between `arena.randomMinArea` and `arena.randomMaxArea` (default 8,000–14,000 blocks²; equal values give a fixed area).
- Random layouts are drawn among those enabled with `arena.layouts.<layout>Enabled` (all on by default; with none enabled, the mountains, forest, or reef).
- Void and rainbow layouts are special and rarer: `arena.layouts.specialPercent` in `arenas.toml` sets their share (default 15, `0` never, `100` always while one is enabled). `arena.layouts.specialShareEnabled = false` makes every enabled layout equally likely.
- A configured core carries an arena code, `<seed>@<area>@<layout>@<element values>`, for example `Vulkan@12000@island@15@5@lrp@40`. The seed is a number or any word, the layout its English name in lower case or `random`. The tooltip lists the values, the advanced tooltip (F3+H) the code.
- `/sheeper seed` in an arena shows its element, seed, and code; click the code to copy it. A core carrying it recreates the arena.
- New arenas capture the element's terrain settings, so the same code gives a different landscape where they differ. A code without an area also follows the world's config. An existing portal keeps its layout.
- Codes keep working in later versions as long as the same layouts are enabled, the settings match, and the update does not deliberately change the layout.

A configured core is refused with a message, and left unchanged, if its layout is disabled, its area lies outside 2,500–20,000, or it uses a lava form or geysers the server has switched off. With `arena.altar.limitToRandomRanges = true` in `arenas.toml` the area (and a water arena's depth) must lie within the element's random range instead.

### Arena altar

Craft an Arena Altar (`sheeper:arena_altar`) from any elemental core above three Sheeper wool above three obsidian. Place a core in its slot to see and change the arena it opens:

- **Seed**: a number or any text. A core without a code shows the server's defaults with a fresh seed.
- **Area**: 2,500–20,000 blocks² in steps of 500, or only the element's random range with `arena.altar.limitToRandomRanges = true`. Yellow marks a value outside the random range, which only configured cores give.
- **Layout**: `Random` or a layout the player has unlocked.
- **Element values**: lava share, lava forms, and geyser density for lava; water share for lightning; depth (marked like the area) and air vent density for water. The crater lake share comes only with a pasted code.
- **Code**: the full arena code. The icon copies it; pasting a code takes all its values.

Hover a label for an explanation; the `?` button explains the altar. The line below the values lists the pending changes. Applying costs one experience level per changed value (the lava forms count as one), nothing in Creative mode. Switched-off lava forms or geysers are removed for free. Closing the screen returns the core. Several players can use one altar at once, each with their own core.

A player unlocks a layout by entering an arena of it. A core keeps a locked layout it already carries, but cannot be switched to one. Unlocks are hidden advancements in the **Arena Layouts** tab. Operators manage them with `/sheeper layouts unlock <targets> <lava|lightning|water> <layout|all>`, `/sheeper layouts lock …`, and `/sheeper layouts list <target>`. With `arena.layouts.unlockRequired = false` in `arenas.toml` every enabled layout can be chosen.

### Portal protection and collapse

- A portal resists explosions, fire, pistons, and mobs, also while nobody is inside. Its wool cannot be ignited, its surface cannot be mined in Survival.
- Every frame block takes 10 seconds to mine. Mining one deactivates the portal and gives up its arena: with shears the frame drops its wool; with anything else every portal block explodes as in the collapse and drops nothing.
- In Creative mode, breaking a portal block removes only that block and the surface; the rest stays plain Sheeper wool. The same happens when a command or another mod changes a portal block.
- None of this is possible while players are in the arena, or after a victory until the portal has collapsed.
- After a registered boss is defeated, the entrance closes and visitors have up to 90 seconds to return, unless a newly summoned boss starts the next encounter and reopens it. Then the portal collapses over five seconds: each second a harmless blast pushes nearby players back, and at the end every portal block explodes. Each nearby player or mob is hurt and pushed once (`wool.unsafeMiningExplosionStrength`, `0` disables it); no other block breaks and nothing drops.

### Lava arenas

Every lava arena has a lava crater lake in the center, rock formations, and decoration. Settings are in `<world>/serverconfig/sheeper/lava.toml`.

- **Mountains**: a caldera enclosed by rim mountains with lavafalls; the portal cave lies in the range.
- **Island**: a hilly island with an obsidian shore in a deep lava sea that fades into fog, with floes, sea stacks, and rock islands beyond an invisible bound. The portal cave lies in mountains on one side that sink into the sea.
- **Cave**: a cave under a layered rock ceiling with openings, lavafalls, stalactites, weeping vines, and pillars. Its wall opens in bays of lava sea that fade into fog.
- **Void**: a plateau of dark rock above the void with a crumbling edge, leaning or broken spires, and floating debris out of reach. Whoever falls over the edge is [rescued](#rescue-instead-of-death) to the portal cave; Sheeper mobs stop at it. The portal cave lies in a floating rock, joined to the plateau by a rock arch.
- **Rainbow**: the mountains built of wool (see [Rainbow layouts](#rainbow-layouts)), with a flatter floor on three terraces, rock formations in rainbow bands, and geysers as wool vents with colored steam.

Terrain:

- `arena.terrain.craterLakePercent`: the crater lake's share of the floor (default 5).
- `arena.terrain.lavaPercent`: share of the remaining floor covered by side lakes, rivers with rock bridges, and puddles (default 15, `0` none). Every pool has a flush shore to climb out.
- `arena.terrain.lakesEnabled`, `riversEnabled`, `puddlesEnabled`: the forms the server allows. A disabled form is left out of random arenas and new cores. Rivers run along a mountain wall, so only in the mountains and the cave.
- `arena.environment.geysers.densityPercent`: geysers in percent of the densest spacing of one per 100 blocks² (default 40; `0` none).

Geysers steam lightly and erupt irregularly. After a stronger hiss, a fountain hurts every player above it once and launches them up; Fire Resistance halves the damage. Under `[arena.environment.geysers]`:

- `minIntervalSeconds`, `maxIntervalSeconds`: rest between eruptions (default 32–80).
- `warningSeconds` (1.5, `0` none), `eruptionSeconds` (2), `damage` in health points (4), `launchHeightBlocks` (4.5, `0` none). They apply from each geyser's next phase.
- `enabled = false` places no geysers, locks the altar's geyser density at 0, refuses cores with geysers, and stops existing geysers.

Haze, reddish light, ash, and ambient sounds fill the arena, darker in the cave. A heat haze lies over the floor of the mountains, the island, and the cave. Around the island the fog glows orange above the lava sea. The void is silent but for a rare eerie sound, with a thin dark violet ash rain.

### Lightning arenas

Settings are under `[arena]` in `<world>/serverconfig/sheeper/lightning.toml`. Codes end with the water share, for example `Blitz@12000@desert@15`.

- **Forest**: an alpine valley enclosed by mountains, with a spruce forest around a clearing with a stone circle.
- **Island**: an island alone in the open sea that fades into fog, with the portal cave in a rock in the sea.
- **Desert**: a sand desert with oases and sandstone pillars, surrounded by quicksand up to the fog; the portal lies in a sandstone temple ruin in the quicksand.
- **Void**: a devastated plateau above the void with obsidian pillars and dark trees. Whoever falls over the edge is [rescued](#rescue-instead-of-death) to the portal cave.
- **Rainbow**: a wool valley (see [Rainbow layouts](#rainbow-layouts)) on three low levels with round trees, flowers, fallen logs, stones, a stone circle of concrete monoliths, and bright blue rivers. Plateaus with trees ring it behind invisible barriers; the portal hall lies in the wall behind them.

`arena.terrain.waterPercent` sets the share of rivers and lakes (default 15, `0` none). In the desert they form oases at least two blocks from the quicksand.

Quicksand has no collision: entities sink to its bed and walk on it slowly. Near the shore the head stays free, further out it is submerged and air runs out. To get out, hold jump against the next shallower row or the shore. Mobs avoid quicksand. Under `[arena.environment.quicksand]`: `walkSpeedPercent` (default 25), `sinkSpeedBlocksPerSecond` (1.0), `climbSpeedBlocksPerSecond` (1.0).

Each arena has a weather stage that only changes its look and sound. New arenas are sunny; the stage is saved with the arena. Operators in the arena see it with `/sheeper arena weather` and set it with `/sheeper arena weather <stage>`; changes blend in over about ten seconds. Each stage adds to the ones before:

1. `sunny`
2. `wind`: the sound of wind.
3. `darkened`: a cloud cover, darker light, and denser haze; the sun and the vanilla clouds fade out.
4. `rain`: rain, in the desert a sandstorm, over the rainbow in rainbow bands.
5. `storm`: harmless lightning with thunder outside the playable area (forest peaks, rainbow wall, desert quicksand, into the void); over the rainbow every bolt has its own color.

The void has neither clouds nor rain, so only `wind` and `storm` change it. Each layout has its own haze and a quiet soundscape of wind; the forest's valley also holds a ground mist. The void is silent like the lava void. At the edge, the fog takes the sea's deep blue or the quicksand's brown near the ground.

### Water arenas

Settings are under `[arena]` in `<world>/serverconfig/sheeper/water.toml`. Water arenas are flooded with real water. Their depth, from the surface to the deepest floor, is drawn from `arena.randomMinWaterDepthBlocks` to `arena.randomMaxWaterDepthBlocks` (20–32). Codes end with the depth and the air vent density, for example `Riff@12000@reef@24@50`.

- **Reef**: a lagoon in a rock shell under a vaulted roof on pillars, open to the sky in a few holes, with corals, kelp, and seagrass around a sandy clearing. The portal temple opens onto the water at the waterline.
- **Sunken hall**: a flooded ruin of stone bricks, calcite, and aged copper with pillars, fallen pillars, a few air pockets under the ceiling, and a sunken fountain ring. The portal temple lies halfway down the water behind a dry opening.
- **Grotto**: a flooded cave of chambers under a hanging rock ceiling, with pillars, dripstone, a few air domes, and a ring of boulders, lit only by glow lichen, sea pickles, and glow berries. The portal temple lies halfway down the water behind a dry opening.
- **Void**: open water with no surface, where small plateaus of dark rock and obsidian with a seabed float in the lower half. A ring of water around it darkens into pitch black; in its outer five blocks players in Survival or Adventure drown at once, whatever protects their breath, and are [rescued](#rescue-instead-of-death) to the portal temple; an invisible wall closes it off. Sheeper mobs stop at the arena's edge. The portal temple lies in a floating rock at the edge, with a flooded stairway into the water.
- **Rainbow**: the grotto built of wool (see [Rainbow layouts](#rainbow-layouts)), with bright blue water, pillars and boulders in rainbow bands, and wool posts instead of dripstone.

- The portal lies at the end of a temple in ruins, built of its layout's blocks: a corridor with candles in niches, a hall with two flights of stairs, and a second corridor. The seed decides what has crumbled; the way through always stays clear.
- A broken stone tablet with glowing signs hangs in the temple's hall, straight ahead of the arrival. Look at it from within three blocks, and its signs turn into a hint at what to do in the arena.
- Nobody can climb out of the water except by the way to the portal.
- Under water every player sees 64 blocks at once; in the void, up to the render distance.
- `arena.environment.airSupplySeconds`: how long a full air bar lasts (default 40, vanilla 15; applies at once).
- Air vents in the floor send up bubbles that restore air quickly and lift gently; in the void the bubbles are purple. Minecraft's particle setting thins them out, but always leaves enough to find the vents. `arena.environment.airVents.densityPercent` sets their number (default 50; `0` none, `100` one per 300 blocks²). The void has no other air: every plateau gets at least one vent, and its density is at least 10.

The reef is clear and blue-green with shafts of daylight through its roof, the hall dimmer and greenish, the grotto dark, the void black-blue. Each layout has its own sounds under and above water.

### Rainbow layouts

Every element has a rainbow layout based on one of its others. Every surface is arena wool in large patches of all sixteen colors; rock formations, pillars, and boulders are stacked in rainbow bands, and bridges, stairs, and railings are wool slabs, stairs, and walls. Arena wool looks and sounds like wool but never burns and cannot be mined or obtained. Lava, water, geysers, light sources, and the portal keep their look; the air vents' bubbles rise in all colors. The portal cave is of colored wool too: a hall for lava and lightning, a temple in ruins for water.

- Color streaks reshape across a cloudless sky, with a sheep's head in changing wool colors as the sun.
- The haze, and under water the water fog, cycle through the rainbow.
- A cheerful note block melody plays in the arena (a calmer one in the portal cave) in the ambient sound category and pauses the game's music.

## Visuals and shader packs

The arena visuals work without shaders, with OptiFine (also its internal shader), and with shader packs in OptiFine or Oculus. A shader pack is detected automatically.

- **Clouds**: vanilla clouds float over the lightning forest, island, and desert and over the reef, following the game's cloud setting. The lava mountains and island and the rainbow layouts have none.
- **Sun**: each sky with a sun has its own time of day, and its sun stands where vanilla's would: lightning island 9:00, forest 14:00, desert about 15:25, reef 16:00. The rainbow keeps noon.

With a shader pack (not OptiFine's internal shader):

- Packs get each arena's time of day, so their shadows fall away from its sun. The cave and void layouts get midnight, so the moon lights them instead of full sunlight.
- The reef's light shafts are hidden, as packs draw their own (`arenas.water.lightShafts.mode`).
- The rainbow sky, and at 60 percent the lava mountains' and island's sky, are drawn over the pack's sky; the pack's clouds do not show there.
- The rainbow's water fog keeps its colors over the pack's water fog.
- The lightning weather also darkens the pack's light. The pack's clouds vanish and return abruptly with the cloud cover instead of fading.
- Known limits: the lightning island's edge fog ends at the sea's surface instead of reaching the sea floor. A pack's own tilt of the sun's path can shift the shadows north or south.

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
| `<world>/serverconfig/sheeper/arenas.toml` | Rules shared by all arenas: special layout share, layout unlocks, limiting configured cores to the random ranges, the rescue in hardcore worlds and from `/kill` (`arena.rescue.hardcoreEnabled`, `arena.rescue.killCommandEnabled`), the bosses' entry window (`boss.entryWindow.enabled`, `boss.entryWindow.seconds`) |
| `<world>/serverconfig/sheeper/lava.toml` | Lava Sheeper; lava arena area, layouts, lava forms, and geysers |
| `<world>/serverconfig/sheeper/water.toml` | Water Sheeper; the round of Water Sheepers before the boss (`boss.preRound`); water boss with its body (`boss.body`: severing the tail and its effect on speed), attacks (`boss.attacks`: number of attacks between two special attacks, special attacks on or off), recovery, and health scaling (`boss.healthScaling.exceedHealthLimit` lifts the 1024 limit); water arena area, depth, layouts, air vents, and air supply |
| `<world>/serverconfig/sheeper/lightning.toml` | Lightning boss and its attacks; lightning arena area, layouts, water share, and quicksand |
| `config/sheeper-client.toml` | Local visuals, particles, and sound volumes |

The server controls gameplay settings; each client controls its own presentation. Durations use seconds, damage uses health points.

Client settings can also be changed in game: the **Config** button of Sheeper in the Mods list opens a screen with every client option, explained when hovering its label. Changes apply at once and are saved when the screen closes. The arena options:

| Key in `config/sheeper-client.toml` | Default | Effect |
| --- | --- | --- |
| `arenas.lava.fog.densityMultiplier` | 1.0 | Haze and heat haze in lava arenas (0–3, `0` hides them) |
| `arenas.lava.tint.strengthMultiplier` | 1.0 | Light and haze color in lava arenas (0–2, `0` neutral) |
| `arenas.lightning.fog.densityMultiplier` | 1.0 | The boss storm's fog (0–3) |
| `arenas.lightning.fog.hazeDensityMultiplier` | 1.0 | Haze of the layouts and their weather, including the forest's mist (0–3); the edge fog stays |
| `arenas.lightning.tint.strengthMultiplier` | 1.0 | Light and fog color of the layouts and their weather (0–2) |
| `arenas.lightning.particles.windLineDensityMultiplier` | 2.0 | Background wind lines (0–3) |
| `arenas.lightning.sound.rumbleVolumeMultiplier` | 0.6 | Ambient thunder (0–4) |
| `arenas.water.fog.hazeDensityMultiplier` | 1.0 | Haze in the air and the reef's light shafts (0–3) |
| `arenas.water.tint.strengthMultiplier` | 1.0 | Light and haze color of the water layouts (0–2) |
| `arenas.water.lightShafts.mode` | `AUTO` | Reef light shafts: `AUTO` only without a shader pack, `ON`, `OFF` |
| `arenas.rainbow.colors.animated` | `true` | Changing colors of the rainbow sky, haze, water fog, boss attacks, and air vents' bubbles; `false` shows fixed colors |
| `arenas.rainbow.sound.musicEnabled` | `true` | The rainbow melody; `false` plays the game's music instead |

Each world loads its gameplay files on startup; Forge also applies changes it detects while the world runs. Reopen the world or restart the server to be sure edits are loaded. Boss size and maximum health update on the next server ticks. Arenas keep the values they captured, and running timers keep their countdown.

## Development

Use JDK 17 and the included Gradle wrapper.

| Command | Purpose |
| --- | --- |
| `./gradlew build` | Build the mod JAR in `build/libs/` |
| `./gradlew verifyMod` | Build, validate resources and the release JAR, check the GameTest tooling, and run all JUnit tests and GameTests |
| `./gradlew verifyPullRequest` | Like `verifyMod`, but with a fixed core set of GameTests (listed in `gradle/verification.gradle`) |
| `./gradlew test` | Run the JUnit tests (no server) |
| `./gradlew listGameTests` | List all GameTests with their groups (no server) |
| `./gradlew verifySelectedGameTests -PgameTest=<tests> -PgameTestGroups=<groups>` | Run only the selected GameTests; either parameter may be omitted |
| `./gradlew checkGameTestTooling` | Check test selection, scheduler, and test world setup (no server) |
| `./gradlew runClient` | Launch the development client |

Pull requests run `verifyPullRequest`. `verifyMod` runs in a manually started workflow and before every release draft; run it locally before opening a pull request.

Tests:

- JUnit tests (`src/test/java`) cover isolated logic such as codecs, arena grid allocation, and encounter state. The `test` task fails if no test ran.
- GameTests (`src/gameTest/java`) cover behavior that needs a running server. They run in a fresh flat world with seed 0 and no structures, set up by the `server.properties` that the Gradle tasks write (`gradle/verification.gradle`).
- Visuals, sound, game feel, and balancing are checked manually.
- `verifyMod` checks that no test code or test library ends up in the release JAR.

GameTest runs:

- Results go to `build/reports/gametest/results.xml`; targeted runs and `verifyPullRequest` write to `build/reports/gametest-selected/` and never replace `verifyMod`'s. Server logs are in `build/gametest/run/logs/` or `build/gametest-selected/run/logs/`.
- A run executes every scheduled test, then fails if any required test failed, is missing, or did not finish. The message lists the counts and each failed test with its message. An exception in a test fails that test; only a server crash, an infrastructure error, or the timeout aborts the run.
- Scheduled actions run by tick, and in registration order within a tick (`TickScheduler`). `GameTestContext.awaitCondition` waits within an explicit tick window and reports the condition, window, and state on timeout.
- Each test restores the settings it changed, including the weather, and releases its arenas. Tests of the `arena` and `portal` groups start with an empty arena registry, so their results do not depend on the order.
- Fingerprint GameTests (`lava_layouts_match_their_fingerprints`, `lightning_…`, `water_…`) compare every layout's blocks, biomes, and gameplay data at fixed seeds with `src/gameTest/resources/arena_fingerprints/` and name the changed layout, sample, and region. On a failure they write the actual fingerprints to `build/reports/gametest-selected/arena-fingerprints/`; to accept a deliberate change, copy the changed layouts' lines over their references.

## License

See [LICENSE](LICENSE) for the MIT license and [FORGE_LICENSE.txt](FORGE_LICENSE.txt) for the Forge license and third-party notices.
