# Magic and Technology: Trailer Build

A small slice of your mod, built only so you can film a trailer. It is **not** the full mod. It targets **Minecraft 1.20.1 with Forge** (the same setup as Tune Control).

> **Honest note:** this code was written without being able to compile it against Minecraft's real code. I checked the Forge event and network calls against Forge's own source and ran a syntax check, but I could not check every Minecraft method name. If the build prints an `error:` line, copy it to Claude and it will be fixed quickly. The first real test in a game has not happened yet either.

---

## What is in it

| From your design docs | What you get in the game |
|---|---|
| Rank ladder, rank particles | Every player and every monster has a rank-colored particle aura. Iron grey, Bronze bronze-brown, Silver white, Gold gold, Diamond cyan, Transcendent rainbow. |
| Monsters have ranks | Monsters get a rank from their species, with occasional stronger or weaker ones. Normal spawns stop at Gold until a Gold+ player is within 128 blocks. Higher ranks have more health and hit harder. |
| Bigger only above the species limit | A monster far above its species' normal rank is drawn bigger and gets a bigger hitbox. Players never change size. |
| Breakthrough | Setting a player's rank higher plays a title, a shockwave of rank-colored rings, and lightning from Diamond up. |
| World Potential and World Magic Level | Rolled once from the world seed and saved. `/mtm world` shows them. Magic Level makes Mana Accumulators fill faster. |
| 30 essences, weighted by environment | Essence Orb: right-click to awaken one. Method C, medium influence, any essence can appear anywhere. Special essences add a lightning strike. |
| Rank disguise (rune route) | The Disguise Circle changes the aura you show. Mobs not above the shown rank are fooled and drop their target. Higher-ranked mobs see through it. |
| Rune system | A Rune Book holding five diagram scrolls. Drawing is a Trace-Walking style minigame: memorize the runes shown in colour on a 3x3, 7x7 or 10x10 temple, then place them from memory with the Sand Bag. Each scroll's runes make its effect. Mana Accumulators on the marked spots power it. No blocks are placed for the runes. |
| Tech machines and wires (invented, placeholders) | Ten machines (generators, an energy cube, processors, an incinerator) and three wire tiers. Wires carry power from generators to machines. Looks borrowed from GregTech, Mekanism, AE2 and Create. |

## What is NOT in it (on purpose)

- **Technology beyond the trailer.** Your docs define no tech tiers, machines, energy units or recipes, so the tech in this build is invented to look good on camera (see **Tech machines and power** below). The machine recipes are a hand-written table in `tech/Recipes.java`, and JEI shows them (see **JEI** below). Get the machines from the creative tab or `/mtm kit`.
- **Free rune combining.** Runes can be placed on a temple, but only the five scroll arrangements are recognised. The invisible-explosive trap is the Trap Diagram.
- Monster growth over time, party difficulty, mob memory of disguises, near-death breakthroughs, config options.

---

## Part 1: One-time setup

If you already built Tune Control you have Java 17 and IntelliJ. This mod needs its **own** MDK folder, separate from Tune Control.

1. Download the **Forge MDK for 1.20.1** (https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html, "Download Recommended", **Mdk**). Unzip it into a new folder, for example `Documents/magictech`.
2. In that MDK, **delete the whole folder** `src/main/java/com/example`.
3. **Copy this zip's `src` folder** into the MDK and choose "merge/replace". This adds `com/magictech/...` and replaces `META-INF/mods.toml` and `pack.mcmeta`.
4. Open `gradle.properties` in the MDK and change **only** these lines:

```
mod_id=magictech
mod_name=Magic and Technology
mod_version=0.1.0
mod_group_id=com.magictech
mod_authors=YourNameHere
mod_description=Trailer build of the Magic and Technology mod.
```

Leave the Minecraft and Forge version lines alone. `mod_id` must be exactly `magictech`.

## Part 2: Try it

1. In IntelliJ choose **File > Open**, pick the MDK's `build.gradle`, "Open as Project", and wait for the Gradle sync.
2. In a terminal in the project folder run `gradlew.bat runClient` (Windows) or `./gradlew runClient` (Mac/Linux).
3. Make a **Creative** world with **cheats on** (the `/mtm` commands need them).
4. Open the **Magic & Technology** tab in the creative inventory, or type `/mtm kit`.

To build a normal mod file, run `gradlew build`; the `.jar` appears in `build/libs/`.

---

## JEI (recipe viewer), for you and the testers

JEI is optional. The mod runs the same without it. With JEI installed, each processor gets its own recipe page: the inputs on the left, the arrow, the output on the right. The Electric Smelter is on JEI's furnace page. The JEI code was checked against JEI's 1.20.1 API source, but it has not been run in a game yet.

**Using it:** hover an item and press **R** to see how to make it, or **U** to see what it is used for. Click a machine's icon in JEI to see every recipe that machine runs.

**For you (dev setup), once:**

1. In the MDK's `gradle.properties`, add this line:

```
jei_version=15.20.0.130
```

2. First, check the ForgeGradle version. In the MDK's `build.gradle`, the `plugins { }` block must have `id 'net.minecraftforge.gradle' version '[6.0.22,6.2)'` (the 6.x line that the 1.20.1 MDK uses). ForgeGradle 7 has no `fg.deobf`, so if it is 7.x, change it to that. Then add the repository next to the existing ones, and these two lines inside the `dependencies { }` block:

```
repositories {
    maven { url = "https://maven.blamejared.com" }
}

dependencies {
    implementation fg.deobf("mezz.jei:jei-${minecraft_version}-forge-api:${jei_version}")
    runtimeOnly fg.deobf("mezz.jei:jei-${minecraft_version}-forge:${jei_version}")
}
```

3. Run `gradlew.bat runClient` again. Gradle downloads JEI the first time. Do **not** also copy the JEI jar into `run\mods` for `runClient`. A jar copied there is not remapped for the dev client, and JEI crashes on startup.

**For the testers** (the built game, not `runClient`): put the JEI jar `jei-1.20.1-forge-15.20.0.130.jar` in the `mods` folder, next to the Magic and Technology jar. Get it from https://www.curseforge.com/minecraft/mc-mods/jei/files/7920915 (Forge 1.20.1).

## Items

| Item | Use |
|---|---|
| **Rune Book** | Holds up to five scrolls. Right-click the ground to project the selected scroll. **Sneak + right-click:** select the next scroll. **Hold a scroll in your other hand and right-click the book** to file it. Right-click the book in the air with an empty other hand to take the selected scroll out. |
| **Starter Book** | Given once, the first time you join a world. Right-click it to read the guide: ranks, essences, drawing diagrams, the tech and the commands. Esc closes it. |
| **Diagram Scrolls (5)** | Trap Diagram (3x3), Launch Circle (3x3), Disguise Circle (7x7), Healing Ring (7x7), Anomaly Circle (10x10). Each one is a temple of rune spots. |
| **Sand Bag** | Hold a rune in your other hand and right-click the top of a block on a rune spot to place it. Right-click a placed spot with an empty other hand to take the rune off. Sneak + right-click shows the score. Nothing is used up and nothing is left in the world. |
| **Mana Accumulator** | Place it on a **magenta** spot. It collects mana slowly. The Anomaly Circle needs two. |
| **Charged Mana Accumulator** | Same thing, full of mana (creative tab or `/mtm kit`). Use this for filming. |
| **Rune items (10)** | One for each rune: Explosion, Invisibility, Jump, Speed, Mind, Light, Life, Plant, Chaos and Lightning. Hold one in your other hand and use the Sand Bag on a rune spot. Stacks to 16. Get them with `/mtm runes give`. |
| **Essence items (31)** | One item per essence, each with its own texture and name (Time Essence, Space Essence, Fire Essence and so on). Right-click to absorb it; the item is used up and the essence is yours. Special essences add a lightning strike. You can absorb at most 4 different essences: a fifth is refused and the item stays in your hand. You can carry at most 4 essences at once (essence items and Essence Orbs together). |
| **Essence Orb** | Right-click to absorb a random essence from the area around you (same limit of 4). Also fuels the Essence Reactor. |
| **Tech machines (10)** | Place them, then right-click to open the machine's screen. Put items in the input slots, watch the energy bar and status, and take the output from the slot on the right. See **Tech machines and power**. |
| **Copper, Steel and Bronze Wire** | Place them to link generators and machines. |
| **Steel and Bronze Ingot** | Output of the Alloy Smelter. |

Right-click a placed Mana Accumulator to read its mana and which diagram it found.

## Commands (`/mtm`, also `/magictech`; press Tab for suggestions)

| Command | What it does |
|---|---|
| `/mtm kit` | Gives you everything above, plus one of every tech machine, 64 of each wire and 16 steel and bronze ingots. |
| `/mtm rank set <targets> <rank>` | Sets rank on players or monsters. Ranks: `inferer` (monsters), `iron`, `bronze`, `silver`, `gold`, `diamond`, `transcendent`. |
| `/mtm spawn <rank> <entity> [count]` | Spawns ranked monsters in front of you, e.g. `/mtm spawn diamond minecraft:zombie 3`. |
| `/mtm disguise <targets> <rank\|hidden\|off> [minutes]` | Changes the aura you show. |
| `/mtm essence give <players> <essence>` | Awakens a chosen essence (all 31 in the Tab list), ignoring the absorb limit. Also `roll` and `clear`. |
| `/mtm essence spawn [count] [radius]` | Drops essence items (Time, Space and so on) on the ground around you: `count` 1 to 64 (default 1), within `radius` 1 to 24 blocks (default 6). Each one is rolled where it lands. You can only pick up four at a time. The chat lists the tally. |
| `/mtm world`, `/mtm world potential 1-6`, `/mtm world magic 1-5` | Shows or overrides the world properties. |
| `/mtm diagram draw <trap\|launch\|disguise\|healing\|anomaly>` | Draws a whole diagram where you look: every rune on its spot at once (great for time-lapse). Place the accumulators on the magenta spots. |
| `/mtm diagram project <id>`, `/mtm diagram clear` | Hologram without the book, and remove it. |
| `/mtm mana fill` | Fills every Mana Accumulator within 12 blocks. |
| `/mtm status` | Your rank, disguise, essences and the world properties. |
| `/mtm runes check` | Runs the rune logic's self-check and the five scroll checks, and prints each check as PASS or FAIL. Needs no world, so you can run it in any world. |
| `/mtm runes give <rune\|all> [count]` | Gives rune items: 1 to 16 of one rune, or `all` for one of each. |
| `/mtm book give <players>` | Gives the Starter Book again. |
| `/mtm book reset <players>` | Players get a Starter Book on their next join (the first-join gift is once per player). |
| `/mtm book check` | Checks the Starter Book's text and its page-splitting self-test. Prints PASS or FAIL for each. |

---

## Tech machines and power

The design docs leave technology open, so everything in this section is invented to make a good trailer shot. The looks borrow from GregTech, Mekanism, Applied Energistics 2 and Create. The rules are mine.

**How power works**

- Generators and Energy Cubes push energy into the wires they touch. Machines take it from the same wires.
- Wires and machines connect to any neighbour that is a wire or holds power. Wire arms show the connections.
- A network is only as fast as its slowest wire. A Copper Wire network carries at most 32 E per tick, however strong the generator.
- A machine that gets too little energy stalls until more arrives.
- Every machine has a screen. Right-click it to open. The energy bar on the left fills as power arrives (hover it for the numbers), the arrow between the slots shows craft or fuel progress, and the status line says what the machine is doing. Input slots only take what that machine can use. Shift-click moves items between the screen and your inventory.

| Machine | Role | Look | What it does (placeholder numbers) |
|---|---|---|---|
| Combustion Dynamo | Generator | Mekanism | Burns any furnace fuel (coal, wood, ...). 20 E per tick while burning. |
| Solar Array | Generator | Mekanism | 8 E per tick in daylight when it can see the sky. Nothing at night. |
| Essence Reactor | Generator | AE2 | Burns one essence (an essence item or an Orb) every 400 ticks for 80 E per tick. The strongest source. |
| Energy Cube | Storage | Mekanism | Holds 50,000 E and gives it back to the grid when it has some. |
| Macerator | Processor | GregTech | Cobblestone to gravel, gravel to sand, raw iron or gold to 3 nuggets, bone to 3 bone meal. 12 E per tick. |
| Electric Smelter | Processor | GregTech | Smelts anything vanilla can smelt. 8 E per tick. |
| Compressor | Processor | Mekanism | 9 iron, gold, copper, diamond, emerald, coal, redstone or lapis into one block. 10 E per tick. |
| Alloy Smelter | Processor | GregTech | Iron + coal makes Steel Ingot. Gold + copper makes Bronze Ingot. 16 E per tick. |
| Mixer | Processor | Create | Sugar + egg makes cake. Blaze powder + gunpowder makes 3 fire charges. 12 E per tick. |
| Incinerator | Incinerator | Create | Burns one item from its slot every 10 ticks, 10 E per item. |

| Wire | Carries | Look |
|---|---|---|
| Copper Wire | 32 E per tick | Copper |
| Steel Wire | 128 E per tick | Grey steel |
| Bronze Wire | 512 E per tick | Pale gold |

## Trailer shot list

Before filming: `/time set midnight` (zombies and skeletons burn in daylight), `/gamerule doMobSpawning false`, and press **F5** for third person so the aura shows.

1. **Rank ladder.** `/mtm rank set @s iron`, then bronze, silver, gold, diamond, transcendent one after another. Each one plays the breakthrough shockwave.
2. **Size comparison.** `/mtm spawn iron minecraft:zombie` and `/mtm spawn diamond minecraft:zombie`. The Diamond one is drawn much bigger and has a cyan aura. Add `/mtm spawn transcendent minecraft:zombie` for the rainbow one.
3. **Essence reveal.** Use an Essence Orb, or `/mtm essence give @s fate` for a Special one with a lightning strike. For a quick batch, `/mtm essence spawn 5 8` drops five essence items around you; hover one to read its name, then right-click it. You can only carry four at once.
4. **Rune drawing.** Hold the Rune Book and right-click the ground to project the selected scroll. For 6 seconds the runes show in their colours on their spots; then they vanish. Get the runes with `/mtm runes give <rune>` (or `all`), hold one in your other hand, and right-click a rune spot with the Sand Bag to place it. A cyan sparkle means it is on the right spot; a red puff means it is not. Right-click a placed spot with an empty other hand to take the rune off. For the fast version, `/mtm diagram draw anomaly` places every rune at once.
5. **Accumulator.** Place a Charged Mana Accumulator on the magenta centre spot. If the runes score 80% or more, the chat says the diagram was recognised, the runes glow, and a shockwave rolls out. If the score is under 80%, the chat says how close it was.
6. **Disguise.** Draw the `disguise` diagram (7x7), place the accumulator on the centre, stand in the circle and throw a **gold ingot** in. Then `/mtm spawn gold minecraft:skeleton 5` and `/mtm spawn silver minecraft:zombie 5`: they lose interest. Finish with `/mtm spawn diamond minecraft:zombie`: it sees through the disguise. Other ingots: iron, copper (Bronze), quartz (Silver), diamond, nether star (Transcendent), ink sac (hide the aura).
7. **Invisible trap.** Draw the `trap` diagram and place the accumulator. The accumulator block vanishes and its runes stop showing. Spawn a zombie, run it across the circle, and it blows up. The person who placed the trap never sets it off.
8. **Anomaly finale.** Draw the `anomaly` diagram (10x10, a rune in the centre), place a Charged Mana Accumulator on each of the two magenta spots on the outer ring, then throw **rotten flesh** (zombie), **bone** (skeleton), **gunpowder** (creeper), **spider eye**, **ender pearl** or **blaze rod** into the circle. After a 5 second countdown with lightning, a Diamond-rank monster tears through, bigger than normal.
9. **Power.** Place an Essence Reactor (`/mtm kit` has the orbs) and four Macerators next to a run of Copper Wire. Right-click the reactor, put an essence in its slot, then right-click each Macerator and put cobblestone in its input. The reactor can only push 32 E per tick through copper, so some Macerators sit idle. Break the copper, lay Bronze Wire along the same path, and all four run at full speed. Open a Macerator to watch its energy bar and progress arrow.

---

## Things I had to make up (the design docs leave them open)

Treat all of these as placeholders you can change:

- Rank colors other than "Bronze is bronze-brown", and the look of each aura.
- The species table (Zombie Iron, Creeper Bronze, Enderman Silver, Blaze Gold, Warden Diamond, and so on), "species limit = base rank + 1", the health and damage multipliers, and the size curve.
- World Potential 1 to 6 (mapped to the highest normal monster rank), World Magic Level 1 to 5, their weights, and 2 mana per second per Magic Level.
- Essence scan radius (6 blocks), affinity points, and the diminishing returns. The weights are your **unapproved** rarity proposal, kept exactly as written, including Growth in Mythic.
- The five scrolls (your docs leave the catalog open): their temple sizes (3x3 for Trap and Launch, 7x7 for Disguise and Healing, 10x10 for Anomaly), which two runes each one uses, mana costs (Trap 200, Launch 150, Disguise 300, Healing 250, Anomaly 800; accumulator holds 1000), the Launch and Healing effects, the ingots, the 5 minute disguise, and the 5 second anomaly. The Anomaly Circle is a trailer prop based on "magical anomalies can spawn higher-rank monsters"; your docs do not define it as a rune effect.
- **Drawing (a Trace-Walking style minigame).** Borrowed from Koopa Trace-Walking in Super Mario Odyssey (memorize a shape, then walk it from memory, then get a score). Here: a 6 second memorize window (the runes shown in colour), cyan and red feedback as each rune is placed, and an 80% pass mark. Each scroll has two runes, so 80% means both on the right spots and nothing extra. The recognition check runs when the accumulator is placed. The runes live in the server's memory, not in the world. Build on **flat ground**.
- **Tech (all of it).** Energy units (E and E per tick), the list of machines and their roles, the looks, every recipe, the wire rates (32, 128 and 512), the buffer sizes, the 400-tick Essence Reactor burn, the Combustion Dynamo's 20 E per tick, the Solar Array's 8 E per tick, and the Incinerator's 10 E per item. The screen layout, colors and status text are placeholders too. Your docs define none of these.

## Troubleshooting

- **Build prints `warning:` or `Note: ... deprecated`:** harmless. Only `error:` stops it.
- **`/mtm` says unknown command:** cheats are off, or the mod did not load. Check the Mods list.
- **The accumulator says the drawing is not recognised:** it needs 80% or more. Every rune must be on its spot, and a wrong rune or an extra rune costs points. Right-click the wrong spot with an empty other hand to take the rune off, then place the right one. Build on flat ground.
- **The Anomaly Circle says it needs 2 accumulators:** place one on each magenta spot on the outer ring. The first one recognises the drawing, and the second joins it.
- **My drawing vanished:** drawings are not saved. A server restart clears them, and an unplaced drawing is dropped if you walk more than 64 blocks away. Project the scroll and draw it again.
- **Trap does nothing:** you placed it, and the owner is immune. Use a zombie.
- **Aura particles too busy in first person:** use F5, or `/mtm disguise @s hidden` for a clean shot.
- **Nothing happens at night with monsters:** `/gamerule doMobSpawning false` also stops natural spawns, which is intended. Use `/mtm spawn`.
- **A tech machine does nothing:** right-click it to open the screen and read the status line. It needs a wire or direct contact with a generator, and it needs an item in its input slot. A Combustion Dynamo or Essence Reactor also needs fuel.
- **JEI shows no magic-tech recipes:** check that JEI is in the Mods list. If Gradle cannot find `jei-1.20.1-forge-api`, open https://maven.blamejared.com/mezz/jei/jei-1.20.1-forge-api/ and set `jei_version` to the newest `15.20.0.x` listed there.
- **Gradle says `Could not find method deobf()` on extension `fg` of type `ForgeGradleExtensionImpl`:** your build uses ForgeGradle 7, which has no `fg.deobf`. In `build.gradle`, set the `net.minecraftforge.gradle` plugin to `version '[6.0.22,6.2)'`, then run again. If it still fails, send the `plugins { }` block from your `build.gradle`.
- **`runClient` crashes with `NoSuchMethodError` in JEI or MezzConfig (`Component.m_...`):** the game log names `ModLauncher naming: mcp`, and a JEI jar in `run\mods` was not remapped. Delete every JEI and `mezz_config` jar from `run\mods`, keep only the Gradle lines from the JEI section, and run again. The Magic and Technology mod itself loads fine; the crash comes from JEI's startup.
