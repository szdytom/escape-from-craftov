# TaCZ Craftov Suppression

TaCZ 子弹击中玩家或从玩家身旁掠过时，画面边缘出现短暂的暗角、模糊和色散。中弹按单发最高强度计入压制，擦弹则是离玩家越近效果越强。同一游戏刻只计入最强的一发，连续受压时效果会叠加并随时间消退。服务端按弹道和方块遮挡判断擦弹，玩家与 NPC 发射的 TaCZ 子弹都适用。

准星周围的红弧表示中弹，白弧表示擦弹，两者都指向来弹方位。玩家属性 `tacz_craftov_suppression:direction_hint` 默认值为 `1`，设为 `0` 关闭该玩家的方向提示。全局压制强度控制暗角、模糊和色散。

需要 Minecraft 1.21.1、NeoForge 21.1.268、Java 21 和官方 NeoForge 版 TaCZ 1.2.0-hotfix。把模组装在客户端和主机或专服，即可单独使用。

从 `1.0.0` 升级时，关闭游戏或服务器，把主机或专服以及各客户端 `mods/` 中的旧 JAR 替换为 `1.0.1`。继续打开原存档即可，世界保存的游戏规则值和实例 `config/` 下的现有配置会自动沿用。

## 服务端配置

有命令权限时，执行 `/gamerule craftovSuppressionIntensity 127` 可即时调整该世界的压制视效强度。接受 `0` 至 `255` 的整数，默认 `127`，设为 `0` 会立即清除所有玩家的压制视效。省略数值可查询当前设置。

超过 `127` 后，强度和消退时间会随数值一起增加。设为 `255` 时，暗角、模糊和色散的计算强度为 `127` 时的 4 倍，暗角仍有上限，消退时间延长到 1.7 倍。

开服或进入单人世界后生成 `config/tacz_craftov_suppression-server.toml`。

| 设置 | 默认值 | 作用 |
| --- | --- | --- |
| `enabled` | `true` | 启用擦弹判定及中弹和擦弹的画面压制 |
| `radius` | `1.5` | 子弹掠过玩家视点的最大距离，单位为格 |

## 客户端配置

`config/tacz_craftov_suppression-client.toml` 改动当前玩家看到的画面效果。表中的强度以游戏规则设为 `127` 时为准，三项强度均可设为 `0`。

| 设置 | 默认值 | 作用 |
| --- | --- | --- |
| `vignette` | `0.46` | 最大暗角强度 |
| `blur` | `4.0` | 最大模糊半径，按 1080p 像素计 |
| `chromatic_aberration` | `2.5` | 最大色散幅度，按 1080p 像素计 |
| `recovery_millis` | `950` | 最大强度自然消退所需的毫秒数 |

## 许可

模组采用 [GPL-3.0-only](../LICENSE)。着色器的边缘遮罩和色散采样改编自 [TaCZ Fixes](https://github.com/3SCR1P7/TaczFixes/blob/6545a07050633659bdf560f30c54b7b668f91415/src/main/resources/assets/taczfixes/shaders/core/suppress_blur.fsh)，保留 [MIT 署名和许可](LICENSE-MIT)。
