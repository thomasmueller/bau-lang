package org.bau.stdlib.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.zip.CRC32;

import org.bau.stdlib.security.SHA256;
import org.junit.Test;

public class HashTest {

    @Test
    public void hash() {
        assertEquals(0, Hash.hash(0));
        assertTrue(1 != Hash.hash(1));
    }

    @Test
    public void hashBytes() {
        assertEquals(0, Hash.hashCode(new byte[0]));
        assertEquals(-2681493644253762628L, Hash.hashCode(new byte[100]));
        assertEquals(-8654754888986385848L, Hash.hashCode(new byte[200]));
    }

    @Test
    public void collisions() {
        Random r = new Random(1);
        for(int algo = 0; algo < 4; algo++) {
            for(int len = 1; len < 10; len++) {
                byte[] data = new byte[len];
                HashSet<Long> set = new HashSet<>();
                int[] bitCounts = new int[64];
                int bitLen = 64;
                for (int j = 0; j < 1000; j++) {
                    data[r.nextInt(data.length)] ^= r.nextInt() & 0xff;
                    long x = 0;
                    switch (algo) {
                    case 0:
                        x = (long) Arrays.hashCode(data);
                        bitLen = 32;
                        break;
                    case 1:
                        CRC32 crc = new CRC32();
                        crc.update(data);
                        x = crc.getValue();
                        bitLen = 32;
                        break;
                    case 2:
                        byte[] sha = SHA256.getHash(data);
                        x = ByteBuffer.wrap(sha).asLongBuffer().get();
                        break;
                    case 3:
                        x = Hash.hashCode(data);
                        break;
                    }
                    set.add(x);
                    for (int b = 0; b < 64; b++) {
                        if ((x & 1) == 1) {
                            bitCounts[b]++;
                        }
                        x >>>= 1;
                    }
                }
                // System.out.println("algo " + algo + " len=" + len + " size=" + set.size() + " " + Arrays.toString(bitCounts));
                int min = 440, max = 560;
                int expSize = 985;
                if (len == 1) {
                    expSize = 245;
                    min -= 40;
                    max += 40;
                } else if (len == 2) {
                    expSize = 940;
                    min -= 20;
                    max += 20;
                } else {
                }
                if (algo == 0) {
                    min -= 200;
                    max += 200;
                    expSize -= 10;
                }

                for (int i = 0; i < bitLen; i++) {
                    assertTrue("bit " + i, bitCounts[i] > min && bitCounts[i] < max);
                }
                assertTrue(set.size() > expSize);
            }
        }
    }

    @Test
    public void reduce() {
        Random r = new Random(0);
        for (int i = 0; i < 1_000_000; i++) {
            long x = r.nextLong();
            int max = r.nextInt(10_000);
            int got = Hash.reduce(x, max);
            if (max == 0) {
                assertEquals(0, got);
            } else {
                assertTrue(got >= 0 && got < max);
                assertEquals(0, Hash.reduce(0, max));
                assertEquals(max - 1, Hash.reduce(-1, max));
            }
        }
    }

}
