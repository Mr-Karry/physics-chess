package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.GameMode;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import org.glavo.m3fx.controls.M3SVGIcon;

/**
 * 图标：全部是 m3fx 的 {@link M3SVGIcon}（单路径 Material 风格 SVG，24×24 viewBox）。
 * 少数需要复合形状的（外观对比度图标、应用图标）自己用 JavaFX 图元画。
 */
public final class Icons {

    private static final Rectangle2D BOX = new Rectangle2D(0, 0, 24, 24);

    private static final String PLAY = "M8 5v14l11-7z";
    private static final String PAUSE = "M6 19h4V5H6v14zm8-14v14h4V5h-4z";
    private static final String BACK = "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z";
    private static final String ARROW_RIGHT = "M12 4l-1.41 1.41L16.17 11H4v2h12.17l-5.58 5.59L12 20l8-8z";
    private static final String REFRESH = "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-8 8s3.57 8 8 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z";
    private static final String CHECK = "M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z";
    private static final String CLOSE = "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z";
    private static final String GLOBE = "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2zm6.93 6h-2.95c-.32-1.25-.78-2.45-1.38-3.56 1.84.63 3.37 1.91 4.33 3.56zM12 4.04c.83 1.2 1.48 2.53 1.91 3.96h-3.82c.43-1.43 1.08-2.76 1.91-3.96zM4.26 14C4.1 13.36 4 12.69 4 12s.1-1.36.26-2h3.38c-.08.66-.14 1.32-.14 2 0 .68.06 1.34.14 2H4.26zm.82 2h2.95c.32 1.25.78 2.45 1.38 3.56-1.84-.63-3.37-1.9-4.33-3.56zm2.95-8H5.08c.96-1.66 2.49-2.93 4.33-3.56C8.81 5.55 8.35 6.75 8.03 8zM12 19.96c-.83-1.2-1.48-2.53-1.91-3.96h3.82c-.43 1.43-1.08 2.76-1.91 3.96zM14.34 14H9.66c-.09-.66-.16-1.32-.16-2 0-.68.07-1.35.16-2h4.68c.09.65.16 1.32.16 2 0 .68-.07 1.34-.16 2zm.25 5.56c.6-1.11 1.06-2.31 1.38-3.56h2.95c-.96 1.65-2.49 2.93-4.33 3.56zM16.36 14c.08-.66.14-1.32.14-2 0-.68-.06-1.34-.14-2h3.38c.16.64.26 1.31.26 2s-.1 1.36-.26 2h-3.38z";
    private static final String WIFI = "M1 9l2 2c4.97-4.97 13.03-4.97 18 0l2-2C16.93 2.93 7.08 2.93 1 9zm8 8l3 3 3-3c-1.65-1.66-4.34-1.66-6 0zm-4-4l2 2c2.76-2.76 7.24-2.76 10 0l2-2C15.14 9.14 8.87 9.14 5 13z";
    private static final String ROBOT = "M20 9V7c0-1.1-.9-2-2-2h-3c0-1.66-1.34-3-3-3S9 3.34 9 5H6c-1.1 0-2 .9-2 2v2c-1.66 0-3 1.34-3 3s1.34 3 3 3v4c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2v-4c1.66 0 3-1.34 3-3s-1.34-3-3-3zM7.5 11.5c0-.83.67-1.5 1.5-1.5s1.5.67 1.5 1.5S9.83 13 9 13s-1.5-.67-1.5-1.5zM16 17H8v-2h8v2zm-.5-4c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5z";
    private static final String PEOPLE = "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z";
    private static final String HUB = "M17 16l-4-4V8.82C14.16 8.4 15 7.3 15 6c0-1.66-1.34-3-3-3S9 4.34 9 6c0 1.3.84 2.4 2 2.82V12l-4 4H3v5h5v-3.05l4-4.2 4 4.2V21h5v-5h-4z";
    private static final String CROWN = "M3 18h18v2H3v-2zm0-11l4.5 4L12 4l4.5 7L21 7l-2 9H5L3 7z";
    private static final String THUMB_UP = "M1 21h4V9H1v12zm22-11c0-1.1-.9-2-2-2h-6.31l.95-4.57.03-.32c0-.41-.17-.79-.44-1.06L14.17 1 7.59 7.59C7.22 7.95 7 8.45 7 9v10c0 1.1.9 2 2 2h9c.83 0 1.54-.5 1.84-1.22l3.02-7.05c.09-.23.14-.47.14-.73v-2z";

    private Icons() {
    }

    /** 按名字取 SVG 图标；tint == null 时用控件自身的图标颜色 token。 */
    public static M3SVGIcon icon(String name, double size, Color tint) {
        String path = switch (name) {
            case "play" -> PLAY;
            case "pause" -> PAUSE;
            case "back" -> BACK;
            case "arrow_right" -> ARROW_RIGHT;
            case "refresh" -> REFRESH;
            case "check" -> CHECK;
            case "close" -> CLOSE;
            case "globe" -> GLOBE;
            case "wifi" -> WIFI;
            case "robot" -> ROBOT;
            case "people" -> PEOPLE;
            case "hub" -> HUB;
            case "crown" -> CROWN;
            case "thumb_up" -> THUMB_UP;
            default -> throw new IllegalArgumentException("unknown icon: " + name);
        };
        M3SVGIcon icon = new M3SVGIcon(path, BOX);
        icon.setIconSize(size);
        if (tint != null) {
            icon.setTint(tint);
        }
        return icon;
    }

    /** 首页/大厅的「外观」图标：一个圆环，左半边填实。 */
    public static Node contrast(double size, Color tint) {
        Color c = tint == null ? Tokens.active.primary : tint;
        double sw = Math.max(1.4, size * 0.085);
        Circle ring = new Circle(size / 2.0, size / 2.0, size / 2.0 - sw / 2.0);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(c);
        ring.setStrokeWidth(sw);
        Arc half = new Arc(size / 2.0, size / 2.0, size / 2.0 - sw * 1.35, size / 2.0 - sw * 1.35, -90, 180);
        half.setType(ArcType.CHORD);
        half.setFill(c);
        half.setStroke(null);
        Group g = new Group(ring, half);
        g.setMouseTransparent(true);
        return g;
    }

    public static Node mode(GameMode mode, double size, Color tint) {
        return icon(switch (mode) {
            case VS_ANDROID -> "robot";
            case VS_HUMAN -> "people";
            case LAN -> "hub";
        }, size, tint);
    }

    /**
     * 窗口图标：深青渐变圆角底、米白棋盘、上方橙子、下方米白子。
     * 必须在 JavaFX 工具包启动之后（FX 线程）调用。
     */
    public static Image appImage(int size) {
        Canvas c = new Canvas(size, size);
        GraphicsContext g = c.getGraphicsContext2D();
        double s = size;
        double sr = s * 0.22;
        g.setFill(new LinearGradient(0, 0, s, s, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#1F6E5E")), new Stop(1, Color.web("#123F38"))));
        g.fillRoundRect(0, 0, s, s, sr, sr);

        double m = s * 0.21;
        double b = s - 2 * m;
        g.setFill(Color.web("#FDF6E7"));
        g.fillRoundRect(m, m, b, b, s * 0.13, s * 0.13);
        double cell = b / 4.0;
        g.setFill(Color.web("#E9E0C8"));
        for (int r = 0; r < 4; r++) {
            for (int col = 0; col < 4; col++) {
                if ((r + col) % 2 == 0) {
                    continue;
                }
                g.fillRect(m + col * cell, m + r * cell, cell, cell);
            }
        }
        double d = b * 0.30;
        double cx = s / 2.0;
        double ty = m + b * 0.24;
        double by = m + b * 0.76;
        g.setFill(Color.web("#C76B3A"));
        g.fillOval(cx - d / 2.0, ty - d / 2.0 + s * 0.015, d, d);
        g.setFill(Color.web("#F6A16F"));
        g.fillOval(cx - d / 2.0, ty - d / 2.0, d, d);
        g.setFill(Color.web("#D9CFB6"));
        g.fillOval(cx - d / 2.0, by - d / 2.0 + s * 0.015, d, d);
        g.setFill(Color.web("#FDF6E7"));
        g.fillOval(cx - d / 2.0, by - d / 2.0, d, d);
        g.setStroke(Color.web("#C9BFA4"));
        g.setLineWidth(Math.max(1, s * 0.012));
        g.strokeOval(cx - d / 2.0, by - d / 2.0, d, d);

        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        return c.snapshot(sp, null);
    }
}
