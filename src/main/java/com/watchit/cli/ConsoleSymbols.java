package com.watchit.cli;

import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Encoding-aware glyph set for box drawing, icons, bars, and ratings.
 * Automatically uses crisp 7-bit ASCII on non-UTF-8 terminals (such as default Windows PowerShell CP437/Cp1252)
 * so borders and icons never render as mojibake, while supporting Unicode on UTF-8 terminals.
 */
public record ConsoleSymbols(
        String topLeft,
        String topRight,
        String bottomLeft,
        String bottomRight,
        String midLeft,
        String midRight,
        String horizontal,
        String vertical,
        String crumb,
        String dot,
        String dash,
        String pipe,
        String back,
        String arrow,
        String play,
        String onlineDot,
        String section,
        String ok,
        String warn,
        String err,
        String info,
        String starFull,
        String starEmpty,
        String savedStar,
        String barFull,
        String barEmpty,
        String ellipsis
) {
    public static final ConsoleSymbols ASCII = new ConsoleSymbols(
            "+", "+", "+", "+", "+", "+", "-", "|",
            ">", "|", "-", "|", "<-", "->", ">", "*",
            ">", "[OK]", "[!]", "[X]", "[i]",
            "*", ".", "*", "#", ".", "..."
    );

    public static final ConsoleSymbols UNICODE = new ConsoleSymbols(
            "╭", "╮", "╰", "╯", "├", "┤", "─", "│",
            "›", "·", "—", "│", "←", "→", "▶", "●",
            "▸", "✓", "!", "✕", "ℹ",
            "★", "☆", "★", "█", "░", "…"
    );

    public static ConsoleSymbols detectSystem() {
        String prop = System.getProperty("watchit.unicode");
        if (prop != null && !prop.isBlank()) {
            return Boolean.parseBoolean(prop) ? UNICODE : ASCII;
        }

        String stdoutEnc = System.getProperty("stdout.encoding", "");
        boolean stdoutUtf8 = stdoutEnc.equalsIgnoreCase("UTF-8") || stdoutEnc.equalsIgnoreCase("UTF8");

        Console console = System.console();
        if (console != null) {
            return StandardCharsets.UTF_8.equals(console.charset()) ? UNICODE : ASCII;
        }

        // On Windows without an attached UTF-8 Console (e.g. Gradle JavaExec -> PowerShell CP437),
        // default to ASCII unless stdout.encoding is explicitly UTF-8.
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return stdoutUtf8 ? UNICODE : ASCII;
        }
        return stdoutUtf8 ? UNICODE : ASCII;
    }
}
