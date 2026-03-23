package common;

import javax.swing.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class Logger {
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static String getTimestamp() {
        return LocalDateTime.now().format(formatter);
    }

    public static String formatLog(String prefix, String message) {
        return "[" + getTimestamp() + "] " + prefix + " " + message;
    }

    public static void log(String prefix, String message) {
        System.out.println(formatLog(prefix, message));
    }

    public static void appendToTextArea(JTextArea textArea, String message) {
        SwingUtilities.invokeLater(() -> {
            textArea.append(message + "\n");
            textArea.setCaretPosition(textArea.getDocument().getLength());
        });
    }
}

