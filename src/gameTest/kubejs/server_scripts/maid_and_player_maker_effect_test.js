// Test-instance rules for any player, any maid, and one example maid.
const makerPreviewJuices = [
  'kaleidoscope_tavern:grape_bucket',
  'kaleidoscope_tavern:ice_grape_bucket',
  'kaleidoscope_tavern:gold_grape_bucket',
  'kaleidoscope_tavern:green_grape_bucket'
]

FoodSafety.makerEffect(makerPreviewJuices, 'minecraft:player',
  0.25, 'minecraft:speed', 400, 0)

if (Platform.isLoaded('touhou_little_maid')) {
  FoodSafety.makerEffect(makerPreviewJuices, 'touhou_little_maid:maid',
    0.25, 'minecraft:regeneration', 200, 0)
  FoodSafety.makerEffect(['kaleidoscope_tavern:wine'], 'touhou_little_maid:maid',
    0.50, 'minecraft:resistance', 400, 0)

  // Replace this example UUID with the UUID of the maid you want to test.
  const exampleMaid = '4a7c0000-0000-4000-8000-000000000001'
  FoodSafety.makerEffect(makerPreviewJuices, 'touhou_little_maid:maid/' + exampleMaid,
    0.50, 'minecraft:haste', 400, 1)
}
