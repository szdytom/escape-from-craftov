# Escape from Craftov

Minecraft Java 1.21.1 的 NeoForge PvE 搜打撤整合项目，支持单人、局域网和专用服务器。安装步骤、依赖和玩法见[模组清单](模组清单.md)，场景和玩法资源见[数据包清单](数据包清单.md)，战利品和价格见[数值平衡](数值平衡.md)。

| 路径 | 内容 |
|---|---|
| `src/main/java/dev/craftov/` | Core 模组，包括行动流程、地图生成、敌人与基地 |
| `src/main/resources/` | 模组元数据、客户端资源和世界类型标签 |
| `searchable-crates/` | 独立的逐格搜索箱模组，含地图作者使用说明和许可 |
| `trade-ui/` | 独立交易界面与服务端接入 API |
| `craftov-weight/` | 独立的负重模组，含物品重量、移动档位和整合包配置说明 |
| `src/test/java/` | 三张地图的布局检查，包括寒原实验区的车站、实验室和战利品点位 |
| `tools/` | 数据包生成和完整安装包打包脚本 |
| `gradle/wrapper/` | 固定版本的 Gradle 启动器 |

## 构建

需要 Java 21 和 Python 3.8 或更新版本。首次构建时 Gradle 会下载构建依赖。

```sh
./gradlew check
./gradlew release
```

`release` 会运行检查，并在 `dist/` 生成 Core、[Searchable Crates](searchable-crates/README.md)、[Craftov Weight](craftov-weight/README.md)、[Trade UI](trade-ui/README.md) 和两个独立数据包。三个独立模组均提供二进制和源码 JAR。世界类型、场景模板和玩法数据由 `tools/build_packs.py` 生成，打包时一并嵌入 Core。

## 完整安装包

先运行 `./gradlew release`，然后把当前版本对应的 NeoForge 安装器、TaCZ、Odyssey Quests、Resourceful Lib、AppleSkin 和 Curios JAR 路径传给打包脚本。依赖版本和下载入口见[模组清单](模组清单.md)。

```sh
python3 tools/package_release.py --version 0.7.0 \
  --installer local/neoforge-21.1.268-installer.jar \
  --tacz local/tacz-neoforge-1.21.1-1.2.0-hotfix.jar \
  --odyssey-quests local/heracles-neoforge-1.21.1-2.0.3.jar \
  --resourceful-lib local/resourcefullib-neoforge-1.21-3.0.12.jar \
  --appleskin local/appleskin-neoforge-mc1.21-3.0.9.jar \
  --curios local/curios-neoforge-9.6.1-1.21.1.jar
```

完整 ZIP 默认写到 `dist/`。下载的依赖和手动联机测试文件可以放在 `local/`，Gradle 的开发实例位于 `run/`，这两个目录都由 Git 忽略。
