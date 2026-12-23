package dev.whale.physicschess.net;

/** 开局参数：房主定，客人照抄，保证两边规则一致。 */
public final class LanMeta {

    private final boolean killKing;
    private final boolean bottomFirst;
    private final String hostName;

    public LanMeta(boolean killKing, boolean bottomFirst, String hostName) {
        this.killKing = killKing;
        this.bottomFirst = bottomFirst;
        this.hostName = hostName == null ? "" : hostName;
    }

    public LanMeta() {
        this(true, true, "房主");
    }

    public boolean killKing() {
        return killKing;
    }

    public boolean bottomFirst() {
        return bottomFirst;
    }

    public String hostName() {
        return hostName;
    }
}
