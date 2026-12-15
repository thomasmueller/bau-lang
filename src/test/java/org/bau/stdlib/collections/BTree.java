package org.bau.stdlib.collections;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class BTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    Page<K, V> root = new Page<K, V>(false);
    HashMap<String, Page<K, V>> pages = new HashMap<>();
    private int maxFileSize = 10;
    private int fileCount;

    public String newFileName() {
        return "" + fileCount++;
    }

    BTree() {
        pages.put("root", new Page<K, V>(false)) ;
    }

    @Override
    public V get(K key) {
        if (key == null) {
            throw new IllegalArgumentException("key must not be null");
        }
        Page<K, V> root = this.root;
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
            String fileName = root.getChild(index);
            root = pages.get(fileName);
            // continue with the new file
        }
    }


    @Override
    public int size() {

        // BUG: not implemented - always returns 0. TODO: track the number of entries.
        return 0;
    }

    @Override
    public void clear() {
        // BUG: not implemented - does nothing. TODO: reset root, pages and fileCount.
    }

    @Override
    public void remove(K key) {
        // BUG: not implemented - does nothing. TODO: remove the entry (put(key, null)) and fix up pages.
    }

    @Override
    public K higherKey(K key) {
        // BUG: not implemented - always returns null. TODO: use Page.getNextKey() on the root path.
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
        put("root", key, value);
    }

    /**
     * Put a value.
     *
     * @param rootFileName
     * @param key
     * @param value (DELETED if we need to put that, or null to remove the entry)
     * @return the file name of the root (different than the passed file name, if the file was copied)
     */
    private void put(String rootFileName, K key, V value) {
        String fileName = rootFileName;
        Page<K, V> page = pages.get(fileName);
        ArrayList<String> parents = new ArrayList<>();
        K k = key;
        while (true) {
            int index = page.getKeyIndex(k);
            if (!page.isInnerNode()) {
                if (index >= 0) {
                    if (value == null) {
                        page.removeRecord(index);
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
                }
                break;
            }
            parents.add(fileName);
            if (index < 0) {
                index = -index - 2;
            }
            index++;
            fileName = page.getChild(index);
            page = pages.get(fileName);
            // continue with the new file
        }
        pages.put(fileName, page);
        splitOrMerge(fileName, page, parents);
    }

    private void splitOrMerge(String fileName, Page<K, V> file, ArrayList<String> parents) {
        int size = file.values.size();
        if (size > maxFileSize && file.canSplit()) {
            split(fileName, file, parents);
        } else if (file.getKeys().size() == 0) {
            merge(fileName, file, parents);
        }
    }

    private void merge(String fileName, Page<K, V> file, ArrayList<String> parents) {
        if (file.getValueCount() > 0) {
            return;
        }
        if (parents.isEmpty()) {
            // root: ignore
            return;
        }
        String parentFileName = parents.remove(parents.size() - 1);
        Page<K, V> parentFile = pages.get(parentFileName);
        for (int i = 0; i < parentFile.getValueCount(); i++) {
            String pf = parentFile.getChild(i);
            if (pf.equals(fileName)) {
                if (parentFile.getValueCount() == 1) {
                    parentFile = new Page<K, V>(false);
                    if (!parentFileName.startsWith("root")) {
                        String newParentFileName = "leaf" + parentFileName.substring("leaf".length());
                        pages.put(newParentFileName, parentFile);
                        updateChildFileName(parents.get(parents.size() - 1), parentFileName, newParentFileName);
                        parentFileName = newParentFileName;
                    }
                } else if (i == parentFile.getValueCount() - 1) {
                    // remove the last entry
                    parentFile.removeKey(i - 1);
                    parentFile.removeValue(i);
                } else {
                    parentFile.removeKey(i);
                    parentFile.removeValue(i);
                }
                pages.put(parentFileName, parentFile);
                merge(parentFileName, parentFile, parents);
                break;
            }
        }
    }

    private void updateChildFileName(String fileName, String oldChild, String newChild) {
        Page<K, V> file = pages.get(fileName);
        for (int i = 0; i < file.getValueCount(); i++) {
            if (file.getChild(i).equals(oldChild)) {
                file.setChild(i, newChild);
                pages.put(fileName, file);
                return;
            }
        }
    }

    private void split(String fileName, Page<K, V> file, ArrayList<String> parents) {
        List<K> keys = new ArrayList<>(file.getKeys());
        String parentFileName, newFileName1, newFileName2;
        Page<K, V> parentFile, newFile1, newFile2;
        boolean isInternalNode = file.isInnerNode();
        if (parents.isEmpty()) {
            // new root
            parentFileName = fileName;
            parentFile = new Page(true);
            newFileName1 = (isInternalNode ? "inner" : "leaf") +
                    newFileName();
            parentFile.addChild(0, null, newFileName1);
        } else {
            parentFileName = parents.remove(parents.size() - 1);
            parentFile = pages.get(parentFileName);
            newFileName1 = fileName;
        }
        newFile1 = new Page(isInternalNode);
        newFileName2 = (isInternalNode ? "inner" : "leaf") +
                newFileName();
        newFile2 = new Page(isInternalNode);
        int sentinelIndex = keys.size() / 2;
        K sentinel = keys.get(sentinelIndex);
//        // shorten the sentinel if possible
//        K beforeSentinal = keys.get(sentinelIndex - 1);
//        while (sentinel.length() > 0 && !isInternalNode) {
//            // for internal nodes, there might be other keys on the left side
//            // that might be shoter than the entry before the sentinel
//            K oneShorter = sentinel.substring(0, sentinel.length() - 1);
//            if (beforeSentinal.compareTo(oneShorter) >= 0) {
//                break;
//            }
//            sentinel = oneShorter;
//        }
        if (!isInternalNode) {
            // leaf
            for (int i = 0; i < keys.size() / 2; i++) {
                K k = keys.get(i);
                V v = file.getValue(i);
                newFile1.appendValue(k, v);
            }
            for (int i = keys.size() / 2; i < keys.size(); i++) {
                K k = keys.get(i);
                V v = file.getValue(i);
                newFile2.appendValue(k, v);
            }
        } else {
            // inner node
            newFile1.addChild(0, null, file.getChild(0));
            for (int i = 1; i <= keys.size() / 2; i++) {
                K p = keys.get(i - 1);
                newFile1.appendChild(p, file.getChild(i));
            }
            newFile2.addChild(0, null, file.getChild(keys.size() / 2 + 1));
            for (int i = keys.size() / 2 + 2; i <= keys.size(); i++) {
                K p = keys.get(i - 1);
                newFile2.appendChild(p, file.getChild(i));
            }
        }
        // insert sentinel into parent
        int index = parentFile.getKeyIndex(sentinel);
        parentFile.addChild(-index, sentinel, newFileName2);
        pages.put(newFileName1, newFile1);
        pages.put(newFileName2, newFile2);
        pages.put(parentFileName, parentFile);
        splitOrMerge(parentFileName, parentFile, parents);
    }

    public static class Page<K extends Comparable<K>, V> {
        private ArrayList<K> keys = new ArrayList<>();
        private ArrayList<String> children = new ArrayList<>();
        private ArrayList<V> values = new ArrayList<>();
        private boolean innerNode;
        // -1: beginning; 0: middle; 1: end
        private int lastSearchIndex;

        Page(boolean innerNode) {
            this.innerNode = innerNode;
            if (innerNode) {
                children = new ArrayList<>();
            } else {
                values = new ArrayList<>();
            }
        }

        public void addChild(int index, K childKey, String newChildFileName) {
            if (index > 0) {
                keys.add(index - 1, childKey);
            }
            children.add(index, newChildFileName);
        }

        public void setValue(int index, V value) {
            values.set(index, value);
        }

        public void setChild(int index, String child) {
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

        public void appendChild(K k, String v) {
            keys.add(k);
            children.add(v);
        }

        public void insertValue(int index, K key, V value) {
            keys.add(index, key);
            values.add(index, value);
        }

        public void insertChild(int index, K key, String value) {
            keys.add(index, key);
            children.add(index, value);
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
            int index;
            if (keys.isEmpty()) {
                return -1;
            }
            if (lastSearchIndex == Integer.MAX_VALUE) {
                if (key.compareTo(keys.get(keys.size() - 1)) > 0) {
                    index = -(keys.size() + 1);
                } else {
                    index = Collections.binarySearch(keys, key);
                }
            } else if (lastSearchIndex == Integer.MIN_VALUE) {
                if (key.compareTo(keys.get(0)) < 0) {
                    index = -1;
                } else {
                    index = Collections.binarySearch(keys, key);
                }
            } else if (lastSearchIndex == 0 || keys.size() < 8) {
                index = Collections.binarySearch(keys, key);
            } else {
                index = binarySearchWithGuess(keys, key, lastSearchIndex);
                lastSearchIndex = Math.abs(index);
            }
            if (index == -(keys.size() + 1)) {
                lastSearchIndex = Integer.MAX_VALUE;
            } else if (index == -1) {
                lastSearchIndex = Integer.MIN_VALUE;
            } else {
                lastSearchIndex = Math.abs(index);
            }
            return index;
        }

        private static <K extends Comparable<K>> int binarySearchWithGuess(ArrayList<K> list, K key, int guess) {
            int x = guess;
            int low = 0;
            int high = list.size() - 1;
            int step = 2;
            while (low <= high) {
                x = Math.max(x, low);
                x = Math.min(x, high);
                K midVal = list.get(x);
                int comp = key.compareTo(midVal);
                if (comp > 0) {
                    low = x + 1;
                    x = low + step;
                } else if (comp < 0) {
                    high = x - 1;
                    x = high - step;
                } else {
                    return x;
                }
                if (high - low < 8 || step >= 256) {
                    int result = binarySearch(list, key, low, high);
                    return result;
                }
                step *= 8;
            }
            return -(low + 1);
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

        public String getChild(int index) {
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

        public void removeValue(int index) {
            values.remove(index);
        }

        public boolean isInnerNode() {
            return innerNode;
        }

        public int getValueCount() {
            return values.size();
        }

        public K getKey(int index) {
            return keys.get(index);
        }

    }

}
