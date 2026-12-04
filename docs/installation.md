# 安装与联机

Escape from Craftov 需要 **Minecraft Java 版 1.21.1、NeoForge 21.1.268 和 Java 21**。可单人游玩，也可由一名玩家的客户端或一台专用服务器主持 1–4 人的合作行动。队伍进度保存在房主的世界存档中。

这是社区制作的 Minecraft 整合包，由 Escape from Craftov 维护者发布，与 Mojang 或 Microsoft 无关，未经两者认可。

所有玩家和主机按[模组清单](mods.md)的安装端要求安装对应版本。完整安装包已包含自研模组、第三方依赖、NeoForge 安装程序和专服数据包。

## 客户端安装

在普通启动器中选择 Minecraft 1.21.1 的 NeoForge 21.1.268 配置，把[模组清单](mods.md)中的 JAR 放进该游戏实例的 `mods/`。也可以直接使用完整安装包 `mods/` 内的全部 JAR。

按[整合包配置](#整合包配置)应用随包的 Refined Storage 和 Lithium 设置。

从旧版升级时，如果 Curios 饰品栏仍绑定在 `G`，可在「选项 → 控制 → 按键绑定」重置该项，将它改为 `J`，给 TaCZ 切换射击模式留出 `G`。

[NeoForge 21.1.268 安装程序](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.268/neoforge-21.1.268-installer.jar)

局域网房主按客户端步骤安装。已有 Craftov 存档可以迁移仓库，升级步骤见[数据包指南](data-packs.md#更新与存档)。

### 可选光影

安装包内含 Iris。想使用光影时，把自己下载的光影包 ZIP 放进游戏实例的 `shaderpacks/`。进入世界后按 `I` 打开光影包菜单并启用，也可以从「选项 → 视频设置 → 光影包」打开菜单。安装包默认没有光影包。

如果已有实例曾用过 Iris，可在「选项 → 控制 → 按键绑定」重置 Iris 的光影包菜单和重载光影两项，以应用整合包默认键位。`O` 和 `R` 分别用于 TaCZ 交互和换弹。

## 单人和局域网

1. 进入「单人游戏 → 创建新的世界 → 世界」。点击「世界类型」切换到 **Escape from Craftov**，再创建世界。
2. 确认游戏的实验性设置提示后，会自动进入基地。地图和玩法由 Core 随世界加载，无需复制独立数据包。
3. 想邀请同一局域网的玩家时，按 Esc，选择「对局域网开放」并启动。队友从「多人游戏」加入，也可用房主的局域网 IP 和聊天栏显示的端口直接连接。

可参考 [Minecraft 局域网玩法说明](https://www.minecraft.net/en-us/article/how-play-minecraft-server)。进入世界后，按[新手指南](getting-started.md)准备第一次出击。

## 专用服务器

1. 用同版本的 NeoForge 安装专服，把[模组清单](mods.md)中标有服务端的 JAR 放进服务端的 `mods/`，并应用[整合包配置](#整合包配置)。
2. 创建新存档前，选择世界预设或独立数据包。使用预设时，在 `server.properties` 中设置 `level-type=craftov:escape_from_craftov`，地图和玩法都从 Core JAR 加载。使用独立包时，保留默认世界类型，按[数据包指南](data-packs.md#专用服务器)放入两个 ZIP。完整安装包的 `world/` 已为后一种方式准备好数据包。
3. 在 `server.properties` 保留 `pvp=true` 以启用行动中的友伤，并设 `spawn-protection=0`，让普通玩家可使用靠近世界出生点的基地设施。
4. 首次按提示确认 Minecraft EULA，再运行 `run.bat` 或 `run.sh`。看到日志中的 `Craftov ready.` 后即可进入基地。

世界预设在创建新存档时生效。更新已有存档或独立数据包时，请查阅[数据包指南](data-packs.md#更新与存档)。

## 整合包配置

把随包的 [refinedstorage-common.toml](../config/refinedstorage-common.toml) 放到游戏实例或专用服务器的 `config/` 目录。如果已有同名文件，将其中的 `requireEnergy` 设为 `false`，使基地终端和驱动器无需供电。

### 性能配置

客户端和专用服务器都需要把随包的 [lithium.properties](../config/lithium.properties) 放到各自的 `config/` 目录。如果已有同名文件，把随包的两项设置合并进去即可。它们关闭 Lithium 里和 ModernFix 重复的区块票据及生物群系温度优化。

接下来阅读[行动手册](gameplay.md)了解交战、救援和撤离；需要修改规则时查阅[配置参考](configuration.md)。
