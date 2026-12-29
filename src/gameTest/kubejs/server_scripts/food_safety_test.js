FoodSafety.mixer('minecraft:water', 250, 'minecraft:lava', 250, 'minecraft:water', 500)
FoodSafety.filter('minecraft:lava', 250, 'minecraft:water', 250)

FoodSafety.onMix(batch => {
  if (batch.firstFluidId === 'minecraft:lava' && batch.secondFluidId === 'minecraft:water') {
    batch.setOutput('minecraft:water', 250)
  }
})

FoodSafety.onFilter(batch => {
  if (batch.firstFluidId === 'minecraft:lava') batch.setOutput('minecraft:water', 125)
})

FoodSafety.onDrink(drink => {
  if (drink.parts('minecraft:villager') != drink.getTotalParts()) return
  if (drink.getItemId() == 'kaleidoscope_tavern:grape_bucket') drink.effect('minecraft:speed', 200, 0)
  if (drink.getItemId() == 'kaleidoscope_tavern:wine') drink.effect('minecraft:regeneration', 100, 0)
})

FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'], 'minecraft:villager',
  0.25, 'minecraft:jump_boost', 600, 1)

FoodSafety.makerEffect([], 'minecraft:rabbit', 0,
  'minecraft:jump_boost', 600, 0)

for (const fish of ['minecraft:cod', 'minecraft:salmon',
  'minecraft:tropical_fish', 'minecraft:pufferfish']) {
  FoodSafety.makerEffect([], fish, 0,
    'minecraft:water_breathing', 600, 0)
}
