package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.FallFx;
import dev.whale.physicschess.core.GameEngine;
import dev.whale.physicschess.core.KillFx;
import dev.whale.physicschess.core.Piece;
import dev.whale.physicschess.core.PieceType;
import dev.whale.physicschess.core.Rules;
import dev.whale.physicschess.core.Side;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 自绘的棋盘：圆角棋盘底板 + 圆形棋子 + 拖拽瞄准 + 出局动效。
 * 坐标系与引擎一致（8×8 格，y 轴向下），镜像时只翻坐标、不翻画布，字形始终保持正立。
 */
public class BoardView extends JComponent {

    public interface Callback {
        /** 玩家完成一次拖拽、且位移达到了 MIN_DRAG。 */
        void onShot(Piece piece, float dx, float dy);

        /** 点击/轻拖被拒绝（不是己方棋子、没轮到、没停稳等）。reason 为 null 表示「拖得太短」。 */
        void onInvalid(String reason);
    }

    private static final int PAD = 10;

    private final Callback cb;
    private GameEngine engine;
    private Side controlSide = Side.BOTTOM;
    private boolean flipped;
    /** 先手选了「上方」时，下方棋子的颜色和上方对调（选颜色 = 选先后手）。 */
    private boolean swapped;

    private Piece dragPiece;
    private float dragX;
    private float dragY;
    private boolean mouseDown;

    public BoardView(GameEngine engine, Callback cb) {
        this.engine = engine;
        this.cb = cb;
        setOpaque(false);
        setFocusable(true);
        setPreferredSize(new java.awt.Dimension(560, 560));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                onPress(e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                onDrag(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                onRelease(e);
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateCursor(e);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!mouseDown) {
                    setCursor(Cursor.getDefaultCursor());
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    public void setEngine(GameEngine engine) {
        this.engine = engine;
        cancelDrag();
        repaint();
    }

    public GameEngine engine() {
        return engine;
    }

    public void setControlSide(Side side) {
        if (controlSide != side) {
            controlSide = side;
            cancelDrag();
            repaint();
        }
    }

    public Side controlSide() {
        return controlSide;
    }

    public void setFlipped(boolean flipped) {
        if (this.flipped != flipped) {
            this.flipped = flipped;
            cancelDrag();
            repaint();
        }
    }

    public boolean isFlipped() {
        return flipped;
    }

    /** 是否把两方棋子的配色对调（见 {@link #swapped}）。 */
    public void setSwapped(boolean swapped) {
        if (this.swapped != swapped) {
            this.swapped = swapped;
            repaint();
        }
    }

    public boolean isSwapped() {
        return swapped;
    }

    private Side colorSide(Side side) {
        return swapped ? side.other() : side;
    }

    /** 放弃当前拖拽（远程局面覆盖、暂停、换手时调用）。 */
    public void cancelDrag() {
        dragPiece = null;
        mouseDown = false;
        repaint();
    }

    public boolean isDragging() {
        return dragPiece != null;
    }

    // ------------------------------------------------------------ 几何

    private double boardSide() {
        return Math.max(1, Math.min(getWidth(), getHeight()) - PAD * 2.0);
    }

    private double originX() {
        return (getWidth() - boardSide()) / 2.0;
    }

    private double originY() {
        return (getHeight() - boardSide()) / 2.0;
    }

    private double cell() {
        return boardSide() / Rules.BOARD;
    }

    private double[] toScreen(float x, float y) {
        double bx = flipped ? Rules.BOARD - x : x;
        double by = flipped ? Rules.BOARD - y : y;
        return new double[]{originX() + bx * cell(), originY() + by * cell()};
    }

    private double[] toBoard(double px, double py) {
        double bx = (px - originX()) / cell();
        double by = (py - originY()) / cell();
        if (flipped) {
            bx = Rules.BOARD - bx;
            by = Rules.BOARD - by;
        }
        return new double[]{bx, by};
    }

    // ------------------------------------------------------------ 输入

    private void onPress(MouseEvent e) {
        requestFocusInWindow();
        if (engine == null || engine.isOver()) {
            cb.onInvalid(engine != null && engine.isOver() ? "over" : null);
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        Piece hit = engine.hitTest((float) b[0], (float) b[1]);
        if (hit == null) {
            cb.onInvalid("miss");
            return;
        }
        if (hit.side() != controlSide) {
            cb.onInvalid("notYours");
            return;
        }
        if (!engine.canAct(hit.side())) {
            cb.onInvalid("cantAct");
            return;
        }
        dragPiece = hit;
        mouseDown = true;
        dragX = (float) b[0];
        dragY = (float) b[1];
        clampDrag();
        repaint();
    }

    private void onDrag(MouseEvent e) {
        if (dragPiece == null) {
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        dragX = (float) b[0];
        dragY = (float) b[1];
        clampDrag();
        repaint();
    }

    private void clampDrag() {
        Piece p = dragPiece;
        if (p == null) {
            return;
        }
        float dx = dragX - p.x;
        float dy = dragY - p.y;
        float len = (float) Math.hypot(dx, dy);
        if (len > Rules.MAX_DRAG) {
            dragX = p.x + dx / len * Rules.MAX_DRAG;
            dragY = p.y + dy / len * Rules.MAX_DRAG;
        }
    }

    private void onRelease(MouseEvent e) {
        if (!mouseDown) {
            return;
        }
        mouseDown = false;
        Piece p = dragPiece;
        dragPiece = null;
        if (p == null) {
            repaint();
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        dragX = (float) b[0];
        dragY = (float) b[1];
        clampDragFor(p);
        float dx = dragX - p.x;
        float dy = dragY - p.y;
        repaint();
        if (Math.hypot(dx, dy) < Rules.MIN_DRAG) {
            cb.onInvalid(null);
            return;
        }
        cb.onShot(p, dx, dy);
    }

    private void clampDragFor(Piece p) {
        float dx = dragX - p.x;
        float dy = dragY - p.y;
        float len = (float) Math.hypot(dx, dy);
        if (len > Rules.MAX_DRAG) {
            dragX = p.x + dx / len * Rules.MAX_DRAG;
            dragY = p.y + dy / len * Rules.MAX_DRAG;
        }
    }

    private void updateCursor(MouseEvent e) {
        if (engine == null || engine.isOver()) {
            setCursor(Cursor.getDefaultCursor());
            return;
        }
        double[] b = toBoard(e.getX(), e.getY());
        Piece hit = engine.hitTest((float) b[0], (float) b[1]);
        boolean ok = hit != null && hit.side() == controlSide && engine.canAct(hit.side());
        setCursor(Cursor.getPredefinedCursor(ok ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    // ------------------------------------------------------------ 绘制

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        Tokens t = Tokens.active;
        double side = boardSide();
        double ox = originX();
        double oy = originY();
        double c = cell();
        long now = System.currentTimeMillis();

        // 底板
        double radius = c * 0.62;
        RoundRectangle2D plate = new RoundRectangle2D.Double(ox, oy, side, side, radius, radius);
        g.setColor(t.dark ? t.container : t.containerLow);
        g.fill(plate);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(t.dark ? Tokens.alpha(t.outlineVariant, 0.9) : Tokens.alpha(t.outlineVariant, 0.95));
        g.draw(new RoundRectangle2D.Double(ox + 0.7, oy + 0.7, side - 1.4, side - 1.4, radius, radius));

        // 格线
        g.setStroke(new BasicStroke(1f));
        g.setColor(Tokens.alpha(t.outlineVariant, t.dark ? 0.45 : 0.7));
        for (int i = 1; i < 8; i++) {
            double x = ox + c * i;
            double y = oy + c * i;
            g.draw(new Line2D.Double(x, oy + c * 0.35, x, oy + side - c * 0.35));
            g.draw(new Line2D.Double(ox + c * 0.35, y, ox + side - c * 0.35, y));
        }

        if (engine == null) {
            g.dispose();
            return;
        }

        // 坠落中的棋子
        for (FallFx f : engine.falls()) {
            double ft = (now - f.startTimeMs()) / (double) Rules.FALL_FX_MS;
            if (ft < 0 || ft > 1) {
                continue;
            }
            double bx = f.fromX() + f.vx() * ft * ft * 0.22;
            double by = f.fromY() + f.vy() * ft * ft * 0.22;
            double[] sp = toScreen((float) bx, (float) by);
            double r = c * Rules.RADIUS * (1 - ft * 0.55);
            double alpha = Math.max(0, 1 - ft * ft);
            paintPieceDisc(g, t, f.side(), f.type(), sp[0], sp[1], r, alpha);
        }

        // 存活棋子：先统一画影子，再画立体棋子
        for (Piece p : engine.pieces()) {
            if (!p.alive) {
                continue;
            }
            double[] sp = toScreen(p.x, p.y);
            double r = c * p.radius;
            g.setColor(new Color(0, 0, 0, t.dark ? 70 : 40));
            g.fill(new Ellipse2D.Double(sp[0] - r, sp[1] - r + r * 0.16, r * 2, r * 2));
        }
        for (Piece p : engine.pieces()) {
            if (!p.alive) {
                continue;
            }
            double[] sp = toScreen(p.x, p.y);
            paintPieceDisc(g, t, p.side(), p.type(), sp[0], sp[1], c * p.radius, 1.0);
        }

        // 破碎涟漪
        for (KillFx k : engine.killFx()) {
            double kt = (now - k.startTimeMs()) / (double) Rules.KILL_FX_MS;
            if (kt < 0 || kt > 1) {
                continue;
            }
            double[] sp = toScreen(k.x(), k.y());
            double r = c * (0.3 + kt * 0.95);
            Color base = t.pieceFace(colorSide(k.colorSide()));
            g.setColor(Tokens.alpha(base, (1 - kt) * 0.55));
            g.setStroke(new BasicStroke((float) (2.6 * (1 - kt * 0.5))));
            g.draw(new Ellipse2D.Double(sp[0] - r, sp[1] - r, r * 2, r * 2));
        }

        // 拖拽瞄准
        if (dragPiece != null) {
            paintAim(g, t, dragPiece, c, now);
        }
        g.dispose();
    }

    private void paintPieceDisc(Graphics2D g, Tokens t, Side side, PieceType type,
                                double cx, double cy, double r, double alpha) {
        Side cs = colorSide(side);
        Color face = Tokens.alpha(t.pieceFace(cs), alpha);
        Color rim = Tokens.alpha(t.pieceRim(cs), alpha);
        Color ink = Tokens.alpha(t.pieceInk(cs), alpha);
        g.setColor(rim);
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        double r2 = r * 0.86;
        g.setColor(face);
        g.fill(new Ellipse2D.Double(cx - r2, cy - r2, r2 * 2, r2 * 2));
        // 内圈高光
        g.setStroke(new BasicStroke((float) Math.max(1.0, r * 0.05)));
        g.setColor(Tokens.alpha(ink, alpha * 0.30));
        double r3 = r * 0.72;
        g.draw(new Ellipse2D.Double(cx - r3, cy - r3, r3 * 2, r3 * 2));

        if (type != null) {
            drawGlyph(g, type.glyph(), cx, cy, r, ink);
        }
    }

    private void drawGlyph(Graphics2D g, String glyph, double cx, double cy, double r, Color ink) {
        float px = (float) (r * 1.42);
        Font f = glyphFont(glyph, px);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(glyph);
        float bx = (float) (cx - w / 2.0);
        float by = (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0) - px * 0.02f;
        g.setColor(ink);
        g.drawString(glyph, bx, by);
    }

    private static Font glyphFont(String glyph, float px) {
        Font f = new Font("Segoe UI Symbol", Font.PLAIN, 1).deriveFont(px);
        if (f.canDisplay(glyph.charAt(0))) {
            return f;
        }
        return new Font(Font.SERIF, Font.BOLD, 1).deriveFont(px);
    }

    private void paintAim(Graphics2D g, Tokens t, Piece p, double c, long now) {
        double[] sp = toScreen(p.x, p.y);
        double[] tp = toScreen(dragX, dragY);
        double r = c * p.radius;

        // 选中环
        double selR = r * 1.28;
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(Tokens.alpha(t.primary, 0.9));
        g.draw(new Ellipse2D.Double(sp[0] - selR, sp[1] - selR, selR * 2, selR * 2));

        double dx = tp[0] - sp[0];
        double dy = tp[1] - sp[1];
        double len = Math.hypot(dx, dy);

        // 瞄准线（先浅色衬底再虚线）
        g.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Tokens.alpha(t.containerLowest, 0.75));
        g.draw(new Line2D.Double(sp[0], sp[1], tp[0], tp[1]));
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{(float) (c * 0.22), (float) (c * 0.18)}, 0f));
        g.setColor(Tokens.alpha(t.primary, 0.95));
        g.draw(new Line2D.Double(sp[0], sp[1], tp[0], tp[1]));

        // 箭头
        if (len > 1e-3) {
            double ang = Math.atan2(dy, dx);
            double a1 = ang + Math.PI * 0.80;
            double a2 = ang - Math.PI * 0.80;
            double head = c * 0.34;
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(tp[0], tp[1], tp[0] + Math.cos(a1) * head, tp[1] + Math.sin(a1) * head));
            g.draw(new Line2D.Double(tp[0], tp[1], tp[0] + Math.cos(a2) * head, tp[1] + Math.sin(a2) * head));
        }

        // 力度弧
        double power = Math.min(1.0, len / (c * Rules.MAX_DRAG));
        if (power > 0.02) {
            double pr = Math.max(c * 0.62, len * 0.7);
            g.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Tokens.alpha(t.outlineVariant, 0.75));
            g.draw(new java.awt.geom.Arc2D.Double(sp[0] - pr, sp[1] - pr, pr * 2, pr * 2, 0, 360, java.awt.geom.Arc2D.OPEN));
            g.setColor(t.tertiary);
            g.draw(new java.awt.geom.Arc2D.Double(sp[0] - pr, sp[1] - pr, pr * 2, pr * 2, 90, -power * 360, java.awt.geom.Arc2D.OPEN));
        }

        // 被拖起来的棋子轻微上浮（画在最后，盖住线头）
        g.setColor(new Color(0, 0, 0, 55));
        g.fill(new Ellipse2D.Double(sp[0] - r, sp[1] - r + r * 0.22, r * 2, r * 2));
        paintPieceDisc(g, t, p.side(), p.type(), sp[0], sp[1] - r * 0.06, r * 1.04, 1.0);
    }
}
