package org.bau.stdlib.sort;

import java.util.Comparator;

/**
 * Insertion sort.
 *
 * Stable.
 * Worst case: O(n^2)
 * Memory: O(1)
 */
public class InsertionSort {

    public static <T> boolean isSorted(T[] d, int from, int to, Comparator<T> comp) {
        for (int i = from + 1; i < to; i++) {
            if (comp.compare(d[i - 1], d[i]) > 0) {
                return false;
            }
        }
        return true;
    }

    public static <T> void insertionSort(T[] d, int left, int right, Comparator<T> comp) {
        for (int i = left + 1, j; i <= right; i++) {
            T t = d[i];
            for (j = i - 1; j >= left && comp.compare(d[j], t) > 0; j--) {
                d[j + 1] = d[j];
            }
            d[j + 1] = t;
        }
    }

    public static <T> void binaryInsertionSort(T[] d, int left, int right, Comparator<T> comp) {
        for (int i = left + 1; i <= right; i++) {
            T x = d[i];
            int ins = BinarySearch.binarySearchMax(d, x, left, i, comp);
            for (int j = i - 1; j >= ins; j--) {
                d[j + 1] = d[j];
            }
            d[ins] = x;
        }
    }

}
