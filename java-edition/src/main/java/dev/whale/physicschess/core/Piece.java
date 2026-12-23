package dev.whale.physicschess.core;

/** 棋盘上的一枚棋子。位置单位是「格」，速度单位是「格/秒」。 */
public final class Piece {

    private final int id;
    private final PieceType type;
    private final Side side;

    public float x;
    public float y;
    public float vx;
    public float vy;
    public boolean alive = true;
    public float radius = Rules.RADIUS;

    /** 己方每死一枚子，王的线阻尼会被削掉一点（原版 onDieFigure 的滚雪球机制）。 */
    public float damping;

    public Piece(int id, PieceType type, Side side, float x, float y) {
        this.id = id;
        this.type = type;
        this.side = side;
        this.x = x;
        this.y = y;
        this.damping = type.damping();
    }

    public int id() {
        return id;
    }

    public PieceType type() {
        return type;
    }

    public Side side() {
        return side;
    }

    public float mass() {
        return type.mass();
    }

    public int points() {
        return type.points();
    }

    public float speed() {
        return (float) Math.hypot(vx, vy);
    }
}
