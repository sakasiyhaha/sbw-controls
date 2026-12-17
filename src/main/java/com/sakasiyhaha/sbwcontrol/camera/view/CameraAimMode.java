package com.sakasiyhaha.sbwcontrol.camera.view;

/**
 * 居中动态相机/跟随相机的瞄准方式。
 */
public enum CameraAimMode {
    /** 相机看向飞机中心，并叠加输入通道的 yaw/pitch 动态偏移（保留旧的动态观感）。 */
    CENTER,
    /**
     * 严格中心瞄准：相机前向严格指向注视点，不再叠加 yaw/pitch 输入通道偏移。
     * 用于 BF6 式“相机射线 = 准星/瞄准射线”的观感。
     */
    CENTER_STRICT,
    /** 相机轴与飞机机体平行。 */
    PARALLEL
}
