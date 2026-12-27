# 森罗酒馆：食品安全

**Kaleidoscope Tavern: Food Safety**

适用于 Minecraft 1.21.1、NeoForge 21.1.248 和 Kaleidoscope Tavern 1.2.0。

果盆按实际产汁量记录赤脚踩踏者。脚部装备槽有物品的实体仍可压榨，产生的汁计入总量。桶和成品酒的提示显示有署名的制作者及其占比。玩家以 UUID 记录，提示显示踩踏时的账号名，离线模式也会保存服务器分配的 UUID 和该玩家名。车万女仆按每位女仆的 UUID 记录，提示显示踩踏时的名字。其余生物直接按实体类型记录，提示显示本地化的生物种类。每批默认最多保留 16 条署名。

- 果汁混合器使用铁锭、铜锭和桶合成。两种相容流体以每侧 250 mB 为一份。每次检查按较少的输入量和输出空间合并尽可能多的整份，每份产生 500 mB。输出罐已有成品时，只有流体及其组件完全相同的新成品才能加入。亮橙色正面只出液，其余面可进液和取回输入罐里的液体。
- 果汁过滤器使用铁锭、木炭和桶合成。其余面进液，亮青色正面输出等量去掉署名的流体。
- Tavern 酿酒桶装满 4,000 mB 后关盖发酵。两批署名和比例相同的混合产物可以装进同一个酿酒桶。Create 可以给混合器供液，酿酒桶使用 Tavern 自己的桶交互进液。

可以在混合器或过滤器的彩色正面安装森罗酒馆的龙头。右键或用红石开启后，龙头每次最多向下方可从顶部进液的容器输送 1,000 mB。也可以在龙头下方放一个掉落状态的空桶装液。混合器输出保留署名。

## 查看完整制作者名单

葡萄汁桶和酒瓶的物品提示最多显示占比最高的三位制作者，更多条目以省略号标记。把一份有署名的饮品和一本普通书或一块空白的机械动力剪切板放进任意两个合成格，即可生成可翻阅的完整名单。取出名单后，饮品容器连同原有数据留在合成格里。

## 模组配置

在提供游戏逻辑的一端修改 `config/kaleidoscope-tavern-food-safety-common.toml`。单人游戏修改本机配置，多人游戏修改服务端配置。首次启动后会生成文件，修改后可重启生效。

| 配置项 | 默认值 | 可选值 |
| --- | --- | --- |
| `provenance.maxMakers` | 16 | 1–128，合并葡萄汁时保留的最多制作者数 |
| `provenance.recordWithBoots` | false | true 或 false，脚部有装备时是否也记录制作者 |
| `mixer.unitMillibuckets` | 250 | 1–1000，每份从每侧输入罐取用的 mB |

降低上限后，已有葡萄汁和成品酒仍可读取。葡萄汁下一次混合时会按新上限计算。

## 本地构建

需要 Java 21。把下面的 JAR 参数换成本机游戏中的路径。从本项目目录运行命令。

```powershell
.\gradlew.bat build "-PtavernJar=D:/path/to/kaleidoscopetavern-1.2.0-neoforge+mc1.21.1.jar"
.\gradlew.bat runGameTestServer "-PtavernJar=D:/path/to/kaleidoscopetavern-1.2.0-neoforge+mc1.21.1.jar" "-PcreateTestJars=D:/path/to/create-1.21.1-6.0.10.jar"
```

发布 JAR 位于 `build/libs`。测试服保存在 `run-gametest`，默认开发客户端保存在 `run`。可选的 `createTestJars` 参数用于验证机械动力双支路。未传入该参数时会跳过这项管道联调。

如需构建后自动安装，在项目根目录创建 `local.properties`，填写 `gameModsDir=D:/path/to/instance/mods`。配置后运行 `.\gradlew.bat build` 即可从该目录读取 Tavern 依赖，并在构建检查通过后覆盖 `mods/kaleidoscope-tavern-food-safety.jar`。新 JAR 安装成功后会清理本附属模组的旧文件名和带版本号的副本。

## KubeJS 兼容

运行时可选 KubeJS。开发构建默认从配置的游戏模组目录读取 KubeJS 2101.7.2-build.368 和 Rhino 2101.2.7-build.85，也可传入 `-PkubejsJar=<路径>` 和 `-PrhinoJar=<路径>`。

将规则放在 `kubejs/server_scripts/food_safety.js`，在脚本顶层调用 `FoodSafety`。重载服务器脚本时会重新注册规则。

```js
// 输入和输出数量单位为 mB。交换两个输入槽也能匹配。
FoodSafety.mixer('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:green_grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 500)

// 过滤器可为特定流体配置产量。
FoodSafety.filter('kaleidoscope_tavern:grape_juice', 250,
  'kaleidoscope_tavern:grape_juice', 250)

// 默认工艺和自定义配方的产物都会经过对应回调。
FoodSafety.onMix(batch => {
  if (batch.firstFluidId === 'kaleidoscope_tavern:grape_juice' &&
      batch.secondFluidId === 'kaleidoscope_tavern:green_grape_juice') {
    batch.setOutput('kaleidoscope_tavern:grape_juice', 400)
  }
})

// 至少有 25% 来自村民时，果汁给速度，酿好的酒给再生。
FoodSafety.onDrink(drink => {
  if (drink.parts('minecraft:villager') < 250000) return
  if (drink.itemId === 'kaleidoscope_tavern:grape_bucket') {
    drink.effect('minecraft:speed', 200, 0)
  }
  if (drink.itemId === 'kaleidoscope_tavern:wine') {
    drink.effect('minecraft:regeneration', 100, 0)
  }
})
```

- 每种输入组合优先使用第一条匹配的脚本配方。原料不足或产物放不下时等待。自定义混合配方按消耗液量合并制作者，过滤配方默认清除署名。配方产物从第一种配方原料复制其他流体组件。
- `onMix` 与 `onFilter` 提供 `getFirst()`、`getSecond()`、`getOutput()` 返回流体堆副本。用 `setOutput(id, amount)` 更换流体和数量并保留产物组件，或用 `setOutput(stack)` 替换完整产物。 `cancel()` 清空当前产物，最终无产物时不扣原料。过滤器没有第二种原料。
- `onDrink` 在森罗酒馆的桶装果汁、瓶装饮品或鸡尾酒喝完后触发。 `parts(entityId)` 读取该生物种类的份额，`getEntityParts()` 返回所有已知类型的份额，`getMakers()` 提供含 UUID 的完整名单。总量 `getTotalParts()` 为 1000000，`getUnsignedParts()` 可读未署名的份额。旧存档中只保存 UUID 的制作者仍在完整名单里，少了可供按类型查询的信息。
- `effect(id, ticks, amplifier)` 为饮用者添加效果。20 刻为 1 秒，等级参数从 0 开始。
