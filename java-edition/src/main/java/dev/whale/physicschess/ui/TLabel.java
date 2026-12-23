package dev.whale.physicschess.ui;

import javax.swing.JLabel;
import java.awt.Color;

/**
 * 跟着 {@link Tokens#active} 走的标签：前景色在绘制时现取，所以切换主题不用逐个改颜色。
 */
public class TLabel extends JLabel {

    public enum Tone {SURFACE, VARIANT, PRIMARY, ON_PRIMARY, ON_CONTAINER, TERTIARY, ERROR, INVERSE}

    private Tone tone;

    public TLabel(String text, float px, int weight, Tone tone) {
        super(text == null ? "" : text);
        this.tone = tone;
        setFont(Tokens.font(px, weight));
        setOpaque(false);
        setEnabled(true);
    }

    public TLabel tone(Tone next) {
        tone = next;
        repaint();
        return this;
    }

    public Tone tone() {
        return tone;
    }

    @Override
    public Color getForeground() {
        Tokens t = Tokens.active;
        return switch (tone) {
            case SURFACE -> t.onSurface;
            case VARIANT -> t.onSurfaceVariant;
            case PRIMARY -> t.primary;
            case ON_PRIMARY -> t.onPrimary;
            case ON_CONTAINER -> t.onPrimaryContainer;
            case TERTIARY -> t.tertiary;
            case ERROR -> t.error;
            case INVERSE -> t.inverseOnSurface;
        };
    }
}
