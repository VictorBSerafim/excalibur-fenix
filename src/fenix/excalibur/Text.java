package fenix.excalibur;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

final class Text {
    static final TextColor GOLD = TextColor.color(0xFFD877);

    private Text() { }

    static Component gray(String text) {
        return Component.text(text, NamedTextColor.GRAY);
    }

    static Component gold(String text) {
        return Component.text(text, GOLD);
    }

    static Component red(String text) {
        return Component.text(text, NamedTextColor.RED);
    }
}
