package dev.chatgamesolver;

/** + - * / ^ ve parantez destekleyen küçük ifade çözücü. */
public class MathEval {
    private final String s;
    private int pos = -1, ch;

    private MathEval(String s) { this.s = s; }

    public static double eval(String expr) {
        MathEval m = new MathEval(expr.replace(',', '.').replace('x', '*').replace('X', '*')
                .replace('×', '*').replace('÷', '/').replace(" ", ""));
        m.next();
        double v = m.parseExpr();
        if (m.pos < m.s.length()) throw new RuntimeException("beklenmeyen: " + (char) m.ch);
        return v;
    }

    private void next() { ch = (++pos < s.length()) ? s.charAt(pos) : -1; }
    private boolean eat(int c) { if (ch == c) { next(); return true; } return false; }

    private double parseExpr() {
        double v = parseTerm();
        for (;;) {
            if (eat('+')) v += parseTerm();
            else if (eat('-')) v -= parseTerm();
            else return v;
        }
    }

    private double parseTerm() {
        double v = parseFactor();
        for (;;) {
            if (eat('*')) v *= parseFactor();
            else if (eat('/')) v /= parseFactor();
            else return v;
        }
    }

    private double parseFactor() {
        if (eat('+')) return parseFactor();
        if (eat('-')) return -parseFactor();
        double v;
        int start = pos;
        if (eat('(')) {
            v = parseExpr();
            if (!eat(')')) throw new RuntimeException("parantez");
        } else if ((ch >= '0' && ch <= '9') || ch == '.') {
            while ((ch >= '0' && ch <= '9') || ch == '.') next();
            v = Double.parseDouble(s.substring(start, pos));
        } else throw new RuntimeException("sayı yok");
        if (eat('^')) v = Math.pow(v, parseFactor());
        return v;
    }
}
