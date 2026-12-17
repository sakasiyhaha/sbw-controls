package com.sakasiyhaha.sbwcontrol.camera.dynamic;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.event.ClientMouseHandler;
import com.sakasiyhaha.sbwcontrol.camera.CameraMath;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraAimMode;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraRollMode;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraViewMode;
import com.sakasiyhaha.sbwcontrol.camera.view.FixedWingCameraBackend;
import com.sakasiyhaha.sbwcontrol.client.CameraAccess;
import com.sakasiyhaha.sbwcontrol.client.ClientControlHandler;
import com.sakasiyhaha.sbwcontrol.config.ClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector4d;

/**
 * 正交固定居中飞行相机。
 *
 * <p>三个通道严格分开：
 * <ul>
 *   <li>YawChannel：只读取偏航输入；</li>
 *   <li>PitchChannel：固定为载具 pitch；</li>
 *   <li>RollChannel：只读取滚转输入。</li>
 * </ul>
 *
 * <p>SW 的 GameRendererMixin 会先按相机 yaw 往 pose stack 上加一个 stock roll；
 * 这里先用“实际进入相机 setup 的 yaw”计算 stockRoll，再用 event.roll 抵消。
 *
 * <p>SW 的 freeCameraYaw/freeCameraPitch 是鼠标驱动的原生动态相机。
 * 本基线会在每帧结束时清零，避免它继续流入 CameraMixin / GameRendererMixin。
 */
@OnlyIn(Dist.CLIENT)
public final class CenteredChaseCamera {

    private final Spring1D yawChannel = new Spring1D(0.0D);
    private final Spring1D rollChannel = new Spring1D(0.0D);
    private final Spring1D pitchChannel = new Spring1D(0.0D);
    private final CameraDistanceController distanceController = new CameraDistanceController();
    private final Spring1D independentCollisionDistance = new Spring1D(0.0D);
    private boolean independentCollisionInitialized;
    /** Follow 公转后的碰撞半径：向内瞬时、向外平滑，避免贴地滚转时半径逐帧跳变。 */
    private final Spring1D followOrbitRadiusSpring = new Spring1D(0.0D);
    private boolean followOrbitRadiusInitialized;
    private boolean lastDynamic = true;
    private double lastAppliedYaw = Double.NaN;
    private double lastAppliedPitch = Double.NaN;
    private double lastAppliedRoll = Double.NaN;
    /** 平滑后的相机摆臂方向（世界空间单位向量）。 */
    private Vec3 smoothedBoomDir = Vec3.ZERO;
    private boolean boomInitialized;
    private double lastBodyRoll = Double.NaN;
    private double lastYawOffset;
    private double lastRollOffset;
    private double lastPitchOffset;
    private double lastEffectiveBankFollow;
    private double lastPathAuthority;
    private double lastBoomWantedDistance;
    private double lastBoomDistance;
    private boolean lastBoomClamped;
    /** 非独立机位（SW_OVERRIDE/旋翼机）上一帧的局部机位，用于 freeCam 释放首帧避开旧自由视角污染。 */
    private double lastNonIndependentLocalY;
    private double lastNonIndependentLocalZ;
    private int lastNonIndependentVehicleId = -1;
    private int lastNonIndependentSeat = -1;
    private boolean hasLastNonIndependentLocal;
    private boolean reuseLastNonIndependentLocal;

    public double getYawOffset() {
        return lastYawOffset;
    }

    public double getRollOffset() {
        return lastRollOffset;
    }

    public double getPitchOffset() {
        return lastPitchOffset;
    }

    public double getEffectiveBankFollow() {
        return lastEffectiveBankFollow;
    }

    public double getPathAuthority() {
        return lastPathAuthority;
    }

    public double getBoomWantedDistance() {
        return lastBoomWantedDistance;
    }

    public double getBoomDistance() {
        return lastBoomDistance;
    }

    public boolean isBoomClamped() {
        return lastBoomClamped;
    }

    /** freeCam 释放首帧：SW 的 Camera.setup 仍用旧自由视角算机位，改用上一帧干净局部机位。 */
    public void markFreeCamReturnFromLastLocal() {
        reuseLastNonIndependentLocal = true;
    }

    public void reset() {
        yawChannel.reset(0.0D);
        rollChannel.reset(0.0D);
        pitchChannel.reset(0.0D);
        distanceController.reset();
        independentCollisionDistance.reset(0.0D);
        independentCollisionInitialized = false;
        followOrbitRadiusSpring.reset(0.0D);
        followOrbitRadiusInitialized = false;
        lastDynamic = true;
        lastAppliedYaw = Double.NaN;
        lastAppliedPitch = Double.NaN;
        lastAppliedRoll = Double.NaN;
        smoothedBoomDir = Vec3.ZERO;
        boomInitialized = false;
        lastBodyRoll = Double.NaN;
        lastYawOffset = 0.0D;
        lastRollOffset = 0.0D;
        lastPitchOffset = 0.0D;
        lastEffectiveBankFollow = 0.0D;
        lastPathAuthority = 0.0D;
        lastBoomWantedDistance = 0.0D;
        lastBoomDistance = 0.0D;
        lastBoomClamped = false;
        reuseLastNonIndependentLocal = false;
    }

    public void apply(ViewportEvent.ComputeCameraAngles event, VehicleEntity vehicle, int seat,
                      float partial, CameraViewMode mode) {
        Minecraft mc = Minecraft.getInstance();
        // 使用最短角插值，避免 roll 跨 ±180° 时 lerp 穿过 0° 造成抽搐。
        double vehicleYaw = rotLerp(partial, vehicle.getYaw(0.0F), vehicle.getYaw(1.0F));
        double vehiclePitch = rotLerp(partial, vehicle.getPitch(0.0F), vehicle.getPitch(1.0F));
        double bodyRoll = rotLerp(partial, vehicle.getRoll(0.0F), vehicle.getRoll(1.0F));
        double dt = Math.max(1.0E-3D, mc.getDeltaFrameTime());
        boolean dynamic = mode == CameraViewMode.CENTERED_DYNAMIC;
        boolean followRoll = mode == CameraViewMode.CENTERED_FOLLOW;
        boolean hardFollow = followRoll && ClientConfig.CAMERA_FOLLOW_HARD_ROTATION.get();
        double bankFollow;
        if (followRoll) {
            bankFollow = 1.0D;
        } else if (dynamic && vehicle.getVehicleType() == VehicleType.AIRPLANE) {
            bankFollow = ClientConfig.CAMERA_ROLL_FOLLOW_MODE.get()
                    .resolve(ClientConfig.CAMERA_BANK_FOLLOW.get());
        } else if (dynamic && vehicle.getVehicleType() == VehicleType.HELICOPTER) {
            bankFollow = ClientConfig.CAMERA_HELICOPTER_ROLL_FOLLOW_MODE.get()
                    .resolve(ClientConfig.CAMERA_BANK_FOLLOW.get());
        } else {
            bankFollow = 0.0D;
        }
        double cameraBank = bodyRoll * bankFollow;
        lastEffectiveBankFollow = bankFollow;
        lastPathAuthority = 0.0D;
        lastBoomWantedDistance = 0.0D;
        lastBoomDistance = 0.0D;
        lastBoomClamped = false;

        if (!dynamic && lastDynamic) {
            yawChannel.reset(0.0D);
            rollChannel.reset(0.0D);
            pitchChannel.reset(0.0D);
        }
        lastDynamic = dynamic;

        // Yaw/Roll/Pitch 三个正交通道。输入已经按控制流派映射过：
        // ROLL_BIRD 时 roll=鼠标X、yaw=A/D；YAW_BIRD 时 yaw=鼠标X、roll=A/D。
        double yawDirection = ClientConfig.CAMERA_INVERT_YAW.get() ? 1.0D : -1.0D;
        // 滚转：关闭反转时使用正向动态，打开反转时取负向。
        double rollDirection = ClientConfig.CAMERA_INVERT_ROLL.get() ? -1.0D : 1.0D;
        double pitchDirection = ClientConfig.CAMERA_INVERT_PITCH.get() ? 1.0D : -1.0D;
        double yawTarget = dynamic
                ? ClientControlHandler.getYaw() * ClientConfig.CAMERA_CHANNEL_YAW_GAIN.get() * yawDirection
                : 0.0D;
        double rollTarget = dynamic
                ? ClientControlHandler.getRoll() * ClientConfig.CAMERA_CHANNEL_ROLL_GAIN.get() * rollDirection
                : 0.0D;
        double pitchTarget = dynamic
                ? ClientControlHandler.getPitch() * ClientConfig.CAMERA_CHANNEL_PITCH_GAIN.get() * pitchDirection
                : 0.0D;
        double damping = ClientConfig.CAMERA_SPRING_DAMPING.get();
        // 低 FPS 时限制弹簧子步的有效帧长，避免固定 12 子步上限造成欠采样/振荡。
        double springDt = Math.min(dt, 0.1D);
        double yawOffset = yawChannel.step(yawTarget,
                ClientConfig.CAMERA_CHANNEL_YAW_LAG.get(), damping, 40.0D, springDt);
        double rollOffset = rollChannel.step(rollTarget,
                ClientConfig.CAMERA_CHANNEL_ROLL_LAG.get(), damping, 30.0D, springDt);
        double pitchOffset = pitchChannel.step(pitchTarget,
                ClientConfig.CAMERA_CHANNEL_PITCH_LAG.get(), damping, 30.0D, springDt);
        lastYawOffset = yawOffset;
        lastRollOffset = rollOffset;
        lastPitchOffset = pitchOffset;

        // 关键：SW 的 stock roll 使用的是 Camera.setup 后的实际相机 yaw，
        // 其中包含 SW 的 freeCameraYaw。必须用这个值抵消，否则鼠标 freeCamera 会残留。
        // SW 的 stock roll 只在其 GameRendererMixin 条件
        // (!mainCamera.isDetached() || zoomVehicle) 成立时加到 pose stack。
        // 第三人称 detached=true，stock roll 不会执行；因此这里不能减去 stockRoll。
        // 跟随：完全跟随飞机滚转；动态：按 bank_follow 部分跟随，再加滚转通道的小幅动态。
        double desiredRoll = followRoll ? bodyRoll + rollOffset : cameraBank + rollOffset;
        double eventRoll = Mth.wrapDegrees(desiredRoll);

        // 停止 SW 原生鼠标动态相机继续流入下一帧的 Camera.setup / stockRoll。
        ClientMouseHandler.freeCameraYaw = 0.0D;
        ClientMouseHandler.freeCameraPitch = 0.0D;

        // PARALLEL 的契约是相机轴平行机体轴；动态模式下也不能再叠加输入通道偏移。
        boolean parallelAim = ClientConfig.CAMERA_AIM_MODE.get() == CameraAimMode.PARALLEL;
        double finalYaw = parallelAim ? vehicleYaw : vehicleYaw + yawOffset;
        double finalPitch = parallelAim ? vehiclePitch : vehiclePitch + pitchOffset;

        boolean independentFixedWing = vehicle.getVehicleType() == VehicleType.AIRPLANE
                && ClientConfig.CAMERA_FIXED_WING_BACKEND.get() == FixedWingCameraBackend.INDEPENDENT;

        // 先计算机位，再根据最终相机位置决定瞄准角。
        try {
            Camera camera = mc.gameRenderer.getMainCamera();
            Vec3 target;
            if (independentFixedWing) {
                reuseLastNonIndependentLocal = false;
                // 完全独立机位：不读取卓越前线座位相机位置。
                // 目标点必须使用 partial tick 插值后的位置；直接使用 AABB center 会按 20Hz 跳动。
                double targetX = Mth.lerp(partial, vehicle.xo, vehicle.getX());
                double targetY = Mth.lerp(partial, vehicle.yo, vehicle.getY())
                        + vehicle.getBbHeight() * 0.5D;
                double targetZ = Mth.lerp(partial, vehicle.zo, vehicle.getZ());
                target = new Vec3(targetX, targetY, targetZ);

                // 自己构建姿态矩阵，避免 SW getClientVehicleTransform 中混入 freeCamera 抖动。
                Matrix4d orientation = new Matrix4d();
                orientation.rotateY(Math.toRadians(-vehicleYaw));
                orientation.rotateX(Math.toRadians(vehiclePitch));
                if (followRoll) {
                    // 刚性跟随：机位与视角都锁定在机体局部系，随机体 roll 绕轴公转。
                    orientation.rotateZ(Math.toRadians(cameraBank));
                }
                // 动态模式只让相机自身朝随机体滚转（eventRoll），机位保持在 yaw/pitch/速度
                // 平面内，不绕机体 roll 轴公转。这样滚转时飞机不会被甩成“绕圈”，
                // 更接近 BF6 1.4.2.0 调整枢轴后的第三人称追尾手感。
                double distance = ClientConfig.CAMERA_FIXED_WING_DISTANCE.get();
                double height = ClientConfig.CAMERA_FIXED_WING_HEIGHT.get();
                Vector3d offset = orientation.transformDirection(new Vector3d(0.0D, height, -distance));
                Vec3 offsetVec = new Vec3(offset.x, offset.y, offset.z);

                // 战地式 PathFrame：机位方向按速度矢量混合，而不是死死挂在机头方向。
                if (dynamic && vehicle.getVehicleType() == VehicleType.AIRPLANE) {
                    Vec3 velocity = vehicle.getDeltaMovement();
                    double speed = velocity.length();
                    if (speed > 1.0E-3D) {
                        double speedFactor = Mth.clamp(speed / 0.4D, 0.0D, 1.0D);
                        double authority = CameraMath.pathAuthority(velocity, vehicleYaw, vehiclePitch);
                        lastPathAuthority = authority;
                        double pathBlend = ClientConfig.CAMERA_PATH_BLEND.get() * speedFactor
                                * authority;
                        if (pathBlend > 1.0E-4D) {
                            Vec3 velocityDir = velocity.scale(1.0D / speed);
                            Vec3 pathOffset = new Vec3(
                                    -velocityDir.x * distance,
                                    height - velocityDir.y * distance,
                                    -velocityDir.z * distance);
                            offsetVec = lerpVector(offsetVec, pathOffset, pathBlend);
                        }
                    }
                }
                double wantedDistance = offsetVec.length();
                Vec3 desiredDirection = wantedDistance > 1.0E-5D
                        ? offsetVec.scale(1.0D / wantedDistance)
                        : Vec3.ZERO;

                // 摆臂惯性：只平滑机位方向，不再让机位刚性粘在机体上。
                if (!boomInitialized || !dynamic || vehicle.getVehicleType() != VehicleType.AIRPLANE) {
                    smoothedBoomDir = desiredDirection;
                    boomInitialized = true;
                } else {
                    double lag = ClientConfig.CAMERA_POSITION_LAG.get();
                    if (lag <= 1.0E-4D) {
                        smoothedBoomDir = desiredDirection;
                    } else {
                        double yawRate = Math.abs(Mth.wrapDegrees(
                                vehicle.getYRot() - vehicle.yRotO)) * 20.0D;
                        // 使用 tick 级滚转差，避免帧时间波动把自适应滞后抖成尖峰。
                        double rollRate = Math.abs(Mth.wrapDegrees(
                                vehicle.getRoll(1.0F) - vehicle.getRoll(0.0F))) * 20.0D;
                        double activity = Mth.clamp((yawRate + rollRate) / 120.0D, 0.0D, 1.0D);
                        double adaptive = ClientConfig.CAMERA_ADAPTIVE_GAIN.get();
                        double adjustedLag = lag / Math.max(0.05D, 1.0D + adaptive * activity);
                        double alpha = 1.0D - Math.exp(-dt / adjustedLag);
                        Vec3 blended = smoothedBoomDir.scale(1.0D - alpha)
                                .add(desiredDirection.scale(alpha));
                        smoothedBoomDir = blended.lengthSqr() > 1.0E-8D
                                ? blended.normalize()
                                : desiredDirection;
                    }
                }
                Vec3 direction = smoothedBoomDir;
                double allowedDistance = wantedDistance;

                if (ClientConfig.CAMERA_DISTANCE_COLLISION.get() && wantedDistance > 1.0E-5D) {
                    Vec3 collided = target.add(direction.scale(wantedDistance));
                    HitResult hit = vehicle.level().clip(new ClipContext(
                            target, collided, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, vehicle));
                    if (hit.getType() == HitResult.Type.BLOCK) {
                        allowedDistance = Math.max(0.5D, hit.getLocation().distanceTo(target) - 0.35D);
                    }
                }
                // 碰撞距离做短平滑，避免地形边缘 hit/no-hit 每帧跳变导致相机抖动。
                double smoothedDistance;
                if (!independentCollisionInitialized) {
                    independentCollisionDistance.reset(allowedDistance);
                    independentCollisionInitialized = true;
                    smoothedDistance = allowedDistance;
                } else if (allowedDistance < independentCollisionDistance.value() - 1.0E-4D) {
                    // 障碍突然靠近时立即收臂，避免碰撞弹簧的滞后把相机留在墙内。
                    independentCollisionDistance.reset(allowedDistance);
                    smoothedDistance = allowedDistance;
                } else {
                    smoothedDistance = independentCollisionDistance.step(
                            allowedDistance, 0.08D, 1.0D, 180.0D, Math.max(1.0E-3D, springDt));
                }
                lastBoomWantedDistance = wantedDistance;
                lastBoomDistance = smoothedDistance;
                lastBoomClamped = allowedDistance < wantedDistance - 1.0E-4D;
                Vec3 desired = target.add(direction.scale(smoothedDistance));
                CameraAccess.setPosition(camera, desired.x, desired.y, desired.z);
            } else {
                Matrix4d transform = vehicle.getClientVehicleTransform(partial);
                Vector4d local;
                if (reuseLastNonIndependentLocal && hasLastNonIndependentLocal
                        && lastNonIndependentVehicleId == vehicle.getId()
                        && lastNonIndependentSeat == seat) {
                    // freeCam 释放首帧：SW Camera.setup 仍按旧自由视角摆放机位；
                    // 直接复用上一帧干净的局部机位，避免一帧距离/高度跳变。
                    local = new Vector4d(0.0D, lastNonIndependentLocalY, lastNonIndependentLocalZ, 1.0D);
                } else {
                    Vec3 position = camera.getPosition();
                    Matrix4d inverse = new Matrix4d(transform).invert();
                    local = inverse.transform(new Vector4d(
                            position.x, position.y, position.z, 1.0D));
                }
                reuseLastNonIndependentLocal = false;
                local.x = 0.0D;
                // 保存 hardFollow 高度覆盖前的原始座位机位，释放时按当前模式重新应用高度。
                lastNonIndependentLocalY = local.y;
                lastNonIndependentLocalZ = local.z;
                lastNonIndependentVehicleId = vehicle.getId();
                lastNonIndependentSeat = seat;
                hasLastNonIndependentLocal = true;
                if (hardFollow && vehicle.getVehicleType() == VehicleType.AIRPLANE) {
                    local.y = Math.max(0.0D, ClientConfig.CAMERA_HARD_FOLLOW_HEIGHT.get());
                }
                boolean helicopter = vehicle.getVehicleType() == VehicleType.HELICOPTER;
                distanceController.apply(camera, vehicle, transform, local, helicopter, partial, dt, hardFollow);
                Vector4d targetWorld = transform.transform(new Vector4d(0.0D, 0.0D, 0.0D, 1.0D));
                target = new Vec3(targetWorld.x, targetWorld.y, targetWorld.z);
                if (followRoll) {
                    // 刚性跟随在 SW_OVERRIDE / 直升机路径上也要让机位绕机体 forward 轴公转，
                    // 否则只有视角 roll、机位仍留在未滚转平面，视觉上会“只转画面不转机位”。
                    Vec3 cameraPos = camera.getPosition();
                    Vec3 relative = cameraPos.subtract(target);
                    Vec3 forward = CameraMath.forwardFromAngles(vehicleYaw, vehiclePitch, 0.0D);
                    Vec3 rolled = CameraMath.rotateAroundAxis(relative, forward, cameraBank);
                    Vec3 orbited = target.add(rolled);
                    // 公转后重新对地形/墙体做一次收臂：SW 的 maxZoom 与本模组碰撞都基于
                    // 未滚转机位，贴地 90°/180° 滚转时公转后的新位置可能穿入地形。
                    double wantedRadius = orbited.distanceTo(target);
                    double targetRadius = wantedRadius;
                    boolean collisionBlocked = false;
                    if (ClientConfig.CAMERA_DISTANCE_COLLISION.get()
                            && wantedRadius > 1.0E-5D) {
                        HitResult hit = vehicle.level().clip(new ClipContext(
                                target, orbited, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, vehicle));
                        if (hit.getType() == HitResult.Type.BLOCK) {
                            targetRadius = Math.max(0.5D,
                                    hit.getLocation().distanceTo(target) - 0.35D);
                            collisionBlocked = true;
                        }
                    }
                    double currentRadius = followOrbitRadiusSpring.value();
                    if (!followOrbitRadiusInitialized
                            || targetRadius < currentRadius - 1.0E-4D) {
                        followOrbitRadiusSpring.reset(targetRadius);
                        followOrbitRadiusInitialized = true;
                    } else if (collisionBlocked || targetRadius > currentRadius + 1.0E-4D) {
                        // 离开障碍/目标半径增大时平滑放出；不能瞬间弹回。
                        followOrbitRadiusSpring.step(targetRadius, 0.08D, 1.0D, 180.0D,
                                Math.max(1.0E-3D, springDt));
                    }
                    double smoothedRadius = followOrbitRadiusSpring.value();
                    if (smoothedRadius < wantedRadius - 1.0E-4D) {
                        Vec3 direction = orbited.subtract(target).normalize();
                        orbited = target.add(direction.scale(smoothedRadius));
                    }
                    CameraAccess.setPosition(camera, orbited.x, orbited.y, orbited.z);
                }
            }

            Vec3 aimTarget = target;
            if (dynamic && vehicle.getVehicleType() == VehicleType.AIRPLANE) {
                Vec3 lookDirection = CameraMath.forwardFromAngles(vehicleYaw, vehiclePitch, cameraBank);
                Vec3 velocity = vehicle.getDeltaMovement();
                double speed = velocity.length();
                if (speed > 1.0E-3D) {
                    double speedFactor = Mth.clamp(speed / 0.4D, 0.0D, 1.0D);
                    double authority = CameraMath.pathAuthority(velocity, vehicleYaw, vehiclePitch);
                    lastPathAuthority = authority;
                    double pathBlend = ClientConfig.CAMERA_PATH_BLEND.get() * speedFactor * authority;
                    if (pathBlend > 1.0E-4D) {
                        Vec3 velocityDir = velocity.scale(1.0D / speed);
                        lookDirection = lerpVector(lookDirection, velocityDir, pathBlend).normalize();
                    }
                }
                double lookAhead = ClientConfig.CAMERA_LOOK_AHEAD.get();
                if (lookAhead > 1.0E-4D) {
                    aimTarget = target.add(lookDirection.scale(lookAhead));
                }
            }

            CameraAimMode aimMode = ClientConfig.CAMERA_AIM_MODE.get();
            boolean centeredAim = aimMode == CameraAimMode.CENTER || aimMode == CameraAimMode.CENTER_STRICT;
            if (centeredAim && !(followRoll && hardFollow)) {
                Vec3 cameraPos = camera.getPosition();
                Vec3 direction = aimTarget.subtract(cameraPos);
                double horizontal = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
                if (horizontal > 1.0E-4D || Math.abs(direction.y) > 1.0E-4D) {
                    // CENTER 保留输入通道的二次动态偏移；CENTER_STRICT 严格看向中心点。
                    double extraYaw = aimMode == CameraAimMode.CENTER ? yawOffset : 0.0D;
                    double extraPitch = aimMode == CameraAimMode.CENTER ? pitchOffset : 0.0D;
                    finalYaw = Math.toDegrees(-Math.atan2(direction.x, direction.z)) + extraYaw;
                    finalPitch = Math.toDegrees(-Math.atan2(direction.y, horizontal)) + extraPitch;
                }
            }
        } catch (Throwable ignored) {
            // 位置计算失败时保留 SW 原机位。
        }

        event.setYaw((float) unwrapNear(finalYaw, lastAppliedYaw));
        event.setPitch((float) unwrapNear(finalPitch, lastAppliedPitch));
        // 第三人称直接输出最终相机 roll；跨 ±180° 时保持连续，避免翻转瞬间抽搐。
        double appliedRoll = unwrapNear(eventRoll, lastAppliedRoll);
        event.setRoll((float) appliedRoll);
        lastAppliedYaw = event.getYaw();
        lastAppliedPitch = event.getPitch();
        lastAppliedRoll = appliedRoll;
        lastBodyRoll = bodyRoll;
    }

    private static Vec3 lerpVector(Vec3 from, Vec3 to, double t) {
        return from.add(to.subtract(from).scale(t));
    }

    private static double unwrapNear(double value, double reference) {
        return Double.isNaN(reference) ? value : reference + Mth.wrapDegrees(value - reference);
    }

    private static double rotLerp(float partial, double from, double to) {
        return from + Mth.wrapDegrees(to - from) * partial;
    }
}
