package dev.whale.physicschess.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/** JavaFX 界面小工具：圆角底 / 描边 / 文字 / 占位。配色一律取 {@link Tokens#active}。 */
final class Ui {

    private Ui() {
    }

    /**
     * 普通 Label 默认带 "label" 样式类，会被 Modena 的 `.label { -fx-text-fill: -fx-text-background-color }`
     * 规则覆盖掉代码里 setTextFill 的颜色（首页的 ScrollPane 设了 -fx-background: transparent，
     * 这个 ladder 颜色就算成了白色，浅色主题下文字直接看不见）。
     * 换成自己的样式类，颜色完全由 Tokens 决定。
     */
    static Label plain(Label l) {
        l.getStyleClass().remove("label");
        l.getStyleClass().add("pc-label");
        return l;
    }

    static Label label(String text, double size, FontWeight weight, Color color) {
        Label l = plain(new Label(text));
        l.setFont(Font.font(null, weight, size));
        l.setTextFill(color);
        return l;
    }

    static Label wrap(Label l) {
        l.setWrapText(true);
        l.setLineSpacing(3);
        return l;
    }

    static void bg(Region n, Color c, double radius) {
        n.setBackground(new Background(new BackgroundFill(c, new CornerRadii(radius), Insets.EMPTY)));
    }

    static void bg(Region n, Color c, CornerRadii rr) {
        n.setBackground(new Background(new BackgroundFill(c, rr, Insets.EMPTY)));
    }

    static void border(Region n, Color c, double radius, double width) {
        n.setBorder(new Border(new BorderStroke(c, BorderStrokeStyle.SOLID, new CornerRadii(radius), new BorderWidths(width))));
    }

    /** 圆角底 + 可选描边。 */
    static void rounded(Region n, Color bg, double radius, Color border, double borderWidth) {
        bg(n, bg, radius);
        if (border != null && borderWidth > 0) {
            border(n, border, radius, borderWidth);
        } else {
            n.setBorder(null);
        }
    }

    static Region hspacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    static Region vspacer() {
        Region r = new Region();
        VBox.setVgrow(r, Priority.ALWAYS);
        return r;
    }

    static void hand(Node n) {
        n.setCursor(Cursor.HAND);
    }

    static void onClick(Node n, Runnable action) {
        n.setOnMouseClicked(e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                action.run();
            }
        });
    }

    static HBox row(double spacing, Node... children) {
        HBox b = new HBox(spacing, children);
        b.setAlignment(Pos.CENTER_LEFT);
        return b;
    }

    static VBox col(double spacing, Node... children) {
        return new VBox(spacing, children);
    }

    static String themeName(String theme) {
        return switch (theme) {
            case "light" -> dev.whale.physicschess.i18n.I18n.t("浅色");
            case "dark" -> dev.whale.physicschess.i18n.I18n.t("深色");
            default -> dev.whale.physicschess.i18n.I18n.t("跟随系统");
        };
    }
}
