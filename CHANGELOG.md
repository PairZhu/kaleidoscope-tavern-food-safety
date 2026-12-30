# Changelog

English · [简体中文](CHANGELOG.zh-CN.md) · [README](README.md)

## 0.1.55

- Keep both config files in `config/kaleidoscope-tavern-food-safety/` and migrate existing files on startup.

## 0.1.54

- Load initial maker effects from a standalone JSON config. KubeJS can add, remove, update, and query active rules without saving to disk.

## 0.1.53

- KubeJS can replace or remove maker effects by rule ID while the game is running. JEI updates when the rules change.

## 0.1.52

- Maker effects registered by a running KubeJS event now sync to online players and refresh JEI's Barefoot Treading recipes without a reload.

## 0.1.51

- Added larger arrows on both sides of the mixer and filter pointing toward the outlet face.

## 0.1.50

- Centered the mixer and filter's round outlets and added paired direction markers.

## 0.1.49

- Simplified the mixer and filter outlet textures and removed the arrows.

## 0.1.48

- Maker displays append maid UUID prefixes directly to names. Crafted maker lists show effect durations after a space.

## 0.1.47

- Barefoot Treading previews face forward with a slight turn and tilt.

## 0.1.46

- Barefoot Treading uses Wine Fox for maid category previews and the real model for individual maids loaded on the client or stored in the local player's inventory.
- Individual maid names in maker displays include the first four characters of their UUID.

## 0.1.45

- Barefoot Treading pairs grapes with their matching juice buckets, aligns the pressing tub and maker preview with the output, and places the maker and effect labels below their slots.

## 0.1.44

- Barefoot Treading loads player skins for UUID-based rules through Minecraft's skin service, with a default player skin as a fallback.

## 0.1.43

- Maker lists and JEI display effect durations as minutes and seconds and omit the level for level I effects.

## 0.1.42

- Crafted maker lists show each maker's share and matching declarative drink effects on separate lines.

## 0.1.41

- Declarative maker effects now apply at the exact share threshold. A zero threshold matches any positive contribution by the specified maker.
- Barefoot Treading shows the localized entity name and threshold condition.

## 0.1.40

- Fixed Barefoot Treading previews being clipped by the inventory renderer in JEI. Preview models scale to fit the card, and effect details have their own line.

## 0.1.39

- Constructed the vanilla rabbit and fish preview entities explicitly for Barefoot Treading JEI recipes.

## 0.1.38

- Adjusted Barefoot Treading entity rendering to follow the same cached inventory renderer pattern used by Create Trading Floor.

## 0.1.37

- Fixed Barefoot Treading recipes not rendering the maker entity when JEI initialized before the client world was available.
- JEI now uses Minecraft's translated mob effect display names.

## 0.1.36

- Updated Barefoot Treading JEI recipes to show the Fruit Basin at the upper left and render the maker as a real entity in the center instead of using spawn eggs.

## 0.1.35

- Added a dedicated Barefoot Treading JEI category. The Fruit Basin and maker icons appear as recipe catalysts, with the maker, basin, drink, and effect shown in each recipe.

## 0.1.34

- Fixed singleplayer world creation and existing world loading crashing when KubeJS scripts reload before the integrated server exists.

## 0.1.33

- Documented player and maid maker categories alongside UUID targeting. Category rules aggregate individual records and generate JEI examples, while callbacks remain available for custom logic.

## 0.1.32

- Added `minecraft:player` and `touhou_little_maid:maid` maker categories for declarative effects, aggregating individual maker records by category.

## 0.1.31

- The declarative maker effect API now takes a list of drink item IDs. An empty list applies the rule to every supported Tavern drink.

## 0.1.30

- Added declarative KubeJS drink effect rules that target a drink item and maker entity type or UUID above a strict share threshold. Server script reloads sync the rules to clients and refresh JEI examples.

## 0.1.29

- Brewing barrels combine compatible grape juice batches and weight maker shares by the amount accepted.

## 0.1.28

- Jade's standard tank display shows the leading maker and total maker count for signed fluids.
- Item tooltip headings show the total maker count.

## 0.1.27

- Create's Mechanical Mixer can blend fluids that differ only in their maker records. JEI shows four grape juice examples with maker shares in the slot tooltips.

## 0.1.26

- Removed the machine maker summary from Jade.

## 0.1.25

- Jade shows the top makers for signed tanks in the mixer and filter.
- Documented cocktail concentration, Tavern recipe inheritance, and KubeJS share units in both languages.

## 0.1.24

- Store maker ratios in millionths and preserve them during bottling and fluid transfer. KubeJS contribution queries can return fractional mB.

## 0.1.21

- Preserve maker shares when wine leaves a barrel or bottle as fluid, passes through Create's Item Drain, and is bottled again at a Spout.

## 0.1.19

- Track maker contributions in whole millibuckets. Shakers add contributions, so the displayed total can exceed 100%.

## 0.1.18

- Remove the add-on's four bottled grape-juice blocks. Machine taps use Create filling recipes for existing drink bottles.

## 0.1.17

- Machine taps use active Create filling recipes to bottle supported drinks, including Create: Gears and Tavern wines. The bottle retains recipe-defined quality and any makers carried by the output fluid.

## 0.1.16

- Accept Kaleidoscope Tavern 1.2.x. Recipe inheritance checks the definitions in the installed Tavern JAR against the active recipes.
- Add JEI categories for the mixer and filter.
- Add the mod icon and author metadata.
- Publish separate English and Simplified Chinese guides for players and KubeJS authors.
