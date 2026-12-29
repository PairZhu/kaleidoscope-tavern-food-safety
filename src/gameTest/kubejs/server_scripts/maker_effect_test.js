// Standardized maker effect checks for the test instance.
// An empty drink list applies each rule to every supported Tavern drink.

FoodSafety.makerEffect(
  [],
  'minecraft:rabbit',
  0,
  'minecraft:jump_boost',
  600,
  0
)

// Minecraft records fish by their concrete entity type rather than a shared
// minecraft:fish type, so cover all vanilla fish entities used by the test.
for (const fish of [
  'minecraft:cod',
  'minecraft:salmon',
  'minecraft:tropical_fish',
  'minecraft:pufferfish'
]) {
  FoodSafety.makerEffect(
    [],
    fish,
    0,
    'minecraft:water_breathing',
    600,
    0
  )
}
