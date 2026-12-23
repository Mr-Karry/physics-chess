package dev.whale.physicschess.ui;

import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * 覆盖在页面之上的模态面板：半透明遮罩 + 居中圆角卡片 + 标题 / 正文 / 纵向按钮列。
 * 用法：把它作为父容器的最后一个子组件（null 布局），调用 {@link #open()} 铺满父容器即可。
 */
public class Sheet extends JPanel {

    private static final int BTN_H = 46;
    private static final int BTN_GAP = 10;
    private static final int PAD = 28;
    private static final int TITLE_H = 36;
    private static final int BODY_LINE_H = 22;
    private static final int GAP_TITLE_BODY = 10;
    private static final int GAP_BODY_BUTTONS = 24;
    private static final BufferedImage SCRATCH = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);

    private String title = "";
    private String body = "";
    private final List<M3Button> buttons = new ArrayList<>();
    private Runnable onDismiss;

    // 由 measure() 计算，paint 与 doLayout 共用同一份结果
    private final List<String> bodyLines = new ArrayList<>();
    private int cardX;
    private int cardY;
    private int cardW;
    private int cardH;

    public Sheet() {
        super(null);
        setOpaque(false);
        setVisible(false);
        setFocusable(true);
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "dismiss");
        getActionMap().put("dismiss", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (onDismiss != null) {
                    onDismiss.run();
                }
            }
        });
    }

    public Sheet title(String t) {
        title = t;
        return this;
    }

    public Sheet body(String b) {
        body = b;
        return this;
    }

    public Sheet onDismiss(Runnable r) {
        onDismiss = r;
        return this;
    }

    public Sheet action(String label, M3Button.Kind kind, Runnable run) {
        M3Button b = new M3Button(label, kind);
        b.setFocusPainted(false);
        b.addActionListener(e -> run.run());
        buttons.add(b);
        add(b);
        return this;
    }

    /** 让面板铺满父容器并显示。 */
    public void open() {
        if (getParent() != null) {
            setBounds(0, 0, getParent().getWidth(), getParent().getHeight());
        }
        measure();
        setVisible(true);
        doLayout();
        repaint();
        if (!buttons.isEmpty()) {
            buttons.get(0).requestFocusInWindow();
        } else {
            requestFocusInWindow();
        }
    }

    public void close() {
        setVisible(false);
        repaint();
    }

    public boolean isOpen() {
        return isVisible();
    }

    /** 面板被外部改了尺寸或语言后调用：重新测量并排按钮。 */
    public void reflow() {
        measure();
        doLayout();
        repaint();
    }

    private void measure() {
        int w = getWidth() > 0 ? getWidth() : 420;
        int h = getHeight() > 0 ? getHeight() : 600;
        cardW = Math.min(440, Math.max(280, w - 48));
        Graphics2D g = (Graphics2D) SCRATCH.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        bodyLines.clear();
        bodyLines.addAll(Wrap.lines(g, body, Tokens.regular(14.5f), cardW - PAD * 2));
        g.dispose();
        int bodyBlock = bodyLines.isEmpty() ? 0 : GAP_TITLE_BODY + bodyLines.size() * BODY_LINE_H;
        int btnBlock = buttons.isEmpty() ? 0 : GAP_BODY_BUTTONS + buttons.size() * BTN_H + (buttons.size() - 1) * BTN_GAP;
        int natural = PAD + TITLE_H + bodyBlock + btnBlock + PAD - 2;
        cardH = Math.min(natural, h - 24);
        cardX = (w - cardW) / 2;
        cardY = (h - cardH) / 2;
    }

    @Override
    public void doLayout() {
        measure();
        int inner = cardW - PAD * 2;
        int bodyBlock = bodyLines.isEmpty() ? 0 : GAP_TITLE_BODY + bodyLines.size() * BODY_LINE_H;
        int btnTop = cardY + PAD + TITLE_H + bodyBlock + (buttons.isEmpty() ? 0 : GAP_BODY_BUTTONS);
        for (int i = 0; i < buttons.size(); i++) {
            int y = btnTop + i * (BTN_H + BTN_GAP);
            buttons.get(i).setBounds(cardX + PAD, y, inner, BTN_H);
        }
    }

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        g.setColor(new Color(0, 0, 0, 130));
        g.fillRect(0, 0, getWidth(), getHeight());
        // 阴影 + 卡片
        g.setColor(new Color(0, 0, 0, 46));
        g.fill(new RoundRectangle2D.Double(cardX, cardY + 5, cardW, cardH, 32, 32));
        g.setColor(t.containerHigh);
        g.fill(new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, 32, 32));
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(Tokens.alpha(t.outlineVariant, 0.7));
        g.draw(new RoundRectangle2D.Double(cardX + 0.6, cardY + 0.6, cardW - 1.2, cardH - 1.2, 32, 32));

        g.setFont(Tokens.bold(24));
        g.setColor(t.onSurface);
        FontMetrics tfm = g.getFontMetrics();
        g.drawString(title, cardX + PAD, cardY + PAD + tfm.getAscent());

        g.setFont(Tokens.regular(14.5f));
        g.setColor(t.onSurfaceVariant);
        int ly = cardY + PAD + TITLE_H + GAP_TITLE_BODY;
        for (String line : bodyLines) {
            g.drawString(line, cardX + PAD, ly + 16);
            ly += BODY_LINE_H;
        }
        g.dispose();
    }
}
