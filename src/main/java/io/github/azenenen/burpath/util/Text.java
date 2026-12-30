package io.github.azenenen.burpath.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class Text {

    public static final MiniMessage MINI = MiniMessage.miniMessage();

    private Text() {
    }

    /** Names and descriptions of items are italic unless told otherwise. */
    public static Component upright(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    /** Lets the color of a text change from the first letter to the last. */
    public static Component gradient(String text, TextColor from, TextColor to) {
        if (from.equals(to) || text.length() < 2) {
            return Component.text(text, from);
        }
        TextComponent.Builder letters = Component.text();
        for (int i = 0; i < text.length(); i++) {
            letters.append(Component.text(text.charAt(i), TextColor.lerp((float) i / (text.length() - 1), from, to)));
        }
        return letters.build();
    }

    public static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    /** Splits a text between words into lines of about the given length. */
    public static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /** Writes a number without unnecessary zeros: 2 and 0.5, not 2.0 and 0.50. */
    public static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        return text.contains(".") ? text.replaceAll("0+$", "").replaceAll("\\.$", "") : text;
    }

    /** Writes a share as a percentage: 0.25 becomes 25%. */
    public static String percent(double share) {
        return number(share * 100) + "%";
    }

    public static String roman(int number) {
        String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return number >= 1 && number <= numerals.length ? numerals[number - 1] : String.valueOf(number);
    }
}
