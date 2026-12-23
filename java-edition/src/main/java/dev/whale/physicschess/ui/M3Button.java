package dev.whale.physicschess.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * Material 3 风格的胶囊按钮：Filled / Tonal / Outlined / Text / Danger 五种语气。
 * 状态层（悬停 8%、按下 12%）、禁用态与键盘焦点环都是自绘的。
 */
public class M3Button extends JButton {

    public enum Kind {FILLED, TONAL, OUTLINED, TEXT, DANGER}

    private final Kind kind;
    private Icon icon;
    private int preferredHeight = 48;
    private int horizontalPadding = 24;
    private float fontSize = 15f;

    public M3Button(String text, Kind kind) {
        this(text, kind, null);
    }

    public M3Button(String text, Kind kind, Icon icon) {
        super(text);
        this.kind = kind;
        this.icon = icon;
        init();
    }

    private void init() {
        setFont(Tokens.font(fontSize, 600));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setFocusable(true);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(null);
        setMargin(new java.awt.Insets(0, 0, 0, 0));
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

    public M3Button tall() {
        preferredHeight = 56;
        horizontalPadding = 28;
        fontSize = 16f;
        setFont(Tokens.font(fontSize, 700));
        revalidate();
        return this;
    }

    public M3Button compact() {
        preferredHeight = 40;
        horizontalPadding = 16;
        fontSize = 13.5f;
        setFont(Tokens.font(fontSize, 600));
        revalidate();
        return this;
    }

    public M3Button icon(Icon newIcon) {
        this.icon = newIcon;
        revalidate();
        return this;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(Tokens.font(fontSize, 600));
        String text = getText() == null ? "" : getText();
        int w = fm.stringWidth(text) + horizontalPadding * 2;
        if (icon != null && !text.isEmpty()) {
            w += 20 + 10;
        }
        return new Dimension(w, preferredHeight);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    private Color bg(Tokens t, boolean enabled) {
        if (!enabled) {
            return Tokens.alpha(t.onSurface, 0.12);
        }
        return switch (kind) {
            case FILLED -> t.primary;
            case TONAL -> t.secondaryContainer;
            case OUTLINED, TEXT -> null;
            case DANGER -> t.error;
        };
    }

    private Color fg(Tokens t, boolean enabled) {
        if (!enabled) {
            return Tokens.alpha(t.onSurface, 0.38);
        }
        return switch (kind) {
            case FILLED -> t.onPrimary;
            case TONAL -> t.onSecondaryContainer;
            case OUTLINED, TEXT -> t.primary;
            case DANGER -> t.onError;
        };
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
        boolean armed = getModel().isArmed() && getModel().isPressed();
        double inset = armed ? 1.5 : 0;
        double radius = Math.min(h, w) / 2.0;
        RoundRectangle2D shape = new RoundRectangle2D.Double(inset, inset, w - inset * 2, h - inset * 2, radius, radius);

        Color bg = bg(t, enabled);
        if (bg != null) {
            g.setColor(bg);
            g.fill(shape);
        }
        boolean hover = enabled && getModel().isRollover() && !armed;
        if (hover) {
            g.setColor(Tokens.alpha(kind == Kind.FILLED || kind == Kind.DANGER ? t.onPrimary : t.onSurface, 0.08));
            g.fill(shape);
        }
        if (armed) {
            g.setColor(Tokens.alpha(kind == Kind.FILLED || kind == Kind.DANGER ? t.onPrimary : t.onSurface, 0.12));
            g.fill(shape);
        }
        if (kind == Kind.OUTLINED) {
            g.setStroke(new java.awt.BasicStroke(1.2f));
            g.setColor(enabled ? t.outline : Tokens.alpha(t.onSurface, 0.12));
            g.draw(new RoundRectangle2D.Double(0.6, 0.6, w - 1.2, h - 1.2, radius, radius));
        }
        if (isFocusOwner() && enabled) {
            g.setStroke(new java.awt.BasicStroke(2.4f));
            g.setColor(t.outline);
            g.draw(new RoundRectangle2D.Double(1.6, 1.6, w - 3.2, h - 3.2, radius, radius));
        }

        // 内容
        Color fg = fg(t, enabled);
        g.setFont(Tokens.font(fontSize, 600));
        FontMetrics fm = g.getFontMetrics();
        String text = getText() == null ? "" : getText();
        int tw = fm.stringWidth(text);
        int iconSize = 18;
        int gap = icon != null && !text.isEmpty() ? 10 : 0;
        int contentW = tw + (icon != null ? iconSize + gap : 0);
        double x = (w - contentW) / 2.0;
        if (icon != null) {
            icon.draw(g, x + iconSize / 2.0, h / 2.0, iconSize, fg);
            x += iconSize + gap;
        }
        g.setColor(fg);
        int baseline = (int) Math.round((h - fm.getHeight()) / 2.0 + fm.getAscent());
        g.drawString(text, (float) x, baseline);
        g.dispose();
    }
}
