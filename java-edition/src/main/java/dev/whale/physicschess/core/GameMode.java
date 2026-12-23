package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

/** 对局模式。 */
public enum GameMode {
    VS_ANDROID("人机对战"),
    VS_HUMAN("双人对战"),
    LAN("局域网对战");

    private final String key;

    GameMode(String key) {
        this.key = key;
    }

    public String label() {
        return I18n.t(key);
    }

    public String key() {
        return key;
    }
}
