package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 弹棋的核心引擎：规则、圆形刚体物理、AI 与局面序列化。
 *
 * <p>它不依赖任何界面库（没有 Swing / Android 的 import），
 * 所以单元测试可以直接 new 一个引擎在控制台里跑；
 * 这也是整个项目里最适合作为「面向对象设计」展示的部分：
 * {@link Piece} 是不可变身份的实体，{@link PieceType} 携带每种棋子的数值，
 * {@link GameEngine} 只负责编排这些对象之间的相互作用。</p>
 *
 * <p>玩法一句话：拖拽己方棋子、松手给它一个初速度，棋子互相碰撞传递动量，
 * 只有<b>整个滑出棋盘</b>才出局；按原版分值给对方加分。</p>
 */
public class GameEngine {

    // ------------------------------------------------------------------ 配置

    private final GameMode mode;
    private final WinCondition winCondition;
    private final Difficulty difficulty;
    private final int seed;
    private final boolean bottomMovesFirst;

    // ------------------------------------------------------------------ 状态

    private final List<Piece> pieces = new ArrayList<>(32);
    private final Random random;
    private final List<KillFx> killFx = new ArrayList<>();
    private final List<FallFx> falls = new ArrayList<>();

    private Side activeSide = Side.BOTTOM;
    private int scoreP1 = 0;
    private int scoreP2 = 0;
    private boolean over = false;
    private Side winner = null;
    private boolean draw = false;
    private int shotStamp = 0;
    private Side lastShotBy = Side.BOTTOM;
    private float stillTime = 0f;
    private String status = "";
    private String endNote = null;

    public GameEngine(GameMode mode, WinCondition winCondition, Difficulty difficulty) {
        this(mode, winCondition, difficulty, new Random().nextInt(), true);
    }

    public GameEngine(GameMode mode, WinCondition winCondition, Difficulty difficulty, int seed, boolean bottomMovesFirst) {
        this.mode = mode;
        this.winCondition = winCondition;
        this.difficulty = difficulty;
        this.seed = seed;
        this.bottomMovesFirst = bottomMovesFirst;
        this.random = new Random(seed);
        reset();
    }

    // ------------------------------------------------------------------ 访问器

    public GameMode mode() {
        return mode;
    }

    public WinCondition winCondition() {
        return winCondition;
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    public boolean bottomMovesFirst() {
        return bottomMovesFirst;
    }

    public List<Piece> pieces() {
        return pieces;
    }

    public List<KillFx> killFx() {
        return killFx;
    }

    public List<FallFx> falls() {
        return falls;
    }

    public Side activeSide() {
        return activeSide;
    }

    public int scoreP1() {
        return scoreP1;
    }

    public int scoreP2() {
        return scoreP2;
    }

    public boolean isOver() {
        return over;
    }

    public Side winner() {
        return winner;
    }

    public boolean isDraw() {
        return draw;
    }

    public int shotStamp() {
        return shotStamp;
    }

    public Side lastShotBy() {
        return lastShotBy;
    }

    public String status() {
        return status;
    }

    /** 认输 / 对手掉线这类「非物理」结束语（中文原文 key）；物理分胜负时为 null。 */
    public String endNote() {
        return endNote;
    }

    // ------------------------------------------------------------------ 开局 / 重置

    public void reset() {
        pieces.clear();
        killFx.clear();
        falls.clear();
        stillTime = 0f;
        scoreP1 = 0;
        scoreP2 = 0;
        over = false;
        winner = null;
        draw = false;
        activeSide = bottomMovesFirst ? Side.BOTTOM : Side.TOP;
        endNote = null;
        status = (mode == GameMode.VS_ANDROID && activeSide == Side.TOP)
                ? I18n.t("AI 正在瞄准…")
                : I18n.turnOf(activeSide.label());

        PieceType[] backRowLayout = {
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
                PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        };
        int id = 0;
        for (Side side : Side.values()) {
            int backRow = side == Side.BOTTOM ? 7 : 0;
            int pawnRow = side == Side.BOTTOM ? 6 : 1;
            for (int col = 0; col < 8; col++) {
                pieces.add(new Piece(id++, PieceType.PAWN, side, col + 0.5f, pawnRow + 0.5f));
            }
            for (int col = 0; col < 8; col++) {
                pieces.add(new Piece(id++, backRowLayout[col], side, col + 0.5f, backRow + 0.5f));
            }
        }
    }

    public List<Piece> piecesOf(Side side) {
        List<Piece> out = new ArrayList<>();
        for (Piece p : pieces) {
            if (p.alive && p.side() == side) {
                out.add(p);
            }
        }
        return out;
    }

    public Piece kingOf(Side side) {
        for (Piece p : pieces) {
            if (p.alive && p.side() == side && p.type() == PieceType.KING) {
                return p;
            }
        }
        return null;
    }

    /** 所有存活棋子都动得够慢了吗？（原版 hasMovementStopped） */
    public boolean isSettled() {
        for (Piece p : pieces) {
            if (p.alive && p.speed() > Rules.SETTLE_SPEED) {
                return false;
            }
        }
        return true;
    }

    /** 现在轮到 {@code side} 出手吗？ */
    public boolean canAct(Side side) {
        return !over && activeSide == side && isSettled();
    }

    /** 命中测试：返回离 (x, y) 最近的、在半径 105% 以内的存活棋子。 */
    public Piece hitTest(float x, float y) {
        Piece best = null;
        float bestDist = Float.MAX_VALUE;
        for (Piece p : pieces) {
            if (!p.alive) {
                continue;
            }
            float d = (float) Math.hypot(p.x - x, p.y - y);
            if (d <= p.radius * 1.05f && d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    /**
     * 出手：把拖拽位移换算成速度（原版 body.setLinearVelocity(touch - center)），
     * 然后立刻换手 —— 和原版一样，不等棋子飞完。
     *
     * @return 是否成功出手（不满足条件时不动任何状态）
     */
    public boolean shoot(Piece piece, float dx, float dy) {
        if (piece == null || !piece.alive || piece.side() != activeSide || over) {
            return false;
        }
        float len = (float) Math.hypot(dx, dy);
        if (len < Rules.MIN_DRAG) {
            return false;
        }
        float scale = len > Rules.MAX_DRAG ? Rules.MAX_DRAG / len : 1f;
        piece.vx = dx * scale * Rules.SHOT_POWER;
        piece.vy = dy * scale * Rules.SHOT_POWER;
        lastShotBy = piece.side();
        shotStamp++;
        endTurn();
        return true;
    }

    private void endTurn() {
        activeSide = activeSide.other();
        status = (mode == GameMode.VS_ANDROID && activeSide == Side.TOP)
                ? I18n.t("对手正在瞄准…")
                : I18n.turnOf(activeSide.label());
    }

    // ------------------------------------------------------------------ 物理

    /**
     * 推进 {@code dtSeconds} 秒。内部用固定的 1/120 秒子步积分，防止掉帧穿模。
     *
     * @param nowMs 当前毫秒时间戳，只用于管理动效条目的过期
     */
    public void tick(float dtSeconds, long nowMs) {
        if (over) {
            pruneFx(nowMs);
            return;
        }
        float remaining = Math.min(dtSeconds, 0.05f);
        final float step = 1f / 120f;
        int guard = 0;
        while (remaining > 0f && guard < Rules.MAX_SUBSTEPS) {
            float h = Math.min(step, remaining);
            integrate(h);
            resolveCollisions();
            checkDeaths(nowMs);
            remaining -= h;
            guard++;
            if (over) {
                break;
            }
        }
        settleIfStuck(dtSeconds);
        pruneFx(nowMs);
    }

    private void pruneFx(long nowMs) {
        killFx.removeIf(fx -> nowMs - fx.startTimeMs() > Rules.KILL_FX_MS);
        falls.removeIf(fx -> nowMs - fx.startTimeMs() > Rules.FALL_FX_MS);
    }

    /**
     * 棋子被挤在一起时速度可能永远降不到 0，导致「等停稳」的出手条件永远不成立。
     * 这里给一个兜底：全场低速维持 {@link Rules#SETTLE_TIME} 秒就直接清零所有速度。
     */
    private void settleIfStuck(float dtSeconds) {
        boolean speedy = false;
        for (Piece p : pieces) {
            if (p.alive && p.speed() > Rules.SETTLE_SPEED) {
                speedy = true;
                break;
            }
        }
        if (speedy) {
            stillTime = 0f;
            return;
        }
        stillTime += dtSeconds;
        if (stillTime >= Rules.SETTLE_TIME) {
            for (Piece p : pieces) {
                p.vx = 0f;
                p.vy = 0f;
            }
        }
    }

    /** 欧拉积分 + 线性阻尼（离散化后等价于 Box2D 的 setLinearDamping：v *= e^(-damping*dt)）。 */
    private void integrate(float h) {
        for (Piece p : pieces) {
            if (!p.alive) {
                continue;
            }
            if (p.vx == 0f && p.vy == 0f) {
                continue;
            }
            p.x += p.vx * h;
            p.y += p.vy * h;
            float decay = 1f - p.damping * h;
            if (decay < 0f) {
                decay = 0f;
            } else if (decay > 1f) {
                decay = 1f;
            }
            p.vx *= decay;
            p.vy *= decay;
            if (p.speed() < Rules.REST_SPEED * 0.5f) {
                p.vx = 0f;
                p.vy = 0f;
            }
        }
    }

    private void resolveCollisions() {
        int n = pieces.size();
        for (int i = 0; i < n; i++) {
            Piece a = pieces.get(i);
            if (!a.alive) {
                continue;
            }
            for (int j = i + 1; j < n; j++) {
                Piece b = pieces.get(j);
                if (!b.alive) {
                    continue;
                }
                resolvePair(a, b);
            }
        }
    }

    /**
     * 两个圆的弹性碰撞：
     * 1) 按质量反比推开重叠；
     * 2) 沿法线方向按恢复系数 {@link Rules#RESTITUTION} 交换冲量。
     */
    private void resolvePair(Piece a, Piece b) {
        float dx = b.x - a.x;
        float dy = b.y - a.y;
        float dist = (float) Math.hypot(dx, dy);
        float minDist = a.radius + b.radius;
        if (dist >= minDist) {
            return;
        }
        if (dist < 1e-4f) {
            dx = 1f;
            dy = 0f;
            dist = 1f;
        }
        float nx = dx / dist;
        float ny = dy / dist;
        float invA = 1f / a.mass();
        float invB = 1f / b.mass();
        float invSum = invA + invB;

        // 位置修正，按质量反比分配
        float overlap = minDist - dist;
        a.x -= nx * overlap * (invA / invSum);
        a.y -= ny * overlap * (invA / invSum);
        b.x += nx * overlap * (invB / invSum);
        b.y += ny * overlap * (invB / invSum);

        // 相对速度在法线上的分量：> 0 表示正在分离，不用再处理
        float rvn = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
        if (rvn > 0f) {
            return;
        }
        float impulse = -(1f + Rules.RESTITUTION) * rvn / invSum;
        a.vx -= impulse * invA * nx;
        a.vy -= impulse * invA * ny;
        b.vx += impulse * invB * nx;
        b.vy += impulse * invB * ny;
    }

    /**
     * 出局判定：棋子<b>中心</b>离开棋盘（原版是撞到棋盘外侧的围墙），
     * 所以棋子会先压到边线上、再整个滑出去，视觉上就像掉下棋盘。
     */
    private void checkDeaths(long nowMs) {
        for (Piece p : pieces) {
            if (!p.alive) {
                continue;
            }
            boolean out = p.x < 0f || p.x > Rules.BOARD || p.y < 0f || p.y > Rules.BOARD;
            if (out) {
                kill(p, nowMs);
            }
        }
    }

    private void kill(Piece p, long nowMs) {
        p.alive = false;
        falls.add(new FallFx(p.type(), p.side(), p.x, p.y, p.vx, p.vy, nowMs));
        p.vx = 0f;
        p.vy = 0f;
        killFx.add(new KillFx(clamp(p.x, 0f, Rules.BOARD), clamp(p.y, 0f, Rules.BOARD), p.side(), nowMs));

        if (p.side() == Side.BOTTOM) {
            scoreP2 += p.points();
        } else {
            scoreP1 += p.points();
        }

        // 原版：己方损失一枚子，己方王的线阻尼下降 → 王越来越容易被推出去
        Piece ownKing = kingOf(p.side());
        if (ownKing != null && p.type() != PieceType.KING) {
            float cut;
            switch (p.type()) {
                case QUEEN:
                    cut = 1.2f;
                    break;
                case ROOK:
                    cut = 0.8f;
                    break;
                case BISHOP:
                case KNIGHT:
                    cut = 0.5f;
                    break;
                case PAWN:
                    cut = 0.15f;
                    break;
                default:
                    cut = 0f;
            }
            ownKing.damping = Math.max(0.35f, ownKing.damping - cut);
        }
        evaluateEnd();
    }

    private void evaluateEnd() {
        if (over) {
            return;
        }
        List<Piece> bottomAlive = piecesOf(Side.BOTTOM);
        List<Piece> topAlive = piecesOf(Side.TOP);
        if (bottomAlive.isEmpty() && topAlive.isEmpty()) {
            finishDraw();
            return;
        }
        if (winCondition == WinCondition.KILL_KING) {
            boolean bottomKing = hasKing(bottomAlive);
            boolean topKing = hasKing(topAlive);
            if (!bottomKing && !topKing) {
                finishDraw();
            } else if (!bottomKing) {
                finish(Side.TOP);
            } else if (!topKing) {
                finish(Side.BOTTOM);
            }
        } else {
            if (bottomAlive.isEmpty()) {
                finish(Side.TOP);
            } else if (topAlive.isEmpty()) {
                finish(Side.BOTTOM);
            }
        }
    }

    private static boolean hasKing(List<Piece> list) {
        for (Piece p : list) {
            if (p.type() == PieceType.KING) {
                return true;
            }
        }
        return false;
    }

    private void finish(Side side) {
        over = true;
        winner = side;
        status = I18n.sideWins(side.label());
    }

    private void finishDraw() {
        over = true;
        winner = null;
        draw = true;
        status = I18n.t("平局");
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------------ 局域网同步

    /**
     * 把局面压成一行字符串，局域网对端拿它对齐。
     *
     * <p>结构：{@code 1|scoreP1|scoreP2|谁该走|是否结束|赢家|32 个槽位}，
     * 槽位是 {@code x,y,阻尼}（都乘 100 取整）或 {@code -} 表示已出局。
     * 棋子顺序是固定的（先底方 16 枚、再顶方 16 枚），所以槽位下标就是棋子 id。</p>
     */
    public String exportState() {
        StringBuilder sb = new StringBuilder(560);
        sb.append("1|").append(scoreP1).append('|').append(scoreP2).append('|')
                .append(activeSide == Side.BOTTOM ? "b" : "t").append('|')
                .append(over ? '1' : '0').append('|');
        if (over && draw) {
            sb.append('d');
        } else if (winner == Side.BOTTOM) {
            sb.append('b');
        } else if (winner == Side.TOP) {
            sb.append('t');
        } else {
            sb.append('-');
        }
        for (Piece p : pieces) {
            sb.append('|');
            if (!p.alive) {
                sb.append('-');
            } else {
                sb.append(Math.round(p.x * 100)).append(',')
                        .append(Math.round(p.y * 100)).append(',')
                        .append(Math.round(p.damping * 100));
            }
        }
        return sb.toString();
    }

    /** 用对端发来的局面覆盖本地局面；格式不对就原样返回 false，本地不动。 */
    public boolean applyState(String state) {
        if (state == null) {
            return false;
        }
        String[] parts = state.split("\\|", -1);
        if (parts.length != 6 + pieces.size() || !parts[0].equals("1")) {
            return false;
        }
        int p1;
        int p2;
        try {
            p1 = Integer.parseInt(parts[1]);
            p2 = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return false;
        }
        Side next;
        if (parts[3].equals("b")) {
            next = Side.BOTTOM;
        } else if (parts[3].equals("t")) {
            next = Side.TOP;
        } else {
            return false;
        }
        boolean isOver = parts[4].equals("1");
        Side win;
        if (parts[5].equals("b")) {
            win = Side.BOTTOM;
        } else if (parts[5].equals("t")) {
            win = Side.TOP;
        } else {
            win = null;
        }

        float[][] parsed = new float[pieces.size()][];
        for (int i = 0; i < pieces.size(); i++) {
            String tok = parts[6 + i];
            if (tok.equals("-")) {
                parsed[i] = null;
                continue;
            }
            String[] f = tok.split(",", -1);
            if (f.length != 3) {
                return false;
            }
            try {
                int x = Integer.parseInt(f[0]);
                int y = Integer.parseInt(f[1]);
                int d = Integer.parseInt(f[2]);
                parsed[i] = new float[]{x / 100f, y / 100f, d / 100f};
            } catch (NumberFormatException e) {
                return false;
            }
        }

        scoreP1 = p1;
        scoreP2 = p2;
        activeSide = next;
        over = isOver;
        winner = win;
        draw = isOver && parts[5].equals("d");
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            float[] st = parsed[i];
            if (st == null) {
                p.alive = false;
                p.vx = 0f;
                p.vy = 0f;
            } else {
                p.alive = true;
                p.x = st[0];
                p.y = st[1];
                p.damping = st[2];
                p.vx = 0f;
                p.vy = 0f;
            }
        }
        if (over) {
            if (draw) {
                status = I18n.t("平局");
            } else if (winner != null) {
                status = I18n.sideWins(winner.label());
            } else {
                status = I18n.t("本局结束");
            }
        } else {
            status = I18n.turnOf(activeSide.label());
        }
        return true;
    }

    /** 局域网里对手认输 / 掉线时，直接把局面收尾。 */
    public void forceEnd(Side w, String reason) {
        if (over) {
            return;
        }
        if (w == null) {
            finishDraw();
        } else {
            finish(w);
        }
        if (reason != null) {
            endNote = reason;
            status = I18n.t(reason);
        }
    }

    // ------------------------------------------------------------------ AI

    /**
     * 复刻原版 BattleFieldBase.androidKick()：
     * 不搜索走法，只挑一枚「最强」的子，朝目标连一条线，把速度设成「朝该方向、大小按到墙的距离」。
     *
     * <p>原版因为用了旧场地常量（384x400）导致力度偏大，这里改成按目标到墙的实际距离给力度。</p>
     */
    public void aiShoot() {
        if (over || activeSide != Side.TOP) {
            return;
        }
        List<Piece> mine = piecesOf(Side.TOP);
        List<Piece> enemy = piecesOf(Side.BOTTOM);
        if (mine.isEmpty() || enemy.isEmpty()) {
            return;
        }

        Piece attacker = strongest(mine);
        Piece target = strongest(enemy);
        if (attacker == null || target == null) {
            return;
        }

        // 对手最强子贴着边（有掉出去的风险）→ 换一个离它最远的己方子，避免误伤自己人
        if (danger(target) < 0.1f) {
            Piece far = farthestFrom(mine, target);
            if (far != null) {
                attacker = far;
            }
        }

        // 原版 18% 概率：换次强子去撞对方的王
        if (random.nextFloat() < 0.18f) {
            Piece next = nextStrongest(mine, attacker);
            if (next != null) {
                attacker = next;
            }
            Piece enemyKing = kingOf(Side.BOTTOM);
            if (enemyKing != null) {
                target = enemyKing;
            }
        }

        // 自家王危险 → 王亲自上（原版 kingArmyTop.getDanger() < 0.1）
        Piece myKing = kingOf(Side.TOP);
        if (myKing != null && danger(myKing) < 0.1f) {
            Piece enemyKing = kingOf(Side.BOTTOM);
            if (enemyKing != null) {
                attacker = myKing;
                target = enemyKing;
            }
        }

        float noise = (float) Math.toRadians(difficulty.aimNoiseDeg());
        float jitter = (random.nextFloat() * 2f - 1f) * noise;
        float dx = target.x - attacker.x;
        float dy = target.y - attacker.y;
        float len = Math.max((float) Math.hypot(dx, dy), 0.001f);
        float cos = (float) Math.cos(jitter);
        float sin = (float) Math.sin(jitter);
        float rx = dx / len * cos - dy / len * sin;
        float ry = dx / len * sin + dy / len * cos;

        // 想把目标顶出棋盘：需要的位移 = 到目标的距离 + 目标身后到边线的距离。
        // 阻尼让速度按 v*e^(-k t) 衰减，行程 ≈ v/k，所以初速取 (行程 * k)。
        float behind = distanceToWall(target.x, target.y, rx, ry);
        float desired = (len + behind + 0.5f) * attacker.damping * difficulty.power();
        float maxSpeed = Rules.MAX_DRAG * 1.02f * difficulty.power();
        float speed = clamp(desired, 1.2f, maxSpeed);

        attacker.vx = rx * speed;
        attacker.vy = ry * speed;
        lastShotBy = attacker.side();
        shotStamp++;
        endTurn();
    }

    private static Piece strongest(List<Piece> list) {
        Piece best = null;
        for (Piece p : list) {
            if (p.alive && (best == null || p.type().strength() > best.type().strength())) {
                best = p;
            }
        }
        return best;
    }

    private static Piece nextStrongest(List<Piece> list, Piece exclude) {
        Piece best = null;
        for (Piece p : list) {
            if (p.alive && p != exclude && p.type().strength() <= exclude.type().strength()) {
                if (best == null || p.type().strength() > best.type().strength()) {
                    best = p;
                }
            }
        }
        if (best != null) {
            return best;
        }
        for (Piece p : list) {
            if (p.alive && p != exclude) {
                if (best == null || p.type().strength() > best.type().strength()) {
                    best = p;
                }
            }
        }
        return best;
    }

    private static Piece farthestFrom(List<Piece> list, Piece from) {
        Piece best = null;
        float bestD = -1f;
        for (Piece p : list) {
            if (!p.alive) {
                continue;
            }
            float d = (p.x - from.x) * (p.x - from.x) + (p.y - from.y) * (p.y - from.y);
            if (d > bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** 中心到最近边界的距离 / 棋盘半径，0 = 贴边，≈0.94 = 正中（原版 Figure.getDanger）。 */
    public float danger(Piece p) {
        float d = Math.min(Math.min(p.x, p.y), Math.min(Rules.BOARD - p.x, Rules.BOARD - p.y));
        return clamp(d / (Rules.BOARD * 0.5f), 0f, 1f);
    }

    private static float distanceToWall(float x, float y, float dx, float dy) {
        float t = Float.MAX_VALUE;
        if (dx > 1e-4f) {
            t = Math.min(t, (Rules.BOARD - x) / dx);
        }
        if (dx < -1e-4f) {
            t = Math.min(t, -x / dx);
        }
        if (dy > 1e-4f) {
            t = Math.min(t, (Rules.BOARD - y) / dy);
        }
        if (dy < -1e-4f) {
            t = Math.min(t, -y / dy);
        }
        return t == Float.MAX_VALUE ? 0f : t;
    }

    public int totalAlive(Side side) {
        int n = 0;
        for (Piece p : pieces) {
            if (p.alive && p.side() == side) {
                n++;
            }
        }
        return n;
    }
}
