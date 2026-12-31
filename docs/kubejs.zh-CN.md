# 食品安全 KubeJS 接口

[English](kubejs.md) · 简体中文 · [主文档](../README.zh-CN.md)

在运行游戏逻辑的一端安装 KubeJS。开发使用 KubeJS 2101.7.2-build.368 和 Rhino 2101.2.7-build.85。在 `kubejs/server_scripts` 中使用 `FoodSafety` 配置机器、注册饮用回调或修改当前生效的制作者效果。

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

### 管理当前生效的制作者效果

这些接口可以在 `server_scripts` 中查询和修改当前规则，包括从[制作者效果配置](../README.zh-CN.md#制作者效果)加载的规则。修改立即影响后续饮用效果，并在服务端刻结束时同步到在线玩家的 JEI。修改仅存于内存。重载服务端脚本时，先从配置文件恢复规则，再执行脚本。

| 方法 | 返回值与行为 |
| --- | --- |
| `addMakerEffect(id, ...rule)` | 新增规则。ID 已存在时返回 `false`。 |
| `updateMakerEffect(id, ...rule)` | 替换规则。ID 不存在时返回 `false`。 |
| `setMakerEffect(id, ...rule)` | 按 ID 新增或替换规则。 |
| `removeMakerEffect(id)` | 删除规则。ID 不存在时返回 `false`。 |
| `getMakerEffect(id)` | 返回规则，ID 不存在时返回 `null`。 |
| `listMakerEffects()` | 返回从规则 ID 到规则的只读映射。 |

`...rule` 依次填写 `drinkItemIds, makerId, minimumShare, effectId, ticks, amplifier`。查询返回的规则对象提供 `drinkItemIds()`、`makerId()`、`minimumShare()`、`effectId()`、`ticks()` 和 `amplifier()`。旧的 `makerEffect(...)` 写法仍可用，规则 ID 自动生成。需要通过脚本反复修改的规则请显式指定 ID。

饮品列表和配置文件使用相同的语法，支持精确物品 ID、`*` 通配符和 `#namespace:tag` 物品标签。饮品命中任意一项即可匹配规则。查询接口返回选择器字符串。

以下示例在第一次手持紫水晶碎片对空右键时新增规则，再次右键时延长效果。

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

用 `minecraft:player/<UUID>` 指定某位玩家，用 `touhou_little_maid:maid/<UUID>` 指定某位女仆。`drink.makerShare(makerId)` 使用相同的写法。玩家 UUID 以服务器记录为准，离线服务器应填写离线 UUID。没有实体种类数据的旧记录仍可用裸 UUID 匹配。

JEI 对通用的 `minecraft:player` 固定显示史蒂夫，对 `minecraft:player/<UUID>` 显示指定玩家的预览。女仆在客户端已加载或收纳于本地玩家物品栏时，JEI 使用她自己的模型。女仆类别和无法获取模型的指定女仆使用酒狐。

声明式规则便于查询，也会自动显示在 JEI。`FoodSafety.onDrink(callback)` 允许用 JavaScript 根据饮品数据自定义效果和参数。JEI 展示声明式规则，回调在实际饮用时执行。

### 饮用回调

完整制作者名单记录合成时命中的声明式效果。某类别的总占比达到阈值时，该类别下有贡献的每位制作者都会列出此效果。回调效果在实际饮用时计算。

生物喝完受支持的森罗酒馆饮品后会触发 `FoodSafety.onDrink(callback)`。贡献量以 mB 返回，可以包含小数。例如一瓶 250 mB 的酒中，75% 对应 187.5 mB。浓缩鸡尾酒的制作者份额总和可以超过成品液量。未署名饮品的各实体类型份额都是零。旧存档中只记录 UUID 的条目仍在完整名单里，按实体类型查询时无法统计这些条目。

| 饮品接口 | 行为 |
| --- | --- |
| `getItem()`、`getItemId()` | 返回饮用前的物品副本及其注册 ID。 |
| `parts(entityId)`、`getEntityParts()` | 查询指定实体类型贡献了多少 mB，或返回按已知实体类型汇总的贡献量。此前按 UUID 分别记录的玩家和女仆在此按各自的实体类型汇总。 |
| `makerShare(makerId)` | 返回制作者的占比，使用与制作者效果相同的选择器。 |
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
