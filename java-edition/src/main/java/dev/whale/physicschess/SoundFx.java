package dev.whale.physicschess;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import java.io.BufferedInputStream;
import java.io.InputStream;

/**
 * 音效：沿用 Android 版（也是原版 CrazyChess）的三段素材。
 *
 * <ul>
 *   <li>{@code whoosh} 甩子 —— 玩家、AI、联机对手出手都响；</li>
 *   <li>{@code plum4} 决出胜负的那一刻（原版是王掉出去才有的响动）；</li>
 *   <li>{@code crowd} 终局欢呼，由 {@code GameView} 连播两次（间隔 1.6 秒）。</li>
 * </ul>
 *
 * <p>素材来自 Android 的 {@code res/raw/*.ogg}，转成了 44.1 kHz 单声道 PCM16 的 WAV
 * （{@code resources/sounds/*.wav}）。用 {@link Clip} 播放，跟 Android 的 SoundPool 一样
 * 可以密集地重复触发。没有声卡 / 加载失败时静默降级，绝不影响对局。</p>
 */
public final class SoundFx {

    private SoundFx() {
    }

    /** 总开关（与 Android 版一致，默认开）。 */
    public static volatile boolean enabled = true;

    private static Clip shotBottom;
    private static Clip shotTop;
    private static Clip decideClip;
    private static Clip cheerClip;
    private static volatile boolean loaded;

    /** 启动时预热，避免第一次出手才去解码造成卡顿。 */
    public static synchronized void init() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (!enabled) {
            return;
        }
        try {
            // 原版 SoundPool.play 的 rate：下方 1.05、上方 0.96，让双方出手听起来略不同
            shotBottom = load("/sounds/whoosh.wav", 0.85f, 1.05f);
            shotTop = load("/sounds/whoosh.wav", 0.85f, 0.96f);
            if (shotBottom == null || shotTop == null) {
                // 有的声卡不接受变速后的采样率，退回正常音高的同一段素材
                shotBottom = shotTop = load("/sounds/whoosh.wav", 0.85f, 1f);
            }
            decideClip = load("/sounds/plum4.wav", 0.85f, 1f);
            cheerClip = load("/sounds/crowd.wav", 0.9f, 1f);
        } catch (Throwable ignored) {
            // 音效不是必需品：没有音频设备就安静地跑
        }
    }

    /** 甩子。{@code byTop} 决定音高（与原版 rate 一致）。 */
    public static void shot(boolean byTop) {
        if (!loaded) {
            init();
        }
        play("whoosh-" + (byTop ? "top" : "bottom"), byTop ? shotTop : shotBottom);
    }

    /** 决定胜负的一枚棋子掉出棋盘。 */
    public static void decide() {
        if (!loaded) {
            init();
        }
        play("decide", decideClip);
    }

    /** 单次欢呼；连续播放由调用方按节奏驱动。 */
    public static void cheer() {
        if (!loaded) {
            init();
        }
        play("cheer", cheerClip);
    }

    /** 退出程序时释放音频线路。 */
    public static synchronized void dispose() {
        close(shotBottom);
        if (shotTop != shotBottom) {
            close(shotTop);
        }
        close(decideClip);
        close(cheerClip);
        shotBottom = null;
        shotTop = null;
        decideClip = null;
        cheerClip = null;
        loaded = false;
    }

    private static Clip load(String resource, float volume, float rate) {
        try (InputStream in = SoundFx.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            AudioInputStream base = AudioSystem.getAudioInputStream(new BufferedInputStream(in));
            AudioInputStream stream = base;
            if (Math.abs(rate - 1f) > 1e-6) {
                // 只改采样率声明即可"变速/变调"，帧数据不动（SoundPool rate 的等价做法）
                AudioFormat f = base.getFormat();
                boolean signed = AudioFormat.Encoding.PCM_SIGNED.equals(f.getEncoding());
                AudioFormat scaled = new AudioFormat(
                        (float) (f.getSampleRate() * rate), f.getSampleSizeInBits(), f.getChannels(),
                        signed, f.isBigEndian());
                stream = new AudioInputStream(base, scaled, base.getFrameLength());
            }
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            setGain(clip, volume);
            return clip;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void setGain(Clip clip, float linear) {
        try {
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl g = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                double db = 20.0 * Math.log10(Math.max(0.0001, linear));
                g.setValue((float) Math.max(g.getMinimum(), Math.min(g.getMaximum(), db)));
            }
        } catch (Throwable ignored) {
            // 某些混音器不提供音量控制：按默认音量播即可
        }
    }

    private static void play(String name, Clip clip) {
        if (!enabled) {
            return;
        }
        if (Boolean.getBoolean("pc.trace")) {
            System.err.println("[trace] sound " + name + (clip == null ? " (no audio)" : ""));
        }
        if (clip == null) {
            return;
        }
        try {
            if (clip.isRunning()) {
                clip.stop();
            }
            clip.setFramePosition(0);
            clip.start();
        } catch (Throwable ignored) {
            // 线路被系统收回等情况：忽略，不打断对局
        }
    }

    private static void close(Clip clip) {
        try {
            if (clip != null) {
                clip.stop();
                clip.close();
            }
        } catch (Throwable ignored) {
        }
    }
}
