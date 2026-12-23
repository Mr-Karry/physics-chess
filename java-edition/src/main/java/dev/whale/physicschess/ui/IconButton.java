package dev.whale.physicschess.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/** 圆形图标按钮（暂停、返回等）。 */
public class IconButton extends JButton {

    public enum Style {TONAL, OUTLINED, STANDARD}

    private final Icon icon;
    private final Style style;
    private final int diameter;

    public IconButton(String accessibleName, Icon icon, Style style) {
        this(accessibleName, icon, style, 44);
    }

    public IconButton(String accessibleName, Icon icon, Style style, int diameter) {
        super();
        this.icon = icon;
        this.style = style;
        this.diameter = diameter;
        getAccessibleContext().setAccessibleName(accessibleName);
        setToolTipText(accessibleName);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setFocusable(true);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(diameter, diameter));
        setMinimumSize(new Dimension(diameter, diameter));
        setMaximumSize(new Dimension(diameter, diameter));
        getModel().addChangeListener(e -> repaint());
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                repaint();
            }
        });
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        int w = getWidth();
        int h = getHeight();
        boolean enabled = isEnabled();
        double radius = Math.min(w, h) / 2.0;
        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, radius, radius);
        Color fg = !enabled ? Tokens.alpha(t.onSurface, 0.38) : t.onSurfaceVariant;
        switch (style) {
            case TONAL -> {
                g.setColor(enabled ? t.containerHigh : Tokens.alpha(t.onSurface, 0.08));
                g.fill(shape);
                fg = !enabled ? Tokens.alpha(t.onSurface, 0.38) : t.onSurface;
            }
            case OUTLINED -> {
                g.setColor(Tokens.alpha(t.outline, 0.9));
                g.setStroke(new java.awt.BasicStroke(1.2f));
                g.draw(new RoundRectangle2D.Double(0.6, 0.6, w - 1.2, h - 1.2, radius, radius));
            }
            default -> {
                // 无底色
            }
        }
        boolean hover = enabled && getModel().isRollover();
        if (hover) {
            g.setColor(Tokens.alpha(t.onSurface, 0.08));
            g.fill(shape);
        }
        if (enabled && getModel().isArmed() && getModel().isPressed()) {
            g.setColor(Tokens.alpha(t.onSurface, 0.12));
            g.fill(shape);
        }
        if (isFocusOwner() && enabled) {
            g.setStroke(new java.awt.BasicStroke(2.2f));
            g.setColor(t.outline);
            g.draw(new RoundRectangle2D.Double(1.8, 1.8, w - 3.6, h - 3.6, radius, radius));
        }
        double size = Math.min(w, h) * 0.46;
        icon.draw(g, w / 2.0, h / 2.0, size, fg);
        g.dispose();
    }
}
