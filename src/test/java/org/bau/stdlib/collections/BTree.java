package org.bau.stdlib.collections;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;

public class BTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private static final int ROOT = 0;
    HashMap<Integer, Page<K, V>> pages = new HashMap<>();
    private int maxPageSize = 100;
    private int pageCount;
    private int size;

    BTree() {
        clear();
    }

    public int newPageId() {
        return ++pageCount;
    }

    void setMaxPageSize(int maxPageSize) {
        this.maxPageSize = Math.max(2, maxPageSize);
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public void clear() {
        pages.clear();
        pages.put(ROOT, new Page<>(false));
        size = 0;
    }

    @Override
    public V get(K key) {
        if (key == null) {
            throw new IllegalArgumentException("key must not be null");
        }
        Page<K, V> page = pages.get(ROOT);
        while (page.innerNode) {
            page = pages.get(page.children.get(childIndex(page, key)));
        }
        int index = page.getKeyIndex(key);
        if (index < 0) {
            return null;
        }
        return page.values.get(index);
    }

    private int childIndex(Page<K, V> page, K key) {
        if (key == null) {
            return 0;
        }
        int index = page.getKeyIndex(key);
        if (index < 0) {
            return -index - 1;
        }
        return index + 1;
    }

    @Override
    public K higherKey(K key) {
        return higherKey(ROOT, key);
    }

    private K higherKey(int pageId, K key) {
        Page<K, V> page = pages.get(pageId);
        if (!page.innerNode) {
            return page.getNextKey(key);
        }
        for (int i = childIndex(page, key); i < page.children.size(); i++) {
            K next = higherKey(page.children.get(i), key);
            if (next != null) {
                return next;
            }
        }
        return null;
    }

    @Override
    public void remove(K key) {
        put(key, null);
    }

    /** A null value removes the key. */
    @Override
    public void put(K key, V value) {
        if (key == null) {
            throw new NullPointerException();
        }
        Page<K, V> root = pages.get(ROOT);
        put(root, key, value);
        if (root.keys.size() > maxPageSize) {
            int pageId = newPageId();
            pages.put(pageId, root);
            root = new Page<>(true);
            root.children.add(pageId);
            split(root, 0);
            pages.put(ROOT, root);
        } else if (root.innerNode && root.keys.isEmpty()) {
            pages.put(ROOT, pages.remove(root.children.get(0)));
        }
    }

    private void put(Page<K, V> page, K key, V value) {
        if (page.innerNode) {
            int index = childIndex(page, key);
            Page<K, V> child = pages.get(page.children.get(index));
            put(child, key, value);
            if (child.keys.size() < maxPageSize / 2 && page.children.size() > 1) {
                index = Math.max(0, index - 1);
                merge(page, index);
            }
            if (pages.get(page.children.get(index)).keys.size() > maxPageSize) {
                split(page, index);
            }
            return;
        }
        int index = page.getKeyIndex(key);
        if (index >= 0) {
            if (value == null) {
                page.keys.remove(index);
                page.values.remove(index);
                size--;
            } else {
                page.values.set(index, value);
            }
        } else if (value != null) {
            page.keys.add(-index - 1, key);
            page.values.add(-index - 1, value);
            size++;
        }
    }

    private void merge(Page<K, V> parent, int index) {
        Page<K, V> left = pages.get(parent.children.get(index));
        Page<K, V> right = pages.remove(parent.children.remove(index + 1));
        K sentinel = parent.keys.remove(index);
        if (left.innerNode) {
            left.keys.add(sentinel);
        }
        left.keys.addAll(right.keys);
        left.values.addAll(right.values);
        left.children.addAll(right.children);
    }

    private void split(Page<K, V> parent, int index) {
        Page<K, V> left = pages.get(parent.children.get(index));
        Page<K, V> right = new Page<>(left.innerNode);
        int middle = left.keys.size() / 2;
        K sentinel = left.keys.get(middle);
        int from = middle;
        if (left.innerNode) {
            from += 1;
        }
        right.keys.addAll(left.keys.subList(from, left.keys.size()));
        left.keys.subList(middle, left.keys.size()).clear();
        if (left.innerNode) {
            right.children.addAll(left.children.subList(from, left.children.size()));
            left.children.subList(from, left.children.size()).clear();
        } else {
            right.values.addAll(left.values.subList(middle, left.values.size()));
            left.values.subList(middle, left.values.size()).clear();
        }
        int pageId = newPageId();
        pages.put(pageId, right);
        if (index + 1 > 0) {
            parent.keys.add(index, sentinel);
        }
        parent.children.add(index + 1, pageId);
    }

    public static class Page<K extends Comparable<K>, V> {
        private ArrayList<K> keys = new ArrayList<>();
        private ArrayList<Integer> children = new ArrayList<>();
        private ArrayList<V> values = new ArrayList<>();
        private boolean innerNode;

        Page(boolean innerNode) {
            this.innerNode = innerNode;
        }

        public int getKeyIndex(K key) {
            return Collections.binarySearch(keys, key);
        }

        public K getNextKey(K largerThan) {
            int index = -1;
            if (largerThan != null) {
                index = getKeyIndex(largerThan);
            }
            if (index < 0) {
                index = -index - 1;
            } else {
                index += 1;
            }
            if (index < keys.size()) {
                return keys.get(index);
            }
            return null;
        }

    }
}
