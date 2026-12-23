package dev.whale.physicschess;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;

/** 调试用：-Dpc.dump=true 时把界面组件树和边界打到 stdout，方便检查布局有没有越界。 */
public final class LayoutDump {

    private LayoutDump() {
    }

    public static void dump(Container root) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== layout dump ===\n");
        walk(root, 0, sb);
        System.out.println(sb);
        System.out.flush();
    }

    private static void walk(Component c, int depth, StringBuilder sb) {
        if (!c.isVisible()) {
            return;
        }
        Rectangle b = new Rectangle(c.getX(), c.getY(), c.getWidth(), c.getHeight());
        sb.append("  ".repeat(Math.min(depth, 12)))
                .append(c.getClass().getSimpleName())
                .append(' ').append(b.x).append(',').append(b.y)
                .append(' ').append(b.width).append('x').append(b.height);
        if (c instanceof AbstractButton btn) {
            sb.append("  \"").append(btn.getText() == null ? "" : btn.getText().replace('\n', ' ')).append('"');
        } else if (c instanceof JLabel l) {
            sb.append("  \"").append(l.getText() == null ? "" : l.getText().replace('\n', ' ')).append('"');
        } else if (c instanceof JTextComponent tc) {
            sb.append("  \"").append(tc.getText() == null ? "" : tc.getText().replace('\n', ' ')).append('"');
        } else if (c instanceof JComponent jc && jc.getToolTipText() != null) {
            sb.append("  tip=\"").append(jc.getToolTipText().replace('\n', ' ')).append('"');
        }
        sb.append('\n');
        if (c instanceof Container ct) {
            for (Component child : ct.getComponents()) {
                walk(child, depth + 1, sb);
            }
        }
    }
}
