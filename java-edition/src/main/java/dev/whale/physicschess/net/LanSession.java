package dev.whale.physicschess.net;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/**
 * 一条局域网连接。协议是「一行一条 JSON」：
 *
 * <pre>
 * {"t":"hello","v":1,"name":"Pixel 7","kk":1,"bf":1}
 * {"t":"shot","id":12,"dx":1.4,"dy":-3.2}
 * {"t":"state","s":"1|0|0|b|0|-|..."}
 * {"t":"resign"}
 * {"t":"rematch"}
 * {"t":"bye"}
 * </pre>
 *
 * <p>不做帧同步：<b>谁出手谁权威</b> —— 出手方在棋子停稳后发一条 {@link LanEvent.RemoteState}，
 * 对端直接用它覆盖自己的局面，误差不会累积。</p>
 *
 * <p>这个类只依赖 {@code java.net}，Android 和 Windows 桌面版编的是同一份协议、</p>
 */
public final class LanSession {

    public static final int PORT = 47800;
    public static final int PROTOCOL = 1;

    private final Socket socket;
    private final boolean isHost;
    private final BufferedReader reader;
    private final BufferedWriter writer;
    private final ExecutorService writerPool;
    private final Thread readerThread;
    private final LanListener listener;
    private final AtomicBoolean leftNotified = new AtomicBoolean(false);

    private volatile boolean closed = false;

    private LanSession(Socket socket, boolean isHost, BufferedReader existingReader, LanListener listener) throws IOException {
        this.socket = socket;
        this.isHost = isHost;
        this.reader = existingReader != null
                ? existingReader
                : new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        this.listener = listener == null ? e -> { } : listener;
        this.writerPool = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "physics-lan-writer");
            t.setDaemon(true);
            return t;
        });
        this.readerThread = new Thread(this::readLoop, "physics-lan-reader");
        this.readerThread.setDaemon(true);
        this.readerThread.start();
    }

    public boolean isHost() {
        return isHost;
    }

    public boolean isClosed() {
        return closed;
    }

    public void send(String line) {
        if (closed) {
            return;
        }
        writerPool.execute(() -> write(line));
    }

    public void sendShot(int pieceId, float dx, float dy) {
        send(Json.obj("t", "shot", "id", pieceId, "dx", dx, "dy", dy));
    }

    public void sendState(String state) {
        send(Json.obj("t", "state", "s", state));
    }

    public void sendResign() {
        send("{\"t\":\"resign\"}");
    }

    public void sendRematch() {
        send("{\"t\":\"rematch\"}");
    }

    /**
     * 主动关闭连接。先发 bye 再断开，最后通知一次 {@link LanEvent.PeerLeft}。
     * 重复调用是安全的。
     */
    public void close(String reason) {
        if (closed) {
            return;
        }
        // bye 要在 closed 置位之前发出去，否则 write() 自己会提前 return
        try {
            writeRaw("{\"t\":\"bye\"}");
        } catch (RuntimeException ignored) {
            // 对端可能已经断了，忽略
        }
        closed = true;
        try {
            socket.close();
        } catch (IOException ignored) {
            // ignore
        }
        writerPool.shutdownNow();
        try {
            writerPool.awaitTermination(200, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        notifyLeft(reason);
    }

    private void notifyLeft(String reason) {
        if (leftNotified.compareAndSet(false, true)) {
            listener.onEvent(new LanEvent.PeerLeft(reason == null ? "已断开" : reason));
        }
    }

    private void write(String line) {
        if (closed) {
            return;
        }
        try {
            writeRaw(line);
        } catch (RuntimeException e) {
            log("写入失败", e);
            close("连接已断开");
        }
    }

    private void writeRaw(String line) {
        synchronized (writer) {
            try {
                writer.write(line);
                writer.write("\n");
                writer.flush();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private void readLoop() {
        try {
            while (!closed) {
                String line = reader.readLine();
                if (line == null) {
                    break;
                }
                if (line.isBlank()) {
                    continue;
                }
                handle(line);
            }
            if (!closed) {
                close("对手断开了连接");
            }
        } catch (IOException e) {
            if (!closed) {
                log("读取失败", e);
                close("对手断开了连接");
            }
        }
    }

    private void handle(String line) {
        Map<String, Object> json = Json.parse(line);
        if (json == null) {
            return;
        }
        String t = Json.str(json, "t");
        switch (t) {
            case "hello" -> listener.onEvent(new LanEvent.PeerJoined(Json.str(json, "name", "对手")));
            case "shot" -> {
                int id = Json.intVal(json, "id", -1);
                if (id < 0) {
                    return;
                }
                listener.onEvent(new LanEvent.RemoteShot(
                        id,
                        (float) Json.dbl(json, "dx", 0.0),
                        (float) Json.dbl(json, "dy", 0.0)));
            }
            case "state" -> {
                String s = Json.str(json, "s");
                if (!s.isEmpty()) {
                    listener.onEvent(new LanEvent.RemoteState(s));
                }
            }
            case "resign" -> listener.onEvent(new LanEvent.RemoteResigned());
            case "rematch" -> listener.onEvent(new LanEvent.RemoteRematch());
            case "bye" -> close("对手退出了对局");
            default -> {
                // 未知消息类型：忽略，保持向前兼容
            }
        }
    }

    private static void log(String msg, Throwable e) {
        System.out.println("[LanSession] " + msg + (e == null || e.getMessage() == null ? "" : ": " + e.getMessage()));
    }

    // ------------------------------------------------------------------ 工厂

    private static String helloJson(LanMeta meta) {
        return Json.obj(
                "t", "hello",
                "v", PROTOCOL,
                "name", meta.hostName(),
                "kk", meta.killKing() ? 1 : 0,
                "bf", meta.bottomFirst() ? 1 : 0);
    }

    private static LanMeta parseHello(String line) {
        if (line == null) {
            return null;
        }
        Map<String, Object> json = Json.parse(line);
        if (json == null || !"hello".equals(Json.str(json, "t"))) {
            return null;
        }
        return new LanMeta(
                Json.intVal(json, "kk", 1) == 1,
                Json.intVal(json, "bf", 1) == 1,
                Json.str(json, "name", "房主"));
    }

    /**
     * 房主等待客人连进来（阻塞调用，请放在工作线程里）。
     *
     * @param meta      开局参数，连上后先发给客人
     * @param port      TCP 端口
     * @param cancelled 取消信号：界面点「取消等待」时把它置为 true，最多 400ms 后这里返回 null
     * @return 连上后的会话；被取消则返回 null
     */
    public static LanSession hostAndWait(LanMeta meta, int port, BooleanSupplier cancelled, LanListener listener) throws IOException {
        ServerSocket server = new ServerSocket();
        try {
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(port));
            server.setSoTimeout(400);
            Socket socket = null;
            while (socket == null) {
                if (cancelled != null && cancelled.getAsBoolean()) {
                    return null;
                }
                try {
                    socket = server.accept();
                } catch (SocketTimeoutException ignored) {
                    // 继续轮询取消信号
                }
            }
            socket.setTcpNoDelay(true);
            LanSession session = new LanSession(socket, true, null, listener);
            session.send(helloJson(meta));
            return session;
        } finally {
            try {
                server.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }

    /**
     * 客人：连到房主，先自报家门，再读第一条 hello 拿到规则。
     *
     * @return 会话 + 房主发来的开局参数
     */
    public static JoinResult join(String host, int port, int timeoutMs, String myName, LanListener listener) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host.trim(), port), timeoutMs);
            socket.setTcpNoDelay(true);
            // 先自报家门，房主才知道对手叫什么
            String hello = Json.obj(
                    "t", "hello",
                    "v", PROTOCOL,
                    "name", myName == null ? "客人" : myName,
                    "kk", 1,
                    "bf", 1);
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            out.write(hello);
            out.write("\n");
            out.flush();
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            socket.setSoTimeout(timeoutMs);
            LanMeta meta = parseHello(reader.readLine());
            socket.setSoTimeout(0);
            if (meta == null) {
                throw new IOException("对方不是弹棋的房主");
            }
            return new JoinResult(new LanSession(socket, false, reader, listener), meta);
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // ignore
            }
            throw e;
        }
    }

    /** 客人加入成功后的返回值。 */
    public record JoinResult(LanSession session, LanMeta meta) {
    }

    // ------------------------------------------------------------------ 地址

    /** 本机的局域网 IPv4，取不到就返回 null。 */
    public static String localIpv4() {
        try {
            String[] virtualHints = {
                    "vethernet", "wsl", "hyper-v", "vmware", "virtualbox",
                    "radmin", "tailscale", "zerotier", "tap", "tun", "docker", "loopback"
            };
            String best = null;
            int bestScore = Integer.MIN_VALUE;
            Enumeration<NetworkInterface> nis = NetworkInterface.getNetworkInterfaces();
            if (nis == null) {
                return null;
            }
            for (NetworkInterface ni : Collections.list(nis)) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (Inet4Address addr : Collections.list(ni.getInetAddresses()).stream()
                        .filter(a -> a instanceof Inet4Address)
                        .map(a -> (Inet4Address) a)
                        .toList()) {
                    if (!addr.isSiteLocalAddress() || addr.isLoopbackAddress()) {
                        continue;
                    }
                    int score = scoreInterface(ni.getName(), addr, virtualHints);
                    if (score > bestScore) {
                        bestScore = score;
                        best = addr.getHostAddress();
                    }
                }
            }
            return best;
        } catch (Exception e) {
            return null;
        }
    }

    /** 越大越像「玩家真正在用的那块网卡」。 */
    private static int scoreInterface(String name, Inet4Address addr, String[] virtualHints) {
        String n = name == null ? "" : name.toLowerCase();
        boolean virtual = false;
        for (String hint : virtualHints) {
            if (n.contains(hint)) {
                virtual = true;
                break;
            }
        }
        byte[] raw = addr.getAddress();
        int b0 = raw[0] & 0xFF;
        int b1 = raw[1] & 0xFF;
        int subnetScore;
        if (b0 == 192 && b1 == 168) {
            subnetScore = 30;
        } else if (b0 == 10) {
            subnetScore = 20;
        } else if (b0 == 172 && b1 >= 16 && b1 <= 31) {
            subnetScore = 15;
        } else {
            subnetScore = 0;
        }
        return subnetScore + (virtual ? -50 : 0);
    }

    /** 所有网卡的 IPv4（给「以 IP 直连」的输入框做提示用，暂时没用到也不删）。 */
    public static List<String> allLocalIpv4() {
        try {
            return Collections.list(NetworkInterface.getNetworkInterfaces()).stream()
                    .filter(ni -> {
                        try {
                            return ni.isUp() && !ni.isLoopback();
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .flatMap(ni -> Collections.list(ni.getInetAddresses()).stream())
                    .filter(a -> a instanceof Inet4Address)
                    .map(a -> a.getHostAddress())
                    .distinct()
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }
}
