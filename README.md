# Kaleidoscope Tavern: Food Safety

English · [简体中文](README.zh-CN.md)

<p align="center"><img src="src/main/resources/food_safety_logo.png" alt="Wine Fox recording makers while stomping grapes" width="256"></p>

Food Safety is a NeoForge add-on for Kaleidoscope Tavern. It records who made your grape juice, carries those shares into wine and cocktails, and adds two blocks for managing juice batches.

## Installation

| Requirement | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.248 or newer in the 21.1 series |
| Kaleidoscope Tavern | 1.2.x for NeoForge 1.21.1. Tested with 1.2.0 |
| Java | 21 |

Put the add-on and Tavern JARs in `mods` on the client and server. JEI 19.57.x on the client shows both machine categories. Create and KubeJS are optional. Create: Gears and Tavern adds wine fluids that the machine taps can bottle.

## Makers and shares

The pressing tub tracks makers by the amount of juice they actually produce. Players and Touhou Little Maid maids are tracked individually by UUID. The tooltip shows the name saved when the juice was pressed, including on offline-mode servers. Other creatures are grouped by entity type.

Juice made while wearing footwear counts toward the batch volume. With default settings it adds no maker, so two makers who each contributed 250 mB to a 1,000 mB batch each show 25%. Existing juice with no maker record is treated the same way. When a blend exceeds the configured limit, the smallest shares are removed and their shares are divided proportionally among the retained makers. The unsigned share is preserved.

The item tooltip shows the total maker count in the heading and lists up to three makers. Craft a signed drink with a regular book or a blank Create clipboard to get the full list. The original drink stays in the crafting grid.

In Jade's standard tank display, each signed fluid shows the highest-share maker and the total maker count next to the fluid name. This works for any tank that supplies the fluid's components to Jade.

## Machines and bottling

| Machine | Inputs | Output |
| --- | --- | --- |
| Juice Mixer | Two 1,000 mB tanks. Any face except the orange front accepts fluid or lets you recover inputs. | 2,000 mB tank. Draw from the orange front. |
| Juice Filter | One 1,000 mB tank. Feed from any face except the teal front. | 1,000 mB tank. Draw from the teal front. |

- The mixer takes equal volumes from both inputs. The default unit is 250 mB per side, and each operation processes as many whole units as will fit. The fluid and all components other than makers must match. An existing output can accept more only when it matches the new output, including makers. Incoming fluid first tops up an input with the same components, or, if no input matches, fills an empty tank. When the matching tank is full, further fluid of that batch is refused.
- The filter transfers as much as fits and strips the maker component. It waits if the output is full or the cleaned fluid would be incompatible with what's already there.
- In JEI, open **Uses** on either machine to see the built-in rules illustrated with four grape juices. The mixer examples use default settings. The filter shows a 1,000 mB example. Server-specific KubeJS rules can change the actual process.
- Right-click either machine's top with a full bucket to add liquid or an empty bucket to retrieve a full bucket from the input. Take processed liquid from the colored front with a Tavern tap. Pipes can still use the sided connections in the table.
- Place a **Tavern pressing tub, open brewing barrel, or empty bottle block** directly below the tap, then right-click the tap or trigger it with redstone. Each activation sends up to 1,000 mB of grape juice into the tub or barrel, preserving makers. The barrel follows Tavern's usual filling rules. Bottles accept water or a supported drink from a filling recipe.

When Create is installed, machine taps use the active Create filling recipes that turn a Tavern empty bottle into one guaranteed placeable Tavern drink. The recipe determines the amount and the resulting bottle, including its quality. For example, Create: Gears and Tavern can fill a bottle of reserve wine from 250 mB.

With Create installed, a Mechanical Mixer can also blend two batches already in its Basin. Each cycle takes 250 mB from each input tank and produces 500 mB. The fluid and all other components must match, and the maker records must differ. One batch can be unsigned. The output keeps the other components and combines maker shares by volume. Existing Create recipes take priority. In JEI, look in **Mixing** for examples using the four Tavern grape juices. Hover over each slot to see its example shares.

The Mechanical Mixer can also remove maker records from a signed drink item. Add charcoal and a signed juice bucket, bottled drink, or cocktail to the Basin. Each cycle returns one drink with its other components intact. The charcoal stays in the Basin for reuse. Examples are listed under **Mixing** in JEI.

## Brewing and cocktails

Tavern's brewing barrel needs **4,000 mB**. When pouring grape juice from a bucket or bottle, batches combine if the fluid and all components other than makers match. The barrel weights each maker's share by the amount it accepts, including unsigned juice. Pumps, pipes, and machine taps can fill an empty barrel or top it up with juice whose components match exactly, including makers. Close the lid to brew. Tavern's built-in grape juice recipes carry makers into the finished wine, including wine bottled at a tap.

The shaker adds the maker contributions from all three slots for built-in recipes and Tavern's fallback cocktail. Different wines can contribute to the same cocktail. Each contribution is the ingredient's volume multiplied by its maker's share. The shaker adds these amounts for each maker and divides by the 250 mB serving size. Two fully signed 250 mB bottles from the same maker contribute 500 mB to the cocktail, shown as 200%.

For both the barrel and the shaker, Food Safety checks the matched recipe ID and compares the active JSON definition with the one in the installed Tavern JAR. A third-party recipe with a new ID or a changed definition under a built-in ID follows its own output logic, without automatic maker inheritance. An identical copy of a built-in definition still qualifies.

Maker ratios are stored in millionths, with 1,000,000 representing 100%. Bottling and fluid transfer retain that ratio. Older saved shares are converted when loaded.

## Configuration and scripting

The mod keeps both configuration files in `config/kaleidoscope-tavern-food-safety/`. On startup it moves each older configuration from the root of `config/` if its new path is empty. If both paths exist, the mod uses the file in the new directory and leaves the older copy in place.

Edit `config/kaleidoscope-tavern-food-safety/common.toml` on the server or in your single-player instance, then restart.

| Setting | Default | Allowed values |
| --- | --- | --- |
| `provenance.maxMakers` | 16 | 1–128, maximum makers retained during a blend |
| `provenance.recordWithBoots` | false | Whether footwear still allows maker recording |
| `mixer.unitMillibuckets` | 250 | 1–1000 mB per input for each mixing unit |

Existing maker lists remain readable after lowering the limit. The next blend uses the new limit.

### Maker effects

Edit `config/kaleidoscope-tavern-food-safety/maker-effects.json` on the server or in your single-player instance. If the file is missing, the mod creates it with default rules. Open a world or run `/reload` to load the file. KubeJS is optional for configured effects.

```json
{
  "example:rabbit_juice": {
    "drinks": ["kaleidoscope_tavern:grape_bucket"],
    "maker": "minecraft:rabbit",
    "minimumShare": 0.25,
    "effect": "minecraft:jump_boost",
    "ticks": 600,
    "amplifier": 1
  }
}
```

Each key is a unique namespaced rule ID. This example grants Jump Boost II for 30 seconds when rabbits contribute at least 25% of the grape juice.

| Field | Value |
| --- | --- |
| `drinks` | A list of item IDs, `*` wildcards such as `kaleidoscope_tavern:*grape_bucket`, or item tags such as `#tavern_juice_provenance:alcoholic_drinks`. Any match among the supported drinks qualifies. An empty array or `["*"]` matches every supported drink. |
| `maker` | An entity type ID, `minecraft:player/<UUID>` for a specific player, or `touhou_little_maid:maid/<UUID>` for a specific maid. Without a UUID suffix, those two type IDs match all players and all maids respectively. An existing bare UUID still matches that UUID regardless of type. |
| `minimumShare` | Inclusive ratio, where `0.25` is 25%. Use `0` for any positive contribution. Concentrated cocktails can exceed `1.0`. |
| `effect` | Registered status effect ID. |
| `ticks` | Positive integer duration. There are 20 ticks per second. |
| `amplifier` | Integer from 0 to 255. `0` is level I. |

Use the player's UUID as recorded by the server, including the offline-mode UUID on offline servers. A typed selector requires a recorded entity type. Use a bare UUID for older maker records that contain only a UUID.

Invalid entries are skipped with a warning in the server log. If the file cannot be read or parsed as a JSON object, the server uses an empty list and logs the error.

The server loads the configured list before running `server_scripts`. Scripts can change the active list in memory, and the server syncs it to JEI's Barefoot Treading category. Each rule with matching drinks has one recipe entry. Its output slot cycles through the matching drinks and shows configured item tags on hover. Reloading server scripts restores the configured list from disk before running the scripts again. See the [KubeJS API guide](docs/kubejs.md) for runtime rule edits, machine recipes, and drink callbacks.

## Building from source

Use Java 21 and run the Gradle wrapper from the repository root. The build compiles against local Tavern, KubeJS, Rhino, JEI, Jade, and Create JARs.

```powershell
.\gradlew.bat build "-PtavernJar=D:/mods/kaleidoscopetavern-1.2.0-neoforge+mc1.21.1.jar" "-PkubejsJar=D:/mods/kubejs-neoforge-2101.7.2-build.368.jar" "-PrhinoJar=D:/mods/rhino-2101.2.7-build.85.jar" "-PjeiJar=D:/mods/jei-1.21.1-neoforge-19.57.0.451.jar" "-PjadeJar=D:/mods/Jade-1.21.1-NeoForge-15.10.6.jar" "-PcreateJar=D:/mods/create-1.21.1-6.0.10.jar"
```

Find the release JAR in `build/libs`. For local development, you can set `gameModsDir=D:/path/to/instance/mods` in `local.properties`. A successful `build` then overwrites the installed add-on JAR and removes copies under its old filenames. Use `-PtavernJar` to select a different 1.2.x build explicitly.

Run `.\gradlew.bat runGameTestServer` with the same dependency settings to run the in-game tests. Test data stays in `run-gametest`. To exercise the Create pipeline, pass `-PcreateTestJars=<jar paths>` with Create and its required runtime dependencies, separated by the platform's path separator.

See the [changelog](CHANGELOG.md) for release changes.
See the [release information](docs/release.md) for the project listing and GitHub Actions workflow.
