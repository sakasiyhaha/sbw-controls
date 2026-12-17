package com.sakasiyhaha.sbwcontrol.gametest;

import com.atsuishio.superbwarfare.entity.vehicle.A10Entity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import com.atsuishio.superbwarfare.init.ModEntities;
import com.atsuishio.superbwarfare.data.vehicle.subdata.EngineInfo;
import com.sakasiyhaha.sbwcontrol.SbwControl;
import com.sakasiyhaha.sbwcontrol.camera.CameraMath;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraRollMode;
import com.sakasiyhaha.sbwcontrol.config.ServerConfig;
import com.sakasiyhaha.sbwcontrol.control.ControlScheme;
import com.sakasiyhaha.sbwcontrol.control.RemoteInput;
import com.sakasiyhaha.sbwcontrol.network.CtlPacket;
import com.sakasiyhaha.sbwcontrol.server.ServerControlHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Forge GameTest：在 GameTest 服务器里生成一架 A-10A，验证三通道→卓越前线公开字段的注入。
 * 对应 {@code gradlew runGameTestServer}；与无头自测互相独立。
 */
@GameTestHolder(SbwControl.MODID)
public final class SbwControlGameTests {

    private SbwControlGameTests() {
    }

    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void serverFieldInjection(GameTestHelper helper) {
        A10Entity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = ModEntities.A_10A.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create A-10A entity");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(vehicle);
            vehicle.setXRot(0.0F);
            vehicle.setZRot(0.0F);
            vehicle.setOnGroundWithKnownMovement(false, Vec3.ZERO);
            vehicle.setDeltaMovement(0.0D, 0.0D, 1.0D);

            float pitch = 0.5F;
            float roll = 1.0F;
            float yaw = -1.0F;
            ServerControlHandler.applyToVehicle(vehicle,
                    new RemoteInput(pitch, roll, yaw, ControlScheme.ROLL_BIRD, true, false, 0.0F, 0.0F, 0L));

            double expectPitch = pitch * ServerConfig.PITCH_SCALE.get();
            double eps = 1.0E-3D;
            // 固定翼 A/D 偏航走原生 mouseMoveSpeedX；反解目标受引擎 yawLimit 限制。
            double yawLimit = 0.3D;
            double desiredYawPerTick = Mth.clamp(yaw * ServerConfig.FIXED_WING_YAW_RATE.get() * 0.05D,
                    -yawLimit, yawLimit);
            double expectedMouseX = desiredYawPerTick / (0.24D * 1.0D);
            if (Math.abs(vehicle.getMouseMoveSpeedX() - expectedMouseX) > eps) {
                helper.fail("fixed-wing native mouse yaw mismatch: " + vehicle.getMouseMoveSpeedX()
                        + " != " + expectedMouseX);
                return;
            }
            if (Math.abs(vehicle.getMouseMoveSpeedY() - expectPitch) > eps) {
                helper.fail("pitch channel mismatch: " + vehicle.getMouseMoveSpeedY() + " != " + expectPitch);
                return;
            }
            if (vehicle.rightInputDown() || vehicle.leftInputDown()) {
                helper.fail("roll A/D keys must be cleared: right=" + vehicle.rightInputDown()
                        + " left=" + vehicle.leftInputDown());
                return;
            }
            double forwardSpeed = 1.0D;
            double rollCoupling = 0.02D * (60.0D - 0.0D) / 60.0D * expectedMouseX * forwardSpeed;
            double expectedDeltaRot = -roll * ServerConfig.FIXED_WING_ROLL_SCALE.get() + rollCoupling;
            if (Math.abs(vehicle.getDeltaRot() - expectedDeltaRot) > eps) {
                helper.fail("roll deltaRot mismatch: " + vehicle.getDeltaRot() + " != " + expectedDeltaRot);
                return;
            }
            double actualYaw = Mth.wrapDegrees(vehicle.getYRot());
            if (Math.abs(actualYaw) > 1.0E-3D) {
                helper.fail("fixed-wing A/D yaw must not directly write yRot: " + actualYaw);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("field injection test failed: " + t);
        } finally {
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * 用真实的 MI-28 炮塔变换验证中心瞄准符号：
     * 机体 yaw=30，客户端 aim=20，局部炮塔 yaw 应为 body-aim=10；
     * 实际 getBarrelVector() 的世界 yaw 应回到 20。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void turretCenterAimSign(GameTestHelper helper) {
        VehicleEntity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = (VehicleEntity) ModEntities.MI_28.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create MI-28");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 5, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 30.0F, 0.0F);
            level.addFreshEntity(vehicle);

            float bodyYaw = 30.0F;
            float aimYaw = 20.0F;
            vehicle.setYRot(bodyYaw);
            vehicle.setXRot(0.0F);
            float localYaw = ServerControlHandler.turretLocalYawForAim(bodyYaw, aimYaw);
            vehicle.setTurretYRot(localYaw);
            vehicle.setTurretYRotO(localYaw);
            vehicle.setTurretXRot(0.0F);
            vehicle.setTurretXRotO(0.0F);

            Vec3 barrel = vehicle.getBarrelVector(1.0F);
            // getYRotFromVector() 返回 atan2(x,z)，与 MC 机体 yaw 符号相反；
            // 卓越前线的 getBarrelYRot() 也显式取负。这里转成机体 yaw 约定。
            double actualYaw = -VehicleVecUtils.getYRotFromVector(barrel);
            double error = Math.abs(Mth.wrapDegrees((float) (actualYaw - aimYaw)));
            if (error > 0.25D) {
                helper.fail("turret yaw sign mismatch: local=" + localYaw
                        + " barrelYaw=" + actualYaw + " aim=" + aimYaw
                        + " error=" + error);
                return;
            }

            // 真实射击向量也必须回到 aim，而不仅是视觉 barrel。
            Vec3 shootVec = vehicle.getShootVec("Cannon", 1.0F);
            double shootYaw = -VehicleVecUtils.getYRotFromVector(shootVec);
            double shootError = Math.abs(Mth.wrapDegrees((float) (shootYaw - aimYaw)));
            if (shootError > 0.25D) {
                helper.fail("getShootVec(Cannon) mismatch: local=" + localYaw
                        + " shootYaw=" + shootYaw + " aim=" + aimYaw
                        + " error=" + shootError);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("turret center aim sign test failed: " + t);
        } finally {
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * 用无炮塔的小鸟直升机验证开火方向覆盖（Unsafe 改写 ShootParameters.shootDirection）：
     * 机体 yaw=30，中心瞄准 aim=20；未覆盖时固定炮会沿 30°，覆盖后应沿 20°。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void fixedGunCenterAimOverride(GameTestHelper helper) {
        VehicleEntity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = (VehicleEntity) ModEntities.AH_6.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create AH-6");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 5, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 30.0F, 0.0F);
            level.addFreshEntity(vehicle);

            float aimYaw = 20.0F;
            ServerControlHandler.setCenterAimTestMode(true);
            ServerControlHandler.putCenterAimDirection(vehicle.getId(), aimYaw, 0.0F);

            Vec3 shootVec = vehicle.getShootVec("Cannon", 1.0F);
            double shootYaw = -VehicleVecUtils.getYRotFromVector(shootVec);
            double error = Math.abs(Mth.wrapDegrees((float) (shootYaw - aimYaw)));
            if (error > 0.5D) {
                helper.fail("fixed gun center aim override mismatch: shootYaw=" + shootYaw
                        + " aim=" + aimYaw + " error=" + error);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("fixed gun center aim override test failed: " + t);
        } finally {
            ServerControlHandler.setCenterAimTestMode(false);
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * A-10A 的 Bomb 使用 DeltaMovement 弹道，不能被 RollBird 中心瞄准覆盖；
     * 同一载具的 Cannon 仍应走中心瞄准覆盖。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void bombShootVecNotOverridden(GameTestHelper helper) {
        A10Entity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = ModEntities.A_10A.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create A-10A for bomb test");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 80, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(vehicle);
            vehicle.setYRot(0.0F);
            vehicle.setXRot(0.0F);
            vehicle.setZRot(0.0F);
            vehicle.setOnGroundWithKnownMovement(false, Vec3.ZERO);
            vehicle.setDeltaMovement(1.0D, 0.0D, 0.0D);

            float aimYaw = 20.0F;
            ServerControlHandler.setCenterAimTestMode(true);
            ServerControlHandler.putCenterAimDirection(vehicle.getId(), aimYaw, 0.0F);

            Vec3 nativeBomb = VehicleVecUtils.getShootVec(vehicle, "Bomb", 1.0F);
            Vec3 actualBomb = vehicle.getShootVec("Bomb", 1.0F);
            if (nativeBomb.distanceTo(actualBomb) > 1.0E-4D) {
                helper.fail("Bomb direction was overridden: native=" + nativeBomb + " actual=" + actualBomb);
                return;
            }
            Vec3 aim = new Vec3(-Math.sin(Math.toRadians(aimYaw)), 0.0D, Math.cos(Math.toRadians(aimYaw)));
            if (actualBomb.distanceTo(aim) < 0.05D) {
                helper.fail("Bomb direction looks like center aim instead of DeltaMovement: " + actualBomb);
                return;
            }
            Vec3 actualCannon = vehicle.getShootVec("Cannon", 1.0F);
            if (actualCannon.distanceTo(aim) > 0.05D) {
                helper.fail("Cannon center-aim override regressed: " + actualCannon + " aim=" + aim);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("bomb shoot vector test failed: " + t);
        } finally {
            ServerControlHandler.setCenterAimTestMode(false);
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * 直升机 A/D 偏航走原版 mouseMoveSpeedX，并按旧公式反算：
     * mouseX = yaw * max_yaw_rate / (40 * synchedPropellerRot)。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void helicopterNativeYawFormula(GameTestHelper helper) {
        VehicleEntity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = (VehicleEntity) ModEntities.MI_28.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create MI-28");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 5, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(vehicle);
            vehicle.setSynchedPropellerRot(0.5F);
            vehicle.setZRot(0.0F);
            vehicle.setOnGroundWithKnownMovement(false, Vec3.ZERO);

            float yaw = -1.0F;
            ServerControlHandler.applyToVehicle(vehicle,
                    new RemoteInput(0.0F, 0.0F, yaw, ControlScheme.ROLL_BIRD, true, false, 0.0F, 0.0F, 0L));

            float yawSpeed = 1.0F;
            if (vehicle.getEngineInfo() instanceof EngineInfo.Helicopter helicopter) {
                yawSpeed = helicopter.getYawSpeed();
            }
            double inner = Mth.clamp(yaw * ServerConfig.MAX_YAW_RATE.get() * 0.05D / yawSpeed,
                    -10.0D, 10.0D);
            double expectedX = inner / (2.0D * 0.5D);
            if (Math.abs(vehicle.getMouseMoveSpeedX() - expectedX) > 1.0E-3D) {
                helper.fail("helicopter mouse yaw mismatch: " + vehicle.getMouseMoveSpeedX()
                        + " != " + expectedX + " yawSpeed=" + yawSpeed);
                return;
            }
            double expectedDeltaRot = -0.25D * expectedX * 0.5D;
            if (Math.abs(vehicle.getDeltaRot() - expectedDeltaRot) > 1.0E-3D) {
                helper.fail("helicopter mouse yaw roll-coupling compensation mismatch: "
                        + vehicle.getDeltaRot() + " != " + expectedDeltaRot);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("helicopter native yaw formula test failed: " + t);
        } finally {
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * 固定翼飞行辅助：自动 Sprint + 俯仰包线只修改输入，不直接写 xRot。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void fixedWingFlightAssist(GameTestHelper helper) {
        VehicleEntity vehicle = null;
        try {
            var level = helper.getLevel();
            vehicle = (VehicleEntity) ModEntities.A_10A.get().create(level);
            if (vehicle == null) {
                helper.fail("failed to create A-10A for flight assist test");
                return;
            }
            BlockPos pos = helper.absolutePos(new BlockPos(1, 80, 1));
            vehicle.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(vehicle);
            vehicle.setXRot(-50.0F);
            vehicle.setForwardInputDown(true);

            ServerControlHandler.applyToVehicle(vehicle,
                    new RemoteInput(-1.0F, 0.0F, 0.0F, ControlScheme.ROLL_BIRD,
                            true, false, 0.0F, 0.0F, 0L));

            if (!vehicle.sprintInputDown()) {
                helper.fail("fixed-wing auto sprint did not activate");
                return;
            }
            double expectedPitch = 0.5D * ServerConfig.PITCH_SCALE.get();
            if (Math.abs(vehicle.getMouseMoveSpeedY() - expectedPitch) > 0.05D) {
                helper.fail("pitch envelope mismatch: " + vehicle.getMouseMoveSpeedY()
                        + " != " + expectedPitch + " xRot=" + vehicle.getXRot());
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("fixed-wing flight assist test failed: " + t);
        } finally {
            if (vehicle != null) {
                vehicle.discard();
            }
        }
    }

    /**
     * 相机纯数学：roll follow 模式解析、速度前向权限、Follow roll 轨道符号。
     * 不依赖客户端渲染，可在 GameTest 服务器验证。
     */
    @PrefixGameTestTemplate(false)
    @GameTest(template = "empty", templateNamespace = SbwControl.MODID, timeoutTicks = 100)
    public static void cameraFlightMath(GameTestHelper helper) {
        try {
            if (CameraRollMode.HORIZON.resolve(0.35D) != 0.0D
                    || CameraRollMode.PARTIAL.resolve(0.35D) != 0.35D
                    || CameraRollMode.BODY.resolve(0.35D) != 1.0D) {
                helper.fail("camera roll mode resolve mismatch");
                return;
            }
            Vec3 forward = CameraMath.forwardFromAngles(0.0D, 0.0D, 0.0D);
            if (forward.distanceTo(new Vec3(0.0D, 0.0D, 1.0D)) > 1.0E-6D) {
                helper.fail("camera forward mismatch: " + forward);
                return;
            }
            Vec3[] axes = CameraMath.cameraAxes(0.0D, 0.0D, 0.0D);
            if (axes[0].distanceTo(new Vec3(-1.0D, 0.0D, 0.0D)) > 1.0E-6D
                    || axes[1].distanceTo(new Vec3(0.0D, 1.0D, 0.0D)) > 1.0E-6D
                    || axes[2].distanceTo(new Vec3(0.0D, 0.0D, 1.0D)) > 1.0E-6D) {
                helper.fail("camera axes base mismatch");
                return;
            }
            Vec3[] rolledAxes = CameraMath.cameraAxes(0.0D, 0.0D, 90.0D);
            if (rolledAxes[0].distanceTo(new Vec3(0.0D, -1.0D, 0.0D)) > 1.0E-6D
                    || rolledAxes[1].distanceTo(new Vec3(-1.0D, 0.0D, 0.0D)) > 1.0E-6D
                    || rolledAxes[2].distanceTo(new Vec3(0.0D, 0.0D, 1.0D)) > 1.0E-6D) {
                helper.fail("camera axes roll sign mismatch");
                return;
            }
            Vec3[] angledAxes = CameraMath.cameraAxes(30.0D, 20.0D, 0.0D);
            if (angledAxes[2].distanceTo(CameraMath.forwardFromAngles(30.0D, 20.0D, 0.0D)) > 1.0E-6D) {
                helper.fail("camera axes forward vs forwardFromAngles mismatch");
                return;
            }
            if (Math.abs(CameraMath.smoothstep(0.0D)) > 1.0E-6D
                    || Math.abs(CameraMath.smoothstep(0.5D) - 0.5D) > 1.0E-6D
                    || Math.abs(CameraMath.smoothstep(1.0D) - 1.0D) > 1.0E-6D
                    || Math.abs(Mth.wrapDegrees(CameraMath.shortestLerp(350.0D, 10.0D, 0.5D) - 360.0D)) > 1.0E-6D
                    || Math.abs(Mth.wrapDegrees(CameraMath.shortestLerp(-170.0D, 170.0D, 0.5D) - 180.0D)) > 1.0E-6D) {
                helper.fail("camera angle blend helpers mismatch");
                return;
            }
            if (Math.abs(CameraMath.pathAuthority(new Vec3(0.0D, 0.0D, 2.0D), 0.0D, 0.0D) - 1.0D) > 1.0E-6D
                    || Math.abs(CameraMath.pathAuthority(new Vec3(0.0D, 0.0D, -2.0D), 0.0D, 0.0D)) > 1.0E-6D
                    || Math.abs(CameraMath.pathAuthority(new Vec3(2.0D, 0.0D, 0.0D), 0.0D, 0.0D)) > 1.0E-6D) {
                helper.fail("camera path authority mismatch");
                return;
            }
            Vec3 rolled = CameraMath.rotateAroundAxis(new Vec3(0.0D, 1.0D, 0.0D), new Vec3(0.0D, 0.0D, 1.0D), 90.0D);
            if (rolled.distanceTo(new Vec3(-1.0D, 0.0D, 0.0D)) > 1.0E-6D) {
                helper.fail("camera follow roll orbit sign mismatch: " + rolled);
                return;
            }
            helper.succeed();
        } catch (Throwable t) {
            helper.fail("camera flight math test failed: " + t);
        }
    }
}
