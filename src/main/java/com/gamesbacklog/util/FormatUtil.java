package com.gamesbacklog.util;

import java.text.Normalizer;
import java.util.Map;

public class FormatUtil {

    private static final Map<Character, Character> ACCENT_MAP = Map.ofEntries(
        Map.entry('á', 'a'), Map.entry('à', 'a'), Map.entry('ã', 'a'), Map.entry('â', 'a'), Map.entry('ä', 'a'),
        Map.entry('Á', 'A'), Map.entry('À', 'A'), Map.entry('Ã', 'A'), Map.entry('Â', 'A'), Map.entry('Ä', 'A'),
        Map.entry('é', 'e'), Map.entry('è', 'e'), Map.entry('ê', 'e'), Map.entry('ë', 'e'),
        Map.entry('É', 'E'), Map.entry('È', 'E'), Map.entry('Ê', 'E'), Map.entry('Ë', 'E'),
        Map.entry('í', 'i'), Map.entry('ì', 'i'), Map.entry('î', 'i'), Map.entry('ï', 'i'),
        Map.entry('Í', 'I'), Map.entry('Ì', 'I'), Map.entry('Î', 'I'), Map.entry('Ï', 'I'),
        Map.entry('ó', 'o'), Map.entry('ò', 'o'), Map.entry('õ', 'o'), Map.entry('ô', 'o'), Map.entry('ö', 'o'),
        Map.entry('Ó', 'O'), Map.entry('Ò', 'O'), Map.entry('Õ', 'O'), Map.entry('Ô', 'O'), Map.entry('Ö', 'O'),
        Map.entry('ú', 'u'), Map.entry('ù', 'u'), Map.entry('û', 'u'), Map.entry('ü', 'u'),
        Map.entry('Ú', 'U'), Map.entry('Ù', 'U'), Map.entry('Û', 'U'), Map.entry('Ü', 'U'),
        Map.entry('ç', 'c'), Map.entry('Ç', 'C'),
        Map.entry('ñ', 'n'), Map.entry('Ñ', 'N')
    );

    public static String removeAccents(String text) {
        if (text == null) return null;
        var sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            sb.append(ACCENT_MAP.getOrDefault(c, c));
        }
        return sb.toString();
    }

    public static int timestampToYear(long timestamp) {
        long secondsInYear = 365L * 24 * 60 * 60;
        long yearsSince1970 = timestamp / secondsInYear;
        return (int) (1970 + yearsSince1970);
    }
}
