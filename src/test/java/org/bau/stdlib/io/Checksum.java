package org.bau.stdlib.io;

public class Checksum {

    private static final int POLYNOMIAL = 0xedb88320;
    private static final int MOD_ADLER = 65521;

    public static long crc32(byte[] value) {
        int crc = 0xffffffff;
        for (byte b : value) {
            crc ^= b & 0xff;
            for (int i = 0; i < 8; i++) {
                int mask = -(crc & 1);
                crc = (crc >>> 1) ^ (POLYNOMIAL & mask);
            }
        }
        return (~crc) & 0xffffffffL;
    }

    public static int adler32(byte[] value) {
        int a = 1;
        int b = 0;
        for (byte x : value) {
            a = (a + (x & 0xff)) % MOD_ADLER;
            b = (b + a) % MOD_ADLER;
        }
        return (b << 16) | a;
    }

}
