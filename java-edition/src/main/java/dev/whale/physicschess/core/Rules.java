package dev.whale.physicschess.core;

/**
 * 棋盘与棋子的规则常量。
 *
 * <p>坐标系以「格」为单位：棋盘是 8x8，x / y 都落在 0f..8f，y 轴向下（第 0 行在屏幕上方）。
 * 所有数值都与 Android 版、Kotlin 桌面版保持一致，三端可以直接联机。</p>
 */
public final class Rules {

    private Rules() {
    }

    /** 棋盘边长（格）。 */
    public static final float BOARD = 8f;

    /** 棋子半径（格）。原版贴图几乎填满一格，这里取 0.44 让棋子之间只留一条细缝。 */
    public static final float RADIUS = 0.44f;

    /** 全场速度低于该值（格/秒）才算「棋盘静止」，静止后才可以出手。 */
    public static final float REST_SPEED = 0.05f;

    /** 慢速临界值：低于它持续 {@link #SETTLE_TIME} 秒就强制判停，避免棋子互相挤住导致永远轮不到下一手。 */
    public static final float SETTLE_SPEED = 0.35f;
    public static final float SETTLE_TIME = 0.45f;

    /** 松手时 速度 = 拖拽位移(格) x 该系数。原版像素偏移 /32 再按 32px=1m 换算，正好等于「格/秒 = 拖拽格数」。 */
    public static final float SHOT_POWER = 1.0f;

    /** 拖拽位移小于该值（格）视为误触。 */
    public static final float MIN_DRAG = 0.22f;

    /** 拖拽长度上限（格），避免无限蓄力。 */
    public static final float MAX_DRAG = 5.5f;

    /** 碰撞恢复系数，原版 Box2D 夹具是 0.5。 */
    public static final float RESTITUTION = 0.5f;

    /** 每帧最多推进的物理子步数，防止掉帧时穿模。 */
    public static final int MAX_SUBSTEPS = 6;

    /** AI 思考时间（秒），原版是 1 秒 TimerHandler。 */
    public static final float AI_THINK_TIME = 0.85f;

    /** 出局动效时长（毫秒）。 */
    public static final long FALL_FX_MS = 520L;

    /** 破碎（涟漪）动效时长（毫秒）。 */
    public static final long KILL_FX_MS = 700L;
}
