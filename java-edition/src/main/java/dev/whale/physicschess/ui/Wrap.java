package dev.whale.physicschess.ui;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/** 简单的中英文混排折行工具：按宽度贪心断行，CJK 可以任意字符处断，拉丁文优先在空格处断。 */
public final class Wrap {

    private Wrap() {
    }

    public static List<String> lines(Graphics2D g, String text, Font font, int maxWidth) {
        List<String> out = new ArrayList<>();
        if (text == null) {
            return out;
        }
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        FontMetrics fm = g.getFontMetrics();
        for (String para : text.split("\n", -1)) {
            if (para.isEmpty()) {
                out.add("");
                continue;
            }
            // 先按「词块」切：CJK 每字一块，拉丁词连同后面的空格一块
            List<String> tokens = new ArrayList<>();
            StringBuilder word = new StringBuilder();
            for (int i = 0; i < para.length(); i++) {
                char ch = para.charAt(i);
                boolean cjk = ch >= 0x2E80;
                if (cjk) {
                    if (word.length() > 0) {
                        tokens.add(word.toString());
                        word.setLength(0);
                    }
                    tokens.add(String.valueOf(ch));
                } else if (ch == ' ') {
                    word.append(ch);
                    tokens.add(word.toString());
                    word.setLength(0);
                } else {
                    word.append(ch);
                }
            }
            if (word.length() > 0) {
                tokens.add(word.toString());
            }
            StringBuilder line = new StringBuilder();
            int lineW = 0;
            for (String tok : tokens) {
                int tw = fm.stringWidth(tok);
                if (lineW + tw > maxWidth && line.length() > 0) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    lineW = 0;
                    if (tok.isBlank()) {
                        continue;
                    }
                }
                // 单个词比整行还宽 → 硬断
                if (tw > maxWidth && line.length() == 0) {
                    StringBuilder part = new StringBuilder();
                    for (int i = 0; i < tok.length(); i++) {
                        char ch = tok.charAt(i);
                        if (fm.stringWidth(part.toString() + ch) > maxWidth && part.length() > 0) {
                            out.add(part.toString());
                            part.setLength(0);
                        }
                        part.append(ch);
                    }
                    line.append(part);
                    lineW = fm.stringWidth(line.toString());
                } else {
                    line.append(tok);
                    lineW += tw;
                }
            }
            if (line.length() > 0) {
                out.add(line.toString().stripTrailing());
            }
        }
        return out;
    }
}
