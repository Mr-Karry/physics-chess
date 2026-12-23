package dev.whale.physicschess.ui;

import dev.whale.physicschess.AppFrame;
import dev.whale.physicschess.Prefs;
import dev.whale.physicschess.core.Difficulty;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;

import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * 首页：品牌区 + 三张模式卡 + 选项面板（强度 / 胜利条件 / 先后手）+ 开始按钮。
 * 文字与静态图形在 paintComponent 里自绘，可交互的按钮 / 单选片是真正的 Swing 组件。
 */
public class HomeView extends JPanel {

    private static final BufferedImage SCRATCH = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);

    private final AppFrame app;
    private final Prefs prefs;

    private final ModeCard[] cards = new ModeCard[GameMode.values().length];
    private final M3Button themeBtn;
    private final M3Button langBtn;
    private final M3Button startBtn;
    private final M3Chip[] diffChips = new M3Chip[Difficulty.values().length];
    private final M3Chip[] winChips = new M3Chip[WinCondition.values().length];
    private final M3Chip[] firstChips = new M3Chip[2];
    private final ButtonGroup diffGroup = new ButtonGroup();
    private final ButtonGroup winGroup = new ButtonGroup();
    private final ButtonGroup firstGroup = new ButtonGroup();

    // 布局结果（doLayout 计算，paint 使用）
    private int x0, cw;
    private int topY = 16, topH = 40;
    private int heroY;
    private int descY;
    private List<String> descLines = List.of();
    private int cardsY, cardW, cardH = 108;
    private int optY, optH;
    private int startY, startH = 52;
    private int footerY;

    public HomeView(AppFrame app, Prefs prefs) {
        super(null);
        this.app = app;
        this.prefs = prefs;
        setOpaque(true);
        setOpaque(false);
        setBackground(Tokens.active.background);

        String themeName = switch (prefs.theme) {
            case "light" -> I18n.t("浅色");
            case "dark" -> I18n.t("深色");
            default -> I18n.t("跟随系统");
        };
        themeBtn = new M3Button(I18n.t("外观") + " · " + themeName, M3Button.Kind.OUTLINED, Icons.CONTRAST).compact();
        themeBtn.setToolTipText(I18n.t("切换外观（跟随系统 / 浅色 / 深色）"));
        themeBtn.addActionListener(e -> app.cycleTheme());
        langBtn = new M3Button(I18n.lang().nativeName(), M3Button.Kind.OUTLINED, Icons.GLOBE).compact();
        langBtn.setToolTipText(I18n.t("语言"));
        langBtn.addActionListener(e -> app.toggleLanguage());
        add(themeBtn);
        add(langBtn);

        // 模式卡
        GameMode[] modes = GameMode.values();
        ButtonGroup modeGroup = new ButtonGroup();
        for (int i = 0; i < modes.length; i++) {
            GameMode m = modes[i];
            String sub = switch (m) {
                case VS_ANDROID -> I18n.t("AI 会挑最强的子去撞你的王");
                case VS_HUMAN -> I18n.t("同一台电脑轮流甩子");
                case LAN -> I18n.t("同一网络，两台设备各执一方");
            };
            ModeCard c = new ModeCard(I18n.t(m.label()), sub, Icons.mode(m));
            c.setSelected(prefs.mode == m);
            c.addActionListener(e -> {
                prefs.mode = m;
                app.savePrefs();
                syncChips();
                repaint();
                revalidate();
            });
            cards[i] = c;
            modeGroup.add(c);
            add(c);
        }

        // 强度
        for (int i = 0; i < Difficulty.values().length; i++) {
            Difficulty d = Difficulty.values()[i];
            M3Chip chip = new M3Chip(I18n.t(d.label()));
            chip.setSelected(prefs.difficulty == d);
            chip.addActionListener(e -> {
                prefs.difficulty = d;
                app.savePrefs();
            });
            diffChips[i] = chip;
            diffGroup.add(chip);
            add(chip);
        }
        // 胜利条件
        for (int i = 0; i < WinCondition.values().length; i++) {
            WinCondition w = WinCondition.values()[i];
            M3Chip chip = new M3Chip(I18n.t(w.label()));
            chip.setSelected(prefs.win == w);
            chip.addActionListener(e -> {
                prefs.win = w;
                app.savePrefs();
            });
            winChips[i] = chip;
            winGroup.add(chip);
            add(chip);
        }
        // 先后手
        for (int i = 0; i < 2; i++) {
            final boolean bottomFirst = i == 0;
            M3Chip chip = new M3Chip(" ");
            chip.setSelected(prefs.bottomMovesFirst == bottomFirst);
            chip.addActionListener(e -> {
                prefs.bottomMovesFirst = bottomFirst;
                app.savePrefs();
            });
            firstChips[i] = chip;
            firstGroup.add(chip);
            add(chip);
        }
        syncChips();

        startBtn = new M3Button(I18n.t("开始对局"), M3Button.Kind.FILLED, Icons.ARROW_RIGHT).tall();
        startBtn.addActionListener(e -> {
            if (prefs.mode == GameMode.LAN) {
                app.showLan();
            } else {
                app.startNewMatch();
            }
        });
        add(startBtn);
    }

    /** 模式变化或重建后，把三组 chips 的文字与选中态对齐到 prefs。 */
    private void syncChips() {
        GameMode m = prefs.mode;
        boolean ai = m == GameMode.VS_ANDROID;
        firstChips[0].setText(I18n.t(ai ? "我方先出" : "下方先出"));
        firstChips[1].setText(I18n.t(ai ? "对方先出" : "上方先出"));
        // 本地双人没有「我方」，默认按下方先手
        firstChips[0].setSelected(prefs.bottomMovesFirst);
        firstChips[1].setSelected(!prefs.bottomMovesFirst);
        for (int i = 0; i < Difficulty.values().length; i++) {
            diffChips[i].setVisible(ai);
        }
    }

    private static int textHeight(String text, Font font, int width) {
        Graphics2D g = (Graphics2D) SCRATCH.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int n = Wrap.lines(g, text, font, width).size();
        g.dispose();
        return n * 22;
    }

    /** 选项面板里每一块（标题 + 一行 chips）的内部布局。 */
    private static final class Block {
        String caption;
        M3Chip[] chips;
        int y;
    }

    private Block[] blocks() {
        GameMode m = prefs.mode;
        if (m == GameMode.VS_ANDROID) {
            Block a = new Block();
            a.caption = I18n.t("AI 强度");
            a.chips = diffChips;
            Block b = new Block();
            b.caption = I18n.t("胜利条件");
            b.chips = winChips;
            Block c = new Block();
            c.caption = I18n.t("棋子颜色 · 决定先后手");
            c.chips = firstChips;
            return new Block[]{a, b, c};
        }
        if (m == GameMode.VS_HUMAN) {
            Block b = new Block();
            b.caption = I18n.t("胜利条件");
            b.chips = winChips;
            Block c = new Block();
            c.caption = I18n.t("棋子颜色 · 决定先后手");
            c.chips = firstChips;
            return new Block[]{b, c};
        }
        return new Block[0];
    }

    private int innerX() {
        return x0 + 24;
    }

    private int innerW() {
        return cw - 48;
    }

    @Override
    public void doLayout() {
        int W = getWidth();
        int H = getHeight();
        cw = Math.min(980, Math.max(600, W - 48));
        x0 = (W - cw) / 2;

        // 顶栏右侧两个按钮
        Dimension tsz = themeBtn.getPreferredSize();
        Dimension lsz = langBtn.getPreferredSize();
        int topRight = x0 + cw;
        langBtn.setBounds(topRight - lsz.width, topY + (topH - lsz.height) / 2, lsz.width, lsz.height);
        themeBtn.setBounds(langBtn.getX() - 10 - tsz.width, topY + (topH - tsz.height) / 2, tsz.width, tsz.height);

        int y = topY + topH + 14;
        heroY = y;
        y += 68 + 8;

        // 说明段落
        descLines = Wrap.lines(scratch(), I18n.t("按住自己的棋子朝目标方向拖，松手把它甩出去：撞开挡路的子，把对方的王挤出棋盘。\n棋子互相碰撞不会碎，整个滑出棋盘才算出局。"), Tokens.regular(14.5f), cw);
        descY = y;
        y += descLines.size() * 22 + 16;

        // 模式卡
        cardsY = y;
        int gap = 12;
        cardW = (cw - gap * 2) / 3;
        for (int i = 0; i < cards.length; i++) {
            cards[i].setBounds(x0 + i * (cardW + gap), cardsY, cardW, cardH);
        }
        y = cardsY + cardH + 16;

        // 选项面板
        optY = y;
        int ix = innerX();
        int iw = innerW();
        int cy = optY + 22;
        Block[] bs = blocks();
        for (Block b : bs) {
            b.y = cy;
            cy += 24; // 标题行
            int cx = ix;
            for (M3Chip chip : b.chips) {
                Dimension s = chip.getPreferredSize();
                chip.setBounds(cx, cy, s.width, s.height);
                cx += s.width + 10;
            }
            cy += 38 + 14;
        }
        if (prefs.mode == GameMode.LAN) {
            List<String> hint = Wrap.lines(scratch(), I18n.t("同一 Wi-Fi 下联机"), Tokens.bold(15f), iw);
            cy += hint.size() * 22 + 6;
            List<String> hint2 = Wrap.lines(scratch(), I18n.t("点「创建房间」后，同一网络里的设备会自动看到它；找不到就展开「以 IP 直连」。"), Tokens.regular(13.5f), iw);
            cy += hint2.size() * 21 + 6;
        }
        startY = cy;
        startBtn.setBounds(ix, startY, iw, startH);
        cy = startY + startH;
        optH = cy + 22 - optY;
        footerY = optY + optH + 18;

        // 隐藏的 chips 挪到屏幕外，免得抢到键盘焦点
        for (M3Chip c : diffChips) {
            if (!c.isVisible()) {
                c.setBounds(-1000, -1000, 1, 1);
            }
        }
    }

    private static Graphics2D scratch() {
        return (Graphics2D) SCRATCH.createGraphics();
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        g.setColor(t.background);
        g.fillRect(0, 0, getWidth(), getHeight());

        // ---- 顶栏：品牌
        int brandIcon = 30;
        Icons.appIcon(brandIcon); // 确保图标资源已生成（静态缓存）
        drawBrandBadge(g, t, x0, topY + (topH - brandIcon) / 2, brandIcon);
        g.setFont(Tokens.bold(18));
        g.setColor(t.onSurface);
        FontMetrics bfm = g.getFontMetrics();
        g.drawString(I18n.t("弹棋"), x0 + brandIcon + 10, topY + (topH + bfm.getAscent() - bfm.getDescent()) / 2);

        // ---- Hero
        int hi = 68;
        RoundRectangle2D badge = new RoundRectangle2D.Double(x0, heroY, hi, hi, 22, 22);
        g.setColor(t.primary);
        g.fill(badge);
        Icons.CROWN.draw(g, x0 + hi / 2.0, heroY + hi / 2.0, 36, t.onPrimary);
        g.setFont(Tokens.bold(38));
        g.setColor(t.onSurface);
        FontMetrics hfm = g.getFontMetrics();
        g.drawString(I18n.t("弹棋"), x0 + hi + 18, heroY + hfm.getAscent() + 2);
        g.setFont(Tokens.medium(15));
        g.setColor(t.onSurfaceVariant);
        g.drawString(I18n.t("Physics Chess"), x0 + hi + 18, heroY + hi - 8);

        // ---- 说明
        g.setFont(Tokens.regular(14.5f));
        g.setColor(t.onSurfaceVariant);
        int ly = descY;
        for (String line : descLines) {
            g.drawString(line, x0, ly + 16);
            ly += 22;
        }

        // ---- 选项面板底
        RoundRectangle2D oc = new RoundRectangle2D.Double(x0, optY, cw, optH, 30, 30);
        g.setColor(t.containerLow);
        g.fill(oc);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Tokens.alpha(t.outlineVariant, 0.7));
        g.draw(new RoundRectangle2D.Double(x0 + 0.5, optY + 0.5, cw - 1, optH - 1, 30, 30));

        // 面板内标题
        g.setFont(Tokens.bold(13.5f));
        g.setColor(t.onSurfaceVariant);
        int ix = innerX();
        for (Block b : blocks()) {
            g.drawString(b.caption, ix, b.y + 15);
        }
        // LAN 模式的提示
        if (prefs.mode == GameMode.LAN) {
            int cy = optY + 22 + 24 + 38 + 14;
            g.setFont(Tokens.bold(15f));
            g.setColor(t.onSurface);
            List<String> hint = Wrap.lines(g, I18n.t("同一 Wi-Fi 下联机"), Tokens.bold(15f), innerW());
            for (String line : hint) {
                g.drawString(line, ix, cy + 16);
                cy += 22;
            }
            cy += 6;
            g.setFont(Tokens.regular(13.5f));
            g.setColor(t.onSurfaceVariant);
            List<String> hint2 = Wrap.lines(g, I18n.t("点「创建房间」后，同一网络里的设备会自动看到它；找不到就展开「以 IP 直连」。"), Tokens.regular(13.5f), innerW());
            for (String line : hint2) {
                g.drawString(line, ix, cy + 15);
                cy += 21;
            }
        }

        // 页脚
        g.setFont(Tokens.regular(12.5f));
        g.setColor(Tokens.alpha(t.onSurfaceVariant, 0.85));
        String foot = I18n.t("配色固定 · 与手机版同一套规则与物理");
        int fw = g.getFontMetrics().stringWidth(foot);
        g.drawString(foot, x0 + (cw - fw) / 2, footerY + 13);
        g.dispose();
    }

    /** 把应用图标（圆角方形渐变徽章）画在指定位置。 */
    static void drawBrandBadge(Graphics2D g, Tokens t, double x, double y, int size) {
        java.awt.image.BufferedImage img = Icons.appIcon(64);
        RoundRectangle2D clip = new RoundRectangle2D.Double(x, y, size, size, size * 0.28, size * 0.28);
        java.awt.Shape old = g.getClip();
        g.clip(clip);
        g.drawImage(img, (int) Math.round(x), (int) Math.round(y), size, size, null);
        g.setClip(old);
    }
}
