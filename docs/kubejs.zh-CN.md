# 食品安全 KubeJS 接口

[English](kubejs.md) · 简体中文 · [主文档](../README.zh-CN.md)

在运行游戏逻辑的一端安装 KubeJS。开发使用 KubeJS 2101.7.2-build.368 和 Rhino 2101.2.7-build.85。把规则放在 `kubejs/server_scripts/food_safety.js`，在脚本顶层调用 `FoodSafety`。重载服务端脚本时会清除并重新注册规则。

## 机器配方

| 方法 | 参数和行为 |
| --- | --- |
| `FoodSafety.mixer(left, leftMb, right, rightMb, output, outputMb)` | 两种原料可以交换输入罐。每侧用量为 1–1,000 mB，产物为 1–2,000 mB。 |
| `FoodSafety.filter(input, inputMb, output, outputMb)` | 使用一种原料，原料和产物的用量各为 1–1,000 mB。 |

流体参数填写注册 ID。第一条匹配的脚本配方优先于内置工艺。匹配后，如果原料不足或完整产物放不下，机器会等待。混合器按实际消耗液量加权合并制作者份额，过滤器清除制作者组件。自定义产物从配方使用的第一个输入罐复制其它流体组件。

```js
FoodSafety.mixer('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:green_grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 500)

FoodSafety.filter('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 250)
```

## 修改产物

混合器仍会把流体送入流体 ID 和全部组件（包括制作者）都匹配的罐。该罐满后会拒收同一批原料。脚本配方每次按声明的用量处理，并按两种原料的消耗量计算制作者比例。改变产物用量时会保留这个比例，包括通过回调调用 `setOutput(id, amount)` 修改用量。

注册 `FoodSafety.onMix(callback)` 或 `FoodSafety.onFilter(callback)`，可同时处理内置工艺和脚本配方的产物。回调会收到机器即将处理的这一批原料和预定产物。

| 批次接口 | 行为 |
| --- | --- |
| `getFirstFluidId()`、`getSecondFluidId()` | 读取原料流体的注册 ID。过滤器的第二种原料为空。 |
| `getFirst()`、`getSecond()`、`getOutput()` | 返回两种原料及当前产物的流体堆副本。 |
| `setOutput(id, amount)` | 更换流体及数量，保留当前产物组件。 |
| `setOutput(stack)` | 用给定流体堆的副本替换完整产物。 |
| `cancel()` | 清空当前产物。最终产物为空时，机器保留原料。 |

最终产物放不下，或回调抛出异常时，机器保留原料。

```js
FoodSafety.onMix(batch => {
  const ids = [batch.getFirstFluidId(), batch.getSecondFluidId()]
  if (ids.includes('kaleidoscope_tavern:grape_juice') &&
      ids.includes('kaleidoscope_tavern:green_grape_juice')) {
    batch.setOutput('kaleidoscope_tavern:grape_juice', 400)
  }
})
```

## 饮用效果

使用 `FoodSafety.makerEffect(drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier)` 明确指定饮品列表、制作者、阈值和效果。空饮品列表表示对所有受支持的森罗酒馆饮品生效。`makerId` 可以是实体种类 ID，也可以是 UUID。`minecraft:player` 匹配所有玩家，包括记录为个人 UUID 的玩家；`touhou_little_maid:maid` 匹配所有女仆。也可以用 UUID 指定某一位玩家或女仆。指定某位女仆时可使用 `touhou_little_maid:maid/<UUID>`，这样她不在客户端视野内时，JEI 也能识别女仆类型。指定女仆在客户端已加载或收纳于本地玩家物品栏时，JEI 使用她自己的模型。女仆类别和无法获取模型的指定女仆使用酒狐。其它实体种类 ID 匹配按该物种记录的制作者。`minimumShare` 是比例值，`0.25` 表示 25%。指定制作者或类别参与制作且占比达到阈值时，饮用后会获得效果。阈值设为 `0` 时，只要有份额就会触发。规则可在 `server_scripts` 注册，重载脚本会替换之前注册的规则，并把当前规则同步给已连接客户端，由 JEI 刷新对应示例。

已加载的 `server_scripts` 事件可以在游戏运行中调用 `FoodSafety.makerEffect(...)`。注册后喝下符合条件的饮品就会获得效果。服务端在当前刻结束时向在线玩家同步规则，JEI 随即刷新「赤足踩踏」配方。完全相同的规则只注册一次。运行时规则保留到服务端脚本重载或世界关闭。如果解锁状态需要长期保存，可把它写入世界数据，并在脚本加载时重新注册对应规则。

以下示例在玩家首次手持紫水晶碎片对空右键时，注册发光鱿鱼的葡萄汁效果。

```js
ItemEvents.rightClicked('minecraft:amethyst_shard', event => {
  FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'], 'minecraft:glow_squid',
    0.25, 'minecraft:night_vision', 600, 0)
})
```

用 `FoodSafety.setMakerEffect(ruleId, drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier)` 按 ID 注册或替换规则，例如 `kubejs:mode_effect`。用 `FoodSafety.removeMakerEffect(ruleId)` 停用该规则。两种变更都会立即影响饮用效果，并在服务端刻结束时同步到 JEI。通过 `makerEffect(...)` 注册的规则没有 ID，独立生效。

`FoodSafety.onDrink(callback)` 更灵活。回调可以检查饮品数据，并在 JavaScript 中自定义效果和参数，但 JEI 无法推断并列出这些自定义行为。`FoodSafety.makerEffect(...)` 更方便，直接声明饮品列表、制作者类别或 UUID、占比阈值和固定效果，JEI 可以自动展示这些规则。需要自定义逻辑并展示标准规则时，可以同时使用两者。

```js
// 葡萄汁中的兔子贡献达到 25% 时，给予 30 秒跳跃提升 II。
FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'], 'minecraft:rabbit',
  0.25, 'minecraft:jump_boost', 600, 1)

// 用 UUID 指定某一位玩家或女仆。
FoodSafety.makerEffect(['kaleidoscope_tavern:wine'], '00000000-0000-0000-0000-000000000001',
  0.10, 'minecraft:regeneration', 200, 0)

// 指定一位女仆，让 JEI 在她不在视野内时也能识别类型。
FoodSafety.makerEffect(['kaleidoscope_tavern:grape_bucket'],
  'touhou_little_maid:maid/4a7c0000-0000-4000-8000-000000000001',
  0.50, 'minecraft:haste', 400, 1)

// 空列表表示对所有受支持的森罗酒馆饮品生效。
FoodSafety.makerEffect([], 'minecraft:warden', 0.10, 'minecraft:darkness', 200, 0)
```

实体种类 ID 匹配记录的物种或类别。`minecraft:player` 和 `touhou_little_maid:maid` 会分别汇总带有对应实体种类数据的玩家或女仆个人记录，UUID 则只匹配一位玩家或女仆。没有实体种类数据的旧 UUID 记录仍可按 UUID 指定。浓缩鸡尾酒的制作者占比可以大于 `1.0`。

完整制作者名单记录合成时命中的声明式效果。某类别的总占比达到阈值时，该类别下有贡献的每位制作者都会列出此效果。回调效果在实际饮用时计算。

生物喝完受支持的森罗酒馆饮品后会触发 `FoodSafety.onDrink(callback)`。贡献量以 mB 返回，可以包含小数。例如一瓶 250 mB 的酒中，75% 对应 187.5 mB。浓缩鸡尾酒的制作者份额总和可以超过成品液量。未署名饮品的各实体类型份额都是零。旧存档中只记录 UUID 的条目仍在完整名单里，按实体类型查询时无法统计这些条目。

| 饮品接口 | 行为 |
| --- | --- |
| `getItem()`、`getItemId()` | 返回饮用前的物品副本及其注册 ID。 |
| `parts(entityId)`、`getEntityParts()` | 查询指定实体类型贡献了多少 mB，或返回按已知实体类型汇总的贡献量。此前按 UUID 分别记录的玩家和女仆在此按各自的实体类型汇总。 |
| `getMakers()` | 返回完整名单。每个条目提供 `id()`、`entityType()`、`name()`、`parts()`。按个人记录的条目保存 UUID 和名字。条目的 `parts()` 返回存储的百万分比，1,000,000 代表 100%。 |
| `getTotalParts()`、`getUnsignedParts()` | 返回单份饮品的 mB 数及未署名量，后者最低为零。 |
| `effect(id, ticks, amplifier)` | 给饮用者施加状态效果。时长单位是刻，20 刻为 1 秒。强度参数 0 代表 I 级。 |

以下示例在村民的贡献量达到单份饮品液量的 25% 时，让果汁提供速度、葡萄酒提供再生。如果村民给一杯 250 mB 的鸡尾酒贡献了 500 mB，`parts('minecraft:villager')` 返回 500，`getTotalParts()` 返回 250。关于哪些配方会把署名传给成品，请参阅[酿酒和鸡尾酒](../README.zh-CN.md#酿酒和鸡尾酒)。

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
