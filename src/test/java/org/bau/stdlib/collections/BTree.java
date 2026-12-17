package org.bau.stdlib.collections;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class BTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private static final int ROOT = 0;
    HashMap<Integer, Page<K, V>> pages = new HashMap<>();
    private int maxPageSize = 10;
    private int pageCount;
    private int size;

    public int newPageId() {
        return ++pageCount;
    }

    BTree() {
        clear();
    }

    void setMaxPageSize(int maxPageSize) {
        this.maxPageSize = maxPageSize;
    }

    @Override
    public V get(K key) {
        if (key == null) {
            throw new IllegalArgumentException("key must not be null");
        }
        Page<K, V> root = pages.get(ROOT);
        while (true) {
            if (!root.isInnerNode()) {
                int index = root.getKeyIndex(key);
                if (index >= 0) {
                    return root.getValue(index);
                }
                return null;
            }
            int index = root.getKeyIndex(key);
            if (index < 0) {
                index = -index - 2;
            }
            index++;
            int pageId = root.getChild(index);
            root = pages.get(pageId);
            // continue with the new page
        }
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public void clear() {
        pages.clear();
        pages.put(ROOT, new Page<K, V>(false)) ;
        size = 0;
    }

    @Override
    public void remove(K key) {
        put(ROOT, key, null);
    }

    @Override
    public K higherKey(K key) {
        return higherKey(ROOT, key);
    }

    private K higherKey(int pageName, K key) {
        Page<K, V> page = pages.get(pageName);
        if (!page.isInnerNode()) {
            K nextKey = page.getNextKey(key);
            if (nextKey != null) {
                return nextKey;
            }
            return null;
        }
        int index;
        index = key == null ? -1 : page.getKeyIndex(key);
        if (index < 0) {
            index = -index - 2;
        }
        index++;
        for (; index < page.children.size(); index++) {
            int pageId = page.getChild(index);
            K result = higherKey(pageId, key);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    /**
     * Put a value.
     * To remove an entry, the value needs to be null.
     *
     * @param key the key
     * @param value the value
     */
    public void put(K key, V value) {
        if (key == null) {
            throw new NullPointerException();
        }
        put(ROOT, key, value);
    }

    private void put(int rootPageId, K key, V value) {
        int pageId = rootPageId;
        Page<K, V> page = pages.get(pageId);
        ArrayList<Integer> parents = new ArrayList<>();
        K k = key;
        while (true) {
            int index = page.getKeyIndex(k);
            if (!page.isInnerNode()) {
                if (index >= 0) {
                    if (value == null) {
                        page.removeRecord(index);
                        size--;
                    } else {
                        page.setValue(index, value);
                    }
                } else {
                    // not found
                    if (value == null) {
                        // nothing to do
                        return;
                    }
                    page.insertValue(-index - 1, k, value);
                    size++;
                }
                break;
            }
            parents.add(pageId);
            if (index < 0) {
                index = -index - 2;
            }
            index++;
            pageId = page.getChild(index);
            page = pages.get(pageId);
            // continue with the new page
        }
        pages.put(pageId, page);
        splitOrMerge(pageId, page, parents);
    }

    private void splitOrMerge(int pageId, Page<K, V> page, ArrayList<Integer> parents) {
        int size = page.keys.size();
        if (size > maxPageSize && page.canSplit()) {
            split(pageId, page, parents);
        } else if (page.getEntryCount() == 0) {
            merge(pageId, page, parents);
        }
    }

    private void merge(int pageId, Page<K, V> page, ArrayList<Integer> parents) {
        if (page.getEntryCount() > 0) {
            return;
        }
        if (parents.isEmpty()) {
            // root: ignore
            return;
        }
        int parentPageId = parents.remove(parents.size() - 1);
        Page<K, V> parent = pages.get(parentPageId);
        for (int i = 0; i < parent.getEntryCount(); i++) {
            int pf = parent.getChild(i);
            if (pf == pageId) {
                if (parent.getEntryCount() == 1) {
                    parent = new Page<K, V>(false);
                    if (parentPageId != ROOT) {
                        int newParent = newPageId();
                        pages.put(newParent, parent);
                        updateChildPage(parents.get(parents.size() - 1), parentPageId, newParent);
                        parentPageId = newParent;
                    }
                } else if (i == parent.getEntryCount() - 1) {
                    // remove the last entry
                    parent.removeKey(i - 1);
                    parent.removeEntry(i);
                } else {
                    parent.removeKey(i);
                    parent.removeEntry(i);
                }
                pages.put(parentPageId, parent);
                merge(parentPageId, parent, parents);
                break;
            }
        }
    }

    private void updateChildPage(int pageId, int oldChild, int newChild) {
        Page<K, V> page = pages.get(pageId);
        for (int i = 0; i < page.getEntryCount(); i++) {
            if (page.getChild(i) == oldChild) {
                page.setChild(i, newChild);
                pages.put(pageId, page);
                return;
            }
        }
    }

    private void split(int pageId, Page<K, V> page, ArrayList<Integer> parents) {
        List<K> keys = new ArrayList<>(page.getKeys());
        int parentPageId, newPageId1, newPageId2;
        Page<K, V> parentPage, newPage1, newPage2;
        boolean isInternalNode = page.isInnerNode();
        if (parents.isEmpty()) {
            // new root
            parentPageId = pageId;
            parentPage = new Page<K, V>(true);
            newPageId1 = newPageId();
            parentPage.addChild(0, null, newPageId1);
        } else {
            parentPageId = parents.remove(parents.size() - 1);
            parentPage = pages.get(parentPageId);
            newPageId1 = pageId;
        }
        newPage1 = new Page<K, V>(isInternalNode);
        newPageId2 = newPageId();
        newPage2 = new Page<K, V>(isInternalNode);
        int sentinelIndex = keys.size() / 2;
        K sentinel = keys.get(sentinelIndex);
        if (!isInternalNode) {
            // leaf
            for (int i = 0; i < keys.size() / 2; i++) {
                K k = keys.get(i);
                V v = page.getValue(i);
                newPage1.appendValue(k, v);
            }
            for (int i = keys.size() / 2; i < keys.size(); i++) {
                K k = keys.get(i);
                V v = page.getValue(i);
                newPage2.appendValue(k, v);
            }
        } else {
            // inner node
            newPage1.addChild(0, null, page.getChild(0));
            for (int i = 1; i <= keys.size() / 2; i++) {
                K p = keys.get(i - 1);
                newPage1.appendChild(p, page.getChild(i));
            }
            newPage2.addChild(0, null, page.getChild(keys.size() / 2 + 1));
            for (int i = keys.size() / 2 + 2; i <= keys.size(); i++) {
                K p = keys.get(i - 1);
                newPage2.appendChild(p, page.getChild(i));
            }
        }
        // insert sentinel into parent
        int index = parentPage.getKeyIndex(sentinel);
        parentPage.addChild(-index, sentinel, newPageId2);
        pages.put(newPageId1, newPage1);
        pages.put(newPageId2, newPage2);
        pages.put(parentPageId, parentPage);
        splitOrMerge(parentPageId, parentPage, parents);
    }

    public static class Page<K extends Comparable<K>, V> {
        private ArrayList<K> keys = new ArrayList<>();
        private ArrayList<Integer> children = new ArrayList<>();
        private ArrayList<V> values = new ArrayList<>();
        private boolean innerNode;

        Page(boolean innerNode) {
            this.innerNode = innerNode;
            if (innerNode) {
                children = new ArrayList<>();
            } else {
                values = new ArrayList<>();
            }
        }

        public void addChild(int index, K childKey, int newChildId) {
            if (index > 0) {
                keys.add(index - 1, childKey);
            }
            children.add(index, newChildId);
        }

        public void setValue(int index, V value) {
            values.set(index, value);
        }

        public void setChild(int index, int child) {
            children.set(index, child);
        }

        public void removeRecord(int index) {
            keys.remove(index);
            if (innerNode) {
                children.remove(index);
            } else {
                values.remove(index);
            }
        }

        public void appendValue(K k, V v) {
            keys.add(k);
            values.add(v);
        }

        public void appendChild(K k, int child) {
            keys.add(k);
            children.add(child);
        }

        public void insertValue(int index, K key, V value) {
            keys.add(index, key);
            values.add(index, value);
        }

        public boolean canSplit() {
            if (innerNode) {
                return keys.size() > 2;
            } else {
                return keys.size() > 1;
            }
        }

        public List<K> getKeys() {
            return keys;
        }

        public int getKeyIndex(K key) {
            if (keys.isEmpty()) {
                return -1;
            }
            return binarySearch(keys, key, 0, keys.size() - 1);
        }

        private static <K extends Comparable<K>> int binarySearch(ArrayList<K> list, K key, int low, int high) {
            int x = (low + high) >>> 1;
            while (low <= high) {
                K midVal = list.get(x);
                int comp = key.compareTo(midVal);
                if (comp > 0) {
                    low = x + 1;
                } else if (comp < 0) {
                    high = x - 1;
                } else {
                    return x;
                }
                x = (low + high) >>> 1;
            }
            return -(low + 1);
        }

        public V getValue(int index) {
            return values.get(index);
        }

        public int getChild(int index) {
            return children.get(index);
        }

        public K getNextKey(K largerThan) {
            int index;
            if (largerThan == null) {
                index = 0;
            } else {
                index = getKeyIndex(largerThan);
                if (index < 0) {
                    index = -index - 1;
                } else {
                    index++;
                }
            }
            if (index < 0 || index >= keys.size()) {
                return null;
            }
            return keys.get(index);
        }

        public void removeKey(int index) {
            keys.remove(index);
        }

        public void removeEntry(int index) {
            if (innerNode) {
                children.remove(index);
            } else {
                values.remove(index);
            }
        }

        public boolean isInnerNode() {
            return innerNode;
        }

        public int getEntryCount() {
            return Math.max(values.size(), children.size());
        }

    }

}
