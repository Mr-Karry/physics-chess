package dev.whale.physicschess.core;

/**
 * 无界面自测：核心引擎的开局、出手、物理停稳、局面序列化。
 * 运行：{@code java -cp out/classes;out/test-classes dev.whale.physicschess.core.EngineSmokeTest}
 */
public final class EngineSmokeTest {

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

    public static void main(String[] args) {
        System.out.println("== EngineSmokeTest ==");

        GameEngine g = new GameEngine(GameMode.VS_HUMAN, WinCondition.KILL_KING, Difficulty.NORMAL, 1, true);
        check("开局 32 颗棋子", g.pieces().size() == 32, String.valueOf(g.pieces().size()));
        check("开局已静止", g.isSettled(), "");
        check("下方先手", g.activeSide() == Side.BOTTOM, g.activeSide().name());
        check("底部 16 子都活着", g.totalAlive(Side.BOTTOM) == 16, String.valueOf(g.totalAlive(Side.BOTTOM)));

        Piece pawn = null;
        for (Piece p : g.piecesOf(Side.BOTTOM)) {
            if (p.type() == PieceType.PAWN && Math.abs(p.x - 4.5f) < 0.01f) {
                pawn = p;
            }
        }
        check("找到 (4.5, 6.5) 的兵", pawn != null, pawn == null ? "" : "x=" + pawn.x + " y=" + pawn.y);

        boolean tooShort = g.shoot(pawn, 0.05f, 0f);
        check("拖得太短不出手", !tooShort, "");
        boolean ok = g.shoot(pawn, 0f, -3f);
        check("向上满力出手成功", ok, "");
        check("出手后立刻换手", g.activeSide() == Side.TOP, g.activeSide().name());
        check("未停稳时不能出手", !g.canAct(Side.TOP), "");
        boolean wrongSide = g.shoot(pawn, 0f, 3f);
        check("出手者不能再动（不是他的回合）", !wrongSide, "");

        long now = 0;
        float before = pawn.y;
        int steps = 0;
        for (int i = 0; i < 900 && !g.isSettled(); i++) {
            g.tick(0.016f, now);
            now += 16;
            steps++;
        }
        check("物理在 15 秒内停稳", g.isSettled(), "steps=" + steps);
        check("兵确实向前滑了", pawn.y < before - 0.5f, "y " + before + " -> " + pawn.y);
        check("滑行距离在合理范围（不超过 6 格）", before - pawn.y < 6f, String.valueOf(before - pawn.y));

        String state = g.exportState();
        GameEngine h = new GameEngine(GameMode.VS_HUMAN, WinCondition.KILL_KING, Difficulty.NORMAL, 99, false);
        boolean applied = h.applyState(state);
        check("exportState → applyState 成功", applied, "(" + state.length() + " 字符)");
        check("导入后手方一致", h.activeSide() == g.activeSide(), h.activeSide().name());
        check("导入后棋子数一致", h.pieces().size() == g.pieces().size(), "");
        check("导入后分值一致", h.scoreP1() == g.scoreP1() && h.scoreP2() == g.scoreP2(), "");
        Piece hp = null;
        for (Piece p : h.pieces()) {
            if (p.id() == pawn.id()) hp = p;
        }
        check("导入后同一颗兵位置一致", hp != null && Math.abs(hp.x - pawn.x) < 0.01f && Math.abs(hp.y - pawn.y) < 0.01f, "");

        check("坏数据被拒绝而不是抛异常", !h.applyState("not a state"), "");

        System.out.println("== 结果: " + passed + " 通过, " + failed + " 失败 ==");
        if (failed > 0) System.exit(1);
        System.exit(0);
    }

    private EngineSmokeTest() {
    }
}
