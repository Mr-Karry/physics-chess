package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.FallFx;
import dev.whale.physicschess.core.GameEngine;
import dev.whale.physicschess.core.KillFx;
import dev.whale.physicschess.core.Piece;
import dev.whale.physicschess.core.PieceType;
import dev.whale.physicschess.core.Rules;
import dev.whale.physicschess.core.Side;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * 棋盘画布（JavaFX Canvas 版），观感对齐 Android 版：
 * 圆角棋盘 + 贯穿格线 + 悬崖描边 + 扁圆棋子（盘面 / 描边 / 字形）+ 脉动选中环 + 虚线瞄准 + 坠落与涟漪。
 * 只负责画与输入，不推进物理；每帧由 {@link GameView} 调 {@link #redraw()}。
 */
public final class BoardView extends Region {

    public interface Callback {
        void onShot(Piece piece, float dx, float dy);

        void onInvalid(String reason);
    }

    /** Android BoardView 的 PAD：棋盘四周留空占画布宽度的比例。 */
    private static final double PAD = 0.055;
    private static final boolean TRACE = Boolean.getBoolean("pc.trace");
    private static String fmt(float v) { return String.format("%.2f", v); }
    private static final boolean IS_WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");

    private final Canvas canvas = new Canvas(560, 560);
    private final Callback cb;

    /** 旋转过渡时长（毫秒）：轮到另一方时棋盘转 180° 的缓动动画。 */
    private static final long FLIP_MS = 360;

    private GameEngine engine;
    private Side controlSide = Side.BOTTOM;
    private boolean flipped;
    /** 旋转过渡：起始角、目标角（弧度）与开始时间。0 = 未翻转，π = 已翻转。 */
    private double flipFrom;
    private double flipTo;
    private long flipStartMs;
    private boolean flipAnimating;
    private boolean swapped;
    private boolean inputEnabled = true;
    private double panFraction;

    private Piece dragPiece;
    private float dragX;
    private float dragY;
    private boolean mouseDown;

    public BoardView(GameEngine engine, Callback cb) {
        this.engine = engine;
        this.cb = cb;
        getChildren().add(canvas);
        if (Boolean.getBoolean("pc.trace")) {
            canvas.setOnMousePressed(ev -> { System.err.println("[trace] raw press " + ev.getX() + "," + ev.getY() + " button=" + ev.getButton()); onPress(ev); });
            canvas.setOnMouseReleased(ev -> { System.err.println("[trace] raw release " + ev.getX() + "," + ev.getY()); onRelease(ev); });
        }
        setMinSize(120, 120);
        setPrefSize(560, 560);
        canvas.setOnMousePressed(this::onPress);
        canvas.setOnMouseDragged(this::onDrag);
        canvas.setOnMouseReleased(this::onRelease);
        canvas.setOnMouseMoved(e -> updateCursor(e.getX(), e.getY()));
        canvas.setOnMouseExited(e -> {
            if (!mouseDown) {
                canvas.setCursor(Cursor.DEFAULT);
            }
        });
    }

    public void setEngine(GameEngine engine) {
        this.engine = engine;
        cancelDrag();
    }

    public void setControlSide(Side side) {
        if (side == null || side == controlSide) {
            return;
        }
        controlSide = side;
        cancelDrag();
        draw();
    }

    public void setFlipped(boolean flipped) {
        if (this.flipped == flipped) {
            return;
        }
        // 先记下当前画面角度（要在 flipped 改掉之前取），再缓动到目标角度；
        // 同一局内来回切换时从半路接着转，不会跳变。
        double from = currentFlipAngle();
        this.flipped = flipped;
        cancelDrag();
        flipFrom = from;
        flipTo = flipped ? Math.PI : 0.0;
        flipStartMs = System.currentTimeMillis();
        flipAnimating = Math.abs(flipTo - flipFrom) > 1e-4;
        draw();
    }

    /** 当前画面绕棋盘中心转过的角度（弧度）：在 flipFrom → flipTo 之间按缓动插值。 */
    private double currentFlipAngle() {
        double target = flipped ? Math.PI : 0.0;
        if (!flipAnimating) {
            return target;
        }
        double p = (System.currentTimeMillis() - flipStartMs) / (double) FLIP_MS;
        if (p >= 1.0) {
            flipAnimating = false;
            return target;
        }
        if (p < 0) {
            p = 0;
        }
        // easeInOutCubic：起步与收尾都柔和。
        double e = p < 0.5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2;
        return flipFrom + (flipTo - flipFrom) * e;
    }

    /** 旋转过渡是否仍在进行（顺便推进动画状态）。 */
    private boolean rotatingNow() {
        currentFlipAngle();
        return flipAnimating;
    }

    public void setSwapped(boolean swapped) {
        this.swapped = swapped;
        draw();
    }

    /** 横向平移（以棋盘画布宽度的比例表示，-0.4375..0.4375，与 Android 的 PAN_LIMIT 一致）。 */
    public void setPanFraction(double fraction) {
        if (Math.abs(fraction - panFraction) < 1e-6) {
            return;
        }
        panFraction = fraction;
        draw();
    }

    /** 局域网同步未对齐时关掉输入，避免两边各算一套物理。 */
    public void setInputEnabled(boolean enabled) {
        if (inputEnabled == enabled) {
            return;
        }
        inputEnabled = enabled;
        if (!enabled) {
            cancelDrag();
        }
        updateCursor(canvas.getWidth() / 2, canvas.getHeight() / 2);
    }

    public void cancelDrag() {
        dragPiece = null;
        mouseDown = false;
        if (canvas.getWidth() > 0 && canvas.getHeight() > 0) {
            draw();
        }
    }

    public boolean isDragging() {
        return dragPiece != null;
    }

    public void redraw() {
        draw();
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
        }
        canvas.relocate(0, 0);
        draw();
    }

    // ------------------------------------------------------------ 几何（对齐 Android：以画布宽度定格子尺寸）

    private double boardSide() {
        return Math.max(1, Math.min(canvas.getWidth(), canvas.getHeight()));
    }

    private double pad() {
        return boardSide() * PAD;
    }

    private double cell() {
        return Math.max(1, boardSide() - 2 * pad()) / Rules.BOARD;
    }

    /** 棋盘左上角（已含画布居中偏移）。 */
    private double originX() {
        return (canvas.getWidth() - boardSide()) / 2.0 + pad();
    }

    private double originY() {
        return (canvas.getHeight() - boardSide()) / 2.0 + pad();
    }

    private double panPx() {
        return panFraction * canvas.getWidth();
    }

    /** 棋盘中心（不含平移）。旋转动画绕这里转。 */
    private double centerX() {
        return originX() + 4 * cell();
    }

    private double centerY() {
        return originY() + 4 * cell();
    }

    /**
     * 格坐标 → 屏幕坐标。未被翻转时就是平移后的普通映射；
     * 旋转过渡期间绕棋盘中心转当前角度 θ（θ=π 时等价于 x→8−x、y→8−y）。
     * 平移量在旋转之后叠加（屏幕空间里的横向位移），所以拖动横条时棋子与底板始终同步。
     */
    private Point2D toScreen(double bx, double by) {
        double lx = originX() + bx * cell();
        double ly = originY() + by * cell();
        double a = currentFlipAngle();
        if (a != 0) {
            double cx = centerX();
            double cy = centerY();
            double dx = lx - cx;
            double dy = ly - cy;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            lx = cx + dx * cos - dy * sin;
            ly = cy + dx * sin + dy * cos;
        }
        return new Point2D(lx + panPx(), ly);
    }

    private double[] toBoard(double sx, double sy) {
        double lx = sx - panPx();
        double ly = sy;
        double a = currentFlipAngle();
        if (a != 0) {
            double cx = centerX();
            double cy = centerY();
            double dx = lx - cx;
            double dy = ly - cy;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            // 逆旋转（角度取负）
            lx = cx + dx * cos + dy * sin;
            ly = cy - dx * sin + dy * cos;
        }
        return new double[]{(lx - originX()) / cell(), (ly - originY()) / cell()};
    }

    private Side colorSide(Side side) {
        return swapped ? side.other() : side;
    }

    // ------------------------------------------------------------ 输入

    private void onPress(MouseEvent e) {
        if (e.getButton() != MouseButton.PRIMARY || !inputEnabled) {
            return;
        }
        if (rotatingNow()) {
            return; // 棋盘正在转，等落位再出手
        }
        GameEngine en = engine;
        if (en == null) {
            return;
        }
        if (en.isOver()) {
            cb.onInvalid("over");
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        float bx = (float) b[0];
        float by = (float) b[1];
        Piece hit = en.hitTest(bx, by);
        if (TRACE) System.err.println("[trace] press board=" + bx + "," + by + " hit=" + (hit==null?"null":hit.type()+"@"+fmt(hit.x)+","+fmt(hit.y)+" side="+hit.side()+" alive="+hit.alive) + " control=" + controlSide + " canAct=" + (hit==null?"-":en.canAct(hit.side())) + " settled=" + en.isSettled() + " active=" + en.activeSide());
        if (hit == null || !hit.alive) {
            cb.onInvalid("miss");
            return;
        }
        if (hit.side() != controlSide) {
            cb.onInvalid("notYours");
            return;
        }
        if (!en.canAct(hit.side())) {
            cb.onInvalid("cantAct");
            return;
        }
        dragPiece = hit;
        mouseDown = true;
        dragX = bx;
        dragY = by;
        canvas.setCursor(Cursor.CLOSED_HAND);
        draw();
    }

    private void onDrag(MouseEvent e) {
        if (!mouseDown || dragPiece == null) {
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        dragX = (float) b[0];
        dragY = (float) b[1];
        clampFor(dragPiece);
        draw();
    }

    private void onRelease(MouseEvent e) {
        if (!mouseDown) {
            return;
        }
        mouseDown = false;
        Piece p = dragPiece;
        if (p == null) {
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        dragX = (float) b[0];
        dragY = (float) b[1];
        clampFor(p);
        float dx = dragX - p.x;
        float dy = dragY - p.y;
        if (TRACE) System.err.println("[trace] release dx=" + dx + " dy=" + dy);
        dragPiece = null;
        draw();
        updateCursor(e.getX(), e.getY());
        if (Math.hypot(dx, dy) < Rules.MIN_DRAG) {
            cb.onInvalid(null);
            return;
        }
        cb.onShot(p, dx, dy);
    }

    private void clampFor(Piece p) {
        float dx = dragX - p.x;
        float dy = dragY - p.y;
        double len = Math.hypot(dx, dy);
        if (len > Rules.MAX_DRAG) {
            dragX = p.x + (float) (dx / len * Rules.MAX_DRAG);
            dragY = p.y + (float) (dy / len * Rules.MAX_DRAG);
        }
    }

    private void updateCursor(double sx, double sy) {
        GameEngine en = engine;
        if (en == null || dragPiece != null || en.isOver() || !inputEnabled || rotatingNow()) {
            canvas.setCursor(Cursor.DEFAULT);
            return;
        }
        double[] b = toBoard(sx, sy);
        Piece hit = en.hitTest((float) b[0], (float) b[1]);
        boolean ok = hit != null && hit.alive && hit.side() == controlSide && en.canAct(hit.side());
        canvas.setCursor(ok ? Cursor.HAND : Cursor.DEFAULT);
    }

    // ------------------------------------------------------------ 绘制

    private static Font glyphFont(double px) {
        if (IS_WINDOWS) {
            return Font.font("Segoe UI Symbol", FontWeight.BOLD, px);
        }
        return Font.font("Serif", FontWeight.BOLD, px);
    }

    private void draw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        GameEngine e = engine;
        if (e == null || w <= 0 || h <= 0) {
            return;
        }
        Tokens t = Tokens.active;
        double side = boardSide();
        // 平移只在这一处生效：底板用 ox（含 pan），棋子走 toScreen（也含 pan）。
        double ox = originX() + panPx();
        double oy = originY();
        double c = cell();
        double radius = Math.min(26, c * 0.62);
        long now = System.currentTimeMillis();

        // ---- 旋转过渡：底板 / 格线 / 悬崖绕棋盘中心整体转过当前角度
        double angle = currentFlipAngle();
        boolean rotating = angle != 0;
        if (rotating) {
            g.save();
            double rx = ox + 4 * c;
            double ry = oy + 4 * c;
            g.translate(rx, ry);
            g.rotate(Math.toDegrees(angle));
            g.translate(-rx, -ry);
        }

        // ---- 棋盘底板：圆角矩形 + 细边
        g.setFill(t.board);
        g.fillRoundRect(ox, oy, side - 2 * pad(), side - 2 * pad(), radius * 2, radius * 2);
        g.setStroke(Tokens.alpha(t.boardEdge, 0.7));
        g.setLineWidth(1.0);
        g.strokeRoundRect(ox + 0.5, oy + 0.5, side - 2 * pad() - 1, side - 2 * pad() - 1, radius * 2, radius * 2);

        // ---- 贯穿格线
        g.setStroke(t.grid);
        g.setLineWidth(1.0);
        for (int i = 1; i < Rules.BOARD; i++) {
            double x = ox + i * c;
            double y = oy + i * c;
            g.strokeLine(x, oy, x, oy + 8 * c);
            g.strokeLine(ox, y, ox + 8 * c, y);
        }

        // ---- 悬崖（外围墙）：error 半透明 3px 圆角描边
        g.setStroke(t.wall);
        g.setLineWidth(3.0);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.strokeRoundRect(ox + 1.5, oy + 1.5, side - 2 * pad() - 3, side - 2 * pad() - 3, radius * 2, radius * 2);

        if (rotating) {
            g.restore();
        }

        // ---- 坠落中的棋子（经 toScreen：位置随旋转角走，字形保持正立）
        for (FallFx f : e.falls()) {
            double p = (now - f.startTimeMs()) / (double) Rules.FALL_FX_MS;
            if (p < 0 || p >= 1) {
                continue;
            }
            double bx = f.fromX() + f.vx() * 0.16 * p;
            double by = f.fromY() + f.vy() * 0.16 * p;
            double r = Rules.RADIUS * c * (1 - 0.45 * p);
            double alpha = 1 - p * p;
            Point2D sp = toScreen(bx, by);
            paintPieceDisc(g, t, f.side(), f.type(), sp.getX(), sp.getY(), r, alpha);

        }

        // ---- 存活的棋子
        for (Piece p : e.pieces()) {
            if (!p.alive) {
                continue;
            }
            Point2D sp = toScreen(p.x, p.y);
            double r = c * p.radius;
            boolean selected = dragPiece == p;
            paintPieceDisc(g, t, p.side(), p.type(), sp.getX(), sp.getY(), r, 1, selected, now);
        }

        // ---- 出局涟漪
        for (KillFx k : e.killFx()) {
            double age = (now - k.startTimeMs()) / 700.0;
            if (age < 0 || age > 1) {
                continue;
            }
            Color base = t.paint(colorSide(k.colorSide())).face();
            double r = (0.2 + age * 1.2) * c;
            Point2D sp = toScreen(k.x(), k.y());
            g.setStroke(Tokens.alpha(base, (1 - age) * 0.45));
            g.setLineWidth(3 * (1 - age) + 1);
            g.strokeOval(sp.getX() - r, sp.getY() - r, 2 * r, 2 * r);
        }

        // ---- 瞄准线（拖拽时只画线，不挪棋子）
        if (dragPiece != null) {
            Piece p = dragPiece;
            Point2D start = toScreen(p.x, p.y);
            Point2D end = toScreen(dragX, dragY);
            drawAim(g, t, c, start.getX(), start.getY(), end.getX(), end.getY());
        }
    }

    /** Android drawAim：secondary→半透明虚线 3px + 实心箭头 + 起点小圆点。 */
    private void drawAim(GraphicsContext g, Tokens t, double c, double sx, double sy, double ex, double ey) {
        double ddx = ex - sx;
        double ddy = ey - sy;
        double len = Math.hypot(ddx, ddy);
        if (len < 2) {
            return;
        }
        LinearGradient grad = new LinearGradient(sx, sy, ex, ey, false, CycleMethod.NO_CYCLE,
                new Stop(0, t.aim), new Stop(1, Tokens.alpha(t.aim, 0.35)));
        g.save();
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setStroke(grad);
        g.setLineWidth(3.0);
        g.setLineDashes(10, 8);
        g.strokeLine(sx, sy, ex, ey);
        g.setLineDashes();

        double ux = ddx / len;
        double uy = ddy / len;
        double head = 14.0;
        // 实心三角箭头（贴住终点）
        g.setFill(t.aim);
        g.fillPolygon(
                new double[]{ex, ex - ux * head - uy * head * 0.7, ex - ux * head + uy * head * 0.7},
                new double[]{ey, ey - uy * head + ux * head * 0.7, ey - uy * head - ux * head * 0.7},
                3);
        // 起点提示圆点
        double dotR = Math.min(head, 12.0);
        g.setFill(Tokens.alpha(t.aim, 0.25));
        g.fillOval(sx - dotR, sy - dotR, dotR * 2, dotR * 2);
        g.restore();
    }

    private void paintPieceDisc(GraphicsContext g, Tokens t, Side rawSide, PieceType type,
                                double cx, double cy, double r, double alpha) {
        paintPieceDisc(g, t, rawSide, type, cx, cy, r, alpha, false, 0);
    }

    /** 一枚棋子：投影 + 实心盘面 + 描边 + 居中字形（+ 拖拽时脉动的选中环）。 */
    private void paintPieceDisc(GraphicsContext g, Tokens t, Side rawSide, PieceType type,
                                double cx, double cy, double r, double alpha, boolean selected, long now) {
        Tokens.PiecePaint paint = t.paint(colorSide(rawSide));
        if (alpha < 1) {
            g.save();
            g.setGlobalAlpha(alpha);
        }
        // 投影
        g.setFill(Color.color(0, 0, 0, 0.13));
        g.fillOval(cx - r, cy - r + r * 0.11, 2 * r, 2 * r);
        // 盘面
        g.setFill(paint.face());
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        // 描边（贴着盘面外沿）
        double edge = Math.max(r * 0.09, 1.2);
        g.setStroke(paint.rim());
        g.setLineWidth(edge);
        double rr = r - edge / 2;
        g.strokeOval(cx - rr, cy - rr, rr * 2, rr * 2);
        // 选中环（0..1 脉动）
        if (selected) {
            double pulse = 0.5 - 0.5 * Math.cos((now % 1400) / 1400.0 * 2 * Math.PI);
            double ringR = r * (1.22 + 0.06 * pulse);
            g.setStroke(Tokens.alpha(paint.face(), 0.45 + 0.4 * pulse));
            g.setLineWidth(Math.max(r * 0.10, 1.5));
            g.strokeOval(cx - ringR, cy - ringR, ringR * 2, ringR * 2);
        }
        // 字形
        g.setFill(paint.ink());
        g.setFont(glyphFont(r * 1.5));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(type.glyph(), cx, cy);
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.BASELINE);
        g.setLineWidth(1);
        if (alpha < 1) {
            g.restore();
        }
    }
}
