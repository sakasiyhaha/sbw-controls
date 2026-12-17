# SBW Controls — 飞行相机模式与滚转语义

> 适用版本：SBW Controls 1.3.0（2026-12-17，相机模式重构 + A/D 输入层修复）
> 目标参考：Battlefield 6 / Delta Force 的第三人称飞行追尾相机与“视角是否随机体滚转”设置。
> 本文只描述当前生效的 `CameraHandler → CenteredChaseCamera` 相机路径；旧的 `DynamicCameraEngine`、`OffsetPipeline`、`RollPipeline` 等已不再驱动相机，相关旧配置为 legacy。

---

## 1. 先看结论：三个独立语义

“视角随机身旋转”不是单一开关，至少有三层：

| 语义 | 由什么控制 | 说明 |
|---|---|---|
| **视角 roll**（画面是否随机体滚转） | `roll_follow_mode`（固定翼动态）、`helicopter_roll_follow_mode`（旋翼机动态）、`CENTERED_FOLLOW`（固定 100%） | 对应 BF6 的 `Third Person Aircraft Camera Roll` 与 Delta 的 `战斗机滚转时相机跟随(TPS视角)` |
| **机位是否绕机体 roll 轴公转** | 动态模式：不公转；`CENTERED_FOLLOW`：随机体公转 | 动态模式只让镜头朝向 roll，机位保持在 yaw/pitch/速度平面；避免滚转时飞机看起来“绕圈” |
| **yaw/pitch 是否锁定机体轴** | `view_mode`、`aim_mode`、`follow_hard_rotation` | `CENTERED_FOLLOW` 的硬跟随锁定机体轴；动态模式用输入通道/PathFrame 偏移；`CENTER_STRICT` 严格看向中心 |

---

## 2. 视角模式（`global_view_mode` / `airplane_view_mode` / `helicopter_view_mode`）

| 模式 | 行为 | 适合 |
|---|---|---|
| `NATIVE` | 完全交回 Superb Warfare 原生座位机位；本模组不覆盖角度/位置/FOV | 对比原生、或用户偏好原生 |
| `CENTERED_DYNAMIC` | 动态追尾相机：固定翼独立机位或 SW 座位机位 + PathFrame + 摆臂惯性 + 滚转跟随模式 + 速度 FOV + 输入通道偏移 | BF6 / Delta 式动态手感 |
| `CENTERED_FOLLOW` | 刚性机身跟随：固定翼独立机位会随 yaw/pitch/roll 绕机体公转，视角满随机体 roll；SW_OVERRIDE/旋翼机也做 roll 轨道 | “视角完全随机身旋转”的机身锁定模式 |

类型级 `VehicleViewMode`：

```text
FOLLOW_GLOBAL     使用全局模式
NATIVE            该类型强制原生
CENTERED_FOLLOW   该类型强制机身跟随
CENTERED_DYNAMIC  该类型强制动态追尾
```

---

## 3. 滚转跟随模式（动态模式）

### 3.1 固定翼：`camera.roll_follow_mode`

| 值 | 行为 | 对应 |
|---|---|---|
| `HORIZON` | 动态镜头 roll = 0（仅保留输入 roll 通道的额外偏移）；机身相对画面滚转，地平线稳定 | BF6 `Third Person Aircraft Camera Roll` **OFF**（KamiGame 推荐） |
| `PARTIAL` | 动态镜头 roll = `bank_follow`（默认 0.35）；BF6/Delta 没有的连续强度扩展 | 模组扩展 / 旧自定义手感 |
| `BODY` | 动态镜头 roll = 机体 roll；镜头随机体滚转、景物倾斜（机位不公转，不是严格机身系锁定；严格锁定用 `CENTERED_FOLLOW`） | BF6 开关 **ON** / Delta 推荐 **ON** |

**重要：动态模式下 roll 只作用于镜头朝向（`eventRoll`），不会让机位绕机体 roll 轴公转。**
依据 BF6 1.4.2.0 官方开发者更新：官方专门调整了第三人称相机枢轴，减少滚转时“飞机看起来在绕圈”的视觉移动；并把第三人称相机视线与 aim/ping/spot 对齐。动态模式保留“机位在 yaw/pitch/速度平面”的做法。

### 3.2 旋翼机：`camera.helicopter_roll_follow_mode`

- 默认 `HORIZON`：保持此前旋翼机动态相机“机体 roll 不进入镜头”的行为。
- `PARTIAL` / `BODY`：按 `bank_follow` / 100% 让旋翼机动态镜头 roll 跟随；同样不绕机体公转。
- `CENTERED_FOLLOW` 下旋翼机始终满 roll，且机位绕 roll 轴公转。

### 3.3 与 `CENTERED_FOLLOW` 的区别

| | `CENTERED_DYNAMIC` + `BODY` | `CENTERED_FOLLOW` |
|---|---|---|
| 镜头 roll | 100% 随机体 | 100% 随机体 |
| 镜头 yaw/pitch | 动态：机体 yaw/pitch + 输入通道偏移/PathFrame | 硬跟随默认锁定机体轴；关闭硬跟随后可中心瞄准 |
| 机位 roll 公转 | **不公转** | **随 roll 公转** |
| 输入/动态通道 | 生效 | 通常被硬跟随锁定为 0 |
| 用途 | BF6/Delta 式滚转跟随 | 纯机身锁定/观察 |

---

## 4. 瞄准模式（`camera.aim_mode`）

| 值 | 行为 | 备注 |
|---|---|---|
| `CENTER` | 相机看向注视点，再叠加 yaw/pitch 输入通道偏移 | 旧默认：屏幕中心不完全等于机体中心；动态偏移保留旧手感 |
| `CENTER_STRICT` | 相机前向严格指向注视点，不加输入通道偏移 | BF6 式“相机射线 = 准星/瞄准射线”参考；尚未作为默认 |
| `PARALLEL` | 相机轴平行机体轴；动态模式忽略 yaw/pitch 输入通道 | 刚性跟随/远距空战 |

`CENTER` / `CENTER_STRICT` 的注视点 = 机体中心（动态固定翼可加 `look_ahead`）。
`CENTERED_FOLLOW` + `follow_hard_rotation=true` 时会跳过中心瞄准，直接使用机体 yaw/pitch（锁定机体轴）。
`channel_yaw_*` / `channel_pitch_*` 只在 `CENTER` 下生效；`CENTER_STRICT` 与 `PARALLEL` 都会忽略它们（`channel_roll_*` 仍生效）。

> 注意：服务器开火/炮弹方向仍由既有 `getShootVec` Mixin 和中心瞄准逻辑决定；本文的相机模式不改变开火方向/协议。

---

## 5. 动态手感参数（BF Dynamic 页）

| 配置 | 默认/参考调参值 | 作用 |
|---|---|---|
| `path_blend` | 0.35 默认 / 当前 0.276 | 机位方向从机头混向速度矢量；`pathAuthority` 在倒飞/大偏角时收回，避免机位翻转 |
| `look_ahead` | 0.0 | 注视点沿飞行方向前移；仅动态固定翼 CENTER/CENTER_STRICT 的注视点使用（PARALLEL 不改变方向） |
| `bank_follow` | 0.35 | 仅 `PARTIAL` 模式使用的 roll 比例（固定翼 + 旋翼机） |
| `position_lag` | 0.08s | 动态固定翼独立摆臂方向的弹簧滞后（只平滑方向，不平移目标） |
| `adaptive_gain` | 1.5 | 急转/急滚时缩短摆臂滞后的自适应增益 |
| `fov_gain` | 0.10 默认 / 当前 0.055 | 速度 FOV 增益：`1 + gain * clamp(speed/2, 0, 1)`；固定翼始终生效，旋翼机需 `helicopter_fov_enabled=true`（默认关闭） |
| `tps_fov` | 0.0 | 第三人称飞行基础 FOV（度）；0 = 使用 Minecraft 当前 FOV；BF6 可试 ~83，Delta TPS 可试 ~110–120 |
| `channel_yaw_gain` / `channel_pitch_gain` / `channel_roll_gain` | 当前 8 / 1 / 0 | 输入通道给相机的额外角度偏移，经弹簧平滑；yaw/pitch 仅在 `CENTER` 下生效 |
| `fixed_wing_distance` / `fixed_wing_height` | 当前 28.89 / 3.97 | 固定翼 INDEPENDENT 机位绝对距离/高度 |
| `aim_mode` | 当前 CENTER | 见上一节 |
| `follow_hard_rotation` / `hard_follow_height` | 当前 true / 2.04 | Follow 硬跟随：锁定机体轴、瞬时距离；高度仅固定翼 SW_OVERRIDE 生效 |

### 已做的稳定性/边界修复

- **动态 roll 不公转**：`HORIZON/PARTIAL/BODY` 只影响镜头 roll；机甲位保持 yaw/pitch/速度平面。
- **Follow 机位 roll 公转**：固定翼 INDEPENDENT 与 SW_OVERRIDE / 旋翼机统一（Rodrigues 绕机体 forward 轴）。
- **pathAuthority**：速度与机头反向/大偏角时收回 PathFrame，防止失速/倒飞机位 180° 翻转；正常前飞不变。
- **碰撞**：独立固定翼机位“障碍靠近时立即收臂、远离时平滑放出”；Follow 在 SW_OVERRIDE/旋翼机公转后也重新收臂，并向内瞬时、向外 0.08s 平滑；距离/通道弹簧有效 dt 上限 0.1s（低 FPS 更稳）。
- **状态重置**：换载具/换座位/切换 view mode/切换 backend 时重置 `CenteredChaseCamera`（摆臂、碰撞、roll 通道、boom）。
- **总开关**：`camera.enabled=false` 现在真正关闭本模组相机与 FOV；不再只是关闭 HUD。
- **第一人称/ADS/前视/freeCam/非驾驶位**：不接管相机；FOV 同步跳过并重置，不再出现半截 FOV。
- **freeCam 释放回中**：自由相机期间记录最后一帧视角；释放后视角在 0.22s 内以最短弧平滑混回当前动态/跟随视角（机位立即回到追尾位）。
- **原版前视**：`THIRD_PERSON_FRONT` 跳过本模组相机，保留 MC 前视。
- **NoseMarker 投影**：`nose_marker` / `replace_crosshair` 的屏幕投影现在计入相机 event roll 与实际世界 FOV（世界 FOV 值由 FOV 回调记录，不采用手部投影的 70° 基值），在 BODY/FOLLOW 下不再相对真实炮口方向偏移；`replace_crosshair` 可单独开启（隐藏 SW 准星并画替代十字）。

### 一键参考预设（战地动态页底部）

按钮会切到动态跟随（全局/固定翼/旋翼机 `CENTERED_DYNAMIC`）、`preset=BATTLEFIELD`，并改相机手感相关激活项；保留固定翼后端、距离/高度、输入方案等；套用后可继续在 UI 微调。

| 预设 | roll | aim | path | posLag | adaptive | tpsFov | channel yaw/pitch | fovGain |
|---|---|---|---:|---:|---:|---:|---|---:|
| **BF6 参考（水平稳定）** | HORIZON（固定翼+旋翼机） | CENTER_STRICT | 0.20 | 0.04 | 1.5 | 83 | 0 / 0 | 0 |
| **Delta 参考（滚转跟随）** | BODY（固定翼+旋翼机） | CENTER | 0.30 | 0.07 | 2.0 | 100 | 8 / 1 | 0 |

- BF6 预设选择“地平线稳定”而非 roll ON，是因为公开攻略（KamiGame）与防晕动考虑更推荐 OFF；想试 BF6 roll ON 可再手动切 `BODY`。
- Delta 预设使用 roll ON + 较宽 TPS FOV；100° 是 Minecraft 观感折中，非 Delta 的 120° 直接照搬；可按画面改 `tps_fov`。
- 这两个预设是**参考起点**，不是对 BF6/Delta 内部参数的逆向；两者都会 `preset=BATTLEFIELD` 且 `fovGain=0`。旧 `CameraPreset` 只剩 `fovScale` 影响速度 FOV（`DELTA=0.2`、`WARTHUNDER=0.35`、`VANILLA=0` 时跳过 FOV）；旧引擎参数不参与。
- 两个预设都会开启 `helicopter_fov_enabled` 并切到动态视图；默认配置（未点预设/未开开关）旋翼机保持旧 FOV。
- 命令：`/sbwctl camera bf6`、`/sbwctl camera delta` 与按钮使用同一套值。

---

## 6. FOV

- 基础 FOV：`tps_fov` 非 0 时第三人称飞行使用该绝对 FOV；为 0 时使用 Minecraft 当前 FOV。仅动态/跟随的第三人称飞行生效。
- 速度 FOV：`基础FOV × (1 + fov_gain * preset.fovScale * clamp(speed/2, 0, 1))`，0.08s 平滑；动态与跟随模式都会生效。只处理 Forge 的世界 FOV 调用（`usedConfiguredFov=true`），手部 FOV（70° 基值）不参与。
- 旋翼机：`camera.helicopter_fov_enabled=false`（默认，保持旧旋翼机 FOV）时关闭；显式开启或套用 BF6/Delta 参考预设后，`tps_fov` 与速度 FOV 都生效。
- 第一人称 / ADS / 前视 / freeCam / 非驾驶位：无速度 FOV，倍率重置 1.0。
- `CameraPreset` 仍只影响 `fovScale`（`BATTLEFIELD=1.0`、`DELTA=0.2`、`WARTHUNDER=0.35`、`VANILLA=0` 跳过 FOV）；参考预设设为 `BATTLEFIELD`。
- BF6 的 79–83 / Delta 的 80–130 是各自独立 FOV 标尺，不一定直接等于 Minecraft 的视觉 FOV；`tps_fov` 需要按 Minecraft 画面观感实测调整。

---

## 7. BF6 / Delta 参考与差异

| 项目 | BF6 | Delta Force | SBW Controls |
|---|---|---|---|
| 滚转跟随 | 二值 `Third Person Aircraft Camera Roll`；社区推荐 OFF（KamiGame）但默认/部分攻略 ON；ON=镜头随机体滚转 | 二值 `战斗机滚转时相机跟随(TPS视角)`；攻略推荐 ON；默认未核实 | `roll_follow_mode`：HORIZON（BF6 OFF）/ BODY（ON）/ PARTIAL（扩展）；默认 PARTIAL 保留用户当前 0.35 |
| 枢轴/公转 | 1.4.2.0 调整 3PS 枢轴，减少滚转“绕圈”；移除 3PS 阻尼 | 公开资料无细项 | 动态模式不公转；Follow 模式公转（`follow_hard_rotation=true` 时刚性锁定） |
| 第三人称 FOV | 独立，79–83 | 独立，80–130，推荐约120 | `tps_fov` 可选绝对基础 FOV（默认0=MC FOV）+ 速度 FOV |
| 自由视角 | V 自由环视 | V 后视（无完整 freelook） | SW 原生 freeCam 跳过本模组相机；释放后视角 0.22s 平滑回中（机位立即回追尾位） |
| 第一人称 | C 切换；部分载具固定 | C 切换；FPV 精确瞄准 | 第一人称/ADS 完全原生；不参与 roll follow |
| 阻尼/角度率 | 1.4.2.0 移除 3PS 阻尼，更直接 | 未公开 | 有摆臂/输入通道弹簧；无独立“机体角速度→镜头滞后/前导”通道 |
| 速度 FOV / 速度矢量跟随 | 无公开依据 | 无公开依据 | 模组扩展（默认值保留用户手调） |

参考来源（外部资料，供设计对照；非官方对本模组的认可）：
- BF6 推荐设置与载具 3PS FOV：[神ゲー攻略](https://kamigame.jp/battlefield-6/page/391123484870246302.html)
- BF6 官方 Flight Camera and Controls Update（1.4.2.0；本环境直连 403，据搜索索引）：[EA Forums](https://forums.ea.com/discussions/battlefield-6-general-discussion-en/flight-camera-and-controls-update/13662692)
- Delta Force 推荐设置（滚转跟随 ON、TPS FOV）：[GameWith](https://gamewith.jp/deltaforce/482153)

---

## 8. 配置与 UI 位置

```text
配置 → 相机
  ├─ 视角模式（MODE）
  │    全局/固定翼/旋翼机 view mode、固定翼后端、Follow 硬旋转、
  │    Follow 高度、瞄准模式、固定翼距离/高度
  ├─ 动态（DYNAMIC）
  │    Yaw/Roll/Pitch 输入通道增益/滞后、弹簧阻尼、反转
  ├─ 战地动态（BATTLEFIELD）
  │    PathFrame、前视、部分滚转比例、摆臂滞后、速度 FOV、
  │    固定翼滚转模式、旋翼机滚转模式、旋翼机速度 FOV、基础 TPS FOV、
  │    BF6 / Delta 一键参考预设
  └─ 相机距离（DISTANCE）
       EXTRA/TOTAL、固定翼/旋翼机距离、碰撞、平滑
```

UI 会按当前模式/后端即时启用或禁用不生效的控件（切换 view mode、backend、hard follow 后会重建控件）：

- `CENTER_STRICT` / `PARALLEL`：禁用 yaw/pitch 通道与对应反转；`PARALLEL` 额外禁用 `look_ahead`
- `hard_follow_height`：仅固定翼 `CENTERED_FOLLOW + SW_OVERRIDE + follow_hard_rotation` 时启用
- `fixed_wing_distance/height`：仅固定翼非 NATIVE + `INDEPENDENT` 时启用
- `aim_mode`：仅存在动态模式，或 Follow 且 `follow_hard_rotation=false` 时启用
- `bank_follow`：固定翼或旋翼机至少一个动态且 roll 模式为 `PARTIAL` 时启用
- `position_lag`：仅固定翼动态 + `INDEPENDENT` 时启用；`path_blend` 在 `SW_OVERRIDE` 动态下不改变机位（只有 `look_ahead>0` 时影响注视点）
- `helicopter_fov_enabled`：仅旋翼机非 NATIVE 时可用
- 视角模式页底部状态显示当前固定翼/旋翼机模式与两个 roll 模式

相关配置键（`config/sbwcontrol-client.toml`）：

```toml
global_view_mode = "CENTERED_DYNAMIC"
airplane_view_mode = "FOLLOW_GLOBAL"
helicopter_view_mode = "FOLLOW_GLOBAL"
fixed_wing_backend = "INDEPENDENT"
aim_mode = "CENTER"
roll_follow_mode = "PARTIAL"
helicopter_roll_follow_mode = "HORIZON"
helicopter_fov_enabled = false
tps_fov = 0.0
enabled = true
```

命令：

```text
/sbwctl camera status   打印当前生效的模式/滚转/Path/FOV 参数
/sbwctl camera on|off   相机总开关（现在真正控制相机与 FOV）
/sbwctl camera bf6      应用 BF6 参考（HORIZON + CENTER_STRICT + 83° TPS FOV 等）
/sbwctl camera delta    应用 Delta 参考（BODY + 0.30 path + 100° TPS FOV 等）
/sbwctl camera rollmode airplane|helicopter HORIZON|PARTIAL|BODY
/sbwctl camera aimmode CENTER|CENTER_STRICT|PARALLEL
```

---

## 9. 遥测 / 调试

`sbwcontrol-telemetry` 的 `camera` 节点新增真实生效字段：

```text
viewMode
fixedWingBackend
aimMode
rollFollowMode
effectiveBankFollow
pathAuthority
boomWantedDistance
boomDistance
boomClamped
fovMultiplier
effectiveFov
```

`vehicle` 节点保留 `power/forwardInputDown/sprintInputDown/verticalSpeed`。
旧遥测字段（stockRoll/activity/agility/edge*/recenter*/rollRatio 等）仍可能为 0/旧值，属 legacy，不再代表当前相机路径；以新增字段为准。

---

## 10. 验证与已知边界

### 自动化

```text
compileJava  BUILD SUCCESSFUL
runGameTestServer  All 7 required tests passed
```

`cameraFlightMath` 覆盖：

- `CameraRollMode` 解析（HORIZON=0 / PARTIAL=bank_follow / BODY=1）
- `pathAuthority` 前飞=1、倒飞/侧向=0
- Follow roll 轨道 Rodrigues 符号（与独立机位 rotation 一致）
- 另有输入层/武器测试：固定翼原生 mouseX 偏航反解、旋翼机 yawSpeed/滚转补偿、A-10 Bomb 不被中心瞄准覆盖（Cannon 仍覆盖）

### 仍需实机 V3

- 一键预设：BF6 参考（HORIZON+CENTER_STRICT+83°/channel 0+posLag0.04）与 Delta 参考（BODY+CENTER+100°/channel yaw8+posLag0.07）；确认按钮/命令一致，随后可正常微调
- UI 真话化：切 view mode / backend / hard follow 后控件即时重建；BF Dynamic 切 roll 模式后 `bank_follow`/预设状态立即更新；NATIVE 下预设仍可用；`CENTER_STRICT`/`PARALLEL` 禁用 yaw/pitch 通道、`PARALLEL` 额外禁用 look_ahead；`hard_follow_height`/固定翼距离高度按后端启用；MODE 页底部显示当前模式+roll
- 固定翼：HORIZON/PARTIAL/BODY、A-10/J-16 急转/滚转 60–180°/失速倒飞/俯冲掠地
- 旋翼机：AH-6/MI-28 的 HORIZON/PARTIAL/BODY、速度 FOV、Follow 公转
- Follow 硬跟随开关/高度、CENTER/CENTER_STRICT/PARALLEL、SW_OVERRIDE、前视、freeCam、第一人称/ADS、换座/换机/限帧
- freeCam：按住自由视角再释放，确认 0.22s 视角回中不硬切、切 FPV/前视/NATIVE 时不会残留旧自由视角
- 贴地/墙边：Follow + SW_OVERRIDE/旋翼机在 60–180° 滚转时公转后不穿模；freeCam 释放后立即换座/切模式不混入旧自由视角
- FOV=90/100 + `nose_marker`/`replace_crosshair`：确认 NoseMarker 与遥测 effectiveFov 使用世界 FOV 而非手部 70°；`replace_crosshair` 单独开启也能画出替代准星
- 较大 `tps_fov`（如 Delta 100°）：确认 Superb Warfare HUD 可见角/标记大小随捕获 FOV 变化仍可接受
- 旋翼机旧配置（无 `helicopter_fov_enabled` 键）保持旧 FOV；开启开关 / 参考预设后才应用 FOV
- 相机/瞄准/炮弹/输入控制回归

### 已知限制

- 旧的 `DynamicCameraEngine` / `Offset*` / `Roll*` / `PositionPipeline`、`recenter_*`、`edge_*`、`roll_*_enabled/coupling/lag`、`roll_ratio`、`sticky_*`、`first_person` 等配置不再驱动当前相机；保留为避免破坏旧 TOML，但不要再用它们调手感。唯一兼容例外：旧 `sticky_rigid + roll_airplane_enabled` 仍按旧行为抑制 FOV。
- 动态相机的 yaw/pitch 偏移来自输入通道 + 摆臂/PathFrame，不是独立的机体角速度滞后/前导；尚无“BF6 1.4.2 移除阻尼”式的专用低滞后通道。
- `tps_fov` 是绝对基础 FOV，会覆盖 Minecraft 当前 FOV 对第三人称飞行的影响；与速度 FOV 叠加，需实机按观感调。
- 较大 `tps_fov` 会被 Superb Warfare 的 FOV 捕获逻辑用于 HUD 可见角/标记缩放（`ClientEventHandler.fov`），可能放宽可见角或缩小标记，需实机确认。
- `CENTER` 仍有输入通道二次偏移；需要严格“相机射线=准星射线”时用 `CENTER_STRICT`。
- freeCam 释放已做 0.22s 视角最短弧回中；机位仍立即回到追尾位（不是 BF6 式完整轨道回中）。
- NoseMarkerHud 已计入相机 roll 与基础/速度 FOV，但 Superb Warfare 自身的额外 FOV 效果（如 ADS/缩放）仍以跳过该状态为准；freeCam 下沿用原版投影。
- 动态 BODY 滚转时，机位不公转；若需要机位也绕 roll 公转，用 `CENTERED_FOLLOW`。
- `CENTERED_DYNAMIC + BODY` 只保证“画面随机体滚转、机位不公转”，不是机身局部系刚性锁定（180° 时从机腹侧看）；严格机身系锁定用 `CENTERED_FOLLOW`，且只有 `follow_hard_rotation=true` 时才是硬锁定。
- `CENTERED_FOLLOW + follow_hard_rotation=false + CENTER` 会因瞄准线偏移让机体在画面中产生几度倾斜；需要严格刚性时保持 `follow_hard_rotation=true`。

---

## 11. V3 实机试飞脚本（建议顺序）

> 目的：用真实客户端 + 你的实际配置验证 V0–V2 之外的手感/渲染链路；每步记录 `/sbwctl camera status`、遥测 `camera` 节点和感受。
> 升级前先备份旧 jar、`config/sbwcontrol-client.toml` 与服务端 `sbwcontrol-server.toml`。

### 准备

1. 备份当前 `config/sbwcontrol-client.toml`、`mods/` 中的旧 jar；确认 `mods/sbwcontrol-1.3.0.jar` 的 SHA256 与发布记录一致。
2. 启动游戏后：

```text
/sbwctl camera status
/sbwctl telemetry on
```

3. 想验证 NoseMarker/FOV：在 TOML 或 UI 开启 `nose_marker`/`replace_crosshair`，把游戏 FOV 设成 90 或 100，再按下面 FOV 条目试。
4. 想对比参考预设前先保存当前自定义值（或复制 TOML）；`camera bf6|delta` 会覆盖相机手感字段。

### A. 固定翼滚转语义（核心）

| 步骤 | 操作 | 期望 |
|---|---|---|
| A1 | 上 A-10/J-16，`/sbwctl camera rollmode airplane HORIZON` | 滚转 60/90/180°：地平线保持水平，机身相对画面滚转；机位不绕机体 roll 轴公转 |
| A2 | `rollmode airplane BODY` | 镜头随机体滚转，景物倾斜；机位仍在后方/上方（不“绕圈”）；约 180° 时从机腹侧看而非机身局部系锁定 |
| A3 | `rollmode airplane PARTIAL` 并调 `bank_follow` | 部分跟随；`bank_follow` 滑块在 PARTIAL 下可用，切 HORIZON/BODY 后即时禁用 |
| A4 | `camera rollmode ...`、UI、`/sbwctl camera status` 互相切换 | 三处一致；`status` 的 roll/eff bank 与配置解析一致（动态模式；Follow 实际恒 1，NATIVE 不应用） |
| A5 | 切 `CENTERED_FOLLOW`，`follow_hard_rotation=true`，贴地/墙边 60–180° 滚转 | 机位随机体 roll 公转并锁定机体轴；公转后不穿地形；离开障碍时半径平滑放出 |
| A6 | Follow 下关闭 hardFollow，试 `CENTER`/`CENTER_STRICT`/`PARALLEL` | 中心瞄准/严格中心/机体平行差异符合文档；CENTER_STRICT/PARALLEL 下 yaw/pitch 通道滑块禁用 |

### B. FOV / NoseMarker / 准星

| 步骤 | 操作 | 期望 |
|---|---|---|
| B1 | 游戏 FOV=90，`tps_fov=0`，开 `nose_marker` | NoseMarker 投影与真实炮口方向一致；遥测 `effectiveFov≈90×(1+速度FOV)`，不是 70° |
| B2 | 套 BF6 参考（`tps_fov=83`）或手动设 83；套 Delta 参考（100） | 第三人称基础 FOV 生效；手部/第一人称不被误改；注意 SW HUD 可见角/标记缩放变化 |
| B3 | 开 `replace_crosshair=true`、`nose_marker=false` | SW 原准星被替代十字替换（不再出现“两处都没有”）；异常时两者自动关闭 |
| B4 | 切第一人称/ADS/前视/freeCam/非驾驶位 | 本模组相机与 FOV 不接管；无半截 FOV；第一人称/ADS 不画 NoseMarker；前视/freeCam/非驾驶位若开启则按原版相机/FOV 投影，不叠加本模组 roll/FOV |

### C. 预设

| 步骤 | 操作 | 期望 |
|---|---|---|
| C1 | 点“套用 BF6 参考”或 `/sbwctl camera bf6` | 切动态视图；HORIZON + CENTER_STRICT + path0.20 + posLag0.04 + tpsFov83 + channel0；`status` 与按钮一致 |
| C2 | 点“套用 Delta 参考”或 `/sbwctl camera delta` | 切动态视图；BODY + CENTER + path0.30 + posLag0.07 + tpsFov100 + channel 8/1；距离/后端/输入方案未被改 |
| C3 | 两种 view mode 都是 NATIVE 时点预设 | 按钮仍可用并把视图切回动态 |
| C4 | 套预设后切回 PARTIAL | `bank_follow` 为 0.35（预设会重置该值，文档已注明） |

### D. 旋翼机

| 步骤 | 操作 | 期望 |
|---|---|---|
| D1 | 旧配置（不设 `helicopter_fov_enabled`，TOML 中 false）飞 AH-6/MI-28 | 旋翼机 FOV 保持旧行为（不因新键突然变宽） |
| D2 | 开 `helicopter_fov_enabled=true` 或套预设 | `tps_fov` + 速度 FOV 生效；`status` 显示 heliFov=true |
| D3 | `/sbwctl camera rollmode helicopter HORIZON/PARTIAL/BODY` | 动态镜头 roll 按模式变化；机位不公转 |
| D4 | 旋翼机 `CENTERED_FOLLOW` 贴地滚转 | 机位公转 + 公转后收臂，无穿模/半径跳变 |

### E. freeCam / 模式切换

| 步骤 | 操作 | 期望 |
|---|---|---|
| E1 | 动态/跟随中按住自由视角再释放 | 0.22s 视角平滑回中（不硬切）；机位立即回追尾位；无旧自由视角残留 |
| E2 | 释放后 0.22s 内切座位/切 view mode/backend/前视/NATIVE | 不混入旧自由视角；首帧无明显距离/高度跳变 |
| E3 | freeCam 期间切第一人称/离开载具/关相机 | 过渡状态清理；回动态时从干净状态开始 |

### F. 回归与边界

- 飞行控制：RollBird/YawBird/Hybrid/CUSTOM 鼠标/键盘输入、原生鼠标偏航、自动回中、失速/倒飞。
- 瞄准/炮弹：`getShootVec` 中心瞄准、机炮/火箭/炮塔方向；CENTER 与 CENTER_STRICT 差异。
- 多人/协议：`CtlPacket`、方案切换、重连；客户端/服务端同版本。
- 低帧率（限 30/60 FPS）、换载具/换座、切配置页/重载 TOML、`camera.enabled=false`。
- 记录：`latest.log` 无异常；`sbwcontrol-telemetry` 的 `effectiveFov/viewMode/rollFollowMode/boom*` 与实际一致。

### 回滚

- 升级前先备份旧 jar 与 client/server TOML；回滚时把旧 jar 放回 `mods/` 并恢复 TOML。
- 若只回滚相机行为：至少保留 `roll_follow_mode="PARTIAL"`、`helicopter_roll_follow_mode="HORIZON"`、`tps_fov=0.0`、`helicopter_fov_enabled=false`，即可保持与旧版一致的相机/FOV 行为。
