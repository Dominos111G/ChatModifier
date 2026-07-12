package pl.szczerbal.utils;

public final class ChatColorsUtils {
    private ChatColorsUtils() {
    }

    public static String formatColors(String text) {
        if (text == null) return "";
        return text.replace('&', '§');
    }
}
