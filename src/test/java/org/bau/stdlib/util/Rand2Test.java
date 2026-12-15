package org.bau.stdlib.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class Rand2Test {

    @Test
    public void determinismBySeed() {
        Rand2 a = new Rand2(42);
        Rand2 b = new Rand2(42);
        for (int i = 0; i < 1000; i++) {
            assertEquals(a.nextLong(), b.nextLong());
        }
        Rand2 c = new Rand2(43);
        boolean differed = false;
        for (int i = 0; i < 1000; i++) {
            if (a.nextLong() != c.nextLong()) differed = true;
        }
        assertTrue(differed);
    }

    @Test
    public void minMax() {
        Rand2 r = new Rand2(1);
        assertEquals(0, r.nextLong(1));
        assertEquals(0, r.nextLong(0));
        assertEquals(0, r.nextLong(-1));
        for (int smallerThan = 1; smallerThan < 16; smallerThan++) {
            for (int i = 0; i < 1000; i++) {
                long result = r.nextLong(smallerThan);
                assertTrue(result >= 0 && result < smallerThan);
            }
        }
    }

    @Test
    public void uniform() {
        Rand2 r = new Rand2(1);
        int[] groups = new int[16];
        for (int i = 0; i < 1_000_000; i++) {
            groups[(int) (r.nextLong() >>> 60)]++;
        }
        for (int n : groups) {
            assertTrue(n >= 61000);
        }
        long max = (long) (Long.MAX_VALUE * 0.75);
        groups = new int[16];
        for (int i = 0; i < 1_000_000; i++) {
            long result = r.nextLong(max);
            assertTrue(result >= 0 && result < max);
            groups[(int) ((double) groups.length * result / max)]++;
        }
        for (int n : groups) {
            assertTrue(n >= 61000);
        }
        groups = new int[16];
        for (int i = 0; i < 1_000_000; i++) {
            double d = r.nextDouble();
            assertTrue(d >= 0 && d < 1.0);
            groups[(int) (d * groups.length)]++;
        }
        for (int n : groups) {
            assertTrue(n >= 61000);
        }
    }
}
