package dev.whale.physicschess;

import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;
import dev.whale.physicschess.net.LanEvent;
import dev.whale.physicschess.net.LanMeta;
import dev.whale.physicschess.net.LanSession;
import dev.whale.physicschess.ui.GameView;
import dev.whale.physicschess.ui.HomeView;
import dev.whale.physicschess.ui.Tokens;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.glavo.m3fx.controls.M3Dialog;
import org.glavo.m3fx.controls.M3DialogHandle;
import org.glavo.m3fx.controls.M3OverlayPane;
import org.glavo.m3fx.theme.M3Theme;
import org.glavo.m3fx.theme.M3ThemeManager;
import org.glavo.monetfx.Brightness;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * JavaFX 主窗口：同一时间只显示一个页面（首页 / 局域网大厅 / 对局）。
 * 页面切换、主题、语言和网络回调都走 JavaFX 线程。
 */
public final class AppFrame extends Application {

    private static final Color SEED = Color.web("#6750a4");

    private final Prefs prefs = new Prefs();
    private final StackPane root = new StackPane();
    private final M3OverlayPane overlay = new M3OverlayPane();

    private Stage stage;
    private Scene scene;
    private M3Theme theme;
    private HomeView home;
    private GameView gameView;
    /** 对局页面还没建好时先到的 PeerJoined 名字。 */
    private volatile String pendingPeer;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        prefs.load();
        I18n.setLang(prefs.lang);
        SoundFx.init();

        root.getStyleClass().add("pc-root");
        overlay.setMinWidth(0);
        overlay.setMinHeight(0);
        overlay.setPrefSize(1040, 840);
        root.getChildren().add(overlay);

        scene = new Scene(root, 1040, 840);
        applyTheme();

        stage.setTitle("Physics Chess");
        stage.setMinWidth(880);
        stage.setMinHeight(740);
        stage.setWidth(1040);
        stage.setHeight(840);
        stage.setScene(scene);
        showHome();
        stage.show();

        if (Boolean.getBoolean("pc.dump")) {
            int every = Integer.getInteger("pc.dump.every", 0);
            Timeline t = new Timeline(new KeyFrame(Duration.millis(every > 0 ? every : 900),
                    e -> LayoutDump.dump(root)));
            t.setCycleCount(every > 0 ? Timeline.INDEFINITE : 1);
            t.play();
        }
    }

    @Override
    public void stop() {
        disposeGame();
        disposeHome();
        SoundFx.dispose();
    }

    public void savePrefs() {
        prefs.save();
    }

    /** 弹出 m3fx 对话框；直接交给覆盖层，随主题着色。 */
    public M3DialogHandle showDialog(M3Dialog dialog) {
        return overlay.showDialog(dialog);
    }

    // ------------------------------------------------------------ 主题 / 语言

    private void applyTheme() {
        boolean dark;
        if ("dark".equals(prefs.theme)) {
            dark = true;
        } else if ("light".equals(prefs.theme)) {
            dark = false;
        } else {
            dark = systemPrefersDark();
        }
        theme = M3Theme.fromSeed(SEED, Brightness.valueOf(dark ? "DARK" : "LIGHT"));
        Tokens.active = Tokens.fromTheme(theme);
        if (scene != null) {
            M3ThemeManager.install(scene, theme);
        }
        if (root != null) {
            root.setStyle("-fx-background-color: " + Tokens.web(Tokens.active.background) + ";");
        }
    }

    /** 读 Windows 的「应用使用浅色主题」开关：0 → 深色。拿不到就当浅色。 */
    private static boolean systemPrefersDark() {
        Process p = null;
        try {
            p = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme").redirectErrorStream(true).start();
            if (!p.waitFor(900, TimeUnit.MILLISECONDS)) {
                p.destroy();
                return false;
            }
            byte[] out;
            try (InputStream in = p.getInputStream()) {
                out = in.readAllBytes();
            }
            String s = new String(out, StandardCharsets.ISO_8859_1);
            return s.contains("0x0");
        } catch (Exception e) {
            if (p != null) {
                p.destroy();
            }
            return false;
        }
    }

    /** auto → light → dark → auto。 */
    public void cycleTheme() {
        prefs.theme = switch (prefs.theme) {
            case "auto" -> "light";
            case "light" -> "dark";
            default -> "auto";
        };
        applyTheme();
        prefs.save();
        rebuildCurrent();
    }

    public void toggleLanguage() {
        I18n.Lang next = I18n.lang() == I18n.Lang.EN ? I18n.Lang.ZH : I18n.Lang.EN;
        prefs.lang = next;
        prefs.save();
        I18n.setLang(next);
        rebuildCurrent();
    }

    private void rebuildCurrent() {
        if (gameView != null) {
            return; // 对局界面没有主题 / 语言入口，保留当前对局
        }
        showHome();
    }

    // ------------------------------------------------------------ 页面切换

    private void setView(Node view) {
        overlay.setContent(view);
    }

    public void showHome() {
        disposeGame();
        disposeHome();
        home = new HomeView(this, prefs);
        setView(home);
        home.requestFocus();
    }

    /** 离开首页时停掉它的 UDP 发现 / 正在等待的房间。 */
    private void disposeHome() {
        if (home != null) {
            home.dispose();
            home = null;
        }
    }

    private void disposeGame() {
        GameView gv = gameView;
        if (gv != null) {
            gameView = null;
            gv.dispose();
        }
    }

    /** 首页点「开始对局」：人机 / 双人本地开局（联机在大厅面板里建房 / 加入）。 */
    public void startNewMatch() {
        int seed = new Random().nextInt(Integer.MAX_VALUE);
        Match m = new Match(prefs.mode, prefs.win, prefs.difficulty, seed, prefs.bottomMovesFirst,
                null, Side.BOTTOM, I18n.t("你"), prefs.mode == GameMode.VS_ANDROID ? "AI" : I18n.t("对手"));
        showGame(m);
    }

    public void showGame(Match m) {
        disposeGame();
        disposeHome();
        GameView gv = new GameView(this, prefs, m);
        gameView = gv;
        setView(gv);
        gv.start();
        gv.requestFocus();
    }

    /** 局域网大厅拿到连接后调用（JavaFX 线程）。 */
    public void onLanConnected(LanSession session, LanMeta meta, Side mySide, String myName, String peerName) {
        if (gameView != null || home == null) {
            // 已经离开了首页（联机面板）
            session.close("已断开");
            return;
        }
        String peer = peerName;
        if (peer == null || peer.isBlank()) {
            peer = pendingPeer == null ? "" : pendingPeer;
        }
        pendingPeer = null;
        WinCondition win = meta.killKing() ? WinCondition.KILL_KING : WinCondition.KILL_EM_ALL;
        int seed = new Random().nextInt(Integer.MAX_VALUE);
        Match m = new Match(GameMode.LAN, win, prefs.difficulty, seed, meta.bottomFirst(),
                session, mySide, myName, peer);
        showGame(m);
    }

    /** LanSession 的监听器：网络线程里回调，转到 JavaFX 线程。 */
    public void onLanEvent(LanEvent ev) {
        Platform.runLater(() -> {
            GameView gv = gameView;
            if (gv != null) {
                gv.onLanEvent(ev);
                return;
            }
            if (ev instanceof LanEvent.PeerJoined pj) {
                pendingPeer = pj.name();
            } else if (ev instanceof LanEvent.PeerLeft) {
                pendingPeer = null;
            }
        });
    }
}
