# SBW Controls — Changelog

## 1.3.0 — 2026-12-17

### Highlights

- New BF6 / Delta Force style third-person camera modes, roll-follow semantics (`HORIZON` / `PARTIAL` / `BODY`), `CENTER_STRICT` aim, FOV controls, BF6/Delta reference presets, freeCam return blend and NoseMarker roll/FOV projection.
- Fixed the recurring A/D turn "projectile follows the rotation tangent" bug at the input layer: fixed-wing A/D now uses the native `mouseMoveSpeedX` yaw path (rotorcraft inverse also accounts for `yawSpeed` and roll coupling), with bombs no longer wrongly overridden by the center-aim shoot-vector fallback.
- Camera config, UI truthfulness, telemetry, tests and docs updated; existing client/server TOML values preserved (`helicopter_fov_enabled` defaults to `false` to keep old rotorcraft FOV).

### 修复：A/D 转弯时子弹/火箭偏向切线（2026-12-16 追加）

- 根因回归到输入层：固定翼 A/D 仍直接写 `yRot`，与 SW `aircraftEngine` 的原生 `mouseMoveSpeedX` 偏航/更新旋转形成第二写入者；A-10A 机炮/火箭同样受影响。
- 固定翼 A/D 改为反解原生 `mouseMoveSpeedX` 偏航公式（`yawSpeed * clamp(0.24 * speed * mouseX, ±(0.3 + 3.2*|calculateY(roll)|))`），不再直接 `setYRot`；目标仍是 `fixed_wing_yaw_rate`，实际权限按 SW 原生速度/坡度限制（平飞较弱、带坡度可到配置值）。
- 固定翼 mouse-X 耦合进滚转的 `0.02*(60-|roll|)/60*mouseX*dot(vel,view)` 项在 `deltaRot` 中抵消，鼠标滚转通道保持独立。
- 旋翼机 A/D 反解补上 `yawSpeed`（MI-28=0.85）、地面/空中系数与损坏偏置；同时抵消 mouse-X 对滚转的 `0.25*propeller` 耦合，A/D 不再额外诱导滚转。
- `getShootVec` 覆盖排除 `DeltaMovement`/`Bomb` 原生方向的武器（A-10A/Ju-87 炸弹不再被改成机头直线），Cannon/Rocket 仍保留最终方向兜底。
- GameTest：`serverFieldInjection` 改为验证固定翼原生 mouseX/滚转补偿/不直接写 yRot；`helicopterNativeYawFormula` 校验 yawSpeed+滚转补偿；新增 `bombShootVecNotOverridden`（A-10 Bomb 不被覆盖、Cannon 仍覆盖）。

### 飞行手感（1.2.0 后本地改动）

- 固定翼/旋翼机调参拆分：`fixed_wing_yaw_rate=45°/s`、`fixed_wing_roll_scale=3.0`、`max_yaw_rate=75°/s`（旋翼机）、`roll_scale=4.5`、`pitch_scale=20`。
- 固定翼 W 单键自动进入 SW 原生最大油门档（`fixed_wing_auto_sprint=true`），解决固定翼爬升动力不足。
- 固定翼俯仰输入包线（`fixed_wing_max_pitch=45°`、`fixed_wing_pitch_soft_zone=10°`、`fixed_wing_auto_pitch_return=true`）：接近上限平滑削减抬头输入，超过后以输入层低头修正拉回；不直接写 `xRot`。
- 客户端滚转独立平滑（`roll_smoothing=0.02s`），滚转为连续模拟 `deltaRot` 通道。
- `/sbwctlserver status` 输出固定翼/旋翼机拆分后的参数；GameTest 增加固定翼飞行辅助测试。

### 相机：BF / Delta 风格与滚转语义

- 新增 `CameraRollMode`：`HORIZON`（BF6 式地平线稳定）/ `PARTIAL`（`bank_follow` 自定义）/ `BODY`（BF6 roll ON、Delta TPS 滚转跟随）。
- 固定翼动态相机使用 `roll_follow_mode`（默认 `PARTIAL` 保留旧 `bank_follow=0.35`）；旋翼机新增 `helicopter_roll_follow_mode`（默认 `HORIZON`）。
- 动态模式滚转只旋转镜头朝向，机位保持在 yaw/pitch/速度平面，不绕机体公转；`CENTERED_FOLLOW` 保持机身公转（固定翼 INDEPENDENT / SW_OVERRIDE 与旋翼机统一），`follow_hard_rotation=true` 时才是严格刚性锁定。
- 新增 `aim_mode=CENTER_STRICT` 严格中心瞄准；`CENTER` 保留输入通道二次偏移；`PARALLEL` 真正保持机体轴（动态模式忽略 yaw/pitch 通道）。
- 动态 PathFrame 新增前向权限 `pathAuthority`：倒飞/大偏角时收回速度矢量混合，避免机位翻转。
- 摆臂自适应角速度改用 tick 级 roll 差；弹簧有效 dt 上限 0.1s；独立固定翼碰撞改为向内瞬时夹紧、向外平滑。
- 独立固定翼碰撞距离、摆臂、通道状态在换载具/座位/模式/backend 时重置。
- `camera.enabled=false` 现在真正关闭相机与 FOV；第一人称/ADS/前视/freeCam/非驾驶位统一跳过并重置 FOV。
- 固定翼支持速度 FOV；旋翼机 `helicopter_fov_enabled` 默认关闭以保持旧 FOV，开启/套用参考预设后同时应用 `tps_fov` 与速度 FOV。
- 新增 `camera.tps_fov`：可选第三人称飞行基础 FOV（0=使用 Minecraft 当前 FOV）；与速度 FOV 叠加。
- 战地动态页新增 **BF6 参考 / Delta 参考** 一键预设；命令新增 `/sbwctl camera bf6`，`camera delta` 与按钮共用同一套值。
- NoseMarker/替换准星投影计入相机 roll 与基础/速度 FOV（新增 `CameraMath.cameraAxes` 测试），滚转跟随时仍能正确显示实际炮口方向。
- freeCam 释放回中：记录自由相机最后视角，释放后 0.22s 内以最短弧平滑混回动态/跟随视角；切 FPV/前视/NATIVE/离开载具时清理过渡状态。
- 审查修复：FOV 只处理 Forge 世界投影（不再被手部 70° FOV 二次调用覆盖/加速）；Follow + SW_OVERRIDE/旋翼机公转后再次做地形收臂；freeCam 释放首帧复用上一帧干净局部机位并在换座/切模式/backend 时清过渡；`replace_crosshair` 可单独启用；NoseMarker/遥测 FOV 使用真实世界 FOV。
- UI 真话化：切 view mode/backend/hard follow 后控件即时重建（延后一 tick 并清焦点）；`CENTER_STRICT`/`PARALLEL` 禁用 yaw/pitch 通道、`PARALLEL` 额外禁用 `look_ahead`；`hard_follow_height`/固定翼距离高度/`position_lag`/`helicopter_fov_enabled`/`aim_mode` 按模式与后端启用；MODE 页状态显示当前模式与 roll 模式。
- Follow 非独立机位（SW_OVERRIDE/旋翼机）公转后碰撞半径改为“向内瞬时、向外 0.08s 平滑”，减少贴地滚转时半径跳变。
- 移除 `/sbwctl camera turnlag|ads|rollratio|rolllag|lateral` 这些只改旧引擎死键的调试子命令；保留 `status/on/off/adaptive/poslag/bf6/delta`。
- 新增 `/sbwctl camera rollmode airplane|helicopter HORIZON|PARTIAL|BODY` 与 `aimmode CENTER|CENTER_STRICT|PARALLEL`，便于 V3 快速切换与对比。

### 配置 / UI / 遥测

- 相机 → 战地动态页新增固定翼/旋翼机滚转跟随模式、旋翼机速度 FOV；按当前动态模式启用控件。
- 视角模式标签更新为“动态跟随 / 机身跟随”；aim_mode 标签更新为“中心+动态偏移 / 严格中心 / 机体平行”。
- `/sbwctl camera status` 输出当前模式/滚转/有效 bank/Path/FOV（含 `tpsFov`、`heliFov`）；`/sbwctl camera bf6|delta` 与按钮共用预设。
- 遥测新增真实字段：`viewMode/backend/aimMode/rollFollowMode/effectiveBankFollow/pathAuthority/boom*/fovMultiplier/effectiveFov`；旧字段保留为 legacy。
- 文档：[docs/CAMERA-MODES.md](docs/CAMERA-MODES.md)。

### 验证

- `compileJava`、`build` 通过。
- GameTest 7 项全部通过（相机数学 `cameraFlightMath`；固定翼/旋翼机原生鼠标偏航反解与滚转耦合补偿；A-10 炸弹不被中心瞄准覆盖、机炮仍覆盖）。
- 实机 V3 相机/滚转/机型矩阵仍待试飞确认。

### 已知边界

- 旧 `DynamicCameraEngine`、`Offset*`、`RollPipeline`、`recenter_*`、`edge_*`、`roll_*_enabled/coupling/lag`、`roll_ratio`、`sticky_*`、`first_person` 等不再驱动当前相机；保留键避免破坏旧 TOML。旧 `sticky_rigid + roll_airplane_enabled` 仍按旧行为抑制 FOV。
- 动态相机尚无独立“机体角速度→镜头滞后/前导”通道；`tps_fov` 为绝对基础 FOV（默认 0=MC FOV）；freeCam 释放只做视角回中，机位立即回追尾位。
- `CENTERED_DYNAMIC + BODY` 不是机身局部系刚性锁定（机位不公转，180° 从机腹侧看）；严格锁定用 `CENTERED_FOLLOW` + `follow_hard_rotation=true`。

## 1.2.0 — 2026-11-24

### 核心修复：RollBird 开火方向

- 修复 A/D 偏航时普通炮弹/火箭弹偏向旋转切线的问题。
  - 直升机 A/D 偏航改用原版 `mouseMoveSpeedX`，并按旧公式反算：
    `mouseX = yaw * max_yaw_rate / (40 * syncedPropellerRot)`。
  - 鼠标滚转最初改为原版 A/D 弹性按键模拟，后因手感迟钝在同版本热修中恢复为无级 `deltaRot`。
  - 新增 `VehicleEntity.getShootVec` Mixin：服务端实际开火方向覆盖为客户端当帧瞄准方向，机炮/火箭弹/炮塔全部生效。
  - 炮塔 yaw 补偿符号修正为 `bodyYaw - aimYaw`，并按真实炮塔包线 clamp。
  - RollBird 中心瞄准现在在第一人称、FOLLOW、DYNAMIC 全部相机模式下生效。

### 相机

- 固定翼独立机位后端（`INDEPENDENT` / `SW_OVERRIDE`）：
  - 目标点使用插值后的飞机包围盒中心；
  - 相机相对机体的绝对距离/高度；
  - 独立碰撞射线 + 距离平滑；
  - 避免 SW 座位机位和 freeCamera 造成的抖动。
- 跟随模式 180° 滚转修复：
  - 载具 yaw/pitch/roll 使用最短角插值；
  - 相机 yaw/pitch/roll 跨 ±180° 连续化；
  - 硬跟随直接使用机体姿态，减少 look-at 与 roll 混合导致的翻转抽搐。
- 动态模式机位不随机体 roll 旋转。
- 固定的 120Hz 子步弹簧、阻尼、角速度平滑、软限幅（1.1.0 引入，继续保留）。

### 输入手感

- 鼠标滚转灵敏度调整：`roll_gain` 默认/活动值降低，减少“鼠标一动就大坡度”。
- `smoothing` 默认更快；`stick_center_time` 默认更短，松杆回中更快。
- RollBird 的 A/D 偏航继续沿用 `max_yaw_rate`、客户端 smoothing/sensitivity 参数函数。
- **滚转手感热修（同版本 1.2.0 覆盖）**：
  - 移除 6 tick 脉冲按键，恢复无级 `setDeltaRot(-roll * roll_scale)`；
  - 新增独立 `roll_smoothing`（默认 `0.02s`），不再与偏航共用 `smoothing`；
  - 新增 `roll_scale`（默认 `6.0`）及服务端 UI 滑条；
  - 解决滚转“大惯性、迟钝、跟不上鼠标”的问题。

### 配置 / UI

- 视角模式页新增固定翼相机后端、独立距离、独立高度。
- 相机距离页继续提供 EXTRA / TOTAL、固定翼/直升机距离、碰撞和距离平滑。
- 服务端页面：`max_yaw_rate`、`pitch_scale`、`roll_scale`、输入超时、允许方案、载具类型、日志。
- 输入手感页：`smoothing`、独立 `roll_smoothing`、增益、死区等。
- 清理废弃配置：`yaw_scale`、`separate_yaw` 及其 UI/命令/语言键（`roll_scale` 在滚转热修中恢复）。
- 清理重复注释和不再使用的测试辅助函数。

### 网络 / 兼容

- 控制包协议版本升级到 **3**；客户端和服务端都需要 `sbwcontrol-1.2.0`。
- 新增 Mixin 配置 `sbwcontrol.mixins.json`，已写入 `mods.toml`。
- 依赖不变：Minecraft 1.20.1、Forge 47.3.0、Superb Warfare 0.8.9.2、Kotlin for Forge 4.12.0。

### 测试

- Forge GameTest 4 项全部通过：
  - 三通道输入注入；
  - MI-28 炮塔中心瞄准符号；
  - AH-6 固定炮 `getShootVec` 中心瞄准覆盖；
  - 直升机 `mouseMoveSpeedX` 偏航公式。
- 独立 Python 数值验证：矩阵链、炮塔随动律、发射/命中误差、旧符号未来侧热力图。

### 已知边界

- 固定翼使用直接 `yRot` 偏航（固定翼引擎没有同形式的 mouse X 偏航项）。
- 动态相机下屏幕中心不等于机头，但炮弹方向以发射装置/机体前向为准。
- HUD 圆圈/工字仍由 Superb Warfare 实际发射方向投影；独立的弹道预判 HUD 尚未实现。
- 大滚转/大俯仰时 Superb Warfare 的欧拉近似可能有约 1°~7° 耦合误差。

---

## 1.1.0 — 2026-11-07

- 第三人称动态相机改为固定 120Hz 子步物理弹簧。
- 新增 `spring_damping`、`rate_smoothing`、`soft_limit`。
- 相机动态页面和遥测字段更新。
- 控制方案、多人降级、载具类别过滤保持不变。

## 1.0.0 — 2026-10

- 首个公开版本：Yaw-bird / Roll-bird / Hybrid / Custom。
- 第三人称相机预设、配置界面、按键绑定、客户端/服务端命令。
- 多人无附属模组时自动降级。
