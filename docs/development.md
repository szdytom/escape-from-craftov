# 构建与发布

本文面向源码构建者和发布维护者。玩家应使用发布页的安装包，并从[安装与联机](installation.md)开始。

## 环境与源码结构

需要 **Java 21 和 Python 3.8 或更新版本**。首次构建时 Gradle 会下载构建依赖。

| 路径 | 内容 |
|---|---|
| `src/main/java/dev/craftov/` | Core 模组，包括行动流程、地图生成、敌人与基地 |
| `src/main/resources/` | 模组元数据、客户端资源和世界类型标签 |
| `searchable-crates/` | 独立的逐格搜索箱模组，含地图作者使用说明和许可 |
| `trade-ui/` | 独立交易界面与服务端接入 API |
| `craftov-weight/` | 独立的负重模组，含物品重量、移动档位和整合包配置说明 |
| `craftov-rarity-overrider/` | 独立的稀有度覆盖模组，含数据包规则与同步 |
| `lootbeams-craftov-fork/` | 客户端掉落物光柱、光晕和名称标签 |
| `src/test/java/` | 地图布局与玩法规则检查 |
| `tools/` | 数据包生成、文档检查和完整安装包打包脚本 |
| `gradle/wrapper/` | 固定版本的 Gradle 启动器 |

附属模组的功能与接入方式见 [Searchable Crates](../searchable-crates/README.md)、[Craftov Weight](../craftov-weight/README.md)、[Craftov Rarity Overrider](../craftov-rarity-overrider/README.md) 和 [Trade UI](../trade-ui/README.md)。

## 检查与构建

```sh
./gradlew check
./gradlew release
```

`check` 包括地图布局、敌人反应、任务进度、饰品、救援等检查，并验证 Markdown 文件名和内部链接。布局测试对货运园区和烬火裂谷各检查 128 个种子，同时检查 128 个寒原实验区布局，覆盖道路坡度、跨河路线和撤离连通性。

`release` 会运行检查，并在 `dist/` 生成 Core、[附属模组](mods.md)和两个独立数据包。附属模组均提供二进制和源码 JAR。世界类型、场景模板和玩法数据由 `tools/build_packs.py` 生成，打包时一并嵌入 Core。

单独构建附属模组：

```sh
./gradlew :searchable-crates:build
./gradlew :craftov-weight:build
./gradlew :craftov-rarity-overrider:build
./gradlew :lootbeams-craftov-fork:build
./gradlew :trade-ui:build
```

## 完整安装包

先运行 `./gradlew release`，然后把 NeoForge 安装器和第三方模组的 JAR 路径传给打包脚本。下载链接和安装端见[模组清单](mods.md)。Iris 1.8.12 与 Sodium 0.6.13 配套使用。

```sh
python3 tools/package_release.py --version 0.7.0 \
  --installer local/neoforge-21.1.268-installer.jar \
  --tacz local/tacz-neoforge-1.21.1-1.2.0-hotfix.jar \
  --odyssey-quests local/heracles-neoforge-1.21.1-2.0.3.jar \
  --resourceful-lib local/resourcefullib-neoforge-1.21-3.0.12.jar \
  --appleskin local/appleskin-neoforge-mc1.21-3.0.9.jar \
  --curios local/curios-neoforge-9.6.1+1.21.1.jar \
  --ferritecore local/ferritecore-7.0.3-neoforge.jar \
  --lithium local/lithium-neoforge-0.15.4+mc1.21.1.jar \
  --modernfix local/modernfix-neoforge-5.28.0+mc1.21.1.jar \
  --sodium local/sodium-neoforge-0.6.13+mc1.21.1.jar \
  --immediatelyfast local/ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar \
  --iris local/iris-neoforge-1.8.12+mc1.21.1.jar
```

完整 ZIP 默认写到 `dist/`。下载的依赖和手动联机测试文件可放在 `local/`，Gradle 开发实例位于 `run/`；两个目录都由 Git 忽略。

仓库中的文档统一使用 ASCII 文件名。`tools/package_release.py` 在 ZIP 内将指南重命名为中文，并同步改写文档互链、模组 JAR、数据包、许可证和配置文件链接。新增或移动文档时必须按[文档维护指南](documentation.md)更新映射并运行检查。
