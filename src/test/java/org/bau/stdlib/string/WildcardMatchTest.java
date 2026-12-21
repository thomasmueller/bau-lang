package org.bau.stdlib.string;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WildcardMatchTest {
    @Test
    public void simple() {
        assertTrue(WildcardMatch.wildcardMatch("", ""));
        assertTrue(WildcardMatch.wildcardMatch("", "*"));
        assertTrue(WildcardMatch.wildcardMatch("a", "**"));
        assertTrue(WildcardMatch.wildcardMatch("test", "test"));
        assertTrue(WildcardMatch.wildcardMatch("test", "*"));
        assertTrue(WildcardMatch.wildcardMatch("*test", "*"));
        assertTrue(WildcardMatch.wildcardMatch("hello", "h?llo"));
        assertTrue(WildcardMatch.wildcardMatch("hello.txt", "*.txt"));
        assertTrue(WildcardMatch.wildcardMatch("hello.txt", "**.txt"));
        assertTrue(WildcardMatch.wildcardMatch("abc", "*c"));
        assertTrue(WildcardMatch.wildcardMatch("aab", "*ab"));
        assertTrue(WildcardMatch.wildcardMatch("abc", "a*"));
        assertTrue(WildcardMatch.wildcardMatch("xxx", "*x"));
        assertTrue(WildcardMatch.wildcardMatch("axbxcxdxe", "a*b*c*d*e*"));
        assertTrue(WildcardMatch.wildcardMatch("axxbxxcxxdxxe", "a*b*c*d*e*"));

        assertFalse(WildcardMatch.wildcardMatch("x", ""));
        assertFalse(WildcardMatch.wildcardMatch("abc", "a"));
        assertFalse(WildcardMatch.wildcardMatch("abc", "*b"));
        assertFalse(WildcardMatch.wildcardMatch("abc", "b*"));
        assertFalse(WildcardMatch.wildcardMatch("abc", "*x"));
        assertFalse(WildcardMatch.wildcardMatch("hllo", "h?llo"));
        assertFalse(WildcardMatch.wildcardMatch("hello.txt", "*.log"));
        assertFalse(WildcardMatch.wildcardMatch("hello.txt", "**.log"));
    }

    @Test
    public void slow() {
        assertTrue(WildcardMatch.wildcardMatch("hello.txt", "******************************.txt"));
        String manyA = new StringBuilder().repeat("a", 10000).toString();
        String manyStar = new StringBuilder().repeat("*", 1000).toString();
        String manyAStar = new StringBuilder().repeat("a*", 1000).toString();
        assertTrue(WildcardMatch.wildcardMatch(manyA + "b", manyStar));
        assertTrue(WildcardMatch.wildcardMatch(manyA + "b", manyAStar));
        assertFalse(WildcardMatch.wildcardMatch(manyA, manyAStar + "b"));
        assertFalse(WildcardMatch.wildcardMatch(manyA, "*" + manyA + "b"));
    }

}
