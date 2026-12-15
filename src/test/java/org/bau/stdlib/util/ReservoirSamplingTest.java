package org.bau.stdlib.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class ReservoirSamplingTest {

    @Test
    public void getCount() {
        ReservoirSampling<Integer> rs = new ReservoirSampling<>(5, new Random(1));
        for (int i = 0; i < 20; i++) rs.add(i);
        assertEquals(20, rs.getCount());
    }

    @Test
    public void bias() {
        int[] counts = new int[20];
        for (int t = 0; t < 1000; t++) {
            ReservoirSampling<Integer> rs = new ReservoirSampling<>(1, new Random(t));
            for (int i = 0; i < 20; i++) {
                rs.add(i);
            }
            counts[rs.getAt(0)]++;
        }
        for (int c : counts) {
            assertTrue("c: " + c, c >= 30 && c <= 70);
        }
    }

}
