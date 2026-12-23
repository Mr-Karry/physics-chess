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
import dev.whale.physicschess.ui.LanView;
import dev.whale.physicschess.ui.Tokens;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Color;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * 主窗口：一个 root 容器里同一时间只放一个页面（首页 / 局域网大厅 / 对局）。
 */
public final class AppFrame extends JFrame {

    private final Prefs prefs = new Prefs();
    private final JPanel root = new JPanel(new BorderLayout());

    private HomeView home;
    private LanView lanView;
    private volatile GameView gameView;
    /** 对局页面还没建好时先到的 PeerJoined 名字。 */
    private volatile String pendingPeer;

    public AppFrame() {
        super("Physics Chess");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        root.setOpaque(true);
        setContentPane(root);
    }

    public void boot() {
        prefs.load();
        I18n.setLang(prefs.lang);
        applyTheme();
        setMinimumSize(new Dimension(880, 740));
        setSize(1040, 840);
        setLocationRelativeTo(null);
        showHome();
        setVisible(true);
        if (Boolean.getBoolean("pc.dump")) {
            int every = Integer.getInteger("pc.dump.every", 0);
            javax.swing.Timer t = new javax.swing.Timer(every > 0 ? every : 900, e -> LayoutDump.dump(root));
            t.setRepeats(every > 0);
            t.start();
        }
    }

    public void savePrefs() {
        prefs.save();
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
        Tokens.active = dark ? Tokens.DARK : Tokens.LIGHT;
        Color bg = Tokens.active.background;
        root.setBackground(bg);
        getContentPane().setBackground(bg);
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
            gameView.repaint();
            root.repaint();
            return;
        }
        if (lanView != null) {
            showLan();
        } else {
            showHome();
        }
    }

    // ------------------------------------------------------------ 页面切换

    private void setView(JComponent view) {
        root.removeAll();
        root.add(view, BorderLayout.CENTER);
        root.revalidate();
        root.repaint();
    }

    public void showHome() {
        disposeGame();
        disposeLanView();
        home = new HomeView(this, prefs);
        setView(home);
        home.requestFocusInWindow();
    }

    public void showLan() {
        disposeGame();
        disposeLanView();
        home = null;
        lanView = new LanView(this, prefs);
        setView(lanView);
        lanView.requestFocusInWindow();
    }

    private void disposeLanView() {
        if (lanView != null) {
            lanView.dispose();
            lanView = null;
        }
    }

    private void disposeGame() {
        GameView gv = gameView;
        if (gv != null) {
            gameView = null;
            gv.dispose();
        }
    }

    /** 首页点「开始对局」：人机 / 双人本地开局。联机走 {@link #showLan()}。 */
    public void startNewMatch() {
        int seed = new Random().nextInt(Integer.MAX_VALUE);
        Match m = new Match(prefs.mode, prefs.win, prefs.difficulty, seed, prefs.bottomMovesFirst,
                null, Side.BOTTOM, I18n.t("你"), prefs.mode == GameMode.VS_ANDROID ? "AI" : I18n.t("对手"));
        showGame(m);
    }

    private void showGame(Match m) {
        disposeGame();
        disposeLanView();
        home = null;
        GameView gv = new GameView(this, prefs, m);
        gameView = gv;
        setView(gv);
        gv.start();
        gv.requestFocusInWindow();
    }

    /** 局域网大厅拿到连接后调用（EDT）。 */
    public void onLanConnected(LanSession session, LanMeta meta, Side mySide, String myName, String peerName) {
        if (gameView != null || lanView == null) {
            // 已经离开了大厅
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

    /** LanSession 的监听器：网络线程里回调，转到 EDT。 */
    public void onLanEvent(LanEvent ev) {
        SwingUtilities.invokeLater(() -> {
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
