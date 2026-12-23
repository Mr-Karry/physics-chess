package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

/** 胜负条件。 */
public enum WinCondition {
    KILL_KING("擒王"),
    KILL_EM_ALL("全歼");

    private final String key;

    WinCondition(String key) {
        this.key = key;
    }

    public String label() {
        return I18n.t(key);
    }

    public String key() {
        return key;
    }
}
