package app.spgp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Spgp {
    static final String SYMBOLS = "!@#$%^&*";
    static final int DEFAULT_LENGTH = 10;
    private static final Pattern HOST = Pattern.compile(
            "^(?:https?://)?(?:[^@/]+@)?([^:/]+)", Pattern.CASE_INSENSITIVE);

    static String prefill(String hostname) {
        return hostname.replaceFirst("(?i)^www\\.(?=.*\\.)", "");
    }

    static String domain(String input, boolean trim) {
        Matcher match = HOST.matcher(input);
        if (!match.find()) return input.toLowerCase(Locale.ROOT);
        String host = match.group(1).toLowerCase(Locale.ROOT);
        if (!trim) return host;
        int last = host.lastIndexOf('.');
        return host.substring(host.lastIndexOf('.', last - 1) + 1);
    }

    private static String hash(MessageDigest md, String input) {
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder().encodeToString(md.digest(bytes))
                .replace('+', '9').replace('/', '8').replace('=', 'A');
    }

    private static boolean valid(String candidate, int count) {
        if (candidate.charAt(0) < 'a' || candidate.charAt(0) > 'z') return false;
        boolean upper = false;
        boolean digit = false;
        for (int i = 1; i < count; i++) {
            char ch = candidate.charAt(i);
            upper |= ch >= 'A' && ch <= 'Z';
            digit |= ch >= '0' && ch <= '9';
        }
        return upper && digit;
    }

    static String generate(String master, String input, int length, String secret,
                           boolean trim, boolean symbols) {
        if (master.isEmpty() || input.isEmpty() || length < 4 || length > 24) {
            throw new IllegalArgumentException();
        }
        MessageDigest md;
        try {
            // Required for byte-for-byte compatibility with the bookmarklets.
            md = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException();
        }
        int extra = symbols ? (length + 7) / 8 : 0;
        int count = length - extra;
        String candidate = master + secret + ":" + domain(input, trim);
        for (int i = 0; i < 10; i++) candidate = hash(md, candidate);
        for (int retries = 0; !valid(candidate, count); retries++) {
            if (retries == 1000) throw new IllegalStateException();
            candidate = hash(md, candidate);
        }
        StringBuilder result = new StringBuilder(candidate.substring(0, count));
        if (symbols) {
            String positions = hash(md, "sym" + candidate);
            for (int i = 0; i < extra; i++) {
                int position = 1 + positions.charAt(2 * i) % result.length();
                int symbol = positions.charAt(2 * i + 1) % SYMBOLS.length();
                result.insert(position, SYMBOLS.charAt(symbol));
            }
        }
        return result.toString();
    }

    static void remember(List<String> history, String input) {
        // Don't store credentials or tokens embedded in URLs.
        if (input.contains("@") || input.contains("/") || input.contains("?")
                || input.contains("#") || input.contains(":")) return;
        history.remove(input);
        history.add(0, input);
    }

    static List<String> matches(List<String> history, String query) {
        String part = query.toLowerCase(Locale.ROOT);
        List<String> first = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (String item : history) {
            int index = item.toLowerCase(Locale.ROOT).indexOf(part);
            if (index == 0) first.add(item);
            else if (index > 0) others.add(item);
        }
        first.addAll(others);
        return first;
    }
}
