package dev.whale.physicschess.ui;

import javax.swing.JToggleButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 筛选 / 选择用的小胶囊（单选 chips 用 ButtonGroup 分组）。
 * 选中：secondaryContainer 填充 + 前置对勾；未选：描边。
 * 对勾槽位始终保留，选中与不选中的宽度完全一致，不会引起布局跳动。
 */
public class M3Chip extends JToggleButton {

    private static final int LEADING_SLOT = 22;
    private static final int HEIGHT = 40;

    public M3Chip(String text) {
        super(text);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setFocusable(true);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(Tokens.medium(14f));
        return new Dimension(fm.stringWidth(getText()) + LEADING_SLOT + 34, HEIGHT);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        int w = getWidth();
        int h = getHeight();
        boolean enabled = isEnabled();
        boolean selected = isSelected();
        double radius = h / 2.0;
        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, radius, radius);
        Color fg;
        if (!enabled) {
            fg = Tokens.alpha(t.onSurface, 0.38);
            g.setColor(Tokens.alpha(t.onSurface, 0.06));
            g.fill(shape);
        } else if (selected) {
            fg = t.onSecondaryContainer;
            g.setColor(t.secondaryContainer);
            g.fill(shape);
        } else {
            fg = t.onSurfaceVariant;
            g.setStroke(new java.awt.BasicStroke(1.2f));
            g.setColor(t.outline);
            g.draw(new RoundRectangle2D.Double(0.6, 0.6, w - 1.2, h - 1.2, radius, radius));
        }
        if (enabled && getModel().isRollover()) {
            g.setColor(Tokens.alpha(selected ? t.onSecondaryContainer : t.onSurface, 0.08));
            g.fill(shape);
        }
        if (enabled && getModel().isArmed() && getModel().isPressed()) {
            g.setColor(Tokens.alpha(selected ? t.onSecondaryContainer : t.onSurface, 0.12));
            g.fill(shape);
        }
        if (isFocusOwner() && enabled) {
            g.setStroke(new java.awt.BasicStroke(2.2f));
            g.setColor(t.outline);
            g.draw(new RoundRectangle2D.Double(1.8, 1.8, w - 3.6, h - 3.6, radius, radius));
        }
        // 前置槽位
        double cx = 20;
        if (selected) {
            Icons.CHECK.draw(g, cx, h / 2.0, 14, fg);
        } else {
            double r = 6.5;
            g.setStroke(new java.awt.BasicStroke(1.6f));
            g.setColor(Tokens.alpha(fg, 0.75));
            g.draw(new Ellipse2D.Double(cx - r, h / 2.0 - r, r * 2, r * 2));
        }
        g.setFont(Tokens.medium(14f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(fg);
        g.drawString(getText(), LEADING_SLOT + 10, (h - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
    }
}
