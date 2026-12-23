package dev.whale.physicschess.ui;

import dev.whale.physicschess.AppFrame;
import dev.whale.physicschess.Prefs;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.i18n.I18n;
import dev.whale.physicschess.net.LanDiscovery;
import dev.whale.physicschess.net.LanDiscovery.LanAdvertiser;
import dev.whale.physicschess.net.LanDiscovery.LanFinder;
import dev.whale.physicschess.net.LanDiscovery.LanRoom;
import dev.whale.physicschess.net.LanMeta;
import dev.whale.physicschess.net.LanSession;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 局域网大厅：昵称、创建房间（UDP 广播自动被发现）、自动发现的房间列表、以 IP 直连兜底。
 */
public class LanView extends JPanel {

    private static final BufferedImage SCRATCH = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
    private static final int NICK_MAX = 10;

    private final AppFrame app;
    private final Prefs prefs;

    private final IconButton backBtn;
    private final M3Button themeBtn;
    private final M3Button langBtn;
    private final M3Field nickField;
    private final M3Button hostBtn;
    private final M3Button cancelBtn;
    private final M3Button refreshBtn;
    private final M3Button ipToggle;
    private final M3Field ipField;
    private final M3Button joinBtn;

    private final LanFinder finder;

    private volatile boolean hosting;
    private volatile boolean connecting;
    private boolean disposed;
    private LanAdvertiser advertiser;
    private final AtomicBoolean hostCancel = new AtomicBoolean(false);
    private Thread hostThread;
    private String status = "";
    private boolean statusError;
    private boolean showIp;
    private List<LanRoom> rooms = List.of();
    private final List<int[]> roomRects = new ArrayList<>();
    private int hoverRoom = -1;
    private int pressedRoom = -1;
    private final String localIp;

    // 布局结果
    private int x0, cw;
    private int topY = 16, topH = 40;
    private int nickCaptionY, nickFieldY, nickFieldH = 46;
    private int hostY, hostH;
    private int descY, descLineH = 21;
    private List<String> hostDescLines = List.of();
    private int ipTextY, hostBtnY, hostBtnH = 48;
    private int statusY = -1;
    private int discHeaderY, roomsStartY;
    private int ipToggleY, ipRowY, ipRowH = 46;

    public LanView(AppFrame app, Prefs prefs) {
        super(null);
        this.app = app;
        this.prefs = prefs;
        setOpaque(false);
        localIp = LanSession.localIpv4();

        backBtn = new IconButton(I18n.t("返回菜单"), Icons.BACK, IconButton.Style.STANDARD);
        backBtn.addActionListener(e -> app.showHome());
        add(backBtn);

        String themeName = switch (prefs.theme) {
            case "light" -> I18n.t("浅色");
            case "dark" -> I18n.t("深色");
            default -> I18n.t("跟随系统");
        };
        themeBtn = new M3Button(I18n.t("外观") + " · " + themeName, M3Button.Kind.OUTLINED, Icons.CONTRAST).compact();
        themeBtn.addActionListener(e -> app.cycleTheme());
        add(themeBtn);
        langBtn = new M3Button(I18n.lang().nativeName(), M3Button.Kind.OUTLINED, Icons.GLOBE).compact();
        langBtn.setToolTipText(I18n.t("语言"));
        langBtn.addActionListener(e -> app.toggleLanguage());
        add(langBtn);

        nickField = new M3Field(I18n.t("留空就是「房主 / 客人」"));
        nickField.setText(prefs.nickname == null ? "" : prefs.nickname);
        ((AbstractDocument) nickField.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr) throws BadLocationException {
                if (string == null) {
                    return;
                }
                fb.insertString(offset, clip(fb.getDocument().getLength() + string.length(), string, attr), attr);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
                int after = fb.getDocument().getLength() - length + (text == null ? 0 : text.length());
                if (after <= NICK_MAX) {
                    fb.replace(offset, length, text, attrs);
                    return;
                }
                // 超出上限时只放能放下的部分
                String cut = text;
                while (cut != null && cut.length() > 0 && fb.getDocument().getLength() - length + cut.length() > NICK_MAX) {
                    cut = cut.substring(0, cut.length() - 1);
                }
                fb.replace(offset, length, cut, attrs);
            }

            private String clip(int after, String string, AttributeSet attr) {
                if (after <= NICK_MAX) {
                    return string;
                }
                return "";
            }
        });
        nickField.getDocument().addDocumentListener(new DocumentListener() {
            private void changed() {
                prefs.nickname = nickField.getText().trim();
                app.savePrefs();
                repaint();
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                changed();
            }
        });
        add(nickField);

        hostBtn = new M3Button(I18n.t("创建房间"), M3Button.Kind.FILLED, Icons.WIFI);
        hostBtn.addActionListener(e -> startHosting());
        add(hostBtn);

        cancelBtn = new M3Button(I18n.t("取消等待"), M3Button.Kind.OUTLINED);
        cancelBtn.setVisible(false);
        cancelBtn.addActionListener(e -> cancelHosting());
        add(cancelBtn);

        refreshBtn = new M3Button(I18n.t("刷新"), M3Button.Kind.TONAL, Icons.REFRESH).compact();
        refreshBtn.addActionListener(e -> finder().poke());
        add(refreshBtn);

        ipToggle = new M3Button(I18n.t("以 IP 直连"), M3Button.Kind.OUTLINED).compact();
        ipToggle.addActionListener(e -> {
            showIp = !showIp;
            ipToggle.setText(I18n.t(showIp ? "隐藏 IP 输入" : "以 IP 直连"));
            revalidate();
            repaint();
        });
        add(ipToggle);

        ipField = new M3Field(I18n.t("房主地址，例如 192.168.1.12"));
        ipField.setVisible(false);
        add(ipField);

        joinBtn = new M3Button(I18n.t("加入房间"), M3Button.Kind.FILLED);
        joinBtn.setVisible(false);
        joinBtn.addActionListener(e -> joinByIp(ipField.getText().trim()));
        add(joinBtn);

        this.finder = new LanFinder(list -> SwingUtilities.invokeLater(() -> updateRooms(list)));
        this.finder.start();

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                pressedRoom = roomAt(e.getX(), e.getY());
                if (pressedRoom >= 0) {
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                int hit = roomAt(e.getX(), e.getY());
                int was = pressedRoom;
                pressedRoom = -1;
                if (was >= 0 && was == hit) {
                    joinRoom(rooms.get(hit));
                }
                repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int hit = roomAt(e.getX(), e.getY());
                if (hit != hoverRoom) {
                    hoverRoom = hit;
                    repaint();
                }
                setCursor(java.awt.Cursor.getPredefinedCursor(
                        hit >= 0 ? java.awt.Cursor.HAND_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverRoom = -1;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private LanFinder finder() {
        return finder;
    }

    private int roomAt(int px, int py) {
        for (int i = 0; i < roomRects.size() && i < rooms.size(); i++) {
            int[] r = roomRects.get(i);
            if (px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3]) {
                return i;
            }
        }
        return -1;
    }

    private void updateRooms(List<LanRoom> list) {
        if (disposed) {
            return;
        }
        List<LanRoom> filtered = new ArrayList<>();
        LanAdvertiser adv = advertiser;
        for (LanRoom r : list) {
            if (hosting && adv != null && r.id().equals(adv.code())) {
                continue; // 自己发出的广播
            }
            filtered.add(r);
        }
        rooms = filtered;
        if (hoverRoom >= rooms.size()) {
            hoverRoom = -1;
        }
        if (pressedRoom >= rooms.size()) {
            pressedRoom = -1;
        }
        revalidate();
        repaint();
    }

    /** 离开这个页面：停掉搜索、取消正在等待/正在连接的网络操作。 */
    public void dispose() {
        disposed = true;
        finder.stop();
        cancelHosting();
        connecting = false;
    }

    // ------------------------------------------------------------ 网络动作

    private String displayNick(String fallbackZh) {
        String n = prefs.nickname == null ? "" : prefs.nickname.trim();
        return n.isEmpty() ? I18n.t(fallbackZh) : n;
    }

    private void startHosting() {
        if (disposed || hosting || connecting) {
            return;
        }
        String myName = displayNick("房主");
        LanMeta meta = new LanMeta(prefs.win == WinCondition.KILL_KING, prefs.bottomMovesFirst, myName);
        hosting = true;
        hostCancel.set(false);
        status = "";
        statusError = false;
        LanAdvertiser adv = new LanAdvertiser(meta, LanSession.PORT);
        advertiser = adv;
        adv.start();
        syncButtons();
        revalidate();
        repaint();
        Thread t = new Thread(() -> {
            try {
                LanSession s = LanSession.hostAndWait(meta, LanSession.PORT, hostCancel::get, app::onLanEvent);
                SwingUtilities.invokeLater(() -> {
                    if (s == null) {
                        return; // 已被取消
                    }
                    if (disposed) {
                        s.send("bye");
                        s.close("bye");
                        return;
                    }
                    stopAdvertiser();
                    hosting = false;
                    app.onLanConnected(s, meta, Side.BOTTOM, myName, null);
                });
            } catch (IOException | RuntimeException e) {
                SwingUtilities.invokeLater(() -> {
                    if (hostCancel.get() || disposed) {
                        return;
                    }
                    stopAdvertiser();
                    hosting = false;
                    status = I18n.hostFailed(e.getMessage() == null ? String.valueOf(e) : e.getMessage());
                    statusError = true;
                    syncButtons();
                    revalidate();
                    repaint();
                });
            }
        }, "pc-lan-host");
        t.setDaemon(true);
        hostThread = t;
        t.start();
    }

    private void cancelHosting() {
        hostCancel.set(true);
        stopAdvertiser();
        if (hosting) {
            hosting = false;
            if (!disposed) {
                syncButtons();
                revalidate();
                repaint();
            }
        }
    }

    private void stopAdvertiser() {
        LanAdvertiser adv = advertiser;
        advertiser = null;
        if (adv != null) {
            adv.stop();
        }
    }

    private void joinRoom(LanRoom room) {
        connect(room.host(), room.port());
    }

    private void joinByIp(String ip) {
        if (ip == null || ip.isBlank()) {
            status = I18n.t("请先填房主的 IP 地址");
            statusError = true;
            repaint();
            return;
        }
        connect(ip.trim(), LanSession.PORT);
    }

    private void connect(String host, int port) {
        if (disposed || hosting || connecting) {
            return;
        }
        String myName = displayNick("客人");
        connecting = true;
        status = I18n.t("正在连接…");
        statusError = false;
        syncButtons();
        revalidate();
        repaint();
        Thread t = new Thread(() -> {
            try {
                LanSession.JoinResult res = LanSession.join(host, port, 4000, myName, app::onLanEvent);
                SwingUtilities.invokeLater(() -> {
                    connecting = false;
                    if (disposed) {
                        res.session().close("bye");
                        return;
                    }
                    status = "";
                    app.onLanConnected(res.session(), res.meta(), Side.TOP, myName, res.meta().hostName());
                });
            } catch (IOException | RuntimeException e) {
                SwingUtilities.invokeLater(() -> {
                    connecting = false;
                    if (disposed) {
                        return;
                    }
                    String detail = e.getMessage() == null || e.getMessage().isBlank()
                            ? I18n.t("确认两台设备在同一个网络、且房主已开房间")
                            : e.getMessage();
                    status = I18n.joinFailed(host, detail);
                    statusError = true;
                    syncButtons();
                    revalidate();
                    repaint();
                });
            }
        }, "pc-lan-join");
        t.setDaemon(true);
        t.start();
    }

    /** 把按钮文字 / 可用状态对齐到当前 hosting / connecting / showIp。 */
    private void syncButtons() {
        boolean busy = hosting || connecting;
        hostBtn.setEnabled(!busy);
        hostBtn.setText(hosting ? I18n.t("等待对手加入…") : I18n.t("创建房间"));
        cancelBtn.setVisible(hosting);
        joinBtn.setEnabled(!busy);
        joinBtn.setText(connecting ? I18n.t("正在连接…") : I18n.t("加入房间"));
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------ 布局

    private static List<String> wrap(String text, Font font, int width) {
        Graphics2D g = (Graphics2D) SCRATCH.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        List<String> lines = Wrap.lines(g, text, font, width);
        g.dispose();
        return lines;
    }

    @Override
    public void doLayout() {
        int W = getWidth();
        int H = getHeight();
        cw = Math.min(880, Math.max(560, W - 48));
        x0 = (W - cw) / 2;

        backBtn.setBounds(x0, topY, 40, 40);
        Dimension lsz = langBtn.getPreferredSize();
        Dimension tsz = themeBtn.getPreferredSize();
        int right = x0 + cw;
        langBtn.setBounds(right - lsz.width, topY + (topH - lsz.height) / 2, lsz.width, lsz.height);
        themeBtn.setBounds(langBtn.getX() - 10 - tsz.width, topY + (topH - tsz.height) / 2, tsz.width, tsz.height);

        int y = topY + topH + 16;
        nickCaptionY = y;
        nickFieldY = y + 22;
        nickField.setBounds(x0, nickFieldY, Math.min(380, cw), nickFieldH);
        y = nickFieldY + nickFieldH + 16;

        // 主机卡
        hostY = y;
        int ix = x0 + 24;
        int iw = cw - 48;
        int cy = hostY + 24;
        cy += 26; // 标题
        hostDescLines = wrap(I18n.t("点「创建房间」后，同一网络里的设备会自动看到它；找不到就展开「以 IP 直连」。"), Tokens.regular(13.5f), iw);
        descY = cy;
        cy += hostDescLines.size() * descLineH + 4;
        ipTextY = cy;
        cy += 20 + 12;
        hostBtnY = cy;
        Dimension hb = hostBtn.getPreferredSize();
        hostBtn.setBounds(ix, hostBtnY, Math.max(180, hb.width), hostBtnH);
        cancelBtn.setBounds(hostBtn.getX() + hostBtn.getWidth() + 12, hostBtnY + (hostBtnH - 48) / 2, 130, 48);
        cy += hostBtnH;
        if (!status.isEmpty()) {
            List<String> sl = wrap(status, Tokens.regular(13f), iw);
            statusY = cy + 10;
            cy += 10 + sl.size() * 19;
        } else {
            statusY = -1;
        }
        hostH = cy + 22 - hostY;
        y = hostY + hostH + 22;

        // 自动发现
        discHeaderY = y;
        Dimension rs = refreshBtn.getPreferredSize();
        refreshBtn.setBounds(x0 + cw - rs.width, discHeaderY - 6, rs.width, 36);
        y += 30;
        roomsStartY = y;
        roomRects.clear();
        if (rooms.isEmpty()) {
            y += 22 + 21 * 2 + 8;
        } else {
            for (int i = 0; i < rooms.size(); i++) {
                roomRects.add(new int[]{x0, roomsStartY + i * 74, cw, 66});
            }
            y = roomsStartY + rooms.size() * 74 - 8;
        }
        y += 18;

        // 以 IP 直连
        ipToggleY = y;
        Dimension it = ipToggle.getPreferredSize();
        ipToggle.setBounds(x0, ipToggleY, it.width, 40);
        y += 40 + 12;
        ipField.setVisible(showIp);
        joinBtn.setVisible(showIp);
        if (showIp) {
            ipRowY = y;
            joinBtn.setBounds(x0 + cw - 140, ipRowY, 140, ipRowH);
            ipField.setBounds(x0, ipRowY, cw - 140 - 12, ipRowH);
            y = ipRowY + ipRowH + 14;
        }
    }

    // ------------------------------------------------------------ 绘制

    @Override
    protected void paintComponent(Graphics gg) {
        Graphics2D g = (Graphics2D) gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Tokens t = Tokens.active;
        g.setColor(t.background);
        g.fillRect(0, 0, getWidth(), getHeight());

        // 标题
        g.setFont(Tokens.bold(22));
        g.setColor(t.onSurface);
        FontMetrics tfm = g.getFontMetrics();
        g.drawString(I18n.t("局域网对战"), x0 + 40 + 12, topY + (topH + tfm.getAscent() - tfm.getDescent()) / 2);

        // 昵称标题
        String nickLabel = I18n.nickLabel(nickField.getText().length(), NICK_MAX);
        g.setFont(Tokens.medium(13.5f));
        g.setColor(t.onSurfaceVariant);
        g.drawString(nickLabel, x0, nickCaptionY + 15);

        // 主机卡
        RoundRectangle2D hc = new RoundRectangle2D.Double(x0, hostY, cw, hostH, 30, 30);
        g.setColor(t.containerLow);
        g.fill(hc);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Tokens.alpha(t.outlineVariant, 0.7));
        g.draw(new RoundRectangle2D.Double(x0 + 0.5, hostY + 0.5, cw - 1, hostH - 1, 30, 30));

        int ix = x0 + 24;
        g.setFont(Tokens.bold(17.5f));
        g.setColor(t.onSurface);
        g.drawString(I18n.t("同一 Wi-Fi 下联机"), ix, hostY + 24 + 19);
        g.setFont(Tokens.regular(13.5f));
        g.setColor(t.onSurfaceVariant);
        int ly = descY;
        for (String line : hostDescLines) {
            g.drawString(line, ix, ly + 15);
            ly += descLineH;
        }
        g.setFont(Tokens.medium(13f));
        g.setColor(t.primary);
        g.drawString(I18n.localIpText(localIp), ix, ipTextY + 15);

        if (statusY >= 0) {
            g.setFont(Tokens.regular(13f));
            g.setColor(statusError ? t.error : t.onSurfaceVariant);
            int sy = statusY;
            for (String line : wrap(status, Tokens.regular(13f), cw - 48)) {
                g.drawString(line, ix, sy + 15);
                sy += 19;
            }
        }

        // 自动发现
        g.setFont(Tokens.bold(15.5f));
        g.setColor(t.onSurface);
        g.drawString(I18n.t("自动发现"), x0, discHeaderY + 16);
        if (!rooms.isEmpty()) {
            FontMetrics dfm = g.getFontMetrics();
            int tw = dfm.stringWidth(I18n.t("自动发现"));
            g.setFont(Tokens.regular(13f));
            g.setColor(t.onSurfaceVariant);
            g.drawString("· " + I18n.discoveredCount(rooms.size()), x0 + tw + 10, discHeaderY + 16);
        }

        if (rooms.isEmpty()) {
            int ey = roomsStartY;
            g.setFont(Tokens.bold(15f));
            g.setColor(t.onSurface);
            g.drawString(I18n.t("没有发现在线房间"), x0, ey + 16);
            g.setFont(Tokens.regular(13.5f));
            g.setColor(t.onSurfaceVariant);
            g.drawString(I18n.searchingHint(), x0, ey + 22 + 16);
            g.drawString(I18n.t("两台设备都要在同一个局域网，且允许访问网络。"), x0, ey + 22 + 21 + 16);
        } else {
            for (int i = 0; i < roomRects.size() && i < rooms.size(); i++) {
                paintRoom(g, t, rooms.get(i), roomRects.get(i), i == hoverRoom, i == pressedRoom);
            }
        }
        g.dispose();
    }

    private void paintRoom(Graphics2D g, Tokens t, LanRoom room, int[] r, boolean hover, boolean press) {
        int rx = r[0], ry = r[1], rw = r[2], rh = r[3];
        RoundRectangle2D shape = new RoundRectangle2D.Double(rx, ry, rw, rh, 22, 22);
        g.setColor(press ? t.containerHighest : hover ? t.containerHigh : t.containerLow);
        g.fill(shape);
        g.setStroke(new BasicStroke(1f));
        g.setColor(Tokens.alpha(t.outlineVariant, 0.75));
        g.draw(new RoundRectangle2D.Double(rx + 0.5, ry + 0.5, rw - 1, rh - 1, 22, 22));

        // 图标徽章
        double bs = 42;
        double bx = rx + 14;
        double by = ry + (rh - bs) / 2.0;
        g.setColor(t.secondaryContainer);
        g.fill(new RoundRectangle2D.Double(bx, by, bs, bs, 13, 13));
        Icons.LAN.draw(g, bx + bs / 2, by + bs / 2, 22, t.onSecondaryContainer);

        g.setFont(Tokens.bold(15.5f));
        g.setColor(t.onSurface);
        g.drawString(I18n.roomTitle(room.name(), room.id()), (float) (bx + bs + 14), ry + 28);

        g.setFont(Tokens.regular(12.5f));
        g.setColor(t.onSurfaceVariant);
        g.drawString(I18n.roomDetail(room.killKing(), room.host()), (float) (bx + bs + 14), ry + 49);

        g.setFont(Tokens.medium(13f));
        g.setColor(t.primary);
        String join = I18n.t("点一下直接加入");
        int jw = g.getFontMetrics().stringWidth(join);
        g.drawString(join, rx + rw - 18 - jw, ry + (rh + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
    }
}
