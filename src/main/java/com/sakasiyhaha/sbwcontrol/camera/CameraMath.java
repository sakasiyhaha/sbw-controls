package com.sakasiyhaha.sbwcontrol.camera;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * 飞行相机共用的纯数学工具：前向/速度权限/绕轴旋转。
 *
 * <p>放在非客户端包中，便于服务端 GameTest 直接验证，不依赖 Minecraft 客户端渲染。
 */
public final class CameraMath {

    private CameraMath() {
    }

    /** 机体前向：SW 的 xRot 正方向为低头，yaw 为 Minecraft 航向。 */
    public static Vec3 forwardFromAngles(double yaw, double pitch, double bank) {
        Matrix4d orientation = new Matrix4d();
        orientation.rotateY(Math.toRadians(-yaw));
        orientation.rotateX(Math.toRadians(pitch));
        orientation.rotateZ(Math.toRadians(bank));
        Vector3d forward = orientation.transformDirection(new Vector3d(0.0D, 0.0D, 1.0D));
        return new Vec3(forward.x, forward.y, forward.z);
    }

    /**
     * 速度方向相对机头的前向权限。
     *
     * <p>正常前飞为 1；大偏角/倒退时逐渐收回速度矢量混合，避免机位被甩到机头前方。
     */
    public static double pathAuthority(Vec3 velocity, double yaw, double pitch) {
        double speed = velocity.length();
        if (speed <= 1.0E-6D) {
            return 0.0D;
        }
        Vec3 forward = forwardFromAngles(yaw, pitch, 0.0D);
        double alignment = velocity.dot(forward) / speed;
        return Mth.clamp(alignment / 0.25D, 0.0D, 1.0D);
    }

    /**
     * 相机世界基向量：{right, up, forward}，滚转符号与 Forge GameRenderer 的
     * {@code ZP.rotationDegrees(event.getRoll())} 一致（view 空间绕视线 roll）。
     *
     * <p>供 NoseMarkerHud 等屏幕投影使用；roll=0 时与 Minecraft 第三人称相机基一致。
     */
    public static Vec3[] cameraAxes(double yawDeg, double pitchDeg, double rollDeg) {
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double roll = Math.toRadians(rollDeg);
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);
        Vec3 forward = new Vec3(-sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
        Vec3 right0 = new Vec3(-cosYaw, 0.0D, -sinYaw);
        // up0 = right0 × forward
        Vec3 up0 = new Vec3(
                -right0.z * forward.y,
                right0.z * forward.x - right0.x * forward.z,
                right0.x * forward.y);
        double cosRoll = Math.cos(roll);
        double sinRoll = Math.sin(roll);
        // 相机 roll 把屏幕坐标旋转；世界基向量等价于绕 forward 反向旋转。
        Vec3 right = new Vec3(
                right0.x * cosRoll - up0.x * sinRoll,
                right0.y * cosRoll - up0.y * sinRoll,
                right0.z * cosRoll - up0.z * sinRoll);
        Vec3 up = new Vec3(
                right0.x * sinRoll + up0.x * cosRoll,
                right0.y * sinRoll + up0.y * cosRoll,
                right0.z * sinRoll + up0.z * cosRoll);
        return new Vec3[]{right, up, forward};
    }

    /** 绕单位轴旋转向量（Rodrigues），用于刚性跟随的机体 roll 轨道。 */
    public static Vec3 rotateAroundAxis(Vec3 vector, Vec3 axis, double degrees) {
        double angle = Math.toRadians(degrees);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        Vec3 normalizedAxis = axis.lengthSqr() > 1.0E-8D
                ? axis.normalize()
                : new Vec3(0.0D, 0.0D, 1.0D);
        double dot = vector.dot(normalizedAxis);
        Vec3 cross = normalizedAxis.cross(vector);
        return vector.scale(cos)
                .add(cross.scale(sin))
                .add(normalizedAxis.scale(dot * (1.0D - cos)));
    }

    /** 0..1 的三次平滑曲线，用于 freeCam 释放回中。 */
    public static double smoothstep(double t) {
        double c = Mth.clamp(t, 0.0D, 1.0D);
        return c * c * (3.0D - 2.0D * c);
    }

    /** 角度最短弧插值（度）；350→10 走 +20°，而不是 -340°。 */
    public static double shortestLerp(double from, double to, double t) {
        double c = Mth.clamp(t, 0.0D, 1.0D);
        return from + Mth.wrapDegrees(to - from) * c;
    }
}
