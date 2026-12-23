package dev.whale.physicschess.ui;

import dev.whale.physicschess.core.Side;
import javafx.scene.paint.Color;
import org.glavo.m3fx.theme.M3Theme;
import org.glavo.monetfx.Brightness;
import org.glavo.monetfx.ColorScheme;

import java.util.Locale;

/**
 * 界面配色：全部来自 m3fx / MonetFX 的主题配色方案（seed → tonal palettes）。
 *
 * <p>棋盘、棋子、瞄准线这些自绘元素不能走 CSS 的 token，所以在这里按 Android 版的
 * `ColorScheme.boardColors` 算一份同源色板（{@link #board} / {@link #paintA} / {@link #paintB} …）；
 * 主题变了由 {@code AppFrame} 重新赋值。</p>
 */
public final class Tokens {

    /** 一枚棋子的三种颜色：盘面、描边、字形。 */
    public record PiecePaint(Color face, Color rim, Color ink) {
    }

    public final boolean dark;
    public final Color background;
    public final Color containerLowest;
    public final Color containerLow;
    public final Color container;
    public final Color containerHigh;
    public final Color containerHighest;
    public final Color onSurface;
    public final Color onSurfaceVariant;
    public final Color outline;
    public final Color outlineVariant;
    public final Color primary;
    public final Color onPrimary;
    public final Color primaryContainer;
    public final Color onPrimaryContainer;
    public final Color secondary;
    public final Color onSecondary;
    public final Color secondaryContainer;
    public final Color onSecondaryContainer;
    public final Color tertiary;
    public final Color onTertiary;
    public final Color tertiaryContainer;
    public final Color onTertiaryContainer;
    public final Color error;
    public final Color onError;
    public final Color errorContainer;
    public final Color onErrorContainer;
    public final Color inverseSurface;
    public final Color inverseOnSurface;
    public final Color inversePrimary;
    public final Color scrim;

    // ------------------------------------------------------ 棋盘色板（对齐 Android ColorScheme.boardColors）

    /** 棋盘底色：浅色 surfaceContainerLow，深色 surfaceContainerHighest。 */
    public final Color board;
    public final Color boardEdge;
    public final Color grid;
    public final Color wall;
    public final Color aim;
    public final Color aimSoft;

    public final PiecePaint paintA;
    public final PiecePaint paintB;

    /** 当前生效的色板。 */
    public static volatile Tokens active = fromTheme(M3Theme.defaultTheme());

    private Tokens(ColorScheme cs) {
        this.dark = cs.getBrightness() == Brightness.DARK;
        this.background = cs.getSurface();
        this.containerLowest = cs.getSurfaceContainerLowest();
        this.containerLow = cs.getSurfaceContainerLow();
        this.container = cs.getSurfaceContainer();
        this.containerHigh = cs.getSurfaceContainerHigh();
        this.containerHighest = cs.getSurfaceContainerHighest();
        this.onSurface = cs.getOnSurface();
        this.onSurfaceVariant = cs.getOnSurfaceVariant();
        this.outline = cs.getOutline();
        this.outlineVariant = cs.getOutlineVariant();
        this.primary = cs.getPrimary();
        this.onPrimary = cs.getOnPrimary();
        this.primaryContainer = cs.getPrimaryContainer();
        this.onPrimaryContainer = cs.getOnPrimaryContainer();
        this.secondary = cs.getSecondary();
        this.onSecondary = cs.getOnSecondary();
        this.secondaryContainer = cs.getSecondaryContainer();
        this.onSecondaryContainer = cs.getOnSecondaryContainer();
        this.tertiary = cs.getTertiary();
        this.onTertiary = cs.getOnTertiary();
        this.tertiaryContainer = cs.getTertiaryContainer();
        this.onTertiaryContainer = cs.getOnTertiaryContainer();
        this.error = cs.getError();
        this.onError = cs.getOnError();
        this.errorContainer = cs.getErrorContainer();
        this.onErrorContainer = cs.getOnErrorContainer();
        this.inverseSurface = cs.getInverseSurface();
        this.inverseOnSurface = cs.getInverseOnSurface();
        this.inversePrimary = cs.getInversePrimary();
        this.scrim = cs.getScrim();

        // ---- 棋盘
        this.board = dark ? containerHighest : containerLow;
        this.boardEdge = outlineVariant;
        this.grid = alpha(outlineVariant, dark ? 0.38 : 0.55);
        this.wall = alpha(error, 0.5);
        this.aim = secondary;
        this.aimSoft = secondaryContainer;

        Color faceA = dark ? mix(primary, board, 0.34) : primary;
        Color faceB = dark ? mix(tertiary, board, 0.34) : tertiary;
        this.paintA = new PiecePaint(faceA, rimOf(faceA), inkOn(faceA));
        this.paintB = new PiecePaint(faceB, rimOf(faceB), inkOn(faceB));
    }

    public static Tokens fromTheme(M3Theme theme) {
        return new Tokens(theme.colorScheme());
    }

    public static Tokens fromScheme(ColorScheme cs) {
        return new Tokens(cs);
    }

    // ------------------------------------------------------------ 棋子用色

    /** 物理上的下方（先手方）用 A 色（primary 系），上方用 B 色（tertiary 系）。 */
    public PiecePaint paint(Side side) {
        return side == Side.BOTTOM ? paintA : paintB;
    }

    public Color pieceFace(Side side) {
        return paint(side).face();
    }

    public Color pieceInk(Side side) {
        return paint(side).ink();
    }

    public Color pieceRim(Side side) {
        return paint(side).rim();
    }

    /** 阵营各自的卡片底色 / 前景色（对局计分卡、回合条）。 */
    public Color sideContainer(Side side) {
        return side == Side.BOTTOM ? primaryContainer : tertiaryContainer;
    }

    public Color onSideContainer(Side side) {
        return side == Side.BOTTOM ? onPrimaryContainer : onTertiaryContainer;
    }

    /** 某阵营棋子的强调色（未随先手互换的原始色）。 */
    public Color sideAccent(Side side) {
        return paint(side).face();
    }

    private Color rimOf(Color face) {
        return dark ? mix(face, Color.WHITE, 0.16) : mix(face, Color.BLACK, 0.28);
    }

    /** 按对比度选深色 / 米白字形（与 Android inkOn 相同的两个候选色）。 */
    private static Color inkOn(Color face) {
        double lum = luminance(face);
        double againstWhite = 1.05 / (lum + 0.05);
        double againstInk = (lum + 0.05) / 0.05;
        return againstInk > againstWhite ? Color.web("#191A13") : Color.web("#FDFBF5");
    }

    /** 相对亮度（sRGB 线性化，WCAG 公式）。 */
    public static double luminance(Color c) {
        return 0.2126 * lin(c.getRed()) + 0.7152 * lin(c.getGreen()) + 0.0722 * lin(c.getBlue());
    }

    private static double lin(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    // ------------------------------------------------------------ 颜色工具

    public static Color alpha(Color c, double a) {
        double aa = Math.max(0, Math.min(1, c.getOpacity() * a));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), aa);
    }

    public static Color mix(Color a, Color b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return new Color(
                a.getRed() + (b.getRed() - a.getRed()) * k,
                a.getGreen() + (b.getGreen() - a.getGreen()) * k,
                a.getBlue() + (b.getBlue() - a.getBlue()) * k,
                a.getOpacity() + (b.getOpacity() - a.getOpacity()) * k);
    }

    /** 给 JavaFX CSS 内联样式用的 rgba() 字符串。 */
    public static String web(Color c) {
        return String.format(Locale.ROOT, "rgba(%.0f,%.0f,%.0f,%.3f)",
                c.getRed() * 255, c.getGreen() * 255, c.getBlue() * 255, c.getOpacity());
    }
}
