package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

/** 对局中的两方。BOTTOM 固定画在棋盘下方，TOP 固定画在上方。 */
public enum Side {
    BOTTOM("下方"),
    TOP("上方");

    private final String key;

    Side(String key) {
        this.key = key;
    }

    public Side other() {
        return this == BOTTOM ? TOP : BOTTOM;
    }

    /** 显示名：切语言时会变，所以每次现取，不缓存。 */
    public String label() {
        return I18n.t(key);
    }

    /** 中文原文（同时是 i18n 词典的 key）。 */
    public String key() {
        return key;
    }
}
