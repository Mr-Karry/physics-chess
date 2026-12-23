package dev.whale.physicschess;

import dev.whale.physicschess.core.Difficulty;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** 本机偏好：语言、外观、上次选的模式与强度、昵称。存成一个 properties 文件，坏了就回到默认值。 */
public final class Prefs {

    public GameMode mode = GameMode.VS_ANDROID;
    public Difficulty difficulty = Difficulty.NORMAL;
    public WinCondition win = WinCondition.KILL_KING;
    /** true = 下方（人机模式下的「我」）先手；false = 上方先手。 */
    public boolean bottomMovesFirst = true;
    public String nickname = "";
    public I18n.Lang lang = I18n.Lang.ZH;
    /** auto / light / dark */
    public String theme = "auto";

    private Path file() {
        String appData = System.getenv("APPDATA");
        Path dir;
        if (appData != null && !appData.isBlank()) {
            dir = Paths.get(appData, "PhysicsChess");
        } else {
            dir = Paths.get(System.getProperty("user.home", "."), ".physics-chess");
        }
        return dir.resolve("prefs.properties");
    }

    public void load() {
        // 首次启动：语言跟随系统
        lang = I18n.Lang.fromLocale(java.util.Locale.getDefault().getLanguage());
        Path f = file();
        if (!Files.isRegularFile(f)) {
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException | RuntimeException e) {
            return;
        }
        try {
            mode = GameMode.valueOf(p.getProperty("mode", mode.name()));
        } catch (RuntimeException ignored) {
        }
        try {
            difficulty = Difficulty.valueOf(p.getProperty("difficulty", difficulty.name()));
        } catch (RuntimeException ignored) {
        }
        try {
            win = WinCondition.valueOf(p.getProperty("win", win.name()));
        } catch (RuntimeException ignored) {
        }
        bottomMovesFirst = !"false".equals(p.getProperty("bottomMovesFirst", "true"));
        String nick = p.getProperty("nickname", "");
        nickname = nick == null ? "" : nick;
        String l = p.getProperty("lang", "");
        if (!l.isBlank()) {
            lang = "en".equalsIgnoreCase(l) ? I18n.Lang.EN : I18n.Lang.ZH;
        }
        String th = p.getProperty("theme", "auto");
        theme = (th.equals("light") || th.equals("dark") || th.equals("auto")) ? th : "auto";
    }

    public void save() {
        Path f = file();
        try {
            Files.createDirectories(f.getParent());
            Properties p = new Properties();
            p.setProperty("mode", mode.name());
            p.setProperty("difficulty", difficulty.name());
            p.setProperty("win", win.name());
            p.setProperty("bottomMovesFirst", String.valueOf(bottomMovesFirst));
            p.setProperty("nickname", nickname == null ? "" : nickname);
            p.setProperty("lang", lang.code());
            p.setProperty("theme", theme);
            try (OutputStream out = Files.newOutputStream(f)) {
                p.store(out, "Physics Chess (Java edition) preferences");
            }
        } catch (IOException | RuntimeException ignored) {
            // 偏好写不进去不该影响对局
        }
    }
}
