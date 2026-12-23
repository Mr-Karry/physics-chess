package dev.whale.physicschess.net;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 无界面自测：同一台机器上起一个广告器 + 一个探测器，验证 UDP 广播自动发现能收到对方的 offer。
 *
 * <p>运行（编译完主源码后）：
 * {@code javac -encoding UTF-8 -cp out/classes -d out/test-classes src/test/java/.../LanDiscoveryTest.java}
 * {@code java -cp out/classes;out/test-classes dev.whale.physicschess.net.LanDiscoveryTest}</p>
 */
public final class LanDiscoveryTest {

    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("  PASS  " + name + (detail.isEmpty() ? "" : "  (" + detail + ")"));
        } else {
            failed++;
            System.out.println("  FAIL  " + name + (detail.isEmpty() ? "" : "  (" + detail + ")"));
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("== LanDiscoveryTest ==");

        final List<List<LanDiscovery.LanRoom>> snapshots = new CopyOnWriteArrayList<>();
        LanMeta meta = new LanMeta(true, false, "TestRoom");
        LanDiscovery.LanAdvertiser adv = new LanDiscovery.LanAdvertiser(meta, 47800);
        String code = adv.code();
        check("房间号是 4 位小写字母数字", code.matches("[2-9a-z]{4}"), code);

        adv.start();
        Thread.sleep(300);
        check("广告器在监听", adv.isRunning(), "");

        LanDiscovery.LanFinder finder = new LanDiscovery.LanFinder(list -> snapshots.add(new ArrayList<>(list)));
        finder.start();

        List<LanDiscovery.LanRoom> rooms = List.of();
        long deadline = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < deadline) {
            rooms = finder.rooms();
            if (!rooms.isEmpty()) break;
            Thread.sleep(100);
        }
        check("6 秒内发现到了房间", !rooms.isEmpty(), "收到 " + rooms.size() + " 个");
        LanDiscovery.LanRoom room = rooms.isEmpty() ? null : rooms.get(0);
        if (room != null) {
            check("房间号一致", code.equals(room.id()), room.id());
            check("房主昵称一致", "TestRoom".equals(room.name()), room.name());
            check("TCP 端口一致", room.port() == 47800, String.valueOf(room.port()));
            check("规则随 offer 带过来 (擒王)", room.killKing(), "");
            check("先手设置一致（bottomFirst=false）", !room.bottomFirst(), "");
            check("主机地址非空", room.host() != null && !room.host().isEmpty(), room.host());
        }
        check("onChange 至少被触发一次", !snapshots.isEmpty(), snapshots.size() + " 次");

        // 停掉广告器后，房间应在 TTL（5s）内从列表里消失
        adv.stop();
        Thread.sleep(150);
        check("广告器已停止", !adv.isRunning(), "");
        long expireDeadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < expireDeadline && !finder.rooms().isEmpty()) {
            Thread.sleep(150);
        }
        check("广告器停止后房间过期消失", finder.rooms().isEmpty(), "");

        finder.stop();
        Thread.sleep(150);
        check("探测器已停止", !finder.isRunning(), "");

        // 再启动一次广告器，同一个 finder 应能重新发现（模拟 "刷新"）
        finder = new LanDiscovery.LanFinder(l -> { });
        LanDiscovery.LanAdvertiser adv2 = new LanDiscovery.LanAdvertiser(meta, 47800, "ab12");
        adv2.start();
        Thread.sleep(250);
        finder.start();
        long again = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < again && finder.rooms().isEmpty()) Thread.sleep(100);
        check("重新启动后再次发现", !finder.rooms().isEmpty(),
                finder.rooms().isEmpty() ? "" : finder.rooms().get(0).name());
        adv2.stop();
        finder.stop();

        System.out.println("== 结果: " + passed + " 通过, " + failed + " 失败 ==");
        if (failed > 0) System.exit(1);
        System.exit(0);
    }

    private LanDiscoveryTest() {
    }
}
