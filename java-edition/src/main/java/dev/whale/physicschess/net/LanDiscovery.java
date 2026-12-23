package dev.whale.physicschess.net;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

/**
 * UDP 广播自动发现。
 *
 * <p>设计成「<b>谁在等，谁应答</b>」的探测 / 应答模型，不依赖被动监听广播：</p>
 * <ul>
 *   <li>客人（{@link LanFinder}）每 1.2 秒往广播地址的 {@link #DISCOVERY_PORT} 发一条 probe，
 *       probe 里带 {@code reply=<自己的端口>}，然后在自己这个<b>临时端口</b>上收应答；</li>
 *   <li>房主（{@link LanAdvertiser}）绑定 {@link #DISCOVERY_PORT}，收到 probe 就按 probe 的
 *       来源地址 + {@code reply} 端口<b>单播</b>回一条 offer。</li>
 * </ul>
 *
 * <p>为什么不让客人绑固定端口：同一台机器上可能同时开着两个实例 / 另一个工具，
 * Windows 的 UDP {@code SO_REUSEADDR} 只会让一个 socket 收到包，固定端口会互相抢。
 * 临时端口各收各的，天然不冲突。</p>
 */
public final class LanDiscovery {

    /** 房主收 probe 的端口。 */
    public static final int DISCOVERY_PORT = 47801;

    /** 旧版固定监听端口，现在不再使用（客人改成临时端口收应答），仅为兼容保留。 */
    @Deprecated
    public static final int WATCH_PORT = 47802;

    public static final int PROTOCOL = 1;

    /** 超过这个时间没再听到，就从列表里消失。 */
    public static final long ROOM_TTL_MS = 5000L;

    public static final long PROBE_INTERVAL_MS = 1200L;

    private static final String CODE_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";
    private static final Random RANDOM = new Random();

    private LanDiscovery() {
    }

    public static String newRoomCode() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    /** 本机所有可能的广播地址（按网卡算）+ 全局广播。 */
    public static List<InetAddress> broadcastTargets() {
        Set<InetAddress> out = new LinkedHashSet<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress b = ia.getBroadcast();
                    if (b instanceof Inet4Address) {
                        out.add(b);
                    }
                }
            }
        } catch (Exception ignored) {
            // 取不到网卡时退化到全局广播
        }
        try {
            out.add(InetAddress.getByName("255.255.255.255"));
        } catch (Exception ignored) {
            // ignore
        }
        return new ArrayList<>(out);
    }

    static DatagramSocket udpSocket(int port) throws SocketException {
        DatagramSocket socket = new DatagramSocket(null);
        socket.setReuseAddress(true);
        socket.setBroadcast(true);
        socket.bind(new InetSocketAddress(port));
        socket.setSoTimeout(400);
        return socket;
    }

    // ------------------------------------------------------------------

    /** 被自动发现到的一个房间。 */
    public record LanRoom(String id, String name, String host, int port,
                          boolean killKing, boolean bottomFirst, long seenAtMs) {
    }

    /** 房主侧：在 {@link #DISCOVERY_PORT} 上应答 probe。 */
    public static final class LanAdvertiser {
        private final LanMeta meta;
        private final int tcpPort;
        private final String code;
        private volatile boolean running = false;
        private volatile DatagramSocket socket;
        private Thread thread;

        public LanAdvertiser(LanMeta meta, int tcpPort) {
            this(meta, tcpPort, newRoomCode());
        }

        public LanAdvertiser(LanMeta meta, int tcpPort, String code) {
            this.meta = meta;
            this.tcpPort = tcpPort;
            this.code = code;
        }

        public String code() {
            return code;
        }

        public boolean isRunning() {
            return running;
        }

        public void start() {
            if (running) {
                return;
            }
            running = true;
            thread = new Thread(this::loop, "physics-lan-advertiser");
            thread.setDaemon(true);
            thread.start();
        }

        public void stop() {
            running = false;
            DatagramSocket s = socket;
            if (s != null) {
                s.close();
            }
            Thread t = thread;
            if (t != null) {
                t.interrupt();
            }
            thread = null;
        }

        private String offerJson() {
            return Json.obj(
                    "t", "offer",
                    "v", PROTOCOL,
                    "id", code,
                    "name", meta.hostName(),
                    "port", tcpPort,
                    "kk", meta.killKing() ? 1 : 0,
                    "bf", meta.bottomFirst() ? 1 : 0);
        }

        private void loop() {
            DatagramSocket s;
            try {
                s = udpSocket(DISCOVERY_PORT);
            } catch (Exception e) {
                running = false;
                return;
            }
            socket = s;
            try {
                byte[] buf = new byte[512];
                while (running) {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    try {
                        s.receive(packet);
                    } catch (SocketTimeoutException e) {
                        continue;
                    } catch (Exception e) {
                        break;
                    }
                    String text = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                    Map<String, Object> json = Json.parse(text);
                    if (json == null || !"probe".equals(Json.str(json, "t"))) {
                        continue;
                    }
                    // 单播回一条 offer：地址用 probe 的源地址（多网卡也不会给错 IP），
                    // 端口用 probe 里指定的应答端口（老客户端没有就回它自己的源端口）
                    int replyPort = Json.intVal(json, "reply", packet.getPort());
                    byte[] reply = offerJson().getBytes(StandardCharsets.UTF_8);
                    try {
                        s.send(new DatagramPacket(reply, reply.length, packet.getAddress(), replyPort));
                    } catch (Exception ignored) {
                        // 发送失败就当这个包丢了，等下一轮 probe
                    }
                }
            } finally {
                try {
                    s.close();
                } catch (Exception ignored) {
                    // ignore
                }
                socket = null;
                running = false;
            }
        }
    }

    // ------------------------------------------------------------------

    /** 客人侧：广播 probe，收集 offer，维护一个会自己过期的房间列表。 */
    public static final class LanFinder {
        private final Consumer<List<LanRoom>> onChange;
        private volatile List<LanRoom> rooms = List.of();
        private volatile boolean running = false;
        private volatile boolean pokeRequested = false;
        private volatile DatagramSocket socket;
        private Thread thread;

        /** @param onChange 房间列表变化时回调（后台线程触发） */
        public LanFinder(Consumer<List<LanRoom>> onChange) {
            this.onChange = onChange == null ? l -> { } : onChange;
        }

        public List<LanRoom> rooms() {
            return rooms;
        }

        public boolean isRunning() {
            return running;
        }

        public void start() {
            if (running) {
                return;
            }
            running = true;
            thread = new Thread(this::loop, "physics-lan-finder");
            thread.setDaemon(true);
            thread.start();
        }

        public void stop() {
            running = false;
            DatagramSocket s = socket;
            if (s != null) {
                s.close();
            }
            Thread t = thread;
            if (t != null) {
                t.interrupt();
            }
            thread = null;
            if (!rooms.isEmpty()) {
                rooms = List.of();
                onChange.accept(rooms);
            }
        }

        /** 立刻再发一轮 probe（「刷新」按钮）。 */
        public void poke() {
            if (running) {
                pokeRequested = true;
            }
        }

        private void loop() {
            DatagramSocket s;
            try {
                s = udpSocket(0);
            } catch (Exception e) {
                running = false;
                return;
            }
            socket = s;
            Map<String, LanRoom> found = new LinkedHashMap<>();
            try {
                long lastProbe = 0L;
                byte[] buf = new byte[512];
                while (running) {
                    long now = System.currentTimeMillis();
                    if (now - lastProbe >= PROBE_INTERVAL_MS || pokeRequested) {
                        pokeRequested = false;
                        probe(s);
                        lastProbe = now;
                    }
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    try {
                        s.receive(packet);
                    } catch (SocketTimeoutException ignored) {
                        // 正常，继续下一轮判断有没有要重发 probe / 清理过期房间
                    } catch (Exception e) {
                        break;
                    }
                    if (packet.getLength() <= 0) {
                        continue;
                    }
                    String text = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
                    Map<String, Object> json = Json.parse(text);
                    if (json != null && "offer".equals(Json.str(json, "t"))) {
                        String host = packet.getAddress() == null ? "" : packet.getAddress().getHostAddress();
                        int pct = host.indexOf('%');
                        if (pct >= 0) {
                            host = host.substring(0, pct);
                        }
                        int port = Json.intVal(json, "port", LanSession.PORT);
                        String id = Json.str(json, "id", "");
                        if (id.isEmpty()) {
                            id = host + ":" + port;
                        }
                        if (!host.isEmpty()) {
                            found.put(id, new LanRoom(
                                    id,
                                    Json.str(json, "name", "房主"),
                                    host,
                                    port,
                                    Json.intVal(json, "kk", 1) == 1,
                                    Json.intVal(json, "bf", 1) == 1,
                                    System.currentTimeMillis()));
                        }
                    }
                    long cutoff = System.currentTimeMillis() - ROOM_TTL_MS;
                    found.entrySet().removeIf(e -> e.getValue().seenAtMs() < cutoff);
                    List<LanRoom> list = new ArrayList<>(found.values());
                    list.sort(Comparator.comparing(LanRoom::name));
                    if (!list.equals(rooms)) {
                        rooms = list;
                        onChange.accept(list);
                    }
                    try {
                        Thread.sleep(20);
                    } catch (InterruptedException e) {
                        if (!running) {
                            break;
                        }
                    }
                }
            } finally {
                try {
                    s.close();
                } catch (Exception ignored) {
                    // ignore
                }
                socket = null;
                running = false;
                if (!rooms.isEmpty()) {
                    rooms = List.of();
                    onChange.accept(rooms);
                }
            }
        }

        private void probe(DatagramSocket s) {
            String json = Json.obj(
                    "t", "probe",
                    "v", PROTOCOL,
                    "reply", s.getLocalPort());
            byte[] payload = json.getBytes(StandardCharsets.UTF_8);
            for (InetAddress target : broadcastTargets()) {
                try {
                    s.send(new DatagramPacket(payload, payload.length, target, DISCOVERY_PORT));
                } catch (Exception ignored) {
                    // 某个网卡发不出去不影响其它网卡
                }
            }
        }
    }
}
