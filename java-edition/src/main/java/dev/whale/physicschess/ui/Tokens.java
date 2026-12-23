package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.Side;

import java.awt.Color;
import java.awt.Font;

/**
 * 语义化设计令牌（Material 3 风格）：完整的浅色 / 深色两套配色，
 * 外加字号与形状常量。所有组件都从这里取色，切主题只需要换 {@link #active}。
 */
public final class Tokens {

    public final boolean dark;

    // 背景与表面
    public final Color background;
    public final Color containerLowest;
    public final Color containerLow;
    public final Color container;
    public final Color containerHigh;
    public final Color containerHighest;

    // 前景
    public final Color onSurface;
    public final Color onSurfaceVariant;
    public final Color outline;
    public final Color outlineVariant;

    // 主色
    public final Color primary;
    public final Color onPrimary;
    public final Color primaryContainer;
    public final Color onPrimaryContainer;

    // 次色
    public final Color secondary;
    public final Color onSecondary;
    public final Color secondaryContainer;
    public final Color onSecondaryContainer;

    // 第三色（暖橙）
    public final Color tertiary;
    public final Color onTertiary;
    public final Color tertiaryContainer;
    public final Color onTertiaryContainer;

    // 错误 / 危险
    public final Color error;
    public final Color onError;
    public final Color errorContainer;
    public final Color onErrorContainer;

    // 反色
    public final Color inverseSurface;
    public final Color inverseOnSurface;
    public final Color inversePrimary;
    public final Color scrim;

    private Tokens(boolean dark) {
        this.dark = dark;
        if (!dark) {
            background = c(0xF5FBF7);
            containerLowest = c(0xFFFFFF);
            containerLow = c(0xEFF5F1);
            container = c(0xE9EFEA);
            containerHigh = c(0xE3E9E5);
            containerHighest = c(0xDEE4DF);
            onSurface = c(0x171D1B);
            onSurfaceVariant = c(0x3F4945);
            outline = c(0x6F7974);
            outlineVariant = c(0xBEC9C3);
            primary = c(0x24695B);
            onPrimary = c(0xFFFFFF);
            primaryContainer = c(0xA9F2DD);
            onPrimaryContainer = c(0x00201A);
            secondary = c(0x4B635B);
            onSecondary = c(0xFFFFFF);
            secondaryContainer = c(0xCEE9DF);
            onSecondaryContainer = c(0x092018);
            tertiary = c(0xA9542E);
            onTertiary = c(0xFFFFFF);
            tertiaryContainer = c(0xFFDBC9);
            onTertiaryContainer = c(0x351000);
            error = c(0xBA1A1A);
            onError = c(0xFFFFFF);
            errorContainer = c(0xFFDAD6);
            onErrorContainer = c(0x410002);
            inverseSurface = c(0x2C322F);
            inverseOnSurface = c(0xEDF2EE);
            inversePrimary = c(0x8CD5C0);
        } else {
            background = c(0x0E1513);
            containerLowest = c(0x090F0E);
            containerLow = c(0x171D1B);
            container = c(0x1B211F);
            containerHigh = c(0x252B28);
            containerHighest = c(0x303633);
            onSurface = c(0xDEE4E0);
            onSurfaceVariant = c(0xBFC9C3);
            outline = c(0x89938E);
            outlineVariant = c(0x3F4945);
            primary = c(0x8BD5C0);
            onPrimary = c(0x00382E);
            primaryContainer = c(0x0A5145);
            onPrimaryContainer = c(0xA9F2DD);
            secondary = c(0xB2CCC2);
            onSecondary = c(0x1D352E);
            secondaryContainer = c(0x344C44);
            onSecondaryContainer = c(0xCEE9DF);
            tertiary = c(0xFFB692);
            onTertiary = c(0x5A1F00);
            tertiaryContainer = c(0x7D3410);
            onTertiaryContainer = c(0xFFDBC9);
            error = c(0xFFB4AB);
            onError = c(0x690005);
            errorContainer = c(0x93000A);
            onErrorContainer = c(0xFFDAD6);
            inverseSurface = c(0xDEE4E0);
            inverseOnSurface = c(0x2B3230);
            inversePrimary = c(0x24695B);
        }
        scrim = c(0x000000);
    }

    private static Color c(int rgb) {
        return new Color(rgb);
    }

    public static final Tokens LIGHT = new Tokens(false);
    public static final Tokens DARK = new Tokens(true);

    /** 当前主题。组件在 paint 时现取，所以切换主题只要改这里再 repaint 整棵树。 */
    public static volatile Tokens active = LIGHT;

    public static boolean isDark() {
        return active.dark;
    }

    // ------------------------------------------------------------ 棋子配色

    public Color pieceFace(Side side) {
        return side == Side.BOTTOM ? primary : tertiary;
    }

    public Color pieceInk(Side side) {
        return side == Side.BOTTOM ? onPrimary : onTertiary;
    }

    public Color pieceRim(Side side) {
        return mix(pieceFace(side), Color.BLACK, dark ? 0.30 : 0.28);
    }

    // ------------------------------------------------------------ 颜色工具

    public static Color alpha(Color c, double a) {
        int aa = (int) Math.round(Math.max(0, Math.min(1, a)) * 255);
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), aa);
    }

    public static Color mix(Color a, Color b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * k));
    }

    // ------------------------------------------------------------ 字体

    public static final String FONT = Font.SANS_SERIF;

    public static Font font(float px, int weight) {
        int style = weight >= 600 ? Font.BOLD : Font.PLAIN;
        return new Font(FONT, style, 1).deriveFont(px);
    }

    /** 等宽数字，计分板用。 */
    public static Font mono(float px, int weight) {
        int style = weight >= 600 ? Font.BOLD : Font.PLAIN;
        return new Font(Font.MONOSPACED, style, 1).deriveFont(px);
    }

    public static Font regular(float px) {
        return font(px, 400);
    }

    public static Font medium(float px) {
        return font(px, 500);
    }

    public static Font bold(float px) {
        return font(px, 700);
    }
}
