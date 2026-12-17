package com.sakasiyhaha.sbwcontrol.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 服务端配置：是否允许各控制流派、服务端应用增益、输入超时。
 *
 * <p>服务端拥有最终裁决权：客户端选择的方案若不在允许列表内，服务端会忽略控制包并保持原版行为；
 * 客户端会收到 {@code SupportPacket} 得知哪些方案可用（HUD 会提示降级）。
 */
public final class ServerConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ALLOW_ROLL_BIRD;
    public static final ForgeConfigSpec.BooleanValue ALLOW_ROLL_YAW_HYBRID;
    public static final ForgeConfigSpec.BooleanValue ALLOW_CUSTOM;

    public static final ForgeConfigSpec.BooleanValue APPLY_AIRPLANE;
    public static final ForgeConfigSpec.BooleanValue APPLY_HELICOPTER;

    /** 俯仰通道 → mouseMoveSpeedY 的缩放。 */
    public static final ForgeConfigSpec.DoubleValue PITCH_SCALE;
    /** 旋翼机滚转通道 → deltaRot 的缩放（1.0 ≈ 每 tick 1 度滚转率）。 */
    public static final ForgeConfigSpec.DoubleValue ROLL_SCALE;
    /**
     * 旋翼机最大偏航角速度（度/秒）。
 * 旋翼机与固定翼都走原版 mouseMoveSpeedX 公式反解；固定翼的引擎 yawLimit 随速度/坡度变化，
 * FIXED_WING_YAW_RATE 是目标偏航速率上限（并非绕过原生限制的硬速率）。
     */
    public static final ForgeConfigSpec.DoubleValue MAX_YAW_RATE;
    /** 固定翼 A/D 偏航目标角速度（度/秒）；实际受 SW 原生速度/坡度 yawLimit 约束。 */
    public static final ForgeConfigSpec.DoubleValue FIXED_WING_YAW_RATE;
    /** 固定翼滚转 deltaRot 倍率。 */
    public static final ForgeConfigSpec.DoubleValue FIXED_WING_ROLL_SCALE;
    /** 固定翼在空中按住前进键时，自动进入 SW 的最大油门档。 */
    public static final ForgeConfigSpec.BooleanValue FIXED_WING_AUTO_SPRINT;
    /** 固定翼抬头最大俯仰角（度，按 SW xRot 的向上绝对值计）。 */
    public static final ForgeConfigSpec.DoubleValue FIXED_WING_MAX_PITCH;
    /** 接近最大俯仰角时开始衰减抬头输入的缓冲区（度）。 */
    public static final ForgeConfigSpec.DoubleValue FIXED_WING_PITCH_SOFT_ZONE;
    /** 超过最大俯仰角时，通过输入层自动给低头修正。 */
    public static final ForgeConfigSpec.BooleanValue FIXED_WING_AUTO_PITCH_RETURN;
    /** 兼容旧代码/自测的别名，实际读取同一个 MAX_YAW_RATE。 */
    public static final ForgeConfigSpec.DoubleValue EXTRA_YAW_RATE;

    /** 超过多少 tick 没收到控制包就不再应用，回退原版。 */
    public static final ForgeConfigSpec.IntValue INPUT_TIMEOUT_TICKS;

    /** 调试用：打印每个被应用的控制状态（仅建议测试时打开）。 */
    public static final ForgeConfigSpec.BooleanValue LOG_APPLY;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("Which control schemes the server allows").push("allowed");
        ALLOW_ROLL_BIRD = b.define("roll_bird", true);
        ALLOW_ROLL_YAW_HYBRID = b.define("roll_yaw_hybrid", true);
        ALLOW_CUSTOM = b.define("custom", true);
        b.pop();

        b.comment("Which vehicle types the server applies the custom control channels to").push("apply");
        APPLY_AIRPLANE = b.define("airplane", true);
        APPLY_HELICOPTER = b.define("helicopter", true);
        b.pop();

        b.comment("Server-side input scaling (tune when flight feel is too weak/strong)").push("scaling");
        PITCH_SCALE = b.comment("pitch channel -> mouseMoveSpeedY (pitch rate = pitchSpeed * clamp(0.1~0.2 * value))")
                .defineInRange("pitch_scale", 20.0, 0.1, 64.0);
        ROLL_SCALE = b.comment("Helicopter mouse roll -> deltaRot (higher = faster/crisper roll)")
                .defineInRange("roll_scale", 4.5, 0.1, 20.0);
        MAX_YAW_RATE = b.comment("Helicopter maximum yaw rate in deg/s; fixed-wing uses fixed_wing_yaw_rate")
                .defineInRange("max_yaw_rate", 75.0, 0.0, 180.0);
        FIXED_WING_YAW_RATE = b.comment("Fixed-wing A/D yaw target in deg/s; actual rate follows SW native yawLimit (speed/bank dependent)")
                .defineInRange("fixed_wing_yaw_rate", 45.0, 0.0, 180.0);
        FIXED_WING_ROLL_SCALE = b.comment("Fixed-wing mouse roll -> deltaRot multiplier")
                .defineInRange("fixed_wing_roll_scale", 3.0, 0.1, 20.0);
        FIXED_WING_AUTO_SPRINT = b.comment("Automatically hold SW sprint/afterburner while fixed-wing forward input is held in the air")
                .define("fixed_wing_auto_sprint", true);
        FIXED_WING_MAX_PITCH = b.comment("Fixed-wing maximum nose-up pitch in degrees (input envelope, not a direct state write)")
                .defineInRange("fixed_wing_max_pitch", 45.0, 0.0, 90.0);
        FIXED_WING_PITCH_SOFT_ZONE = b.comment("Degrees before max pitch where nose-up input starts fading out")
                .defineInRange("fixed_wing_pitch_soft_zone", 10.0, 0.0, 30.0);
        FIXED_WING_AUTO_PITCH_RETURN = b.comment("When nose-up pitch exceeds the limit, add a nose-down correction through input")
                .define("fixed_wing_auto_pitch_return", true);
        EXTRA_YAW_RATE = MAX_YAW_RATE;
        b.pop();

        INPUT_TIMEOUT_TICKS = b.comment("Drop control input after this many ticks without a packet")
                .defineInRange("input_timeout_ticks", 5, 1, 100);
        LOG_APPLY = b.define("log_apply", false);

        SPEC = b.build();
    }

    private ServerConfig() {
    }
}
