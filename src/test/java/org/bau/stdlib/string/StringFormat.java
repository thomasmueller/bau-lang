package org.bau.stdlib.string;

public class StringFormat {

    // escape each odd argument
    public static String sql(String... args) {
        int len = 0;
        for (String a : args) {
            len += a.length();
        }
        StringBuilder buff = new StringBuilder(len);
        boolean escape = false;
        for (String a : args) {
            if (escape) {
                a = a.replace("\'", "\'\'");
                escape = false;
            } else {
                for (char c : a.toCharArray()) {
                    if (c == '\'') {
                        escape = !escape;
                    }
                }
            }
            buff.append(a);
        }
        return buff.toString();
    }

    public static String format(String... args) {
        int len = 0;
        for (String a : args) {
            len += a.length();
        }
        StringBuilder buff = new StringBuilder(len);
        for (String a : args) {
            buff.append(a);
        }
        return buff.toString();
    }

    public static String pad(String s, int len) {
        return pad(s, len, ' ');
    }

    public static String pad(String s, int len, char ch) {
        if (s.length() >= len) {
            return s;
        }
        return s + new StringBuilder().repeat(ch, len - s.length());
    }

    public static String hex(long x) {
        return Long.toHexString(x);
    }

    public static String hex(long x, int len) {
        String s = Long.toHexString(x);
        if (s.length() >= len) {
            return s;
        }
        return new StringBuilder().repeat('0', len - s.length()) + s;
    }

    public static String pad(long x, int len) {
        return pad(x, len, ' ');
    }

    public static String pad(long x, int len, char ch) {
        String s = Long.toString(x);
        if (s.length() >= len) {
            return s;
        }
        return new StringBuilder().repeat(ch, len - s.length()) + s;
    }

    public static String pad(double x, int len, int precision) {
        return pad(x, len, precision, ' ');
    }

    // does not handle very large or very small numbers
    // does not handle -0.0
    public static String pad(double x, int len, int precision, char ch) {
        precision = Math.min(18, precision);
        precision = Math.max(0, precision);
        StringBuilder buff = new StringBuilder();
        if (x < 0) {
            x = -x;
            buff.append('-');
        }
        if (precision == 0) {
            long y = (long) (x + 0.5);
            buff.append(y);
        } else {
            long scale = 1;
            for (int i = 0; i < precision; i++) {
                scale *= 10;
            }
            long y = (long) (x * scale + 0.5);
            long n = y / scale;
            buff.append(n);
            buff.append('.');
            y -= n * scale;
            for (int i = 0; i < precision; i++) {
                scale /= 10;
                long d = y / scale;
                buff.append((char) ('0' + d));
                y -= d * scale;
            }
        }
        String s = buff.toString();
        if (s.length() >= len) {
            return s;
        }
        return new StringBuilder().repeat(ch, len - s.length()) + s;
    }

}
