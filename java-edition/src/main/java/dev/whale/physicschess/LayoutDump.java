package dev.whale.physicschess;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Shape;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 调试用：-Dpc.dump=true 时把 JavaFX 节点树和场景坐标打到 stdout（或 -Dpc.dump.file=... 指定的 UTF-8 文件）。 */
public final class LayoutDump {

    private LayoutDump() {
    }

    public static void dump(Parent root) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== layout dump ===\n");
        sb.append("tokens onSurface=").append(dev.whale.physicschess.ui.Tokens.active.onSurface)
                .append(" onSurfaceVariant=").append(dev.whale.physicschess.ui.Tokens.active.onSurfaceVariant)
                .append(" background=").append(dev.whale.physicschess.ui.Tokens.active.background)
                .append(" dark=").append(dev.whale.physicschess.ui.Tokens.active.dark).append('\n');
        walk(root, 0, sb);
        String file = System.getProperty("pc.dump.file");
        if (file != null && !file.isBlank()) {
            try {
                Files.writeString(Path.of(file), sb.toString(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                System.out.println("dump write failed: " + e);
            }
        } else {
            System.out.println(sb);
            System.out.flush();
        }
    }

    private static void walk(Node n, int depth, StringBuilder sb) {
        if (!n.isVisible()) {
            return;
        }
        Bounds b = n.localToScene(n.getBoundsInLocal());
        if (b == null) {
            b = n.getBoundsInParent();
        }
        sb.append("  ".repeat(Math.min(depth, 12)))
                .append(n.getClass().getSimpleName())
                .append(' ').append(Math.round(b.getMinX())).append(',').append(Math.round(b.getMinY()))
                .append(' ').append(Math.round(b.getWidth())).append('x').append(Math.round(b.getHeight()));
        if (n instanceof Labeled l && l.getText() != null && !l.getText().isEmpty()) {
            sb.append("  \"").append(l.getText().replace('\n', ' ')).append('"');
            sb.append(" tf=").append(l.getTextFill());
        } else if (n instanceof TextInputControl tc) {
            sb.append("  \"").append(tc.getText() == null ? "" : tc.getText().replace('\n', ' ')).append('"');
        }
        if (n instanceof Region r) {
            Background bg = r.getBackground();
            if (bg != null && !bg.getFills().isEmpty()) {
                BackgroundFill f = bg.getFills().get(0);
                Paint p = f.getFill();
                if (p != null) {
                    sb.append(" bg=").append(p.toString());
                }
            }
        } else if (n instanceof Shape s && s.getFill() != null) {
            sb.append(" fill=").append(s.getFill());
        }
        sb.append('\n');
        if (n instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                walk(child, depth + 1, sb);
            }
        }
    }
}
