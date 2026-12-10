package org.bau.stdlib.sort;

import java.util.Comparator;

public class BinarySearch {

    public static <T extends Comparable<T>> int binarySearch(T[] d, T x) {
        return binarySearch(d, x, 0, d.length);
    }

    // from: including; to: excluding
    public static <T extends Comparable<T>> int binarySearch(T[] d, T x, int from, int to) {
        while (from < to) {
            int m = (from + to) >>> 1;
            int cmp = x.compareTo(d[m]);
            if (cmp > 0) {
                from = m + 1;
            } else if (cmp < 0) {
                to = m;
            } else {
                return m;
            }
        }
        return -from - 1;
    }

    // the first index with a value greater than this entry
    // from: including; to: excluding
    public static <T> int binarySearchMax(T[] d, T x, int from, int to, Comparator<T> comp) {
        while (from < to) {
            int m = (from + to) >>> 1;
            if (comp.compare(x, d[m]) >= 0) {
                from = m + 1;
            } else {
                to = m;
            }
        }
        return from;
    }

}
