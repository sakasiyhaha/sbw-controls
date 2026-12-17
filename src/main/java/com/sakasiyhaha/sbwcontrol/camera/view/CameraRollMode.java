package com.sakasiyhaha.sbwcontrol.camera.view;

/**
 * 固定翼动态相机的机体滚转跟随模式。
 *
 * <p>对应主流空战 TPS 的“相机随机体滚转”选项：
 * <ul>
 *   <li>HORIZON：地平线稳定；战地 6 的 3rd person aircraft camera roll 关闭时的观感。</li>
 *   <li>PARTIAL：使用 {@code camera.bank_follow} 的连续比例，保留当前自定义手感（模组扩展）。</li>
 *   <li>BODY：镜头完全随机体滚转；对应战地 6 开启 / 三角洲 TPS 开启的观感。</li>
 * </ul>
 *
 * <p>本模式只影响 CENTERED_DYNAMIC：只旋转镜头朝向（eventRoll），机位保持在 yaw/pitch/速度
 * 平面内，不绕机体 roll 轴公转。CENTERED_FOLLOW 仍保持刚性随机体（机位与视角都锁定局部系）。
 */
public enum CameraRollMode {
    /** 地平线稳定：机体滚转不影响相机 roll。 */
    HORIZON,
    /** 部分跟随：按 camera.bank_follow 连续混合。 */
    PARTIAL,
    /** 随机体滚转：相机与机体一起 roll。 */
    BODY;

    /**
     * 解析实际使用的滚转跟随比例。
     *
     * @param partial 配置的 bank_follow 比例
     * @return 0 = HORIZON，1 = BODY，PARTIAL 使用配置值
     */
    public double resolve(double partial) {
        return switch (this) {
            case HORIZON -> 0.0D;
            case BODY -> 1.0D;
            case PARTIAL -> partial;
        };
    }
}
