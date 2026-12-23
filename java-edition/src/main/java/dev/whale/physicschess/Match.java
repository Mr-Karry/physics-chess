package dev.whale.physicschess;

import dev.whale.physicschess.core.Difficulty;
import dev.whale.physicschess.core.GameMode;
import dev.whale.physicschess.core.Side;
import dev.whale.physicschess.core.WinCondition;
import dev.whale.physicschess.net.LanSession;

/** 一局对局的全部参数（含联机会话，人机/双人时为 null）。 */
public record Match(
        GameMode mode,
        WinCondition win,
        Difficulty difficulty,
        int seed,
        boolean bottomMovesFirst,
        LanSession lan,
        Side mySide,
        String myName,
        String peerName) {

    public boolean isLan() {
        return lan != null;
    }
}
