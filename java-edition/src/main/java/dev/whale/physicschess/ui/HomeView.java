package dev.whale.physicschess.ui;

import dev.whale.physicschess.AppFrame;
import dev.whale.physicschess.Prefs;
import dev.whale.physicschess.core.Difficulty;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;
import dev.whale.physicschess.net.LanDiscovery.LanAdvertiser;
import dev.whale.physicschess.net.LanDiscovery.LanFinder;
import dev.whale.physicschess.net.LanDiscovery.LanRoom;
import dev.whale.physicschess.net.LanListener;
import dev.whale.physicschess.net.LanMeta;
import dev.whale.physicschess.net.LanSession;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.glavo.m3fx.controls.M3Button;
import org.glavo.m3fx.controls.M3ButtonSize;
import org.glavo.m3fx.controls.M3ButtonVariant;
import org.glavo.m3fx.controls.M3TextField;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 首页（JavaFX）——照 Android 的 HomeScreen 适配：窄列最大 560px 居中。
 * 标题 + 语言圆钮 + 棋子色环 / 三张模式卡（人机、双人、局域网）/ 分段选项 /
 * 局域网面板（UDP 自动发现 + IP 直连兜底，全部在同屏内完成）/ 底部固定的「开始对局」。
 */
public final class HomeView extends StackPane {

    private static final double MAX_WIDTH = 560;
    private static final int NICK_MAX = 10;

    private final AppFrame app;
    private final Prefs prefs;

    private final VBox options = new VBox();
    private final Label descLabel;
    private final List<Card> cards = new ArrayList<>();
    private final VBox bottom = new VBox();
    private final HBox header;
    private final VBox modeCards;
    private boolean laidOut;
    private boolean wideLayout;
    private LanPanel lanPanel;
    private boolean lanPanelBuilt;
    private boolean disposed;

    // ------------------------------------------------------------ 模式卡状态

    private static final class Card {
        GameMode mode;
        String title;
        String subtitle;
        String glyph;
        Side colour;
        HBox node;
        StackPane badge;
        Label titleLabel;
        Label subLabel;
        Circle trailing;
    }

    public HomeView(AppFrame app, Prefs prefs) {
        this.app = app;
        this.prefs = prefs;
        Tokens t = Tokens.active;
        setStyle("-fx-background-color: " + Tokens.web(t.background) + ";");

        // ---------- 页眉
        Label brand = Ui.label("弹棋", 45, FontWeight.BOLD, t.onSurface);
        Label brandEn = Ui.label("Physics Chess", 16, FontWeight.MEDIUM, t.onSurfaceVariant);
        VBox brandBox = new VBox(0, brand, brandEn);
        brandBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(brandBox, Priority.ALWAYS);

        M3Button langBtn = new M3Button(I18n.lang() == I18n.Lang.EN ? "EN" : "中", M3ButtonVariant.TONAL);
        langBtn.setSize(M3ButtonSize.SMALL);
        langBtn.setContainerHeight(38);
        langBtn.setContainerShape(19);
        langBtn.setHorizontalPadding(14);
        langBtn.setMinWidth(48);
        langBtn.setOnAction(e -> app.toggleLanguage());

        Circle haloOuter = new Circle(46, t.sideContainer(Side.BOTTOM));
        Circle haloInner = new Circle(31);
        haloInner.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(1, 1, 1, 0.55)), new Stop(1, t.sideContainer(Side.BOTTOM))));
        haloInner.setStroke(Tokens.alpha(t.sideAccent(Side.BOTTOM), 0.45));
        haloInner.setStrokeWidth(3);
        haloInner.setStrokeType(StrokeType.INSIDE);
        Label haloText = Ui.plain(new Label("♛"));
        haloText.setFont(Font.font(null, FontWeight.NORMAL, 30));
        haloText.setTextFill(t.onSideContainer(Side.BOTTOM));
        StackPane halo = new StackPane(haloOuter, haloInner, haloText);
        halo.setMinSize(94, 94);
        halo.setMaxSize(94, 94);

        header = new HBox(10, brandBox, langBtn, halo);
        header.setAlignment(Pos.CENTER_LEFT);

        // ---------- 通用说明（联机模式下收起）
        descLabel = Ui.wrap(Ui.label(I18n.t("按住自己的棋子朝目标方向拖，松手把它甩出去：撞开挡路的子，把对方的王挤出棋盘。\n棋子互相碰撞不会碎，整个滑出棋盘才算出局。"),
                13.5, FontWeight.NORMAL, t.onSurfaceVariant));
        descLabel.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(descLabel, new Insets(14, 0, 16, 0));

        // ---------- 三张模式卡
        modeCards = new VBox(10);
        Card ai = newCard(GameMode.VS_ANDROID, "人机对战", "AI 会挑最强的子去撞你的王", "♚", Side.BOTTOM);
        Card human = newCard(GameMode.VS_HUMAN, "双人对战", "同一台电脑轮流甩子", "♞", Side.TOP);
        Card lan = newCard(GameMode.LAN, "局域网对战", "同一 Wi-Fi，两台设备各执一方", "♜", Side.BOTTOM);
        for (Card c : List.of(ai, human, lan)) {
            cards.add(c);
            modeCards.getChildren().add(c.node);
        }

        options.setFillWidth(true);

        bottom.setAlignment(Pos.CENTER);
        bottom.setFillWidth(true);

        refreshSelection();
        rebuildOptions();
        rebuildBottom();

        widthProperty().addListener((o, a, b) -> checkOrientation());
        heightProperty().addListener((o, a, b) -> checkOrientation());

        if (prefs.mode == GameMode.LAN) {
            enterLan();
        }
    }

    // ------------------------------------------------------------ 横屏 / 竖屏布局

    private void checkOrientation() {
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        boolean wide = getWidth() > getHeight();
        if (!laidOut || wide != wideLayout) {
            rebuildLayout(wide);
        }
    }

    /**
     * 竖屏沿用 Android 的窄列（最大 560 居中，可滚动）；
     * 横屏（桌面默认窗口）改成左右两栏：左列标题+模式卡，右列选项+「开始对局」，一屏放得下。
     */
    private void rebuildLayout(boolean wide) {
        laidOut = true;
        wideLayout = wide;
        getChildren().clear();
        if (wide) {
            VBox left = new VBox();
            left.setFillWidth(true);
            left.setMinWidth(0);
            left.setPrefWidth(430);
            left.setMaxWidth(430);
            left.getChildren().addAll(header, descLabel, modeCards);

            VBox right = new VBox();
            right.setFillWidth(true);
            right.setMinWidth(0);
            right.setPrefWidth(430);
            right.setMaxWidth(430);
            right.setPadding(new Insets(18, 20, 14, 20));
            Ui.rounded(right, Tokens.active.containerLow, 28, Tokens.alpha(Tokens.active.outlineVariant, 0.8), 1);
            VBox.setMargin(options, new Insets(0, 0, 0, 0));
            bottom.setPadding(new Insets(6, 0, 0, 0));
            Region spacer = new Region();
            VBox.setVgrow(spacer, Priority.ALWAYS);
            right.getChildren().addAll(options, spacer, bottom);

            HBox cols = new HBox(36, left, right);
            cols.setAlignment(Pos.CENTER);
            cols.setPadding(new Insets(22, 28, 20, 28));
            cols.setMaxWidth(980);
            HBox.setHgrow(left, Priority.ALWAYS);
            HBox.setHgrow(right, Priority.ALWAYS);

            StackPane holder = new StackPane(cols);
            getChildren().add(transparentScroll(holder));
        } else {
            VBox body = new VBox();
            body.setPadding(new Insets(20, 20, 8, 20));
            body.setFillWidth(true);
            VBox.setMargin(options, new Insets(16, 0, 0, 0));
            bottom.setPadding(new Insets(6, 20, 12, 20));
            body.getChildren().addAll(header, descLabel, modeCards, options);

            ScrollPane scroll = transparentScroll(body);
            VBox.setVgrow(scroll, Priority.ALWAYS);
            scroll.setMinHeight(120);

            VBox column = new VBox(scroll, bottom);
            column.setMaxWidth(MAX_WIDTH);
            column.setPrefWidth(MAX_WIDTH);
            column.setFillWidth(true);
            getChildren().add(column);
        }
    }

    private static ScrollPane transparentScroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPannable(false);
        scroll.setFocusTraversable(false);
        String css = ".home-scroll, .home-scroll > .viewport, .home-scroll > .corner { -fx-background-color: transparent; }"
                + ".home-scroll { -fx-background: transparent; -fx-padding: 0; -fx-border-color: transparent; }";
        scroll.getStylesheets().add("data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8)));
        scroll.getStyleClass().add("home-scroll");
        return scroll;
    }

    // ------------------------------------------------------------ 公共生命周期

    /** 离开首页（进对局 / 换语言重建）时收尾：停 UDP 监听，取消等待中的连接。 */
    public void dispose() {
        disposed = true;
        if (lanPanel != null) {
            lanPanel.dispose();
        }
    }

    // ------------------------------------------------------------ 模式卡

    private Card newCard(GameMode mode, String titleZh, String subZh, String glyph, Side accentSide) {
        Tokens t = Tokens.active;
        Card c = new Card();
        c.mode = mode;
        c.title = titleZh;
        c.subtitle = subZh;
        c.glyph = glyph;
        c.colour = accentSide;

        Label title = Ui.label(I18n.t(titleZh), 19, FontWeight.BOLD, t.onSurface);
        Label sub = Ui.label(I18n.t(subZh), 12.5, FontWeight.NORMAL, t.onSurfaceVariant);
        c.titleLabel = title;
        c.subLabel = sub;
        VBox texts = new VBox(1, title, sub);
        texts.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texts, Priority.ALWAYS);

        c.badge = badge(glyph, t.sideAccent(accentSide), t.onSideContainer(accentSide), 44);
        c.trailing = new Circle(5, t.sideAccent(accentSide));

        HBox box = new HBox(16, c.badge, texts, c.trailing);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(15, 18, 15, 18));
        box.setMinHeight(78);
        box.setCursor(Cursor.HAND);
        box.setOnMouseClicked(e -> selectMode(mode));
        c.node = box;
        return c;
    }

    private static StackPane badge(String glyph, Color accent, Color onColor, double size) {
        Circle circle = new Circle(size / 2);
        circle.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(1, 1, 1, 0.42)), new Stop(1, accent)));
        Label l = Ui.plain(new Label(glyph));
        l.setFont(Font.font(null, FontWeight.NORMAL, size * 0.5));
        l.setTextFill(onColor);
        StackPane sp = new StackPane(circle, l);
        sp.setMinSize(size, size);
        sp.setPrefSize(size, size);
        sp.setMaxSize(size, size);
        return sp;
    }

    private void selectMode(GameMode mode) {
        if (prefs.mode == mode) {
            return;
        }
        if (prefs.mode == GameMode.LAN) {
            leaveLan();
        }
        prefs.mode = mode;
        app.savePrefs();
        refreshSelection();
        rebuildOptions();
        rebuildBottom();
        if (mode == GameMode.LAN) {
            enterLan();
        }
    }

    private void refreshSelection() {
        Tokens t = Tokens.active;
        for (Card c : cards) {
            boolean selected = c.mode == prefs.mode;
            Color accent = t.sideAccent(c.colour);
            Color container = t.sideContainer(c.colour);
            Color onColor = t.onSideContainer(c.colour);
            Ui.rounded(c.node, selected ? container : t.containerHigh, 22, null, 0);
            c.titleLabel.setTextFill(selected ? onColor : t.onSurface);
            c.subLabel.setTextFill(selected ? Tokens.alpha(onColor, 0.75) : t.onSurfaceVariant);
            c.trailing.setVisible(selected);
            c.trailing.setManaged(selected);
            // 选中的卡片给一点「抬起来」的观感
            c.node.setEffect(selected ? new javafx.scene.effect.DropShadow(12, 0, 4, Tokens.alpha(Color.BLACK, 0.18)) : null);
            c.badge.setOpacity(selected ? 1 : 0.86);
        }
        boolean lan = prefs.mode == GameMode.LAN;
        descLabel.setVisible(!lan);
        descLabel.setManaged(!lan);
        VBox.setMargin(descLabel, new Insets(lan ? 8 : 14, 0, lan ? 0 : 16, 0));
    }

    // ------------------------------------------------------------ 动态选项区

    private void rebuildOptions() {
        options.getChildren().clear();
        Tokens t = Tokens.active;
        if (prefs.mode == GameMode.VS_ANDROID) {
            options.getChildren().add(sectionLabel("AI 强度"));
            options.getChildren().add(segmented(Difficulty.values(), d -> I18n.t(d.label()),
                    () -> prefs.difficulty, v -> prefs.difficulty = v));
        }
        if (prefs.mode == GameMode.LAN) {
            if (lanPanel == null) {
                lanPanel = new LanPanel();
            }
            VBox.setMargin(lanPanel.node, new Insets(0, 0, 0, 0));
            options.getChildren().add(lanPanel.node);
        }
        options.getChildren().add(sectionLabel("胜利条件"));
        options.getChildren().add(segmented(WinCondition.values(), w -> I18n.t(w.label()),
                () -> prefs.win, v -> prefs.win = v));
        options.getChildren().add(sectionLabel("棋子颜色 · 决定先后手"));
        options.getChildren().add(colourRow());
    }

    private Label sectionLabel(String key) {
        Label l = Ui.label(I18n.t(key), 13, FontWeight.BOLD, Tokens.active.onSurfaceVariant);
        l.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(l, new Insets(14, 0, 6, 0));
        return l;
    }

    private <T> HBox segmented(T[] values, Function<T, String> labelOf, Supplier<T> getter, Consumer<T> setter) {
        HBox row = new HBox(8);
        List<M3Button> btns = new ArrayList<>();
        for (T v : values) {
            M3Button b = new M3Button(labelOf.apply(v), M3ButtonVariant.OUTLINED);
            b.setMaxWidth(Double.MAX_VALUE);
            b.setMinWidth(72);
            b.setPrefHeight(42);
            b.setMinHeight(42);
            b.setContainerHeight(42);
            b.setHorizontalPadding(10);
            HBox.setHgrow(b, Priority.ALWAYS);
            b.setOnAction(e -> {
                setter.accept(v);
                app.savePrefs();
                syncSegmented(btns, values, getter);
            });
            btns.add(b);
            row.getChildren().add(b);
        }
        syncSegmented(btns, values, getter);
        return row;
    }

    private <T> void syncSegmented(List<M3Button> btns, T[] values, Supplier<T> getter) {
        T cur = getter.get();
        for (int i = 0; i < values.length && i < btns.size(); i++) {
            btns.get(i).setVariant(values[i] == cur ? M3ButtonVariant.TONAL : M3ButtonVariant.OUTLINED);
        }
    }

    /** 「选颜色 = 选先后手」的两张色卡（照 Android ColorChoiceCard）。 */
    private HBox colourRow() {
        HBox row = new HBox(12);
        row.getChildren().add(colourCard("我方先出", Side.BOTTOM, true));
        row.getChildren().add(colourCard("对方先出", Side.TOP, false));
        return row;
    }

    private Node colourCard(String titleKey, Side side, boolean first) {
        Tokens t = Tokens.active;
        if (prefs.mode == GameMode.VS_HUMAN) {
            titleKey = first ? "下方先出" : "上方先出";
        }
        boolean selected = (prefs.bottomMovesFirst == first);
        Tokens.PiecePaint paint = t.paint(side);
        Circle disc = new Circle(14, paint.face());
        disc.setStroke(paint.rim());
        disc.setStrokeWidth(2);
        disc.setStrokeType(StrokeType.INSIDE);
        Label tick = Ui.plain(new Label(selected ? "✓" : ""));
        tick.setFont(Font.font(null, FontWeight.BOLD, 12));
        tick.setTextFill(paint.ink());
        StackPane discBox = new StackPane(disc, tick);
        discBox.setMinSize(28, 28);
        discBox.setMaxSize(28, 28);

        Label title = Ui.label(I18n.t(titleKey), 14, FontWeight.BOLD,
                selected ? t.onSecondaryContainer : t.onSurfaceVariant);
        Label sub = Ui.label(I18n.t("执此色"), 11.5, FontWeight.NORMAL,
                selected ? t.onSecondaryContainer : t.onSurfaceVariant);
        VBox texts = new VBox(0, title, sub);
        texts.setAlignment(Pos.CENTER_LEFT);
        HBox box = new HBox(10, discBox, texts);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(10, 14, 10, 14));
        box.setMinHeight(62);
        box.setCursor(Cursor.HAND);
        Ui.rounded(box, selected ? t.secondaryContainer : t.containerHigh, 22, null, 0);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setOnMouseClicked(e -> {
            prefs.bottomMovesFirst = first;
            app.savePrefs();
            rebuildOptions();
        });
        return box;
    }

    // ------------------------------------------------------------ 固定底栏

    private void rebuildBottom() {
        bottom.getChildren().clear();
        Tokens t = Tokens.active;
        if (prefs.mode == GameMode.LAN) {
            Label hint = Ui.wrap(Ui.label(I18n.t("自动开局 · 房主执下方，客人执上方"), 11.5, FontWeight.NORMAL, t.onSurfaceVariant));
            hint.setMaxWidth(Double.MAX_VALUE);
            hint.setAlignment(Pos.CENTER);
            bottom.getChildren().add(hint);
        } else {
            M3Button start = new M3Button(I18n.t("开始对局"), M3ButtonVariant.FILLED);
            start.setMaxWidth(Double.MAX_VALUE);
            start.setPrefHeight(56);
            start.setMinHeight(56);
            start.setContainerHeight(56);
            start.setContainerShape(28);
            start.setFont(Font.font(null, FontWeight.BOLD, 19));
            start.setOnAction(e -> app.startNewMatch());
            bottom.getChildren().add(start);
        }
        Label foot = Ui.label(I18n.t("配色随主题变化 · Material 3 Expressive"), 11, FontWeight.NORMAL, t.onSurfaceVariant);
        foot.setAlignment(Pos.CENTER);
        foot.setMaxWidth(Double.MAX_VALUE);
        VBox.setMargin(foot, new Insets(8, 0, 0, 0));
        bottom.getChildren().add(foot);
    }

    // ------------------------------------------------------------ 局域网（进入 / 离开）

    private void enterLan() {
        if (lanPanel != null) {
            lanPanel.enter();
        }
    }

    private void leaveLan() {
        if (lanPanel != null) {
            lanPanel.leave();
        }
    }

    /**
     * 首页内嵌的局域网面板：自动发现（UDP 广播）+ 以 IP 直连兜底。
     * 进入局域网模式时开始搜索；离开时停掉搜索与等待。
     */
    private final class LanPanel {

        private final VBox node = new VBox();
        private final String localIp = LanSession.localIpv4();
        private LanFinder finder;
        private final AtomicBoolean hostCancel = new AtomicBoolean(false);

        private final M3TextField nickField;
        private final M3Button hostBtn;
        private final M3Button cancelWait;
        private final Label countLabel;
        private final VBox roomsBox;
        private final M3Button refreshBtn;
        private final M3Button ipToggle;
        private final M3TextField ipField;
        private final M3Button joinBtn;
        private final M3Button cancelConnect;
        private final Label statusLabel;
        private VBox ipArea;

        private volatile boolean hosting;
        private volatile boolean connecting;
        private boolean showIp;
        private String status = "";
        private boolean statusError;
        private List<LanRoom> rooms = List.of();
        private LanAdvertiser advertiser;
        private String myRoomCode;

        LanPanel() {
            Tokens t = Tokens.active;
            node.setPadding(new Insets(14, 14, 14, 14));
            node.setSpacing(4);
            Ui.rounded(node, t.containerHigh, 22, null, 0);

            Label title = Ui.label(I18n.t("同一 Wi-Fi 下联机"), 16, FontWeight.BOLD, t.onSurface);
            Label desc = Ui.wrap(Ui.label(I18n.t("房主点「创建房间」，对面在下面的列表里点一下就能加入；找不到再展开「以 IP 直连」。"),
                    12, FontWeight.NORMAL, t.onSurfaceVariant));
            desc.setMaxWidth(Double.MAX_VALUE);
            Label ipLine = Ui.label(I18n.localIpText(localIp), 14, FontWeight.BOLD, t.sideAccent(Side.BOTTOM));
            ipLine.setMaxWidth(Double.MAX_VALUE);

            nickField = new M3TextField(I18n.t("留空就是「房主 / 客人」"));
            nickField.setText(prefs.nickname == null ? "" : prefs.nickname);
            nickField.setTextFormatter(new TextFormatter<String>(change -> change.getControlNewText().length() <= NICK_MAX ? change : null));
            nickField.textProperty().addListener((obs, old, val) -> {
                prefs.nickname = val == null ? "" : val.trim();
                app.savePrefs();
            });
            nickField.setMaxWidth(Double.MAX_VALUE);

            hostBtn = new M3Button(I18n.t("创建房间"), M3ButtonVariant.TONAL);
            hostBtn.setMaxWidth(Double.MAX_VALUE);
            hostBtn.setPrefHeight(46);
            hostBtn.setContainerHeight(46);
            hostBtn.setContainerShape(23);
            hostBtn.setOnAction(e -> startHosting());

            cancelWait = new M3Button(I18n.t("取消等待"), M3ButtonVariant.TEXT);
            cancelWait.setMaxWidth(Double.MAX_VALUE);
            cancelWait.setOnAction(e -> cancelHostOnly());
            cancelWait.setVisible(false);
            cancelWait.setManaged(false);

            // ---- 自动发现
            Label discTitle = Ui.label(I18n.t("自动发现"), 13, FontWeight.BOLD, t.onSurfaceVariant);
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            countLabel = Ui.label("", 11.5, FontWeight.NORMAL, t.onSurfaceVariant);
            refreshBtn = new M3Button(I18n.t("刷新"), M3ButtonVariant.TEXT);
            refreshBtn.setSize(M3ButtonSize.SMALL);
            refreshBtn.setHorizontalPadding(8);
            refreshBtn.setOnAction(e -> finder.poke());
            HBox discRow = new HBox(8, discTitle, sp, countLabel, refreshBtn);
            discRow.setAlignment(Pos.CENTER_LEFT);
            discRow.setPadding(new Insets(10, 0, 2, 0));

            roomsBox = new VBox(6);
            roomsBox.setFillWidth(true);

            // ---- IP 直连
            ipToggle = new M3Button(I18n.t("以 IP 直连"), M3ButtonVariant.TEXT);
            ipToggle.setMaxWidth(Double.MAX_VALUE);
            ipToggle.setOnAction(e -> {
                showIp = !showIp;
                ipToggle.setText(I18n.t(showIp ? "隐藏 IP 输入" : "以 IP 直连"));
                ipArea.setVisible(showIp);
                ipArea.setManaged(showIp);
            });

            ipField = new M3TextField(I18n.t("房主地址，例如 192.168.1.12"));
            ipField.setMaxWidth(Double.MAX_VALUE);
            ipField.textProperty().addListener((o, a, b) -> syncUi());
            joinBtn = new M3Button(I18n.t("加入房间"), M3ButtonVariant.FILLED);
            joinBtn.setMaxWidth(Double.MAX_VALUE);
            joinBtn.setPrefHeight(46);
            joinBtn.setContainerHeight(46);
            joinBtn.setContainerShape(23);
            joinBtn.setOnAction(e -> joinByIp(ipField.getText() == null ? "" : ipField.getText().trim()));

            cancelConnect = new M3Button(I18n.t("取消连接"), M3ButtonVariant.TEXT);
            cancelConnect.setMaxWidth(Double.MAX_VALUE);
            cancelConnect.setOnAction(e -> cancelConnectOnly());
            cancelConnect.setVisible(false);
            cancelConnect.setManaged(false);

            ipArea = new VBox(6, ipField, joinBtn, cancelConnect);
            ipArea.setVisible(false);
            ipArea.setManaged(false);

            statusLabel = Ui.wrap(Ui.label("", 12, FontWeight.NORMAL, t.onSurfaceVariant));
            statusLabel.setMaxWidth(Double.MAX_VALUE);
            statusLabel.setVisible(false);
            statusLabel.setManaged(false);

            VBox.setMargin(nickField, new Insets(8, 0, 0, 0));
            VBox.setMargin(hostBtn, new Insets(6, 0, 0, 0));
            VBox.setMargin(ipToggle, new Insets(8, 0, 0, 0));
            VBox.setMargin(statusLabel, new Insets(8, 0, 0, 0));

            node.getChildren().addAll(title, desc, ipLine, nickField, hostBtn, cancelWait,
                    discRow, roomsBox, ipToggle, ipArea, statusLabel);

            finder = new LanFinder(list -> Platform.runLater(() -> updateRooms(list)));
            updateRooms(List.of());
            syncUi();
            lanPanelBuilt = true;
        }

        // ---- 进入 / 离开

        void enter() {
            if (!finder.isRunning()) {
                finder.start();
            }
            syncUi();
        }

        void leave() {
            finder.stop();
            cancelHostOnly();
            if (connecting) {
                connecting = false;
                syncUi();
            }
        }

        void dispose() {
            finder.stop();
            cancelHostOnly();
            connecting = false;
        }

        // ---- 列表

        private void updateRooms(List<LanRoom> list) {
            if (disposed) {
                return;
            }
            List<LanRoom> visible = new ArrayList<>();
            for (LanRoom r : list) {
                if (myRoomCode != null && r.id().equals(myRoomCode)) {
                    continue; // 自己开的房间不显示
                }
                visible.add(r);
            }
            rooms = visible;
            rebuildRooms();
            syncUi();
        }

        private void rebuildRooms() {
            if (roomsBox == null) {
                return;
            }
            Tokens t = Tokens.active;
            boolean busy = hosting || connecting;
            roomsBox.getChildren().clear();
            if (rooms.isEmpty()) {
                roomsBox.getChildren().add(Ui.label(I18n.t(busy ? "正在搜索…" : "没有发现在线房间"), 12, FontWeight.NORMAL, t.onSurfaceVariant));
                Label hint = Ui.wrap(Ui.label(I18n.t("两台设备都要在同一个局域网，且允许访问网络。"), 11.5, FontWeight.NORMAL,
                        Tokens.alpha(t.onSurfaceVariant, 0.75)));
                hint.setMaxWidth(Double.MAX_VALUE);
                roomsBox.getChildren().add(hint);
            } else {
                for (LanRoom room : rooms) {
                    roomsBox.getChildren().add(roomRow(room));
                }
                roomsBox.getChildren().add(Ui.label(I18n.t("点一下直接加入"), 11.5, FontWeight.NORMAL,
                        Tokens.alpha(t.onSurfaceVariant, 0.75)));
            }
            countLabel.setText(rooms.isEmpty() ? "" : I18n.discoveredCount(rooms.size()));
        }

        private Node roomRow(LanRoom room) {
            Tokens t = Tokens.active;
            Circle dot = new Circle(5, t.sideAccent(Side.BOTTOM));
            Label title = Ui.label(I18n.roomTitle(room.name(), room.id()), 14, FontWeight.BOLD, t.onSurface);
            Label detail = Ui.label(I18n.roomDetail(room.killKing(), room.host()), 11.5, FontWeight.NORMAL, t.onSurfaceVariant);
            VBox texts = new VBox(1, title, detail);
            texts.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(texts, Priority.ALWAYS);
            Label arrow = Ui.label("›", 20, FontWeight.NORMAL, t.onSurfaceVariant);
            HBox row = new HBox(12, dot, texts, arrow);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(10, 14, 10, 14));
            row.setMinHeight(58);
            row.setCursor(Cursor.HAND);
            Ui.rounded(row, t.background, 16, null, 0);
            row.setOnMouseClicked(e -> {
                if (hosting || connecting || disposed) {
                    return;
                }
                connect(room.host(), room.port());
            });
            return row;
        }

        // ---- 状态同步

        private void syncUi() {
            if (node == null || hostBtn == null) {
                return;
            }
            Tokens t = Tokens.active;
            boolean busy = hosting || connecting;
            hostBtn.setText(I18n.t(hosting ? "等待对手加入…" : "创建房间"));
            hostBtn.setDisable(busy);
            cancelWait.setVisible(hosting);
            cancelWait.setManaged(hosting);
            nickField.setDisable(busy);
            refreshBtn.setDisable(busy);
            ipToggle.setDisable(busy);
            ipField.setDisable(busy);
            String ip = ipField.getText() == null ? "" : ipField.getText().trim();
            joinBtn.setText(I18n.t(connecting ? "正在连接…" : "加入房间"));
            joinBtn.setDisable(busy || ip.isEmpty());
            cancelConnect.setVisible(connecting);
            cancelConnect.setManaged(connecting);
            statusLabel.setText(status);
            statusLabel.setTextFill(statusError ? t.error : t.onSurfaceVariant);
            boolean shown = status != null && !status.isEmpty();
            statusLabel.setVisible(shown);
            statusLabel.setManaged(shown);
        }

        private void setStatus(String text, boolean error) {
            status = text == null ? "" : text;
            statusError = error;
            syncUi();
        }

        // ---- 网络动作（与 LanView 相同的 TCP 会话逻辑，回调由 AppFrame 转到 JavaFX 线程）

        private String displayNick(String fallbackZh) {
            String n = prefs.nickname == null ? "" : prefs.nickname.trim();
            return n.isEmpty() ? I18n.t(fallbackZh) : n;
        }

        private void startHosting() {
            if (disposed || hosting || connecting) {
                return;
            }
            String myName = displayNick("房主");
            LanMeta meta = new LanMeta(prefs.win == WinCondition.KILL_KING, prefs.bottomMovesFirst, myName);
            hosting = true;
            hostCancel.set(false);
            setStatus("", false);
            LanAdvertiser adv = new LanAdvertiser(meta, LanSession.PORT);
            advertiser = adv;
            myRoomCode = adv.code();
            adv.start();
            rebuildRooms();
            syncUi();
            LanListener listener = app::onLanEvent;
            Thread th = new Thread(() -> {
                try {
                    LanSession s = LanSession.hostAndWait(meta, LanSession.PORT, hostCancel::get, listener);
                    Platform.runLater(() -> {
                        if (s == null) {
                            return; // 已取消
                        }
                        if (disposed) {
                            s.send("bye");
                            s.close("bye");
                            return;
                        }
                        stopAdvertiser();
                        hosting = false;
                        myRoomCode = null;
                        app.onLanConnected(s, meta, Side.BOTTOM, myName, null);
                    });
                } catch (IOException | RuntimeException e) {
                    Platform.runLater(() -> {
                        if (hostCancel.get() || disposed) {
                            return;
                        }
                        stopAdvertiser();
                        hosting = false;
                        myRoomCode = null;
                        setStatus(I18n.hostFailed(e.getMessage() == null ? String.valueOf(e) : e.getMessage()), true);
                        rebuildRooms();
                    });
                }
            }, "pc-lan-host");
            th.setDaemon(true);
            th.start();
        }

        private void stopAdvertiser() {
            LanAdvertiser adv = advertiser;
            advertiser = null;
            if (adv != null) {
                adv.stop();
            }
        }

        /** 只取消「等待对手加入」（不影响正在进行的连接）。 */
        private void cancelHostOnly() {
            hostCancel.set(true);
            stopAdvertiser();
            if (hosting) {
                hosting = false;
                myRoomCode = null;
                if (!disposed) {
                    rebuildRooms();
                    syncUi();
                }
            }
        }

        private void cancelConnectOnly() {
            if (connecting) {
                connecting = false;
                setStatus("", false);
                syncUi();
            }
        }

        private void joinByIp(String ip) {
            if (ip == null || ip.isBlank()) {
                setStatus(I18n.t("请先填房主的 IP 地址"), true);
                return;
            }
            connect(ip.trim(), LanSession.PORT);
        }

        private void connect(String host, int port) {
            if (disposed || hosting || connecting) {
                return;
            }
            String myName = displayNick("客人");
            connecting = true;
            status = I18n.t("正在连接…");
            statusError = false;
            rebuildRooms();
            syncUi();
            LanListener listener = app::onLanEvent;
            Thread th = new Thread(() -> {
                try {
                    LanSession.JoinResult res = LanSession.join(host, port, 4000, myName, listener);
                    Platform.runLater(() -> {
                        connecting = false;
                        if (disposed) {
                            res.session().close("bye");
                            return;
                        }
                        status = "";
                        app.onLanConnected(res.session(), res.meta(), Side.TOP, myName, res.meta().hostName());
                    });
                } catch (IOException | RuntimeException e) {
                    Platform.runLater(() -> {
                        connecting = false;
                        if (disposed) {
                            return;
                        }
                        String detail = e.getMessage() == null || e.getMessage().isBlank()
                                ? I18n.t("确认两台设备在同一个网络、且房主已开房间")
                                : e.getMessage();
                        setStatus(I18n.joinFailed(host, detail), true);
                        rebuildRooms();
                    });
                }
            }, "pc-lan-join");
            th.setDaemon(true);
            th.start();
        }
    }
}
