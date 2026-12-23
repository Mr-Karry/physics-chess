package dev.whale.physicschess.ui;

import javax.swing.BorderFactory;
import javax.swing.JTextField;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.RoundRectangle2D;

/** 圆角填充输入框（Material 3 风格），带占位提示与聚焦描边。 */
public class M3Field extends JTextField {

    private final String placeholder;
    private boolean focused;

    public M3Field(String placeholder) {
        this.placeholder = placeholder == null ? "" : placeholder;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        setFont(Tokens.regular(15));
        setForeground(Tokens.active.onSurface);
        setCaretColor(Tokens.active.primary);
        setSelectionColor(Tokens.alpha(Tokens.active.primary, 0.28));
        setSelectedTextColor(Tokens.active.onSurface);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                focused = true;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                focused = false;
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Tokens t = Tokens.active;
        RoundRectangle2D r = new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16);
        g.setColor(t.containerHighest);
        g.fill(r);
        if (focused) {
            g.setColor(t.primary);
            g.setStroke(new BasicStroke(2f));
            g.draw(new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, 16, 16));
        } else {
            g.setStroke(new BasicStroke(1f));
            g.setColor(Tokens.alpha(t.outline, 0.55));
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 16, 16));
        }
        g.dispose();
        super.paintComponent(gg);
        if (getText() == null || getText().isEmpty()) {
            Graphics2D g2 = (Graphics2D) gg.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(Tokens.regular(15));
            g2.setColor(Tokens.alpha(t.onSurfaceVariant, 0.75));
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(placeholder, 16, baseline);
            g2.dispose();
        }
    }
}
