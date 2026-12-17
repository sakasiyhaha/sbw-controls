package com.sakasiyhaha.sbwcontrol.client;

import com.sakasiyhaha.sbwcontrol.camera.CameraPreset;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraAimMode;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraRollMode;
import com.sakasiyhaha.sbwcontrol.camera.view.CameraViewMode;
import com.sakasiyhaha.sbwcontrol.camera.view.VehicleViewMode;
import com.sakasiyhaha.sbwcontrol.config.ClientConfig;

/**
 * BF6 / Delta Force 参考配置（一键套用）。
 *
 * <p>这些值是“接近参考游戏的起点”，不是官方复刻；会切到动态跟随并改相机手感相关激活项，
 * 保留距离/高度、固定翼后端、输入方案等用户配置。套用后可在 UI 继续微调。
 */
public final class CameraReferencePresets {

    private CameraReferencePresets() {
    }

    /** BF6 参考：地平线稳定 + 严格中心瞄准 + 低摆臂滞后 + 83° TPS FOV。 */
    public static void applyBf6() {
        ClientConfig.CAMERA_ENABLED.set(true);
        ClientConfig.CAMERA_PRESET.set(CameraPreset.BATTLEFIELD);
        ClientConfig.CAMERA_GLOBAL_VIEW_MODE.set(CameraViewMode.CENTERED_DYNAMIC);
        ClientConfig.CAMERA_AIRPLANE_VIEW_MODE.set(VehicleViewMode.FOLLOW_GLOBAL);
        ClientConfig.CAMERA_HELICOPTER_VIEW_MODE.set(VehicleViewMode.FOLLOW_GLOBAL);
        ClientConfig.CAMERA_AIM_MODE.set(CameraAimMode.CENTER_STRICT);
        ClientConfig.CAMERA_ROLL_FOLLOW_MODE.set(CameraRollMode.HORIZON);
        ClientConfig.CAMERA_HELICOPTER_ROLL_FOLLOW_MODE.set(CameraRollMode.HORIZON);
        ClientConfig.CAMERA_HELICOPTER_FOV_ENABLED.set(true);
        ClientConfig.CAMERA_LOOK_AHEAD.set(0.0D);
        ClientConfig.CAMERA_BANK_FOLLOW.set(0.35D);
        ClientConfig.CAMERA_PATH_BLEND.set(0.20D);
        ClientConfig.CAMERA_POSITION_LAG.set(0.04D);
        ClientConfig.CAMERA_ADAPTIVE_GAIN.set(1.5D);
        ClientConfig.CAMERA_FOV_GAIN.set(0.0D);
        ClientConfig.CAMERA_TPS_FOV.set(83.0D);
        ClientConfig.CAMERA_CHANNEL_YAW_GAIN.set(0.0D);
        ClientConfig.CAMERA_CHANNEL_PITCH_GAIN.set(0.0D);
        ClientConfig.CAMERA_CHANNEL_ROLL_GAIN.set(0.0D);
        ClientConfig.SPEC.save();
    }

    /** Delta Force 参考：随机体滚转 + 中心+动态偏移 + 100° TPS FOV。 */
    public static void applyDelta() {
        ClientConfig.CAMERA_ENABLED.set(true);
        ClientConfig.CAMERA_PRESET.set(CameraPreset.BATTLEFIELD);
        ClientConfig.CAMERA_GLOBAL_VIEW_MODE.set(CameraViewMode.CENTERED_DYNAMIC);
        ClientConfig.CAMERA_AIRPLANE_VIEW_MODE.set(VehicleViewMode.FOLLOW_GLOBAL);
        ClientConfig.CAMERA_HELICOPTER_VIEW_MODE.set(VehicleViewMode.FOLLOW_GLOBAL);
        ClientConfig.CAMERA_AIM_MODE.set(CameraAimMode.CENTER);
        ClientConfig.CAMERA_ROLL_FOLLOW_MODE.set(CameraRollMode.BODY);
        ClientConfig.CAMERA_HELICOPTER_ROLL_FOLLOW_MODE.set(CameraRollMode.BODY);
        ClientConfig.CAMERA_HELICOPTER_FOV_ENABLED.set(true);
        ClientConfig.CAMERA_LOOK_AHEAD.set(0.0D);
        ClientConfig.CAMERA_BANK_FOLLOW.set(0.35D);
        ClientConfig.CAMERA_PATH_BLEND.set(0.30D);
        ClientConfig.CAMERA_POSITION_LAG.set(0.07D);
        ClientConfig.CAMERA_ADAPTIVE_GAIN.set(2.0D);
        ClientConfig.CAMERA_FOV_GAIN.set(0.0D);
        ClientConfig.CAMERA_TPS_FOV.set(100.0D);
        ClientConfig.CAMERA_CHANNEL_YAW_GAIN.set(8.0D);
        ClientConfig.CAMERA_CHANNEL_PITCH_GAIN.set(1.0D);
        ClientConfig.CAMERA_CHANNEL_ROLL_GAIN.set(0.0D);
        ClientConfig.SPEC.save();
    }
}
