package org.bau.stdlib.collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Collections;
import org.junit.Test;

public class BTreeTest {

    @Test
    public void getOnEmptyTreeReturnsNull() {
        BTree tree = new BTree();
        assertNull(tree.get("anything"));
    }

    @Test
    public void getWithNullKeyThrows() {
        BTree tree = new BTree();
        try {
            tree.get(null);
            fail("expected IllegalArgumentException for null key");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test
    public void newFileNameIncrements() {
        BTree tree = new BTree();
        assertEquals("0", tree.newFileName());
        assertEquals("1", tree.newFileName());
        assertEquals("2", tree.newFileName());
    }

    @Test
    public void pageGetKeyIndexFindsExistingKeys() {
        BTree.Page page = new BTree.Page(false);
        ArrayList<String> keys = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            keys.add(String.format("key-%03d", i));
        }
        for (String k : keys) {
            page.appendRecord(k, "value-" + k);
        }
        for (int i = 0; i < keys.size(); i++) {
            assertEquals(i, page.getKeyIndex(keys.get(i)));
        }
    }

    @Test
    public void pageGetKeyIndexReturnsNegativeForMissingKeys() {
        BTree.Page page = new BTree.Page(false);
        ArrayList<String> keys = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            keys.add(String.format("key-%03d", i));
        }
        for (String k : keys) {
            page.appendRecord(k, "value-" + k);
        }
        // missing key between existing keys: insertion point is 5, so index = -(5+1)
        assertEquals(-6, page.getKeyIndex("key-004x"));
        // missing key before all keys: insertion point is 0, so index = -1
        assertEquals(-1, page.getKeyIndex("aaa"));
        // missing key after all keys: insertion point is size, so index = -(size+1)
        assertEquals(-21, page.getKeyIndex("zzz"));
    }

    @Test
    public void pageGetKeyIndexWithGuessPath() {
        // with >= 8 keys, repeated searches exercise the lastSearchIndex guess path
        BTree.Page page = new BTree.Page(false);
        ArrayList<String> keys = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            keys.add(String.format("key-%03d", i));
        }
        for (String k : keys) {
            page.appendRecord(k, "value-" + k);
        }
        // repeated searches, including missing keys, to exercise the guess path
        for (int round = 0; round < 5; round++) {
            for (int i = 0; i < keys.size(); i++) {
                assertEquals(i, page.getKeyIndex(keys.get(i)));
            }
            for (int i = 0; i < keys.size(); i++) {
                String missing = "key-" + String.format("%03d", i) + "x"; // sorts right after key-i
                int expected = Collections.binarySearch(keys, missing);
                assertEquals(expected, page.getKeyIndex(missing));
            }
        }
    }

    @Test
    public void pageGetNextKeyReturnsSmallestGreaterKey() {
        BTree.Page page = new BTree.Page(false);
        ArrayList<String> keys = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            keys.add(String.format("key-%03d", i));
        }
        for (String k : keys) {
            page.appendRecord(k, "value-" + k);
        }
        // existing key: next key is the one after it
        assertEquals("key-005", page.getNextKey("key-004"));
        // missing key: next key is the first key strictly greater than it
        assertEquals("key-005", page.getNextKey("key-004x"));
        // key after all keys: null
        assertNull(page.getNextKey("key-009"));
        // key before all keys: first key
        assertEquals("key-000", page.getNextKey("aaa"));
    }

    @Test
    public void pageGetNextKeyWithNullReturnsFirstKey() {
        BTree.Page page = new BTree.Page(false);
        page.appendRecord("b", "v1");
        page.appendRecord("c", "v2");
        assertEquals("b", page.getNextKey(null));
    }
}
