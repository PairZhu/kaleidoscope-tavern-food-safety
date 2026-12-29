# 发布信息

[English](release.md) · 简体中文 · [主文档](../README.zh-CN.md)

## 项目页面

| 字段 | 内容 |
| --- | --- |
| 中文名 | 森罗酒馆：食品安全 |
| 英文名 | Kaleidoscope Tavern: Food Safety |
| Slug | `kaleidoscope-tavern-food-safety` |
| 模组 ID | `tavern_juice_provenance` |
| 作者 | PairZhu |
| Minecraft | 1.21.1 |
| 加载器 | NeoForge 21.1.248 或更新的 21.1.x |
| Java | 21 |
| 运行环境 | 客户端和服务端 |
| 许可证 | All Rights Reserved |
| 必需依赖 | 森罗酒馆 1.2.x，已验证 1.2.0 |
| 可选联动 | 机械动力、Create: Gears and Tavern、JEI、Jade、KubeJS、车万女仆 |

发布页可以使用[项目图标](../src/main/resources/food_safety_logo.png)。[森罗酒馆](https://github.com/KaleidoscopeMods/KaleidoscopeTavern)是本附属的上游项目及必需依赖。

**一句话简介**

记录葡萄汁的制作者，把各自的份额传给酒和鸡尾酒，并用混合器和过滤器管理批次。

**项目简介**

食品安全会记录森罗酒馆果盆产出的葡萄汁由谁制作。玩家和车万女仆按个体记录，其它生物按种类记录。受支持的森罗酒馆配方会把署名传给葡萄酒和鸡尾酒。

- 用果汁混合器合并相容的批次，也可以用果汁过滤器清除制作者记录。
- 在物品提示查看占比最高的制作者和总数，也可以用普通书或机械动力剪切板制作完整名单。
- 安装机械动力后，可以用动力搅拌器混合批次，并借助森罗酒馆龙头为受支持的流体装瓶。JEI 可查看机器配方，Jade 可在兼容的储罐提示中显示署名摘要。
- 通过 KubeJS 定义机器配方，或按饮品的制作者份额添加饮用效果。

客户端和服务端都需安装食品安全和森罗酒馆。机器用法见[玩家指南](../README.zh-CN.md)，脚本接口见 [KubeJS 指南](kubejs.zh-CN.md)。

## GitHub Actions

[构建和发布准备工作流](../.github/workflows/build-release.yml)会在拉取请求、推送到 `main` 或手动触发时运行。它使用 Java 21，下载固定版本的构建依赖并校验 SHA-512，然后运行 Gradle 构建检查。产物 `food-safety-release` 包含模组 JAR、SHA-256 校验文件和从英文更新记录提取的对应版本说明。

推送 `v0.1.28` 这类版本标签时，工作流还会创建 GitHub Release 草稿。标签必须和 JAR 中的版本一致。发新版本前，在同一个提交里更新 `build.gradle` 和中英文更新记录。检查草稿后即可手动发布。公开仓库建立后，可以在发布页补上源码和问题反馈地址。

构建依赖的版本和哈希记录在 [build-dependencies.json](../.github/build-dependencies.json)。升级依赖时一起更新下载地址和校验值。
