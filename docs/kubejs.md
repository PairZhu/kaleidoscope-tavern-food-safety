# Food Safety KubeJS API

English · [简体中文](kubejs.zh-CN.md) · [README](../README.md)

Install KubeJS on the server that runs the game logic. The integration was developed against KubeJS 2101.7.2-build.368 and Rhino 2101.2.7-build.85. Use `FoodSafety` in `kubejs/server_scripts` to configure machines, register drink callbacks, or edit the active maker effect list.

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

### Manage the active maker effects

Use these methods in `server_scripts` to inspect or change the active list, including rules loaded from the [maker effects configuration](../README.md#maker-effects). Changes apply to future drinks immediately and reach online players' JEI at the end of the server tick. Changes live in memory. Reloading server scripts restores the list from disk before the scripts run again.

| Method | Result |
| --- | --- |
| `addMakerEffect(id, ...rule)` | Adds a rule. Returns `false` if the ID already exists. |
| `updateMakerEffect(id, ...rule)` | Replaces a rule. Returns `false` if the ID is missing. |
| `setMakerEffect(id, ...rule)` | Adds or replaces a rule under the given ID. |
| `removeMakerEffect(id)` | Removes a rule. Returns `false` if the ID is missing. |
| `getMakerEffect(id)` | Returns the rule or `null`. |
| `listMakerEffects()` | Returns a read-only map from rule IDs to rules. |

Pass `drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier` in that order for `...rule`. Rule objects returned by the queries expose `drinkItemIds()`, `makerId()`, `minimumShare()`, `effectId()`, `ticks()` and `amplifier()`. The older `makerEffect(...)` shorthand still adds a rule under a generated ID. Use explicit IDs for rules your scripts will edit.

The drink list accepts the same exact item IDs, `*` wildcards, and `#namespace:tag` item tags as the configuration. A rule matches when any selector matches the drink. The query methods return the selectors as strings.

The following example adds a rule on the first use of an amethyst shard in the air and upgrades it on subsequent uses.

```js
ItemEvents.rightClicked('minecraft:amethyst_shard', event => {
  const id = 'kubejs:glow_squid_juice'
  const drinks = ['kaleidoscope_tavern:grape_bucket']
  const existing = FoodSafety.getMakerEffect(id)
  if (existing == null) {
    FoodSafety.addMakerEffect(id, drinks, 'minecraft:glow_squid', 0.25, 'minecraft:night_vision', 600, 0)
  } else if (existing.ticks() < 1200) {
    FoodSafety.updateMakerEffect(id, drinks, 'minecraft:glow_squid', 0.25, 'minecraft:night_vision', 1200, 0)
  }
})
```

Use `minecraft:player/<UUID>` for a specific player and `touhou_little_maid:maid/<UUID>` for a specific maid. The same selectors work in `drink.makerShare(makerId)`. For a player, use the UUID the server records, including the offline-mode UUID where applicable. A bare UUID still matches older records without a type.

JEI shows Steve for the generic `minecraft:player` selector and previews the selected player for `minecraft:player/<UUID>`. It uses a specific maid's model when she is loaded on the client or stored in the local player's inventory. The maid category and unavailable individual maids use the Wine Fox model.

The declarative rules are straightforward to inspect and automatically appear in JEI. `FoodSafety.onDrink(callback)` lets JavaScript choose effects and parameters from the drink data. JEI previews the declarative rules, while callbacks run when consumed.

### Drink callbacks

Crafted maker lists record the matching declarative effects at the time of crafting. When a category meets its threshold, each contributing maker in that category lists the effect. Callback effects are calculated when the drink is consumed.

`FoodSafety.onDrink(callback)` runs after a living entity finishes a supported Tavern drink. Contribution queries return mB and can include fractions, such as 187.5 mB for a 75% share in a 250 mB bottle. A concentrated cocktail can have more maker parts than its own volume. An unsigned drink has zero share for every entity type. Older UUID-only entries are still included in the full maker list and have no entity type to query.

| Drink member | Behavior |
| --- | --- |
| `getItem()`, `getItemId()` | A copy of the consumed item and its registry ID. |
| `parts(entityId)`, `getEntityParts()` | The contribution in mB of one entity type, or a map of contributions grouped by known entity types. Individual players and maids are grouped by their recorded entity type in these queries. |
| `makerShare(makerId)` | The maker's contribution as a ratio, using the same selectors as maker effects. |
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
