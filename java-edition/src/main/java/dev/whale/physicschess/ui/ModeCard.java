package dev.whale.physicschess.ui;

import javax.swing.JToggleButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * 首页的模式选择卡：大圆角、图标徽章、标题 + 副标题，选中态使用 primaryContainer。
 * 继承 JToggleButton，所以天然支持 Tab 聚焦和空格切换。
 */
public class ModeCard extends JToggleButton {

    private final String title;
    private final String subtitle;
    private final Icon icon;

    public ModeCard(String title, String subtitle, Icon icon) {
        this.title = title;
        this.subtitle = subtitle;
        this.icon = icon;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setFocusable(true);
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(300, 116));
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
    public Dimension getMinimumSize() {
        return new Dimension(200, 116);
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
        boolean sel = isSelected();
        boolean armed = getModel().isArmed() && getModel().isPressed();
        boolean hover = getModel().isRollover() && !armed;
        double rr = 26;

        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, rr, rr);
        g.setColor(sel ? t.primaryContainer : t.container);
        g.fill(shape);
        if (armed) {
            g.setColor(Tokens.alpha(sel ? t.onPrimaryContainer : t.onSurface, 0.10));
            g.fill(shape);
        } else if (hover) {
            g.setColor(Tokens.alpha(sel ? t.onPrimaryContainer : t.onSurface, 0.06));
            g.fill(shape);
        }
        g.setStroke(new BasicStroke(sel ? 1.6f : 1f));
        g.setColor(sel ? Tokens.alpha(t.primary, 0.0) : Tokens.alpha(t.outlineVariant, 0.9));
        if (!sel) {
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, rr, rr));
        }
        if (isFocusOwner()) {
            g.setStroke(new BasicStroke(2.4f));
            g.setColor(t.primary);
            g.draw(new RoundRectangle2D.Double(2, 2, w - 4, h - 4, rr - 2, rr - 2));
        }

        Color fg = sel ? t.onPrimaryContainer : t.onSurface;
        Color sub = sel ? Tokens.alpha(t.onPrimaryContainer, 0.78) : t.onSurfaceVariant;

        // 图标徽章
        int badge = 48;
        double bx = 20;
        double by = (h - badge) / 2.0;
        RoundRectangle2D badgeShape = new RoundRectangle2D.Double(bx, by, badge, badge, 16, 16);
        g.setColor(sel ? t.primary : t.secondaryContainer);
        g.fill(badgeShape);
        icon.draw(g, bx + badge / 2.0, by + badge / 2.0, 24, sel ? t.onPrimary : t.onSecondaryContainer);

        // 文本
        double tx = bx + badge + 16;
        int maxText = (int) (w - tx - 16);
        Font tf = Tokens.bold(17.5f);
        Font sf = Tokens.regular(12.5f);
        g.setFont(tf);
        g.setColor(fg);
        var tfm = g.getFontMetrics();
        int ty = (int) Math.round(h / 2.0 - 4 - tfm.getDescent());
        drawClipped(g, title, tfm, tx, ty, maxText);
        g.setFont(sf);
        g.setColor(sub);
        var sfm = g.getFontMetrics();
        drawClipped(g, subtitle, sfm, tx, ty + 24, maxText);
        g.dispose();
    }

    private static void drawClipped(Graphics2D g, String text, java.awt.FontMetrics fm, double x, int y, int maxW) {
        if (text == null) {
            return;
        }
        if (fm.stringWidth(text) <= maxW) {
            g.drawString(text, (float) x, y);
            return;
        }
        String ell = "…";
        String cut = text;
        while (cut.length() > 1 && fm.stringWidth(cut + ell) > maxW) {
            cut = cut.substring(0, cut.length() - 1);
        }
        g.drawString(cut + ell, (float) x, y);
    }
}
