package az.tabletennis;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class PlayerNameSearch {
    private static final Locale AZERBAIJANI = Locale.forLanguageTag("az");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s\\p{Z}\\x85/]+");
    private static final Pattern WORD_PARTS = Pattern.compile("sh|[sş]|[^sş]+");
    private final Map<String, Pattern> wordPatterns = new LinkedHashMap<>();

    PlayerNameSearch(String query) {
        for (String word : SEPARATORS.split(foldLetters(query))) {
            if (!word.isEmpty()) wordPatterns.put(word, null);
        }
    }

    boolean isEmpty() { return wordPatterns.isEmpty(); }

    boolean matches(DoublesPair pair) {
        return matches(pair.first.name, pair.second.name);
    }

    boolean matches(String name) {
        return matches(name, "");
    }

    boolean matches(String firstName, String secondName) {
        if (isEmpty()) return true;
        String first = foldLetters(firstName);
        String second = foldLetters(secondName);
        long longestPossibleWord = 2L * Math.max(first.length(), second.length());
        for (var entry : wordPatterns.entrySet()) {
            String word = entry.getKey();
            // A query can consume at most two characters per name character (sh for ş).
            if (word.length() > longestPossibleWord) return false;
            Pattern pattern = entry.getValue();
            if (pattern == null) {
                pattern = wordPattern(word);
                entry.setValue(pattern);
            }
            if (!pattern.matcher(first).find() && !pattern.matcher(second).find()) return false;
        }
        return true;
    }

    private static Pattern wordPattern(String word) {
        StringBuilder pattern = new StringBuilder();
        var parts = WORD_PARTS.matcher(word);
        // Match the digraph as a unit so that an 'h' fragment only finds an actual 'h'.
        while (parts.find()) {
            String part = parts.group();
            pattern.append(switch (part) {
                case "sh" -> "[sş]h?";
                case "s", "ş" -> "(?:sh|[sş])";
                default -> Pattern.quote(part);
            });
        }
        return Pattern.compile(pattern.toString());
    }

    private static String foldLetters(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(AZERBAIJANI)
                .replace('ç', 'c').replace('ə', 'e').replace('ğ', 'g').replace('ı', 'i')
                .replace('ö', 'o').replace('ü', 'u');
    }
}
