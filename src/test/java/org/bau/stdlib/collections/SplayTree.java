package org.bau.stdlib.collections;

import java.util.Objects;

public class SplayTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private Node<K, V> root;
    private int size;

    @Override
    public V get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        if (root == null) {
            return null;
        }
        splay(key);
        if (root.key.compareTo(key) == 0) {
            return root.value;
        }
        return null;
    }

    @Override
    public K higherKey(K key) {
        Node<K, V> node = root, candidate = null;
        while (node != null) {
            if (key == null || key.compareTo(node.key) < 0) {
                candidate = node;
                node = node.left;
            } else {
                node = node.right;
            }
        }
        if (candidate != null) {
            splay(candidate.key);
            return candidate.key;
        }
        return null;
    }

    @Override
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        if (root == null) {
            root = new Node<>(key, value);
            size++;
            return;
        }
        splay(key);
        int cmp = key.compareTo(root.key);
        if (cmp == 0) {
            root.value = value;
            return;
        }
        Node<K, V> newNode = new Node<>(key, value);
        boolean left = cmp < 0;
        newNode.set(left, root.get(left));
        newNode.set(!left, root);
        root.set(left, null);
        root = newNode;
        size++;
    }

    @Override
    public void remove(K key) {
        Objects.requireNonNull(key, "key must not be null");
        if (root == null) {
            return;
        }
        splay(key);
        if (key.compareTo(root.key) == 0) {
            size--;
            Node<K, V> right = root.right;
            root = root.left;
            if (root == null) {
                root = right;
            } else {
                splay(key);
                root.right = right;
            }
        }
    }

    private void splay(K key) {
        Node<K, V> header = new Node<>(null, null), left = header, right = header;
        while (true) {
            int cmp = key.compareTo(root.key);
            if (cmp == 0) {
                break;
            }
            boolean isLeft = cmp < 0;
            if (root.get(isLeft) == null) {
                break;
            }
            int next = key.compareTo(root.get(isLeft).key);
            if (isLeft ? next < 0 : next > 0) {
                root = rotate(root, !isLeft);
                if (root.get(isLeft) == null) {
                    break;
                }
            }
            if (isLeft) {
                right.left = root;
                right = root;
            } else {
                left.right = root;
                left = root;
            }
            root = root.get(isLeft);
        }
        left.right = root.left;
        right.left = root.right;
        root.left = header.right;
        root.right = header.left;
    }

    private Node<K, V> rotate(Node<K, V> node, boolean left) {
        Node<K, V> child = node.get(!left);
        node.set(!left, child.get(left));
        child.set(left, node);
        return child;
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public void clear() {
        root = null;
        size = 0;
    }

    private static class Node<K, V> {
        K key;
        V value;
        Node<K, V> left, right;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }

        Node<K, V> get(boolean isLeft) {
            if (isLeft) {
                return left;
            }
            return right;
        }

        void set(boolean isLeft, Node<K, V> child) {
            if (isLeft) {
                left = child;
            } else {
                right = child;
            }
        }
    }
}
