package ez.mikrofon.core;
import java.util.*;
/** Splits path text into tokens and remembers the result. */
public final class PathP {
    static final Map<String, String[]> cache = new HashMap<String, String[]>();
    public static String[] tok(String d) {
        String[] r = cache.get(d); if (r != null) return r; List<String> l = new ArrayList<String>(); int i = 0, n = d.length();
        while (i < n) { char c = d.charAt(i); if (c == ' ') i++; else if (Character.isLetter(c)) { l.add("" + c); i++; } else { int j = i + 1; while (j < n && (Character.isDigit(d.charAt(j)) || d.charAt(j) == '.')) j++; l.add(d.substring(i, j)); i = j; } }
        r = l.toArray(new String[0]); cache.put(d, r); return r;
    }
}
