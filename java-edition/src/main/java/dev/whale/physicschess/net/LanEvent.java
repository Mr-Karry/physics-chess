package dev.whale.physicschess.net;

/** 局域网对局里会发生的几件事（密封接口，配套 switch 模式匹配做穷举分发）。 */
public sealed interface LanEvent {

    /** 对手连上来了（只在房主侧收到客户端第一条 hello 时触发）。 */
    record PeerJoined(String name) implements LanEvent {
    }

    /** 对手甩了一子。 */
    record RemoteShot(int pieceId, float dx, float dy) implements LanEvent {
    }

    /** 对手发来的权威局面，用来对齐。 */
    record RemoteState(String state) implements LanEvent {
    }

    /** 对手认输了。 */
    record RemoteResigned() implements LanEvent {
    }

    /** 对手想再来一局。 */
    record RemoteRematch() implements LanEvent {
    }

    /** 对手掉线 / 主动退出。 */
    record PeerLeft(String reason) implements LanEvent {
    }
}
