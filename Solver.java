package dev.chatgamesolver;

import java.nio.file.Files;
import java.util.*;
import java.util.regex.*;

public class Solver {
    private static final Locale TR = Locale.forLanguageTag("tr");
    private static final Pattern EXPR = Pattern.compile("[\\d(][\\d\\s+\\-*/xX×÷^().,]*[\\d)]");
    private static final Pattern MATH_HINT = Pattern.compile("(?i)=|\\?|kaç|hesap|işlem|sonuç|eder");
    private static final Pattern SCRAMBLE_HINT = Pattern.compile("(?i)karışık|düzelt|harfleri|kelimeyi|unscramble|çöz");

    private Map<String, List<String>> wordIndex = new HashMap<>();
    private List<String> allWords = new ArrayList<>();

    // "Bu kelimeyi doğru şekilde yaz: inşha"  -> yanlış yazılmış kelimenin doğrusu
    private static final Pattern SPELL_HINT = Pattern.compile(
            "(?iu)doğru(?:\\s+\\p{L}+)?\\s+yaz|doğrusunu|yazılışını|yazılışı|imla");

    public Solver() { loadWords(); }

    public void loadWords() {
        wordIndex = new HashMap<>();
        allWords = new ArrayList<>();
        try {
            if (Files.exists(Config.WORDS_FILE)) {
                for (String w : Files.readAllLines(Config.WORDS_FILE)) {
                    w = w.trim().toLowerCase(TR);
                    if (w.length() >= 3) allWords.add(w);
                    if (w.length() >= 3) wordIndex.computeIfAbsent(sortLetters(w), k -> new ArrayList<>()).add(w);
                }
            }
        } catch (Exception ignored) {}
    }

    /** Yapay zeka olmadan, yerelde çözmeye çalışır. */
    public Optional<String> solveLocal(List<String> lines, Config cfg) {
        if (hasSpellHint(lines)) return spelling(lines, cfg); // "yaz: inşha" kelimesini olduğu gibi yollama!
        return typeText(lines).or(() -> math(lines)).or(() -> scramble(lines)).or(() -> qa(lines, cfg));
    }

    private boolean hasSpellHint(List<String> lines) {
        for (String l : lines) if (!l.startsWith("<") && SPELL_HINT.matcher(l).find()) return true;
        return false;
    }

    private Optional<String> spelling(List<String> lines, Config cfg) {
        for (String line : lines) {
            if (line.startsWith("<") || !SPELL_HINT.matcher(line).find() || !line.contains(":")) continue;
            String tail = line.substring(line.lastIndexOf(':') + 1).trim().toLowerCase(TR);
            tail = tail.replaceAll("[^\\p{L}]", "");
            if (tail.length() < 3) continue;
            String fixed = null;
            for (Map.Entry<String, String> e : cfg.corrections.entrySet()) {
                if (e.getKey().toLowerCase(TR).equals(tail)) { fixed = e.getValue(); break; }
            }
            if (fixed != null) return Optional.of(fixed);
            if (allWords.contains(tail)) return Optional.of(tail); // zaten doğru görünüyor
            String best = null; int bestD = 3; boolean tie = false;
            for (String w : allWords) {
                if (Math.abs(w.length() - tail.length()) > 2) continue;
                int d = lev(tail, w);
                if (d < bestD) { bestD = d; best = w; tie = false; }
                else if (d == bestD && best != null) tie = true;
            }
            if (best != null && !tie) return Optional.of(best);
        }
        return Optional.empty();
    }

    private static int lev(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    // "Yaz: abc123"  /  "Şunu yazın: abc123"
    private static final Pattern TYPE_COLON = Pattern.compile("(?iu)\\b(?:yaz|yazın|yazınız|yazin)\\s*[:：]\\s*(.+)$");
    // "abc123" yazın  /  'abc123' yaz
    private static final Pattern TYPE_QUOTED = Pattern.compile(
            "(?iu)[\"'“”‘’«»`]([^\"'“”‘’«»`]{2,})[\"'“”‘’«»`]\\s*(?:yaz|yazın|yazınız|yazin)\\b");

    /** "şu yazıyı yaz" diyen satırlarda yazılacak metni olduğu gibi döndürür. */
    private Optional<String> typeText(List<String> lines) {
        for (String line : lines) {
            if (line.startsWith("<")) continue; // oyuncu sohbetini atla
            Matcher q = TYPE_QUOTED.matcher(line);
            if (q.find()) return Optional.of(q.group(1).trim());
            Matcher c = TYPE_COLON.matcher(line);
            if (c.find()) {
                String t = c.group(1).trim();
                if (!t.isEmpty() && t.length() <= 100) return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    private Optional<String> math(List<String> lines) {
        for (String line : lines) {
            if (!MATH_HINT.matcher(line).find()) continue;
            Matcher m = EXPR.matcher(line);
            while (m.find()) {
                String e = m.group().trim();
                if (!e.matches(".*\\d\\s*[-+*/xX×÷^]\\s*[\\d(].*")) continue;
                try {
                    double v = MathEval.eval(e);
                    if (Double.isNaN(v) || Double.isInfinite(v)) continue;
                    if (v == Math.rint(v) && Math.abs(v) < 1e15) return Optional.of(String.valueOf((long) v));
                    return Optional.of(String.format(Locale.US, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", ""));
                } catch (Exception ignored) {}
            }
        }
        return Optional.empty();
    }

    private Optional<String> scramble(List<String> lines) {
        if (wordIndex.isEmpty()) return Optional.empty();
        for (String line : lines) {
            if (!SCRAMBLE_HINT.matcher(line).find()) continue;
            String tail = line.contains(":") ? line.substring(line.lastIndexOf(':') + 1) : line;
            for (String tok : tail.toLowerCase(TR).split("[^\\p{L}]+")) {
                if (tok.length() < 3) continue;
                List<String> c = wordIndex.get(sortLetters(tok));
                if (c == null) continue;
                for (String w : c) if (!w.equals(tok)) return Optional.of(w);
            }
        }
        return Optional.empty();
    }

    private Optional<String> qa(List<String> lines, Config cfg) {
        String ctx = normalize(String.join(" ", lines));
        for (Map.Entry<String, String> e : cfg.qa.entrySet()) {
            boolean all = true;
            for (String k : normalize(e.getKey()).split(" ")) {
                if (!k.isEmpty() && !ctx.contains(k)) { all = false; break; }
            }
            if (all) return Optional.of(e.getValue());
        }
        return Optional.empty();
    }

    private static String normalize(String s) {
        return s.toLowerCase(TR).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static String sortLetters(String s) {
        char[] c = s.toCharArray();
        Arrays.sort(c);
        return new String(c);
    }
}
