package org.bau.stdlib.math;

public class FastDivide {

    private final long multiply;
    private final int shift;

    private FastDivide(long multiply, int shift) {
        this.multiply = multiply;
        this.shift = shift;
    }

    // x must be at most Integer.MAX_VALUE
    public long divide(long x) {
        return (x * multiply) >>> shift;
    }

    // the divisor must be between 0 and Integer.MAX_VALUE
    public static FastDivide build(long divisor) {
        if (divisor <= 0) {
            throw new IllegalArgumentException("not a positive divisor");
        } else if (divisor >= Integer.MAX_VALUE / 2) {
            throw new IllegalArgumentException("divisor too large");
        }
        int shift = 32 + (64 - Long.numberOfLeadingZeros(divisor - 1));
        long multiply = (1L << shift) / divisor;
        if ((1L << 32) - multiply * divisor <= multiply - 1) {
            multiply++;
        }
        return new FastDivide(multiply, shift);
    }

}
