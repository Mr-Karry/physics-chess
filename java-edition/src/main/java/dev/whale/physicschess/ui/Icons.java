package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.GameMode;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** 全部图标都是用 Graphics2D 画的，不依赖图片资源，任何缩放比例都清晰。 */
public final class Icons {

    private Icons() {
    }

    private static BasicStroke round(double w) {
        return new BasicStroke((float) w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    public static final Icon PLAY = (g, cx, cy, s, c) -> {
        Path2D p = new Path2D.Double();
        p.moveTo(cx - s * 0.28, cy - s * 0.36);
        p.lineTo(cx + s * 0.38, cy);
        p.lineTo(cx - s * 0.28, cy + s * 0.36);
        p.closePath();
        g.setColor(c);
        g.fill(p);
    };

    public static final Icon PAUSE = (g, cx, cy, s, c) -> {
        g.setColor(c);
        double w = s * 0.22;
        double h = s * 0.72;
        g.fill(new RoundRectangle2D.Double(cx - s * 0.32, cy - h / 2, w, h, w * 0.6, w * 0.6));
        g.fill(new RoundRectangle2D.Double(cx + s * 0.10, cy - h / 2, w, h, w * 0.6, w * 0.6));
    };

    public static final Icon BACK = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.14));
        g.draw(new java.awt.geom.Line2D.Double(cx + s * 0.34, cy, cx - s * 0.34, cy));
        Path2D p = new Path2D.Double();
        p.moveTo(cx - s * 0.05, cy - s * 0.30);
        p.lineTo(cx - s * 0.35, cy);
        p.lineTo(cx - s * 0.05, cy + s * 0.30);
        g.draw(p);
    };

    public static final Icon ARROW_RIGHT = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.14));
        g.draw(new java.awt.geom.Line2D.Double(cx - s * 0.30, cy, cx + s * 0.30, cy));
        Path2D p = new Path2D.Double();
        p.moveTo(cx + s * 0.02, cy - s * 0.28);
        p.lineTo(cx + s * 0.30, cy);
        p.lineTo(cx + s * 0.02, cy + s * 0.28);
        g.draw(p);
    };

    public static final Icon REFRESH = (g, cx, cy, s, c) -> {
        g.setColor(c);
        double r = s * 0.36;
        g.setStroke(round(s * 0.14));
        Arc2D arc = new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 50, 285, Arc2D.OPEN);
        g.draw(arc);
        double a = Math.toRadians(50);
        double px = cx + r * Math.cos(a);
        double py = cy - r * Math.sin(a);
        // 运动方向（逆时针）的切向量：屏幕坐标下为 (-sin a, -cos a)
        double tx = -Math.sin(a);
        double ty = -Math.cos(a);
        double nx = Math.cos(a);
        double ny = -Math.sin(a);
        Path2D head = new Path2D.Double();
        head.moveTo(px + tx * s * 0.26, py + ty * s * 0.26);
        head.lineTo(px + nx * s * 0.20, py + ny * s * 0.20);
        head.lineTo(px - nx * s * 0.20, py - ny * s * 0.20);
        head.closePath();
        g.fill(head);
    };

    public static final Icon CHECK = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.18));
        Path2D p = new Path2D.Double();
        p.moveTo(cx - s * 0.34, cy + s * 0.02);
        p.lineTo(cx - s * 0.08, cy + s * 0.28);
        p.lineTo(cx + s * 0.36, cy - s * 0.28);
        g.draw(p);
    };

    public static final Icon CLOSE = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.15));
        g.draw(new java.awt.geom.Line2D.Double(cx - s * 0.28, cy - s * 0.28, cx + s * 0.28, cy + s * 0.28));
        g.draw(new java.awt.geom.Line2D.Double(cx + s * 0.28, cy - s * 0.28, cx - s * 0.28, cy + s * 0.28));
    };

    /** 外观：一个半明半暗的圆。 */
    public static final Icon CONTRAST = (g, cx, cy, s, c) -> {
        double r = s * 0.36;
        g.setColor(c);
        g.setStroke(round(s * 0.12));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.fill(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, -90, 180, Arc2D.PIE));
    };

    /** 语言：地球经纬线。 */
    public static final Icon GLOBE = (g, cx, cy, s, c) -> {
        double r = s * 0.36;
        g.setColor(c);
        g.setStroke(round(s * 0.11));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.draw(new Ellipse2D.Double(cx - r * 0.5, cy - r, r, r * 2));
        g.draw(new java.awt.geom.Line2D.Double(cx - r, cy, cx + r, cy));
    };

    public static final Icon WIFI = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.12));
        for (double k : new double[]{1.0, 0.64, 0.30}) {
            double r = s * 0.46 * k;
            g.draw(new Arc2D.Double(cx - r, cy + s * 0.28 - r, r * 2, r * 2, 40, 100, Arc2D.OPEN));
        }
        double d = s * 0.15;
        g.fill(new Ellipse2D.Double(cx - d / 2, cy + s * 0.28 - d / 2, d, d));
    };

    /** 人机：机器人头部。 */
    public static final Icon ROBOT = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.10));
        double w = s * 0.72, h = s * 0.56;
        g.draw(new RoundRectangle2D.Double(cx - w / 2, cy - h / 2 + s * 0.08, w, h, s * 0.18, s * 0.18));
        g.draw(new java.awt.geom.Line2D.Double(cx, cy - h / 2 + s * 0.08, cx, cy - s * 0.44));
        g.fill(new Ellipse2D.Double(cx - s * 0.07, cy - s * 0.54, s * 0.14, s * 0.14));
        double e = s * 0.13;
        g.fill(new Ellipse2D.Double(cx - s * 0.21, cy - e / 2 + s * 0.08, e, e));
        g.fill(new Ellipse2D.Double(cx + s * 0.08, cy - e / 2 + s * 0.08, e, e));
    };

    /** 双人：两个简化的小人。 */
    public static final Icon PEOPLE = (g, cx, cy, s, c) -> {
        g.setColor(c);
        double r = s * 0.17;
        g.fill(new Ellipse2D.Double(cx - s * 0.32 - r, cy - s * 0.36, r * 2, r * 2));
        g.fill(new Arc2D.Double(cx - s * 0.32 - s * 0.30, cy - s * 0.06, s * 0.60, s * 0.62, 0, 180, Arc2D.PIE));
        double r2 = s * 0.14;
        g.fill(new Ellipse2D.Double(cx + s * 0.24 - r2, cy - s * 0.24, r2 * 2, r2 * 2));
        g.fill(new Arc2D.Double(cx + s * 0.24 - s * 0.24, cy - s * 0.0, s * 0.48, s * 0.52, 0, 180, Arc2D.PIE));
    };

    /** 局域网：无线信号 + 小底座。 */
    public static final Icon LAN = (g, cx, cy, s, c) -> {
        g.setColor(c);
        g.setStroke(round(s * 0.11));
        for (double k : new double[]{1.0, 0.66, 0.32}) {
            double r = s * 0.42 * k;
            g.draw(new Arc2D.Double(cx - r, cy + s * 0.24 - r, r * 2, r * 2, 40, 100, Arc2D.OPEN));
        }
        double d = s * 0.16;
        g.fill(new Ellipse2D.Double(cx - d / 2, cy + s * 0.24 - d / 2, d, d));
        g.fill(new RoundRectangle2D.Double(cx - s * 0.30, cy + s * 0.40, s * 0.60, s * 0.09, s * 0.045, s * 0.045));
    };

    public static Icon mode(GameMode mode) {
        return switch (mode) {
            case VS_ANDROID -> ROBOT;
            case VS_HUMAN -> PEOPLE;
            case LAN -> LAN;
        };
    }

    /** 王冠：结算弹层用。 */
    public static final Icon CROWN = (g, cx, cy, s, c) -> {
        g.setColor(c);
        Path2D p = new Path2D.Double();
        double w = s * 0.80, h = s * 0.58;
        double left = cx - w / 2, right = cx + w / 2, top = cy - h / 2, bottom = cy + h / 2;
        p.moveTo(left, bottom);
        p.lineTo(left - w * 0.02, top + h * 0.16);
        p.lineTo(cx - w * 0.22, top + h * 0.46);
        p.lineTo(cx - w * 0.04, top);
        p.lineTo(cx, top + h * 0.28);
        p.lineTo(cx + w * 0.04, top);
        p.lineTo(cx + w * 0.22, top + h * 0.46);
        p.lineTo(right + w * 0.02, top + h * 0.16);
        p.lineTo(right, bottom);
        p.closePath();
        g.fill(p);
        g.fill(new RoundRectangle2D.Double(left, bottom - h * 0.04, w, h * 0.16, h * 0.08, h * 0.08));
    };

    // ------------------------------------------------------------ 窗口图标

    /** 应用图标：深青色渐变底上的米白棋盘与两枚棋子。 */
    public static BufferedImage appIcon(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = size;
        g.setPaint(new GradientPaint(0, 0, new Color(0x1F6E5E), (float) s, (float) s, new Color(0x123F38)));
        g.fill(new RoundRectangle2D.Double(0, 0, s, s, s * 0.28, s * 0.28));
        // 棋盘
        double b = s * 0.56;
        double bx = (s - b) / 2, by = (s - b) / 2;
        Color paper = new Color(0xFDF6E7);
        g.setColor(new Color(255, 255, 255, 38));
        g.fill(new RoundRectangle2D.Double(bx, by, b, b, s * 0.10, s * 0.10));
        g.setColor(new Color(255, 255, 255, 70));
        g.setStroke(new BasicStroke((float) (s * 0.012f)));
        for (int i = 1; i < 4; i++) {
            double t = bx + b * i / 4.0;
            g.draw(new java.awt.geom.Line2D.Double(t, by + b * 0.08, t, by + b * 0.92));
            g.draw(new java.awt.geom.Line2D.Double(bx + b * 0.08, by + b * i / 4.0, bx + b * 0.92, by + b * i / 4.0));
        }
        // 两枚棋子：上橙下米白
        double r = s * 0.115;
        double cx = s * 0.5;
        drawDisc(g, cx, by + b * 0.26, r, new Color(0xF6A16F), new Color(0xC76B3A), paper);
        drawDisc(g, cx, by + b * 0.72, r, paper, new Color(0xD9CFB6), new Color(0x123F38));
        g.dispose();
        return img;
    }

    private static void drawDisc(Graphics2D g, double cx, double cy, double r, Color face, Color rim, Color ink) {
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new Ellipse2D.Double(cx - r, cy - r + r * 0.16, r * 2, r * 2));
        g.setColor(face);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(rim);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        double r2 = r * 0.86;
        g.setColor(face);
        g.fill(new Ellipse2D.Double(cx - r2, cy - r2, r2 * 2, r2 * 2));
        g.setColor(ink);
        java.awt.Font f = new java.awt.Font(java.awt.Font.SERIF, java.awt.Font.BOLD, 1).deriveFont((float) (r * 1.35));
        g.setFont(f);
        java.awt.FontMetrics fm = g.getFontMetrics();
        String glyph = "♛";
        int w = fm.stringWidth(glyph);
        g.drawString(glyph, (float) (cx - w / 2.0), (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0));
    }
}
