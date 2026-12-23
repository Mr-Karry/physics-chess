package dev.whale.physicschess.ui;

import dev.whale.physicschess.AppFrame;
import dev.whale.physicschess.Match;
import dev.whale.physicschess.Prefs;
import dev.whale.physicschess.core.GameEngine;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.Piece;
import dev.whale.physicschess.core.Rules;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;
import dev.whale.physicschess.net.LanEvent;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * 对局页面：顶部两张计分卡 + 暂停、中间棋盘、底部状态提示；暂停与结算用 {@link Sheet} 弹出。
 * <p>逻辑与 Kotlin 桌面版一致：16ms 主循环推物理、AI 自动出手、联机「谁出手谁权威」。</p>
 */
public class GameView extends JPanel {

    private static final int CARD_H = 64;
    private static final int TOP = 14;

    private final AppFrame app;
    private final Prefs prefs;
    private final Match match;
    private final GameEngine engine;
    private final BoardView board;
    private final M3Button pauseBtn;
    private final Timer timer;
    private final Side controlSide;

    private Sheet sheet;
    private boolean disposed;
    private long lastNanos = System.nanoTime();
    private float aiThink;
    private boolean shownResult;
    private boolean awaitingSync;
    private long syncDeadline;
    private int myShotSeq;
    private int sentSeq;
    private String hintMessage;
    private long hintUntil;
    private String peerName;
    private String peerGone;

    // 布局
    private final int[][] cardRects = new int[2][4];
    private int hintY;
    private int hintH = 40;

    public GameView(AppFrame app, Prefs prefs, Match match) {
        this.app = app;
        this.prefs = prefs;
        this.match = match;
        this.engine = new GameEngine(match.mode(), match.win(), match.difficulty(), match.seed(), match.bottomMovesFirst());
        this.peerName = match.peerName() == null ? "" : match.peerName();
        this.controlSide = match.mode() == GameMode.LAN
                ? match.mySide()
                : (match.mode() == GameMode.VS_HUMAN ? engine.activeSide() : Side.BOTTOM);
        this.hintMessage = null;
        this.peerGone = null;
        setOpaque(true);
        setLayout(null);

        this.board = new BoardView(engine, new BoardView.Callback() {
            @Override
            public void onShot(Piece piece, float dx, float dy) {
                handleShot(piece, dx, dy);
            }

            @Override
            public void onInvalid(String reason) {
                handleInvalid(reason);
            }
        });
        board.setControlSide(controlSide);
        board.setFlipped(match.isLan() && match.mySide() == Side.TOP);
        board.setSwapped(!match.bottomMovesFirst());
        add(board);

        pauseBtn = new M3Button(I18n.t("暂停对局"), M3Button.Kind.OUTLINED);
        pauseBtn.addActionListener(e -> showPause());
        add(pauseBtn);

        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                board.requestFocusInWindow();
            }
        });
    }

    /** 进入页面后由 AppFrame 调用：开始主循环。 */
    public void start() {
        lastNanos = System.nanoTime();
        timer.start();
    }

    /** 离开页面：停表、关联机连接。 */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        timer.stop();
        if (match.isLan() && !match.lan().isClosed()) {
            match.lan().close("已断开");
        }
    }

    // ------------------------------------------------------------ 主循环

    private void tick() {
        if (disposed) {
            return;
        }
        long nowNanos = System.nanoTime();
        float dt = Math.max(0f, Math.min(0.05f, (nowNanos - lastNanos) / 1_000_000_000f));
        lastNanos = nowNanos;
        long nowMs = System.currentTimeMillis();
        engine.tick(dt, nowMs);

        // AI
        if (match.mode() == GameMode.VS_ANDROID && !engine.isOver() && engine.activeSide() == Side.TOP) {
            aiThink += dt;
            if (aiThink >= Rules.AI_THINK_TIME && engine.isSettled()) {
                aiThink = 0f;
                engine.aiShoot();
            }
        } else {
            aiThink = 0f;
        }

        // 联机：本地停稳后补一条权威局面
        if (match.isLan() && myShotSeq > sentSeq && engine.isSettled()) {
            match.lan().sendState(engine.exportState());
            sentSeq = myShotSeq;
        }

        if (awaitingSync && nowMs > syncDeadline) {
            awaitingSync = false;
        }

        if (!engine.isOver()) {
            if (hintMessage != null && nowMs > hintUntil) {
                hintMessage = null;
            }
        }
        if (match.mode() == GameMode.VS_HUMAN) {
            board.setControlSide(engine.activeSide());
        }
        repaint();

        if (engine.isOver() && !shownResult) {
            shownResult = true;
            timer.stop();
            SwingUtilities.invokeLater(this::showResult);
        }
    }

    // ------------------------------------------------------------ 输入回调

    private void handleShot(Piece piece, float dx, float dy) {
        if (disposed) {
            return;
        }
        boolean ok = engine.shoot(piece, dx, dy);
        if (!ok) {
            return;
        }
        hintMessage = null;
        if (match.isLan()) {
            match.lan().sendShot(piece.id(), dx, dy);
            myShotSeq++;
        }
    }

    private void handleInvalid(String reason) {
        if (disposed) {
            return;
        }
        hintMessage = invalidHint();
        hintUntil = System.currentTimeMillis() + 2200;
        repaint();
    }

    private Side myControlSide() {
        return match.mode() == GameMode.LAN ? match.mySide() : Side.BOTTOM;
    }

    private String turnText() {
        if (match.isLan() && awaitingSync) {
            return I18n.t("同步中…");
        }
        if (match.isLan() && engine.activeSide() != match.mySide()) {
            return I18n.t("等对手出手…");
        }
        if (match.isLan()) {
            return I18n.t("轮到你出手");
        }
        if (match.mode() == GameMode.VS_ANDROID) {
            return engine.activeSide() == Side.TOP ? I18n.t("对手正在瞄准…") : I18n.t("轮到你出手");
        }
        return I18n.turnOf(engine.activeSide().label());
    }

    private String invalidHint() {
        if (engine.isOver()) {
            return I18n.t("本局已经结束");
        }
        if (!engine.isSettled()) {
            return I18n.t("等棋子停稳再出手");
        }
        if (match.isLan() && engine.activeSide() != match.mySide()) {
            return I18n.t("等对手出手…");
        }
        if (engine.activeSide() != myControlSide()) {
            return I18n.turnIsNow(engine.activeSide().label());
        }
        return I18n.t("按住自己的棋子拖动");
    }

    // ------------------------------------------------------------ 联机事件（EDT）

    public void onLanEvent(LanEvent ev) {
        if (disposed) {
            return;
        }
        if (ev instanceof LanEvent.PeerJoined pj) {
            peerName = pj.name();
            repaint();
        } else if (ev instanceof LanEvent.RemoteShot rs) {
            Piece target = null;
            for (Piece p : engine.pieces()) {
                if (p.id() == rs.pieceId() && p.alive) {
                    target = p;
                    break;
                }
            }
            if (target != null) {
                engine.shoot(target, rs.dx(), rs.dy());
            }
            awaitingSync = true;
            syncDeadline = System.currentTimeMillis() + 6000;
        } else if (ev instanceof LanEvent.RemoteState st) {
            engine.applyState(st.state());
            awaitingSync = false;
            board.cancelDrag();
        } else if (ev instanceof LanEvent.RemoteResigned) {
            if (!engine.isOver()) {
                engine.forceEnd(match.mySide(), "对手认输了");
            }
        } else if (ev instanceof LanEvent.RemoteRematch) {
            engine.reset();
            myShotSeq = 0;
            sentSeq = 0;
            awaitingSync = false;
            shownResult = false;
            hintMessage = null;
            peerGone = null;
            board.cancelDrag();
            closeSheet();
            lastNanos = System.nanoTime();
            timer.restart();
        } else if (ev instanceof LanEvent.PeerLeft pl) {
            peerGone = pl.reason();
            if (!engine.isOver()) {
                engine.forceEnd(match.mySide(), pl.reason());
            }
        }
        repaint();
    }

    // ------------------------------------------------------------ 暂停 / 结算

    private void openSheet(Sheet s) {
        if (sheet != null) {
            remove(sheet);
        }
        sheet = s;
        add(s);
        s.setBounds(0, 0, getWidth(), getHeight());
        setComponentZOrder(s, 0);
        revalidate();
        s.open();
    }

    private void closeSheet() {
        if (sheet != null) {
            sheet.close();
            remove(sheet);
            sheet = null;
            revalidate();
            repaint();
        }
    }

    private void showPause() {
        if (disposed || (sheet != null && sheet.isOpen()) || engine.isOver()) {
            return;
        }
        timer.stop();
        board.cancelDrag();
        int out = 32 - engine.totalAlive(Side.BOTTOM) - engine.totalAlive(Side.TOP);
        String info = I18n.pauseInfo(engine.scoreP1(), engine.scoreP2(), engine.winCondition().label(), out);
        Sheet s = new Sheet().title(I18n.t("暂停")).body(info).onDismiss(this::resumeFromPause);
        s.action(I18n.t("继续"), M3Button.Kind.FILLED, this::resumeFromPause);
        if (match.isLan()) {
            s.action(I18n.t("认输"), M3Button.Kind.OUTLINED, this::resignFromPause);
        }
        s.action(I18n.t("退出对局"), M3Button.Kind.TEXT, this::exitToMenu);
        openSheet(s);
    }

    private void resumeFromPause() {
        if (disposed) {
            return;
        }
        closeSheet();
        if (engine.isOver()) {
            return;
        }
        lastNanos = System.nanoTime();
        timer.start();
        board.requestFocusInWindow();
    }

    private void resignFromPause() {
        if (disposed) {
            return;
        }
        closeSheet();
        if (match.isLan()) {
            match.lan().sendResign();
        }
        if (!engine.isOver()) {
            engine.forceEnd(match.mySide().other(), "你认输了");
        }
        showResult();
    }

    private void exitToMenu() {
        closeSheet();
        if (match.isLan() && !match.lan().isClosed()) {
            match.lan().close("已断开");
        }
        app.showHome();
    }

    private void showResult() {
        if (disposed) {
            return;
        }
        timer.stop();
        String title;
        if (engine.isDraw()) {
            title = I18n.t("同归于尽");
        } else if (match.isLan()) {
            title = engine.winner() == match.mySide() ? I18n.t("你赢了") : I18n.t("对手获胜");
        } else if (engine.winner() == Side.TOP && match.mode() == GameMode.VS_ANDROID) {
            title = I18n.t("AI 获胜");
        } else if (engine.winner() == Side.BOTTOM) {
            title = match.mode() == GameMode.VS_ANDROID ? I18n.t("你赢了") : I18n.t("下方获胜");
        } else {
            title = I18n.t("上方获胜");
        }
        String reason = engine.endNote() != null
                ? engine.endNote()
                : (engine.winCondition() == WinCondition.KILL_KING
                ? "擒王模式：王被撞出棋盘即落败"
                : "全歼模式：吃光对方所有棋子");
        String msg = I18n.scoreLine(engine.scoreP1(), engine.scoreP2()) + "\n" + I18n.t(reason);
        boolean canReplay = !(match.isLan() && peerGone != null);
        Sheet s = new Sheet().title(title).body(msg);
        if (canReplay) {
            s.action(I18n.t("再来一局"), M3Button.Kind.FILLED, this::playAgain);
        }
        s.action(I18n.t("返回菜单"), M3Button.Kind.OUTLINED, this::exitToMenu);
        openSheet(s);
    }

    private void playAgain() {
        if (disposed) {
            return;
        }
        closeSheet();
        if (match.isLan()) {
            match.lan().sendRematch();
        }
        engine.reset();
        myShotSeq = 0;
        sentSeq = 0;
        awaitingSync = false;
        shownResult = false;
        hintMessage = null;
        peerGone = null;
        aiThink = 0f;
        board.cancelDrag();
        lastNanos = System.nanoTime();
        timer.restart();
        repaint();
    }

    // ------------------------------------------------------------ 布局

    @Override
    public void doLayout() {
        int W = getWidth();
        int H = getHeight();
        int margin = 22;
        int gap = 10;

        Dimension pb = pauseBtn.getPreferredSize();
        int pw = Math.min(pb.width, 118);
        int ph = Math.min(pb.height, 44);
        int py = TOP + (CARD_H - ph) / 2;
        pauseBtn.setBounds(W - margin - pw, py, pw, ph);

        int cardsW = W - 2 * margin - pw - gap;
        int firstW = Math.max(120, (cardsW - gap) / 2);
        cardRects[0] = new int[]{margin, TOP, firstW, CARD_H};
        cardRects[1] = new int[]{margin + firstW + gap, TOP, cardsW - firstW, CARD_H};

        int areaTop = TOP + CARD_H + 8;
        int areaBottom = H - 10 - hintH;
        int avail = Math.max(140, areaBottom - areaTop);
        int size = Math.min(W - 28, avail);
        board.setBounds((W - size) / 2, areaTop + (avail - size) / 2, size, size);
        hintY = areaBottom;

        if (sheet != null) {
            sheet.setBounds(0, 0, W, H);
            sheet.doLayout();
        }
    }

    // ------------------------------------------------------------ 绘制

    private String nameOf(Side side) {
        if (match.isLan()) {
            if (side == match.mySide()) {
                return match.myName() == null ? "" : match.myName();
            }
            return peerName == null || peerName.isBlank() ? I18n.t("对手") : peerName;
        }
        if (match.mode() == GameMode.VS_ANDROID) {
            return side == Side.BOTTOM ? match.myName() : "AI";
        }
        return side.label();
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        g.setColor(t.background);
        g.fillRect(0, 0, getWidth(), getHeight());

        paintCard(g, t, cardRects[0], Side.BOTTOM);
        paintCard(g, t, cardRects[1], Side.TOP);

        // 底部提示
        boolean alert = hintMessage != null;
        String hint = alert ? hintMessage : turnText();
        g.setFont(Tokens.bold(15f));
        g.setColor(alert ? t.primary : t.onSurfaceVariant);
        FontMetrics fm = g.getFontMetrics();
        int tw = fm.stringWidth(hint);
        g.drawString(hint, (getWidth() - tw) / 2, hintY + (hintH + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }

    private void paintCard(Graphics2D g, Tokens t, int[] r, Side side) {
        boolean active = !engine.isOver() && engine.activeSide() == side;
        int x = r[0], y = r[1], w = r[2], h = r[3];
        g.setColor(active ? t.secondaryContainer : t.containerLow);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, 22, 22));
        if (!active) {
            g.setStroke(new BasicStroke(1f));
            g.setColor(Tokens.alpha(t.outlineVariant, 0.55));
            g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, w - 1, h - 1, 22, 22));
        }

        String name = nameOf(side);
        g.setFont(Tokens.bold(15f));
        g.setColor(active ? t.onSecondaryContainer : t.onSurface);
        g.drawString(name, x + 16, y + 27);

        int score = side == Side.BOTTOM ? engine.scoreP1() : engine.scoreP2();
        int alive = engine.totalAlive(side);
        g.setFont(Tokens.regular(12.5f));
        g.setColor(active ? t.onSecondaryContainer : t.onSurfaceVariant);
        g.drawString(I18n.t("分值") + " " + score + " · " + I18n.aliveLeft(alive), x + 16, y + 49);

        // 右侧的棋子色点（与棋盘上的颜色一致）
        Side shown = match.bottomMovesFirst() ? side : side.other();
        g.setColor(t.pieceFace(shown));
        g.fillOval(x + w - 46, y + (h - 28) / 2, 28, 28);
        g.setStroke(new BasicStroke(2f));
        g.setColor(t.pieceRim(shown));
        g.drawOval(x + w - 46, y + (h - 28) / 2, 28, 28);
    }
}
