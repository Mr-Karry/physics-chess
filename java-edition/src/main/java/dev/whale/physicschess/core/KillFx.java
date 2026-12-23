package dev.whale.physicschess.core;

/** 一次出局事件，供界面在出局点播放扩散涟漪。坐标已夹在棋盘范围内。 */
public record KillFx(float x, float y, Side colorSide, long startTimeMs) {
}
