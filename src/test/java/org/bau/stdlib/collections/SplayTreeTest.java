package org.bau.stdlib.collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.List;
import java.util.Random;
import java.util.TreeMap;

import org.junit.Test;

public class SplayTreeTest {

    @Test
    public void nullKeys() {
        for (SortedMap<Integer, String> tree : this.<Integer, String>trees()) {
            assertNull(tree.higherKey(null));
            assertNullKeysRejected(tree);
            assertEquals(0, tree.size());
            tree.put(1, null);
            assertNullKeysRejected(tree);
            assertEquals(1, tree.size());
            assertNull(tree.get(1));
            assertEquals(Integer.valueOf(1), tree.higherKey(null));
            tree.put(1, "updated");
            assertEquals("updated", tree.get(1));
        }
    }

    @Test
    public void extremeComparisonResults() {
        for (SortedMap<Key, Integer> tree : this.<Key, Integer>trees()) {
            TreeMap<Key, Integer> expected = new TreeMap<>();
            for (int i = 0; i < 4; i++) {
                tree.put(new Key(i), i);
                expected.put(new Key(i), i);
            }
            assertEquals(Integer.valueOf(0), tree.get(new Key(0)));
            assertEquals(Integer.valueOf(1), tree.get(new Key(1)));
            Random random = new Random(1);
            for (int i = 0; i < 5000; i++) {
                Key key = new Key(random.nextInt(128));
                switch (random.nextInt(3)) {
                case 0:
                    int value = random.nextInt();
                    tree.put(key, value);
                    expected.put(key, value);
                    break;
                case 1:
                    tree.remove(key);
                    expected.remove(key);
                    break;
                default:
                    break;
                }
                assertEquals(expected.size(), tree.size());
                assertEquals(expected.get(key), tree.get(key));
                assertEquals(expected.higherKey(key), tree.higherKey(key));
            }
            for (Key key : expected.keySet()) {
                assertEquals(expected.get(key), tree.get(key));
            }
        }
    }

    private void assertNullKeysRejected(SortedMap<Integer, String> tree) {
        assertThrows(NullPointerException.class, () -> tree.get(null));
        assertThrows(NullPointerException.class, () -> tree.put(null, "value"));
        assertThrows(NullPointerException.class, () -> tree.remove(null));
    }

    private <K extends Comparable<K>, V> List<SortedMap<K, V>> trees() {
        return List.of(new SplayTree<>(), new SplayTree<>());
    }

    private record Key(int value) implements Comparable<Key> {
        @Override
        public int compareTo(Key other) {
            return value == other.value ? 0
                    : value < other.value ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        }
    }
}
