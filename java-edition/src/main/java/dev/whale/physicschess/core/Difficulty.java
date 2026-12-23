package dev.whale.physicschess.core;

import dev.whale.physicschess.i18n.I18n;

/** AI 难度：只调瞄准噪声与力度，不改变行为规则。 */
public enum Difficulty {
    EASY("轻松", 14f, 0.82f),
    NORMAL("标准", 5f, 0.95f),
    HARD("凶狠", 1.5f, 1.06f);

    private final String key;
    private final float aimNoiseDeg;
    private final float power;

    Difficulty(String key, float aimNoiseDeg, float power) {
        this.key = key;
        this.aimNoiseDeg = aimNoiseDeg;
        this.power = power;
    }

    public String label() {
        return I18n.t(key);
    }

    public String key() {
        return key;
    }

    /** 瞄准噪声的最大偏角（度）。 */
    public float aimNoiseDeg() {
        return aimNoiseDeg;
    }

    /** 力度倍率。 */
    public float power() {
        return power;
    }
}
