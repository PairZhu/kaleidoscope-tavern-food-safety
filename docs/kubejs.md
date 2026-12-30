# Food Safety KubeJS API

English · [简体中文](kubejs.zh-CN.md) · [README](../README.md)

Install KubeJS on the server that runs the game logic. The integration was developed against KubeJS 2101.7.2-build.368 and Rhino 2101.2.7-build.85. Put your rules in `kubejs/server_scripts/food_safety.js` and call `FoodSafety` at the top level. Reloading server scripts clears and re-registers the rules.

## Machine recipes

| Method | Arguments and behavior |
| --- | --- |
| `FoodSafety.mixer(left, leftMb, right, rightMb, output, outputMb)` | Uses two fluids in either tank order. Each input must be 1–1,000 mB, and the output must be 1–2,000 mB. |
| `FoodSafety.filter(input, inputMb, output, outputMb)` | Uses one fluid. Input and output must each be 1–1,000 mB. |

Fluid arguments are registry IDs. The first matching script recipe takes precedence over built-in processing. A matching recipe waits if fluid volumes are too low or the full output cannot fit. Mixers weight maker shares by the volumes consumed, and filters remove the maker component. Custom products copy other fluid components from the first occupied input tank used by the recipe.

```js
FoodSafety.mixer('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:green_grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 500)

FoodSafety.filter('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 250)
```

## Changing the output

The mixer still routes incoming fluid to a tank holding the same fluid and components, including makers. Once that tank is full it refuses more of that batch. Script recipes use their declared quantities per operation. For a scripted blend, the maker ratio is weighted by the two input volumes. Changing the output amount preserves that ratio, including when a callback uses `setOutput(id, amount)`.

Register `FoodSafety.onMix(callback)` or `FoodSafety.onFilter(callback)` to handle both default processing and script recipes. Each callback receives the batch the machine is about to process.

| Batch member | Behavior |
| --- | --- |
| `getFirstFluidId()`, `getSecondFluidId()` | Input fluid registry IDs. A filter has an empty second input. |
| `getFirst()`, `getSecond()`, `getOutput()` | Copies of the two consumed fluid stacks and the proposed product. |
| `setOutput(id, amount)` | Changes the fluid and amount while preserving the product's components. |
| `setOutput(stack)` | Uses a copy of the supplied fluid stack as the complete product. |
| `cancel()` | Sets the current product to empty. If the final product is empty, the machine keeps the inputs. |

If the final product cannot fit, or a callback throws an error, the machine keeps the inputs.

```js
FoodSafety.onMix(batch => {
  const ids = [batch.getFirstFluidId(), batch.getSecondFluidId()]
  if (ids.includes('kaleidoscope_tavern:grape_juice') &&
      ids.includes('kaleidoscope_tavern:green_grape_juice')) {
    batch.setOutput('kaleidoscope_tavern:grape_juice', 400)
  }
})
```

## Effects after drinking

Use `FoodSafety.makerEffect(drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier)` to define a drink list, maker, threshold, and effect. An empty drink list applies to every supported Tavern drink. `makerId` accepts an entity type ID or a UUID. Use `minecraft:player` for every player, including players whose maker records contain individual UUIDs. Use `touhou_little_maid:maid` for every maid, or a UUID for one specific player or maid. For a specific maid, use `touhou_little_maid:maid/<UUID>` to identify her as a maid in JEI even when she is out of view. JEI uses the maid's own model when she is loaded on the client or stored in the local player's inventory. The category and unavailable individual maids use the Wine Fox model. Other entity type IDs match makers recorded under that species. `minimumShare` is a ratio, so `0.25` means 25%. The specified maker or category must contribute to the drink and meet or exceed the threshold. A threshold of `0` accepts any positive contribution. Rules are registered from `server_scripts`. Reloading those scripts replaces the previous rules and syncs the current list to connected clients, where JEI refreshes its examples.

`FoodSafety.onDrink(callback)` is the flexible interface. A callback can inspect any drink data and calculate different effects or parameters in JavaScript, but JEI cannot infer and list those custom behaviors. `FoodSafety.makerEffect(...)` is the convenient declarative interface. It directly maps a drink list, maker category or UUID, and share threshold to a fixed effect, and JEI can automatically show those rules. Use both when a script needs custom logic plus browsable standard rules.

```js
// At least 25% rabbit contribution in grape juice grants Jump Boost II for 30 seconds.
FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'], 'minecraft:rabbit',
  0.25, 'minecraft:jump_boost', 600, 1)

// Use a UUID to target one specific player or maid.
FoodSafety.makerEffect(['kaleidoscope_tavern:wine'], '00000000-0000-0000-0000-000000000001',
  0.10, 'minecraft:regeneration', 200, 0)

// Target one maid and let JEI identify her even when she is out of view.
FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'],
  'touhou_little_maid:maid/4a7c0000-0000-4000-8000-000000000001',
  0.50, 'minecraft:haste', 400, 1)

// An empty list applies to all supported Tavern drinks.
FoodSafety.makerEffect([], 'minecraft:warden', 0.10, 'minecraft:darkness', 200, 0)
```

Entity type IDs match the recorded species or category. `minecraft:player` and `touhou_little_maid:maid` aggregate individual records by category when those records include an entity type, while UUIDs match one individual player or maid entry. Older UUID records without an entity type remain addressable by UUID. Concentrated cocktails can have a share greater than `1.0`.

An event handler already loaded from `server_scripts` can call `FoodSafety.makerEffect(...)` while the game is running. The rule applies to drinks consumed after registration. At the end of the server tick, online clients receive the updated rules and JEI refreshes the Barefoot Treading recipes. Identical rules are registered once. Runtime registrations last until the server scripts are reloaded or the world closes. Persist unlocks in world data and register their rules again during script load if they should survive either event.

This example unlocks a glow squid rule the first time a player uses an amethyst shard in the air during the current script session.

```js
ItemEvents.rightClicked('minecraft:amethyst_shard', event => {
  FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'], 'minecraft:glow_squid',
    0.25, 'minecraft:night_vision', 600, 0)
})
```

Use `FoodSafety.setMakerEffect(ruleId, drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier)` to register or replace a rule under an ID such as `kubejs:mode_effect`. Use `FoodSafety.removeMakerEffect(ruleId)` to deactivate it. Both changes take effect immediately for drinking and sync to JEI at the end of the server tick. Rules registered with `makerEffect(...)` have no ID and remain active independently.

Crafted maker lists record the matching declarative effects at the time of crafting. When a category meets its threshold, each contributing maker in that category lists the effect. Callback effects are calculated when the drink is consumed.

`FoodSafety.onDrink(callback)` runs after a living entity finishes a supported Tavern drink. Contribution queries return mB and can include fractions, such as 187.5 mB for a 75% share in a 250 mB bottle. A concentrated cocktail can have more maker parts than its own volume. An unsigned drink has zero share for every entity type. Older UUID-only entries are still included in the full maker list and have no entity type to query.

| Drink member | Behavior |
| --- | --- |
| `getItem()`, `getItemId()` | A copy of the consumed item and its registry ID. |
| `parts(entityId)`, `getEntityParts()` | The contribution in mB of one entity type, or a map of contributions grouped by known entity types. Individual players and maids are grouped by their recorded entity type in these queries. |
| `getMakers()` | Complete list of maker entries, with `id()`, `entityType()`, `name()`, and `parts()`. UUID and name are present for individual makers. The entry's `parts()` is the stored ratio in millionths, where 1,000,000 is 100%. |
| `getTotalParts()`, `getUnsignedParts()` | Serving volume in mB, and the volume left unsigned (at least zero). |
| `effect(id, ticks, amplifier)` | Applies a status effect to the drinker. Duration is in ticks, with 20 ticks per second. Amplifier 0 means level I. |

The following gives speed for grape juice and regeneration for wine when the villager contribution reaches 25% of the serving volume. For a 250 mB cocktail with 500 mB of villager contribution, `parts('minecraft:villager')` returns 500 and `getTotalParts()` returns 250. See the [recipe inheritance rules](../README.md#brewing-and-cocktails) for which Tavern recipes carry maker records to their output.

```js
FoodSafety.onDrink(drink => {
  if (drink.parts('minecraft:villager') * 4 < drink.getTotalParts()) return

  const id = drink.getItemId()
  if (id === 'kaleidoscope_tavern:grape_bucket') {
    drink.effect('minecraft:speed', 200, 0)
  } else if (id === 'kaleidoscope_tavern:wine') {
    drink.effect('minecraft:regeneration', 100, 0)
  }
})
```
