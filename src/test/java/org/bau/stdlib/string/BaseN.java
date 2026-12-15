package org.bau.stdlib.string;

public class BaseN {

    static String toBinary(long x) {
        return toString(x, 2);
    }

    // only for positive x and base 2 .. 10
    // on error, null is returned
    static String toString(long x, int base) {
        if (base < 2 || base > 10 || x < 0) {
            // error
            return null;
        }
        x = -x;
        byte[] buff = new byte[65];
        int pos = 64;
        while (pos == 64 || x != 0) {
            long d = x % base;
            buff[pos--] = (byte) ('0' - d);
            x = x / base;
        }
        return new String(buff, pos + 1, 64 - pos);
    }

    static long parseBinary(String s) {
        return parseInt(s, 2);
    }

    // only for 0 and positive numbers
    // on error, -1 is returned
    static long parseInt(String s, int base) {
        if (base < 2 || base > 10) {
            return -1;
        }
        long x = 0;
        for (int i = 0; i < s.length(); i++) {
            int c = s.charAt(i) - '0';
            if (c < 0 || c >= base) {
                return -1;
            }
            x = x * base + c;
        }
        return x;
    }

}
