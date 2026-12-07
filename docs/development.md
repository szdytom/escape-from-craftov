# 构建与发布

本文面向源码构建者和发布维护者。玩家应使用发布页的安装包，并从[安装与联机](installation.md)开始。

## 环境与源码结构

需要 **Java 21、Python 3.9 或更新版本及 Git**。建议用 `git clone` 获取源码。从发布页的源码 ZIP 解压后构建时，先在源码根目录执行 `git init`，让文档检查能枚举文件。首次构建时 Gradle 会下载构建依赖。

| 路径 | 内容 |
|---|---|
| `src/main/java/dev/craftov/` | Core 模组，包括行动流程、地图生成、敌人与基地 |
| `src/main/resources/` | 模组元数据、客户端资源和世界类型标签 |
| `searchable-crates/` | 独立的逐格搜索箱模组，含地图作者使用说明和许可 |
| `trade-ui/` | 独立交易界面与服务端接入 API |
| `craftov-weight/` | 独立的负重模组，含物品重量、移动档位和整合包配置说明 |
| `craftov-rarity-overrider/` | 独立的稀有度覆盖模组，含数据包规则与同步 |
| `lootbeams-craftov-fork/` | 客户端掉落物光柱、光晕和名称标签 |
| `tacz-craftov-suppression/` | 独立的 TaCZ 擦弹判定和画面压制模组 |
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

发布构建也会开启一个临时本地开发服务器，以种子 42 生成三张出击地图，再由 mcmap 渲染预览并嵌入 Core JAR。预览图写入 `build/generated/deploymentPreviews/`。发布构建需要 Pillow、CMake、C++ 编译器以及 PNG、zlib、fmt、spdlog 的开发库。可单独运行 `python3 tools/install_mcmap.py` 将固定版本的 mcmap 编译到 `.tools/`，也可设置 `MCMAP` 指向已有的 mcmap 可执行文件。只生成预览时运行 `./gradlew renderDeploymentPreviews`。

单独构建附属模组：

```sh
./gradlew :searchable-crates:build
./gradlew :craftov-weight:build
./gradlew :craftov-rarity-overrider:build
./gradlew :lootbeams-craftov-fork:build
./gradlew :tacz-craftov-suppression:build
./gradlew :trade-ui:build
```

## 完整安装包

先运行 `./gradlew release`，然后把 NeoForge 安装器和第三方模组的 JAR 路径传给打包脚本。下载链接和安装端见[模组清单](mods.md)。Iris 1.8.12 与 Sodium 0.6.13 配套使用。

```sh
python3 tools/package_release.py --version 0.12.0 \
  --installer local/neoforge-21.1.268-installer.jar \
  --tacz local/tacz-neoforge-1.21.1-1.2.0-hotfix.jar \
  --tacz-turrets local/tacz_turrets-neoforge-4.6.0-1.21.1.jar \
  --refined-storage local/refinedstorage-neoforge-2.0.9.jar \
  --odyssey-quests local/heracles-neoforge-1.21.1-2.0.3.jar \
  --resourceful-lib local/resourcefullib-neoforge-1.21-3.0.12.jar \
  --appleskin local/appleskin-neoforge-mc1.21-3.0.9.jar \
  --curios local/curios-neoforge-9.6.1+1.21.1.jar \
  --health-bars local/healthbars-v21.1.1-mc1.21.1+neoforge.jar \
  --locked-in-slots local/LockedInSlots-v21.1.0-1.21.1-NeoForge.jar \
  --pick-up-notifier local/PickUpNotifier-v21.1.1-1.21.1-NeoForge.jar \
  --puzzles-lib local/puzzleslib-v21.1.66-mc1.21.1+neoforge.jar \
  --ferritecore local/ferritecore-7.0.3-neoforge.jar \
  --lithium local/lithium-neoforge-0.15.4+mc1.21.1.jar \
  --modernfix local/modernfix-neoforge-5.28.0+mc1.21.1.jar \
  --sodium local/sodium-neoforge-0.6.13+mc1.21.1.jar \
  --immediatelyfast local/ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar \
  --iris local/iris-neoforge-1.8.12+mc1.21.1.jar
```

完整 ZIP 默认写到 `dist/`。下载的依赖和手动联机测试文件可放在 `local/`，Gradle 开发实例位于 `run/`；两个目录都由 Git 忽略。

仓库中的文档统一使用 ASCII 文件名。`tools/package_release.py` 在 ZIP 内将指南重命名为中文，并同步改写文档互链、模组 JAR、数据包、许可证和配置文件链接。新增或移动文档时必须按[文档维护指南](documentation.md)更新映射并运行检查。

GitHub Actions 的 **Build install package** 工作流在每次 push 后运行。工作流进入默认分支后，也可在 Actions 页面手动触发。成功构建后的安装 ZIP 可从该次运行的 Artifacts 下载，保留 3 天。更新依赖版本时，需同步工作流的下载地址和打包脚本的 SHA-256。

### 发布到 GitHub Releases

1. 在要发布的 Git 标签上构建，确认工作树干净、标签和产物版本一致。发布说明同时提供该标签的完整源码，包含 Gradle、数据包生成脚本和打包脚本。GitHub 同一 Release 的 `Source code (zip)` 可作为 Craftov 的源码下载入口。
2. 用模组清单里的官方原版 JAR 打包。打包器按 SHA-256 检查安装器和各依赖，并带上[第三方许可与源码清单](../THIRD_PARTY_NOTICES.md)及配套许可文本。升级依赖时，同时更新模组清单、源码对应关系和打包器中的校验值。
3. 在同一 Release 的安装 ZIP 旁提供 GPL、LGPL、AGPL 和 MPL 组件的对应源码。可以上传源码附件，或在发布说明里列出清单中已核对的精确源码入口。需包含生成相应二进制所需的源码和构建脚本，并在该 ZIP 可用期间保持源码可得。NeoForge 安装器的 LGPL-2.1 源码随 Release 一并提供。发布前核对每个入口及源码与实际 JAR 的对应关系。
4. 以非商业方式提供含原版 TaCZ 的完整 ZIP，保留 TaCZ 的署名和素材许可。在发布页注明维护者、公开联系方式，并沿用[安装指南](installation.md)开头的社区制作声明。Minecraft 游戏文件由官方启动器或 NeoForge 安装流程获取。服主首次开服时按[安装指南](installation.md#专用服务器)确认 Minecraft EULA。

[GPLv3 对应源码条款](https://www.gnu.org/licenses/gpl-3.0.en.html#section6) · [Minecraft EULA](https://www.minecraft.net/en-us/eula) · [Minecraft 使用指南](https://www.minecraft.net/en-us/usage-guidelines)
