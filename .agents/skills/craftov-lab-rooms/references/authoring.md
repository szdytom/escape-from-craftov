# 制作与装配

## 独立房型模块

使用小写 ASCII 下划线命名，模块名就是房型 ID。例如 [室内图书室](../../../../tools/frostfield_lab_rooms/small_library.py) 和 [地下餐厅](../../../../tools/frostfield_lab_rooms/dining_hall.py)。以 `_` 开头的模块用于放包内共享实现，例如两间图书室共用的吊灯。

- `SIZE = (width, height, depth)` 是 NBT 边界，包含地面和房型最高一层方块。共用尺寸和材质常量见 [实验室材质](../../../../tools/frostfield_lab_materials.py)。
- `build(piece)` 用 `piece.block` 和 `piece.box` 写方块及方块状态，并返回非木桶战利品箱候选坐标，例如 `((0, 1, 3), (8, 1, 1))`。候选格和上方一格留空，检查下方支撑及接近路线。备用配色共用同一组候选点。可搜索木桶及其掉落表照常写入 NBT。
- `SENTRY_MOUNTS` 可登记多个 `(x, y, z, facing)`。挂点本身及其下方一格要留空，上方一格要有可挂载的实体天花板。使用楼体天花板时，NBT 声明的高度也要包含 `y=10`。方向字符串用 `north`、`east`、`south`、`west`。避开灯具、家具和入口头顶。
- `PAINTINGS` 可登记若干 `{"pos": (x, y, z), "facing": "east", "variant": "minecraft:cotan"}`。点位是画占用的空气格内的定位点，方向朝向房间。核对整个画幅及其背后的墙面。绘制脚本和实机装配均按房型读取挂画元数据。

保持稀疏模板。未写入的位置保留楼体的既有方块，通过显式空气块开出需要清除的局部。墙体、层间板和外窗由楼体提供。在模板边缘放墙饰时，为门洞和侧窗预留空间。

## 构建与预览

从 worktree 根目录运行。生成结果在该 worktree 的 `build/generated/craftovPacks/craftov_world.zip`。每张图用有房型 ID 和视角的文件名，便于同一任务反复修订。

```sh
./gradlew buildDatapacks
python3 tools/render_lab_room.py small_library \
  --client-jar /path/to/1.21.1.jar --view nw --elevation 30 \
  --output build/previews/small_library-isometric.png
python3 tools/render_lab_room.py small_library \
  --client-jar /path/to/1.21.1.jar --view ne --elevation 64 \
  --output build/previews/small_library-overhead.png
```

- 用 `--cut-ceiling` 打开顶面挡住的视野，保留灯具外观和动线。靠窗可用 `--rear-facade ground_glass_9` 展示现有外墙模块。对照修改前后时可沿用同一相机角度。`--no-markers` 可另出一张纯结构图。
- 检查图片里的入口、台面支撑、照明、通路、候选点和装饰是否清楚。预览用统一的「战利品箱候选」标记空位。遇到遮挡先换相机或剖切角度。安装依赖和参数见 [房间预览](../../../../docs/development.md#中心实验室房间预览)。
- 用户在 QQ 提供参考时，可用 `qqbot history --direction in --limit 20` 找到对应消息，从状态为 `ready` 的附件取得 `localPath`。发图使用 `qqbot send --file /absolute/path/to/preview.png --caption '房型及视角'`，检查返回的 `ok`。遇到 `SEND_UNKNOWN` 时先查发送记录，避免重复发送。若当前环境用其他 QQ 工具，按该工具的实际能力交付。

## 入池与实机检查

- `SnowLaboratory` 负责格位、楼层和特殊房间，`SnowArchitecture` 根据 NBT 尺寸、门向和实际外窗选择并放置房型。普通房型先各尝试放置一次，再按格位和房型池重复选取，填满 B1、1F 和 2F 的普通房间。B1 使用地下房型池，1F 与 2F 共用靠窗和室内房型。缺少合适背窗的外墙格位使用对窗位无要求的模板。3F 可以留空。纯房型稿通过 Python 模块独立构建和渲染。
- 数据包的 `data/craftov/craftov/snow_lab_crate_candidates.json` 按房型 ID 保存 `[[x, y, z], ...]`。`SnowArena` 按当局实际放置的模板读取候选，沿用 `SnowArchitecture.roomOrigin`、模板旋转和楼层高度将候选点转为世界坐标。每个有可用候选点的房间会生成一只常规箱。
- 入池时校验尺寸、方向和楼层，确认装配后家具、外窗、板面灯和箱位相容。运行 `./gradlew checkSnowLayouts`，再用 `./gradlew runDeploymentPreview -PverifySnowDefense=<seed>` 查对应种子的装配。用目标版本客户端检查进入、照明、挂画或箱位净空时，注明截图种子和房型位置。
