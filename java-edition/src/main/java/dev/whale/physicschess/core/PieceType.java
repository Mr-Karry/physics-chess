package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

/**
 * 棋子类型。质量 / 阻尼 / 分值都取自原版 BattleFieldBase.createFigure1：
 * 兵 800、车 2000、马 1800、象 1500、后 2200、王 3000；线阻尼统一 1.2，王是 6.0。
 * 这里把质量除以 1000，单位变成「千克」，相对关系不变。
 */
public enum PieceType {

    PAWN("♟", "兵", 0.8f, 5, 1.2f),
    ROOK("♜", "车", 2.0f, 30, 1.2f),
    KNIGHT("♞", "马", 1.8f, 25, 1.2f),
    BISHOP("♝", "象", 1.5f, 20, 1.2f),
    QUEEN("♛", "后", 2.2f, 50, 1.2f),
    KING("♚", "王", 3.0f, 100, 6.0f);

    private final String glyph;
    private final String key;
    private final float mass;
    private final int points;
    private final float damping;

    PieceType(String glyph, String key, float mass, int points, float damping) {
        this.glyph = glyph;
        this.key = key;
        this.mass = mass;
        this.points = points;
        this.damping = damping;
    }

    /** Unicode 国际象棋字形（实心），绘制时用对比色填充。 */
    public String glyph() {
        return glyph;
    }

    public String key() {
        return key;
    }

    public float mass() {
        return mass;
    }

    public int points() {
        return points;
    }

    /** 初始线阻尼（王特别高，最不容易被推出去）。 */
    public float damping() {
        return damping;
    }

    public String label() {
        return I18n.t(key);
    }

    /** 原版 getStrongestFigure 的优先级：后 > 车 > 马 > 象 > 兵 > 王。 */
    public int strength() {
        switch (this) {
            case QUEEN:
                return 5;
            case ROOK:
                return 4;
            case KNIGHT:
                return 3;
            case BISHOP:
                return 2;
            case PAWN:
                return 1;
            default:
                return 0;
        }
    }
}
