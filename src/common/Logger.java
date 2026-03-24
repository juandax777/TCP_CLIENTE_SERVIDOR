package common;

import javax.swing.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class Logger {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Logger() {
    }

    public static String getTimestamp() {
        return LocalDateTime.now().format(FORMATTER);
    }

    public static String formatLog(String prefix, String message) {
        return "[" + getTimestamp() + "] " + prefix + " " + message;
    }

    public static void log(String prefix, String message) {
        System.out.println(formatLog(prefix, message));
    }

    public static void appendToTextArea(JTextArea area, String message) {
        SwingUtilities.invokeLater(() -> {
            area.append(message);
            if (!message.endsWith("\n")) {
                area.append("\n");
            }
            area.setCaretPosition(area.getDocument().getLength());
        });
    }
}
