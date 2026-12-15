package org.bau.stdlib.security;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

public class ChaCha12RandomTest {

    @Test
    public void test() {
        // same seed => same data
        int[] bitCounts1 = test(new ChaCha12Random(new Random(1)));
        int[] bitCounts2 = test(new ChaCha12Random(new Random(1)));
        assertTrue(Arrays.compare(bitCounts1, bitCounts2) == 0);

        // default => different data
        bitCounts1 = test(ChaCha12Random.createDefault());
        bitCounts2 = test(ChaCha12Random.createDefault());
        assertFalse(Arrays.compare(bitCounts1, bitCounts2) == 0);
    }

    private static int[] test(ChaCha12Random r) {
        int[] bitCounts = new int[64];
        for (int i = 0; i < 1000; i++) {
            long x = r.nextLong();
            for (int j = 0; j < 64; j++) {
                if ((x & 1) == 1) {
                    bitCounts[j]++;
                }
                x >>>= 1;
            }
        }
        for (int b : bitCounts) {
            assertTrue(b >= 400 && b <= 600);
        }
        return bitCounts;
    }

}
