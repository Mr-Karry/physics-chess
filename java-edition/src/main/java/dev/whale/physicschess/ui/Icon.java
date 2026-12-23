package dev.whale.physicschess.ui;

import java.awt.Graphics2D;

/** 一个可以按颜色、中心点、尺寸矢量绘制的图标。 */
@FunctionalInterface
public interface Icon {
    void draw(Graphics2D g, double cx, double cy, double size, java.awt.Color color);
}
