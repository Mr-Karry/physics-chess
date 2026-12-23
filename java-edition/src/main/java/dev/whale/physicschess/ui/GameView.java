package dev.whale.physicschess.ui;

import dev.whale.physicschess.AppFrame;
import dev.whale.physicschess.Match;
import dev.whale.physicschess.Prefs;
import dev.whale.physicschess.SoundFx;
import dev.whale.physicschess.core.GameEngine;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.Piece;
import dev.whale.physicschess.core.PieceType;
import dev.whale.physicschess.core.Rules;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;
import dev.whale.physicschess.net.LanEvent;
import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import org.glavo.m3fx.controls.M3Button;
import org.glavo.m3fx.controls.M3ButtonVariant;
import org.glavo.m3fx.controls.M3Dialog;
import org.glavo.m3fx.controls.M3DialogHandle;
import org.glavo.m3fx.controls.M3DialogPane;

import java.util.ArrayList;
import java.util.List;

/**
 * 对局页面：照着 Android 版 {@code GameScreen.kt} 的布局适配 JavaFX。
 *
 * <p>竖屏：计分卡（或双人信息条）在上、棋盘居中、回合条 / 已碎棋子 / 提示在下；
 * 横屏：棋盘在左，计分与回合在右。联网「谁出手谁权威」的逻辑与旧版一致。</p>
 */
public final class GameView extends StackPane {

    /** 棋盘最多左右各平移 3.5 格（占棋盘宽度的比例）。 */
    private static final double PAN_LIMIT = 0.4375;

    private final AppFrame app;
    private final Prefs prefs;
    private final Match match;
    private final GameEngine engine;
    private final BoardView board;
    private final AnimationTimer timer;
    private final Side controlSide;
    private final boolean humanMode;

    private final StackPane content = new StackPane();
    private final StackPane stampLayer = new StackPane();
    private final List<PanBar> panBars = new ArrayList<>();
    private final DoubleProperty pan = new SimpleDoubleProperty(0);

    // 每次重建布局时重新赋值
    private boolean layoutBuilt;
    private boolean landscape;
    private ScoreCard bottomCard;
    private ScoreCard topCard;
    private HumanBar humanTop;
    private HumanBar humanBottom;
    private PanBar farPanBar;
    private PanBar nearPanBar;
    private TurnBanner turnBanner;
    private HBox fallenStrip;
    private Label hintLabel;
    private String fallenKey;

    // 状态
    private M3DialogHandle dialog;
    private boolean disposed;
    private boolean timerStarted;
    private boolean running;
    private long lastNanos;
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
    private Side lastActive;
    private Timeline panAnim;
    /** 结算前的等待：平局 0.7 秒；分出胜负时是播放两遍欢呼（间隔 1.6 秒）的时间线。 */
    private Animation resultDelay;
    private double boardWidthPx;
    /** 上一帧看到的 shotStamp：变了说明有人出手（玩家 / AI / 联机对手），响 whoosh。 */
    private int lastShotStamp;
    /** 本局的终局音效（decide + 欢呼）是否已经响起。 */
    private boolean overSoundPlayed;

    public GameView(AppFrame app, Prefs prefs, Match match) {
        this.app = app;
        this.prefs = prefs;
        this.match = match;
        this.engine = new GameEngine(match.mode(), match.win(), match.difficulty(), match.seed(), match.bottomMovesFirst());
        this.humanMode = match.mode() == GameMode.VS_HUMAN;
        this.peerName = match.peerName() == null ? "" : match.peerName();
        this.controlSide = match.mode() == GameMode.LAN
                ? match.mySide()
                : (humanMode ? engine.activeSide() : Side.BOTTOM);
        this.lastActive = engine.activeSide();
        this.lastShotStamp = engine.shotStamp();

        setStyle("-fx-background-color: " + Tokens.web(Tokens.active.background) + ";");
        content.setPickOnBounds(true);
        stampLayer.setMouseTransparent(true);
        getChildren().addAll(content, stampLayer);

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
        // 同屏双人：轮到的玩家永远坐屏幕下方（轮到上方时把棋盘转 180°）。
        board.setFlipped(humanMode ? lastActive == Side.TOP : (match.isLan() && match.mySide() == Side.TOP));
        board.setSwapped(!match.bottomMovesFirst());
        board.widthProperty().addListener((o, a, b) -> boardWidthPx = b.doubleValue());
        pan.addListener((o, a, b) -> {
            board.setPanFraction(b.doubleValue());
            for (PanBar pb : panBars) {
                pb.redraw();
            }
        });

        widthProperty().addListener((o, a, b) -> checkOrientation());
        heightProperty().addListener((o, a, b) -> checkOrientation());

        this.timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (disposed || !running) {
                    return;
                }
                if (lastNanos == 0) {
                    lastNanos = now;
                    return;
                }
                double dt = Math.min(0.05, (now - lastNanos) / 1_000_000_000.0);
                lastNanos = now;
                tick(dt);
            }
        };
    }

    // ------------------------------------------------------------ 生命周期

    public void start() {
        if (disposed) {
            return;
        }
        rebuildIfNeeded();
        lastNanos = 0;
        running = true;
        if (!timerStarted) {
            timer.start();
            timerStarted = true;
        }
        updateHud();
        board.redraw();
    }

    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        running = false;
        timer.stop();
        timerStarted = false;
        if (panAnim != null) {
            panAnim.stop();
        }
        if (resultDelay != null) {
            resultDelay.stop();
        }
        M3DialogHandle h = dialog;
        dialog = null;
        if (h != null) {
            h.requestClose();
        }
        if (match.isLan() && !match.lan().isClosed()) {
            match.lan().close("已断开");
        }
    }

    // ------------------------------------------------------------ 布局

    private void checkOrientation() {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        boolean ls = getWidth() > getHeight();
        if (!layoutBuilt || ls != landscape) {
            rebuildIfNeeded();
        }
    }

    private void rebuildIfNeeded() {
        double w = getWidth();
        double h = getHeight();
        if (w <= 0 || h <= 0) {
            layoutBuilt = false;
            return;
        }
        boolean ls = w > h;
        layoutBuilt = true;
        landscape = ls;
        panBars.clear();
        bottomCard = null;
        topCard = null;
        humanTop = null;
        humanBottom = null;
        farPanBar = null;
        nearPanBar = null;
        turnBanner = null;
        fallenStrip = null;
        fallenKey = null;
        hintLabel = null;
        content.getChildren().clear();
        content.getChildren().add(ls ? buildLandscape() : buildPortrait());
        pan.set(pan.get());
        board.redraw();
        if (humanMode) {
            applyHumanTurn();
        }
        if (engine.isOver()) {
            updateHud();
        }
    }

    private Region buildPortrait() {
        Tokens t = Tokens.active;
        VBox col = new VBox(0);
        col.setAlignment(Pos.TOP_CENTER);
        col.setPadding(new Insets(0, 16, 0, 16));

        if (humanMode) {
            humanTop = new HumanBar(Side.TOP, false);
            col.getChildren().add(humanTop);
        } else {
            col.getChildren().add(buildScoreHeader(false));
        }

        Region topSpace = new Region();
        VBox.setVgrow(topSpace, Priority.ALWAYS);
        topSpace.setPrefHeight(humanMode ? 36 : 16);
        col.getChildren().add(topSpace);

        if (humanMode) {
            farPanBar = addPanBar(col, t.paint(Side.TOP));
            col.getChildren().add(space(8));
        }

        col.getChildren().add(new BoardSlot());

        col.getChildren().add(space(8));
        PanBar bottomPan = addPanBar(col, t.paint(Side.BOTTOM));
        if (humanMode) {
            nearPanBar = bottomPan;
        }

        Region midSpace = new Region();
        VBox.setVgrow(midSpace, Priority.ALWAYS);
        midSpace.setPrefHeight(humanMode ? 36 : 10);
        col.getChildren().add(midSpace);

        if (humanMode) {
            humanBottom = new HumanBar(Side.BOTTOM, true);
            col.getChildren().add(humanBottom);
        } else {
            turnBanner = new TurnBanner();
            col.getChildren().add(turnBanner);
        }

        col.getChildren().add(space(10));
        fallenStrip = new HBox(6);
        fallenStrip.setAlignment(Pos.CENTER);
        fallenStrip.setMinHeight(22);
        col.getChildren().add(fallenStrip);
        col.getChildren().add(space(8));
        hintLabel = newHintLabel();
        col.getChildren().add(hintLabel);

        if (!humanMode) {
            Region bottomSpace = new Region();
            VBox.setVgrow(bottomSpace, Priority.ALWAYS);
            bottomSpace.setPrefHeight(10);
            col.getChildren().add(bottomSpace);
        }
        col.getChildren().add(space(10));
        return col;
    }

    private Region buildLandscape() {
        Tokens t = Tokens.active;
        GridPane grid = new GridPane();
        grid.setPadding(new Insets(10, 16, 10, 16));
        grid.setHgap(18);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(52.4);
        c1.setHgrow(Priority.ALWAYS);
        c1.setHalignment(HPos.CENTER);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(47.6);
        c2.setHgrow(Priority.ALWAYS);
        c2.setHalignment(HPos.CENTER);
        grid.getColumnConstraints().addAll(c1, c2);

        VBox left = new VBox(8);
        left.setAlignment(Pos.CENTER);
        if (humanMode) {
            farPanBar = addPanBar(left, t.paint(Side.TOP));
        }
        BoardSlot slot = new BoardSlot();
        VBox.setVgrow(slot, Priority.ALWAYS);
        left.getChildren().add(slot);
        PanBar bottomPan = addPanBar(left, t.paint(Side.BOTTOM));
        if (humanMode) {
            nearPanBar = bottomPan;
        }
        grid.add(left, 0, 0);

        VBox right = new VBox(0);
        right.setAlignment(Pos.CENTER);
        right.setFillWidth(true);
        if (humanMode) {
            humanTop = new HumanBar(Side.TOP, false);
            humanBottom = new HumanBar(Side.BOTTOM, true);
            right.getChildren().addAll(humanTop, space(10), humanBottom);
        } else {
            right.getChildren().add(buildScoreHeader(true));
            right.getChildren().add(space(14));
            turnBanner = new TurnBanner();
            right.getChildren().add(turnBanner);
        }
        right.getChildren().add(space(10));
        fallenStrip = new HBox(6);
        fallenStrip.setAlignment(Pos.CENTER);
        fallenStrip.setMinHeight(22);
        right.getChildren().add(fallenStrip);
        right.getChildren().add(space(10));
        hintLabel = newHintLabel();
        right.getChildren().add(hintLabel);
        grid.add(right, 1, 0);
        return grid;
    }

    private PanBar addPanBar(VBox box, Tokens.PiecePaint paint) {
        PanBar pb = new PanBar(paint);
        panBars.add(pb);
        box.getChildren().add(pb);
        return pb;
    }

    private static Region space(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        r.setPrefHeight(h);
        r.setMaxHeight(h);
        return r;
    }

    private Region buildScoreHeader(boolean stacked) {
        bottomCard = new ScoreCard(Side.BOTTOM);
        topCard = new ScoreCard(Side.TOP);
        if (stacked) {
            VBox col = new VBox(10);
            col.setFillWidth(true);
            col.setAlignment(Pos.CENTER);
            M3Button pause = new M3Button(I18n.t("暂停"), M3ButtonVariant.TONAL);
            pause.setFont(Font.font(null, FontWeight.BOLD, 14));
            pause.setOnAction(e -> showPause());
            col.getChildren().addAll(bottomCard, topCard, pause);
            return col;
        }
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER);
        row.setPadding(new Insets(10, 0, 0, 0));
        HBox.setHgrow(bottomCard, Priority.ALWAYS);
        HBox.setHgrow(topCard, Priority.ALWAYS);
        M3Button pause = new M3Button("II", M3ButtonVariant.TONAL);
        pause.setFont(Font.font(null, FontWeight.BLACK, 15));
        pause.setMinHeight(48);
        pause.setPrefHeight(48);
        pause.setOnAction(e -> showPause());
        row.getChildren().addAll(bottomCard, topCard, pause);
        return row;
    }

    private Label newHintLabel() {
        Label l = Ui.plain(new Label());
        l.setFont(Font.font(null, FontWeight.NORMAL, 12.5));
        l.setTextFill(Tokens.active.onSurfaceVariant);
        l.setWrapText(true);
        l.setTextAlignment(TextAlignment.CENTER);
        l.setAlignment(Pos.CENTER);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    // ------------------------------------------------------------ 每帧

    private void tick(double dt) {
        engine.tick((float) dt, System.currentTimeMillis());

        if (match.mode() == GameMode.VS_ANDROID && !engine.isOver() && engine.activeSide() == Side.TOP) {
            aiThink += dt;
            if (aiThink >= Rules.AI_THINK_TIME && engine.isSettled()) {
                aiThink = 0f;
                engine.aiShoot();
            }
        } else {
            aiThink = 0f;
        }

        // 甩子音效：谁出手都响（玩家在 BoardView 松开、AI 在 aiShoot、联机对手的 RemoteShot
        // 都会递增 shotStamp，所以统一在这里按 stamp 的变化触发一次）。
        if (engine.shotStamp() != lastShotStamp) {
            lastShotStamp = engine.shotStamp();
            SoundFx.shot(engine.lastShotBy() == Side.TOP);
        }

        if (match.isLan() && myShotSeq > sentSeq && (engine.isSettled() || engine.isOver())) {
            match.lan().sendState(engine.exportState());
            sentSeq = myShotSeq;
        }

        long nowMs = System.currentTimeMillis();
        if (awaitingSync && nowMs > syncDeadline) {
            awaitingSync = false;
        }
        if (!engine.isOver() && hintMessage != null && nowMs > hintUntil) {
            hintMessage = null;
        }
        if (humanMode) {
            board.setControlSide(engine.activeSide());
        }
        if (lastActive != engine.activeSide()) {
            lastActive = engine.activeSide();
            resetPanSmooth();
            if (turnBanner != null) {
                turnBanner.pulse();
            }
            if (humanMode) {
                applyHumanTurn();
            }
        }

        board.redraw();
        updateHud();

        if (engine.isOver() && !shownResult) {
            shownResult = true;
            running = false;
            Platform.runLater(this::showResult);
        }
    }

    /**
     * 同屏双人：正在出手的一方永远在屏幕下方。轮到上方（TOP）时把棋盘转 180°，
     * 下方的信息条 / 横条换成出手方的配色，上方那条换给另一方。
     */
    private void applyHumanTurn() {
        Side active = engine.activeSide();
        board.setFlipped(active == Side.TOP);
        if (humanBottom != null) {
            humanBottom.setSide(active);
        }
        if (humanTop != null) {
            humanTop.setSide(active.other());
        }
        if (nearPanBar != null) {
            nearPanBar.setPaint(Tokens.active.paint(active));
        }
        if (farPanBar != null) {
            farPanBar.setPaint(Tokens.active.paint(active.other()));
        }
        updateHud();
    }

    private void updateHud() {
        if (bottomCard != null) {
            bottomCard.update();
        }
        if (topCard != null) {
            topCard.update();
        }
        if (humanTop != null) {
            humanTop.update();
        }
        if (humanBottom != null) {
            humanBottom.update();
        }
        if (turnBanner != null) {
            turnBanner.update();
        }
        updateFallen();
        updateHint();
    }

    private void updateHint() {
        if (hintLabel == null) {
            return;
        }
        Tokens t = Tokens.active;
        if (hintMessage != null) {
            hintLabel.setText(hintMessage);
            hintLabel.setTextFill(t.primary);
        } else {
            hintLabel.setText(I18n.t("拖动己方棋子瞄准，松手甩出 · 拖横条可左右挪棋盘"));
            hintLabel.setTextFill(t.onSurfaceVariant);
        }
    }

    private void updateFallen() {
        if (fallenStrip == null) {
            return;
        }
        List<Piece> pieces = engine.pieces();
        StringBuilder sb = new StringBuilder();
        int dead = 0;
        for (Piece p : pieces) {
            if (!p.alive) {
                dead++;
                sb.append(p.side().ordinal()).append(p.type().ordinal()).append(',');
            }
        }
        String key = sb.toString();
        if (key.equals(fallenKey)) {
            return;
        }
        fallenKey = key;
        fallenStrip.getChildren().clear();
        if (dead == 0) {
            return;
        }
        Tokens t = Tokens.active;
        fallenStrip.getChildren().add(Ui.label(I18n.t("已碎"), 11, FontWeight.NORMAL, t.onSurfaceVariant));
        int shown = 0;
        for (Piece p : pieces) {
            if (p.alive) {
                continue;
            }
            if (shown >= 12) {
                break;
            }
            shown++;
            fallenStrip.getChildren().add(fallenChip(p.side(), p.type()));
        }
        if (dead > 12) {
            fallenStrip.getChildren().add(Ui.label("+" + (dead - 12), 11, FontWeight.NORMAL, t.onSurfaceVariant));
        }
    }

    private Region fallenChip(Side side, PieceType type) {
        Tokens.PiecePaint p = Tokens.active.paint(side);
        StackPane box = new StackPane();
        box.setMinSize(22, 22);
        box.setPrefSize(22, 22);
        box.setMaxSize(22, 22);
        Circle c = new Circle(11);
        c.setFill(p.face());
        Label l = Ui.plain(new Label(type.glyph()));
        l.setTextFill(p.ink());
        l.setFont(Font.font(null, FontWeight.BLACK, 12));
        box.getChildren().addAll(c, l);
        return box;
    }

    // ------------------------------------------------------------ 输入回调

    private void handleShot(Piece piece, float dx, float dy) {
        if (disposed) {
            return;
        }
        boolean okShot = engine.shoot(piece, dx, dy);
        if (Boolean.getBoolean("pc.trace")) System.err.println("[trace] handleShot " + piece.type() + " dx=" + dx + " dy=" + dy + " ok=" + okShot);
        if (!okShot) {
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
        hintUntil = System.currentTimeMillis() + 1600;
        updateHint();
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
        if (match.isLan() && awaitingSync) {
            return I18n.t("同步中…");
        }
        if (engine.activeSide() != controlSide && !humanMode) {
            return I18n.turnIsNow(engine.activeSide().label());
        }
        return I18n.t("按住自己的棋子拖动");
    }

    private String turnText() {
        if (engine.isOver()) {
            if (engine.isDraw()) {
                return I18n.t("同归于尽");
            }
            Side w = engine.winner();
            if (w == null) {
                return I18n.t("本局结束");
            }
            if (match.isLan()) {
                return w == match.mySide() ? I18n.t("你赢了") : I18n.t("对手获胜");
            }
            return I18n.sideWins(w.label());
        }
        if (match.isLan()) {
            if (awaitingSync) {
                return I18n.t("同步中…");
            }
            if (engine.activeSide() != match.mySide()) {
                return I18n.t("等对手出手…");
            }
            return I18n.t("轮到你出手");
        }
        if (match.mode() == GameMode.VS_ANDROID) {
            if (engine.activeSide() == Side.TOP) {
                return I18n.t("对手正在瞄准…");
            }
            return I18n.t("轮到你出手");
        }
        return I18n.turnOf(engine.activeSide().label());
    }

    private String nameFor(Side side) {
        if (match.mode() == GameMode.VS_ANDROID) {
            return side == Side.BOTTOM ? I18n.t("你") : "AI";
        }
        if (match.isLan()) {
            if (side == match.mySide()) {
                String n = match.myName();
                return n == null || n.isEmpty() ? I18n.t("你") : n;
            }
            String p = peerName;
            return p == null || p.isEmpty() ? I18n.t("对手") : p;
        }
        return side.label();
    }

    // ------------------------------------------------------------ 平移

    private void addPanDelta(double dx) {
        if (boardWidthPx <= 0) {
            return;
        }
        if (panAnim != null) {
            panAnim.stop();
        }
        setPan(pan.get() + dx / boardWidthPx);
    }

    private void setPan(double v) {
        pan.set(Math.max(-PAN_LIMIT, Math.min(PAN_LIMIT, v)));
    }

    private void resetPanSmooth() {
        if (pan.get() == 0) {
            return;
        }
        if (panAnim != null) {
            panAnim.stop();
        }
        panAnim = new Timeline(new KeyFrame(Duration.millis(320), new KeyValue(pan, 0.0,
                Interpolator.EASE_BOTH)));
        panAnim.play();
    }

    // ------------------------------------------------------------ 联机事件

    public void onLanEvent(LanEvent ev) {
        if (disposed) {
            return;
        }
        if (ev instanceof LanEvent.PeerJoined pj) {
            peerName = pj.name();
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
                awaitingSync = true;
                syncDeadline = System.currentTimeMillis() + 6000;
            }
        } else if (ev instanceof LanEvent.RemoteState st) {
            engine.applyState(st.state());
            awaitingSync = false;
            board.cancelDrag();
        } else if (ev instanceof LanEvent.RemoteResigned) {
            if (!engine.isOver()) {
                engine.forceEnd(match.mySide(), "对手认输了");
            }
        } else if (ev instanceof LanEvent.RemoteRematch) {
            hardReset();
        } else if (ev instanceof LanEvent.PeerLeft pl) {
            peerGone = pl.reason();
            if (!engine.isOver()) {
                engine.forceEnd(match.mySide(), pl.reason());
            }
        }
        if (engine.isOver() && !shownResult) {
            shownResult = true;
            running = false;
            showResult();
        }
        updateHud();
    }

    private void hardReset() {
        if (disposed) {
            return;
        }
        dialog = null;
        if (resultDelay != null) {
            resultDelay.stop();
        }
        if (engine.isOver() || shownResult) {
            engine.reset();
        } else {
            engine.reset();
        }
        myShotSeq = 0;
        sentSeq = 0;
        awaitingSync = false;
        shownResult = false;
        overSoundPlayed = false;
        hintMessage = null;
        peerGone = null;
        aiThink = 0f;
        lastShotStamp = engine.shotStamp();
        lastActive = engine.activeSide();
        board.cancelDrag();
        board.redraw();
        stampLayer.getChildren().clear();
        setPan(0);
        lastNanos = 0;
        running = true;
        updateHud();
    }

    // ------------------------------------------------------------ 暂停 / 结算

    private M3Dialog newDialog() {
        M3Dialog d = new M3Dialog();
        M3DialogPane pane = d.getDialogPane();
        pane.setContainerMinWidth(340);
        pane.setContainerMaxWidth(460);
        return d;
    }

    private void showPause() {
        if (disposed || dialog != null || engine.isOver()) {
            return;
        }
        running = false;
        board.cancelDrag();
        int out = 32 - engine.totalAlive(Side.BOTTOM) - engine.totalAlive(Side.TOP);
        String info = I18n.pauseInfo(engine.scoreP1(), engine.scoreP2(), engine.winCondition().label(), out);

        M3Button resume = new M3Button(I18n.t("继续"), M3ButtonVariant.FILLED);
        M3Button resign = match.isLan() ? new M3Button(I18n.t("认输"), M3ButtonVariant.OUTLINED) : null;
        M3Button exit = new M3Button(I18n.t("退出对局"), M3ButtonVariant.TEXT);
        if (resign != null) {
            resign.setContentColor(Tokens.active.error);
        }

        M3Dialog d = newDialog();
        M3DialogPane pane = d.getDialogPane();
        pane.setHeadline(I18n.t("暂停"));
        pane.setSupportingText(info);
        pane.getActions().add(resume);
        if (resign != null) {
            pane.getActions().add(resign);
        }
        pane.getActions().add(exit);
        d.setOnHidden(ev -> {
            if (dialog != null && dialog.getDialog() == d) {
                dialog = null;
            }
            if (disposed) {
                return;
            }
            M3Button a = ev.getAction();
            if (a == resign) {
                resignFromPause();
            } else if (a == exit) {
                exitToMenu();
            } else {
                resumeFromPause();
            }
        });
        dialog = app.showDialog(d);
    }

    private void closeDialog() {
        M3DialogHandle h = dialog;
        dialog = null;
        if (h != null) {
            h.requestClose();
        }
    }

    private void resumeLoop() {
        if (disposed || engine.isOver()) {
            return;
        }
        lastNanos = 0;
        running = true;
        if (!timerStarted) {
            timer.start();
            timerStarted = true;
        }
    }

    private void resumeFromPause() {
        if (disposed) {
            return;
        }
        dialog = null;
        if (engine.isOver()) {
            return;
        }
        resumeLoop();
        updateHud();
    }

    private void resignFromPause() {
        if (disposed) {
            return;
        }
        if (match.isLan()) {
            match.lan().sendResign();
        }
        if (!engine.isOver()) {
            engine.forceEnd(match.mySide().other(), "你认输了");
        }
        showResult();
    }

    private void exitToMenu() {
        if (match.isLan() && !match.lan().isClosed()) {
            match.lan().close("已断开");
        }
        app.showHome();
    }

    private void showResult() {
        if (disposed) {
            return;
        }
        running = false;
        shownResult = true;
        board.cancelDrag();
        showStamp();
        if (resultDelay != null) {
            resultDelay.stop();
        }
        boolean playEndSound = !overSoundPlayed;
        overSoundPlayed = true;
        if (playEndSound) {
            // 与 Android 版一致：先响「决出胜负」，再起欢呼（平局只欢呼一声）
            SoundFx.decide();
            SoundFx.cheer();
        }
        if (engine.isDraw()) {
            PauseTransition d = new PauseTransition(Duration.millis(700));
            d.setOnFinished(e -> {
                if (!disposed) {
                    showResultDialog();
                }
            });
            resultDelay = d;
        } else {
            // 分出胜负：欢呼两声（间隔 1.6 秒），放完再弹结算
            resultDelay = new Timeline(
                    new KeyFrame(Duration.millis(1600), e -> {
                        if (!disposed) {
                            SoundFx.cheer();
                        }
                    }),
                    new KeyFrame(Duration.millis(3200), e -> {
                        if (!disposed) {
                            showResultDialog();
                        }
                    }));
        }
        resultDelay.play();
    }

    private void showStamp() {
        stampLayer.getChildren().clear();
        if (engine.isDraw() || engine.winner() == null) {
            return;
        }
        Tokens t = Tokens.active;
        Side w = engine.winner();
        Tokens.PiecePaint p = t.paint(w);

        Circle disc = new Circle(84);
        disc.setFill(p.face());
        Node icon = Icons.icon("thumb_up", 96, p.ink());
        StackPane stamp = new StackPane(disc, icon);
        stamp.setMinSize(168, 168);
        stamp.setPrefSize(168, 168);
        stamp.setMaxSize(168, 168);
        stamp.setAlignment(Pos.CENTER);

        Side myBottom = match.isLan() ? match.mySide() : Side.BOTTOM;
        if (w != myBottom) {
            stamp.setRotate(180);
        }
        stamp.setScaleX(0.35);
        stamp.setScaleY(0.35);
        stamp.setOpacity(0.0);
        stampLayer.getChildren().add(stamp);

        ScaleTransition st = new ScaleTransition(Duration.millis(420), stamp);
        st.setToX(1.0);
        st.setToY(1.0);
        // JavaFX 的 SPLINE 只接受 [0,1] 内的控制点（CSS 的 cubic-bezier 才能越界）
        st.setInterpolator(Interpolator.SPLINE(0.2, 0.9, 0.3, 1.0));
        st.play();
        javafx.animation.FadeTransition ft = new javafx.animation.FadeTransition(Duration.millis(120), stamp);
        ft.setToValue(1.0);
        ft.play();
    }

    private void showResultDialog() {
        if (disposed || dialog != null) {
            return;
        }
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

        M3Button again = canReplay ? new M3Button(I18n.t("再来一局"), M3ButtonVariant.FILLED) : null;
        M3Button menu = new M3Button(I18n.t("返回菜单"), M3ButtonVariant.TEXT);

        M3Dialog d = newDialog();
        M3DialogPane pane = d.getDialogPane();
        pane.setHeadline(title);
        pane.setSupportingText(msg);
        if (again != null) {
            pane.getActions().add(again);
        }
        pane.getActions().add(menu);
        d.setDismissOnScrimClick(false);
        d.setOnHidden(ev -> {
            if (dialog != null && dialog.getDialog() == d) {
                dialog = null;
            }
            if (disposed) {
                return;
            }
            M3Button a = ev.getAction();
            if (a == again) {
                playAgain();
            } else if (a == menu) {
                exitToMenu();
            }
        });
        dialog = app.showDialog(d);
    }

    private void playAgain() {
        if (disposed) {
            return;
        }
        dialog = null;
        if (match.isLan()) {
            match.lan().sendRematch();
        }
        if (resultDelay != null) {
            resultDelay.stop();
        }
        engine.reset();
        myShotSeq = 0;
        sentSeq = 0;
        awaitingSync = false;
        shownResult = false;
        overSoundPlayed = false;
        hintMessage = null;
        peerGone = null;
        aiThink = 0f;
        lastShotStamp = engine.shotStamp();
        lastActive = engine.activeSide();
        board.cancelDrag();
        stampLayer.getChildren().clear();
        setPan(0);
        resumeLoop();
        updateHud();
        board.redraw();
    }

    // ============================================================ 内部组件

    /** 棋盘槽：把 {@link BoardView} 摆成居中的正方形（宽度上限 560）。 */
    private final class BoardSlot extends Region {
        BoardSlot() {
            getChildren().add(board);
            setMaxWidth(560);
            setMinHeight(120);
        }

        @Override
        protected double computePrefWidth(double height) {
            return 560;
        }

        @Override
        protected double computePrefHeight(double width) {
            double w = Double.isNaN(width) || width <= 0 ? 560 : Math.min(560, width);
            return Math.max(120, w);
        }

        @Override
        protected double computeMinWidth(double height) {
            return 0;
        }

        @Override
        protected double computeMinHeight(double width) {
            return 0;
        }

        @Override
        protected void layoutChildren() {
            double side = Math.max(0, Math.min(getWidth(), getHeight()));
            double x = (getWidth() - side) / 2.0;
            double y = (getHeight() - side) / 2.0;
            board.resizeRelocate(x, y, side, side);
        }
    }

    /** 棋盘下的横条：拖动它左右平移棋盘。 */
    private final class PanBar extends Region {
        private Tokens.PiecePaint paint;
        private final Canvas canvas = new Canvas();
        private double lastX;

        PanBar(Tokens.PiecePaint paint) {
            this.paint = paint;
            setMinHeight(34);
            setPrefHeight(34);
            setMaxHeight(34);
            setMaxWidth(Double.MAX_VALUE);
            Ui.rounded(this, Tokens.active.containerHigh, 17, null, 0);
            getChildren().add(canvas);
            setCursor(Cursor.H_RESIZE);
            setOnMousePressed(e -> {
                if (panAnim != null) {
                    panAnim.stop();
                }
                lastX = e.getX();
            });
            setOnMouseDragged(e -> {
                double dx = e.getX() - lastX;
                lastX = e.getX();
                addPanDelta(dx);
            });
        }

        void setPaint(Tokens.PiecePaint p) {
            paint = p;
            redraw();
        }

        @Override
        protected double computePrefWidth(double height) {
            return 240;
        }

        @Override
        protected double computeMinWidth(double height) {
            return 80;
        }

        @Override
        protected double computePrefHeight(double width) {
            return 34;
        }

        @Override
        protected void layoutChildren() {
            double w = getWidth();
            double h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            canvas.setWidth(w);
            canvas.setHeight(h);
            redraw();
        }

        void redraw() {
            double w = canvas.getWidth();
            double h = canvas.getHeight();
            if (w <= 1 || h <= 1) {
                return;
            }
            GraphicsContext g = canvas.getGraphicsContext2D();
            g.clearRect(0, 0, w, h);
            // 轨道
            g.setFill(Tokens.alpha(paint.rim(), 0.45));
            g.fillRoundRect(w * 0.09, h / 2.0 - 1, w * 0.82, 2, 2, 2);
            // 滑块
            double thumbW = 66;
            double thumbH = 26;
            double travel = Math.max(0, (w - thumbW) / 2.0);
            double frac = Math.max(-1, Math.min(1, pan.get() / PAN_LIMIT));
            double x = (w - thumbW) / 2.0 + travel * frac;
            double y = (h - thumbH) / 2.0;
            g.setFill(paint.face());
            g.fillRoundRect(x, y, thumbW, thumbH, 26, 26);
            g.setFill(paint.ink());
            g.setFont(Font.font(null, FontWeight.MEDIUM, 13));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.fillText("⇆", x + thumbW / 2.0, y + thumbH / 2.0 + 0.5);
        }
    }

    /** 计分卡：小圆点 + 名字 + 剩余子数 + 大号分数。 */
    private final class ScoreCard extends VBox {
        private final Side side;
        private final Label nameLabel;
        private final Label aliveLabel;
        private final Label scoreLabel;
        private final Circle dot;

        ScoreCard(Side side) {
            super(0);
            this.side = side;
            setPadding(new Insets(10, 14, 10, 14));
            setMinWidth(0);
            setMaxWidth(Double.MAX_VALUE);
            Tokens t = Tokens.active;
            dot = new Circle(6);
            nameLabel = Ui.label("", 13, FontWeight.MEDIUM, t.onSurface);
            aliveLabel = Ui.label("", 11, FontWeight.NORMAL, t.onSurfaceVariant);
            HBox head = new HBox(8);
            head.setAlignment(Pos.CENTER_LEFT);
            head.getChildren().addAll(dot, nameLabel, Ui.hspacer(), aliveLabel);
            scoreLabel = Ui.label("0", 34, FontWeight.BLACK, t.onSurface);
            getChildren().addAll(head, scoreLabel);
            update();
        }

        void update() {
            Tokens t = Tokens.active;
            boolean active = engine.activeSide() == side && !engine.isOver();
            Color fg = active ? t.onSideContainer(side) : t.onSurface;
            nameLabel.setText(nameFor(side));
            nameLabel.setTextFill(active ? fg : t.onSurfaceVariant);
            aliveLabel.setText(I18n.aliveLeft(engine.totalAlive(side)));
            aliveLabel.setTextFill(active ? Tokens.alpha(fg, 0.7) : t.onSurfaceVariant);
            scoreLabel.setText(String.valueOf(side == Side.BOTTOM ? engine.scoreP1() : engine.scoreP2()));
            scoreLabel.setTextFill(fg);
            dot.setFill(t.paint(side).face());
            Ui.bg(this, active ? t.sideContainer(side) : t.containerHigh, 16);
        }
    }

    /** 同屏双人一侧的信息条；{@link #side} 随回合换边（出手方永远在屏幕下方）。 */
    private final class HumanBar extends HBox {
        private Side side;
        private final Circle dot;
        private final Label nameLabel;
        private final Label scoreLabel;
        private final Label aliveLabel;
        private final Region pillGap;
        private final Label pill;
        private final M3Button pauseBtn;

        HumanBar(Side side, boolean withPause) {
            super(0);
            this.side = side;
            setAlignment(Pos.CENTER_LEFT);
            setPadding(new Insets(4, withPause ? 6 : 14, 4, 14));
            setMaxWidth(Double.MAX_VALUE);
            Tokens t = Tokens.active;
            dot = new Circle(7);
            nameLabel = Ui.label(side.label(), 13, FontWeight.MEDIUM, t.onSurfaceVariant);
            scoreLabel = Ui.label("0", 28, FontWeight.BLACK, t.onSurface);
            aliveLabel = Ui.label("", 11, FontWeight.NORMAL, t.onSurfaceVariant);
            pillGap = new Region();
            pillGap.setMinWidth(8);
            pillGap.setPrefWidth(8);
            pillGap.setMaxWidth(8);
            pill = Ui.plain(new Label(I18n.t("出手")));
            pill.setFont(Font.font(null, FontWeight.BLACK, 11));
            pill.setPadding(new Insets(4, 10, 4, 10));
            getChildren().addAll(dot, gap(10), nameLabel, gap(12), scoreLabel, Ui.hspacer(),
                    aliveLabel, pillGap, pill);
            if (withPause) {
                M3Button pause = new M3Button("II", M3ButtonVariant.TEXT);
                pause.setFont(Font.font(null, FontWeight.BLACK, 14));
                pause.setMinHeight(36);
                pause.setPrefHeight(36);
                pause.setOnAction(e -> showPause());
                pauseBtn = pause;
                getChildren().add(pauseBtn);
            } else {
                pauseBtn = null;
            }
            update();
        }

        private Region gap(double w) {
            Region r = new Region();
            r.setMinWidth(w);
            r.setPrefWidth(w);
            r.setMaxWidth(w);
            return r;
        }

        void setSide(Side s) {
            if (s == null || s == side) {
                return;
            }
            side = s;
            nameLabel.setText(s.label());
            update();
        }

        void update() {
            Tokens t = Tokens.active;
            boolean active = engine.activeSide() == side && !engine.isOver();
            Color c3 = active ? t.onSideContainer(side) : t.onSurfaceVariant;
            dot.setFill(t.paint(side).face());
            nameLabel.setTextFill(c3);
            scoreLabel.setText(String.valueOf(side == Side.BOTTOM ? engine.scoreP1() : engine.scoreP2()));
            scoreLabel.setTextFill(active ? c3 : t.onSurface);
            aliveLabel.setText(I18n.aliveLeft(engine.totalAlive(side)));
            aliveLabel.setTextFill(active ? Tokens.alpha(c3, 0.75) : t.onSurfaceVariant);
            Ui.bg(this, active ? t.sideContainer(side) : t.containerHigh, 16);
            pillGap.setVisible(active);
            pillGap.setManaged(active);
            pill.setVisible(active);
            pill.setManaged(active);
            if (active) {
                pill.setTextFill(t.paint(side).ink());
                Ui.bg(pill, t.paint(side).face(), 12);
            }
            if (pauseBtn != null) {
                pauseBtn.setContentColor(c3);
            }
        }
    }

    /** 回合提示条：当前行动方配色的圆角横幅。 */
    private final class TurnBanner extends Label {
        TurnBanner() {
            setFont(Font.font(null, FontWeight.NORMAL, 19));
            setPadding(new Insets(10, 22, 10, 22));
            update();
        }

        void update() {
            Tokens t = Tokens.active;
            boolean over = engine.isOver();
            Color bg;
            Color fg;
            if (over) {
                bg = t.errorContainer;
                fg = t.onErrorContainer;
            } else {
                Side a = engine.activeSide();
                bg = t.sideContainer(a);
                fg = t.onSideContainer(a);
            }
            setText(turnText());
            setTextFill(fg);
            Ui.bg(this, bg, 24);
        }

        void pulse() {
            javafx.animation.FadeTransition ft = new javafx.animation.FadeTransition(Duration.millis(90), this);
            ft.setFromValue(0.55);
            ft.setToValue(1.0);
            ft.play();
        }
    }
}
