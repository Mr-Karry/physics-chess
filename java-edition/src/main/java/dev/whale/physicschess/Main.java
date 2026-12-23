package dev.whale.physicschess;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** 入口：Physics Chess · Java 桌面版（Windows / macOS / Linux）。 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.setProperty("file.encoding", "UTF-8");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // 用默认外观也能跑，界面都是自绘的
        }
        SwingUtilities.invokeLater(() -> {
            AppFrame frame = new AppFrame();
            frame.boot();
        });
    }
}
