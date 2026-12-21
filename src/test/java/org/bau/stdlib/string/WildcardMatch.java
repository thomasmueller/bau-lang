package org.bau.stdlib.string;

public class WildcardMatch {

    /**
     * Checks whether the text matches the pattern using a simple glob syntax:
     * "?" matches any any character, and "*" matches zero or more characters.
     * All other characters are matches literally. Matching is case sensitive.
     *
     * Example: "hello.txt" matches "*.txt"; "hello" matches "h?llo".
     *
     * To limit CPU usage and prevent denial-of-service attacks, matching stops and returns false
     * if the number of matching-loop iterations exceeds 1000 plus 10 times the combined
     * length of text and pattern.
     *
     * @param text the text to match
     * @param pattern the wildcard pattern
     * @return true if the entire text matches within the work limit; false otherwise
     */
    public static boolean wildcardMatch(String text, String pattern) {
        long iterations = 1000 + 10 * (text.length() + pattern.length());
        if (iterations < 0) {
            iterations = Long.MAX_VALUE;
        }
        // position in the text
        int t = 0;
        // position in the pattern
        int p = 0;
        // position of the next pattern character to check
        int nextP = 0;
        // position of the next text character to check, or 0 if none
        int nextT = 0;
        while (true) {
            if (--iterations <= 0) {
                return false;
            }
            if (p < pattern.length()) {
                int pc = pattern.charAt(p);
                if (pc == '*') {
                    nextP = p;
                    nextT = t + 1;
                    p++;
                    continue;
                } else if (t < text.length() && (pc == '?' || pc == text.charAt(t))) {
                    t++;
                    p++;
                    continue;
                }
            } else if (t == text.length()) {
                return true;
            }
            if (nextT == 0 || nextT > text.length()) {
                return false;
            }
            t = nextT;
            p = nextP;
        }
    }

}
