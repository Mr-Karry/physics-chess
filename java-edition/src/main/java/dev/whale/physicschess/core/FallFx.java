package dev.whale.physicschess.core;

/** 一枚掉出棋盘的棋子，界面按这个数据把「坠落」动画画完。 */
public record FallFx(PieceType type, Side side, float fromX, float fromY, float vx, float vy, long startTimeMs) {
}
