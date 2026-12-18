package org.bau.stdlib.collections;

import java.util.Random;

public class Treap<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private Node<K, V> root;
    private int size;
    private final Random random = new Random();

    @Override
    public int size() {
        return size;
    }

    @Override
    public void clear() {
        root = null;
        size = 0;
    }

    @Override
    public V get(K key) {
        Node<K, V> node = root;
        while (node != null) {
            int cmp = key.compareTo(node.key);
            if (cmp == 0) {
                return node.value;
            }
            node = cmp < 0 ? node.left : node.right;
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
        return candidate == null ? null : candidate.key;
    }

    @Override
    public void put(K key, V value) {
        if (key == null) {
            throw new NullPointerException("key must not be null");
        }
        root = put(root, key, value, false);
    }

    @Override
    public void remove(K key) {
        if (key != null) {
            root = put(root, key, null, true);
        }
    }

    private Node<K, V> put(Node<K, V> node, K key, V value, boolean remove) {
        if (node == null) {
            if (remove) {
                return null;
            }
            size++;
            return new Node<>(key, value, random.nextInt());
        }
        int cmp = key.compareTo(node.key);
        if (cmp < 0) {
            node.left = put(node.left, key, value, remove);
            if (!remove && node.left.priority > node.priority) {
                return rotateRight(node);
            }
        } else if (cmp > 0) {
            node.right = put(node.right, key, value, remove);
            if (!remove && node.right.priority > node.priority) {
                return rotateLeft(node);
            }
        } else if (remove) {
            size--;
            return merge(node.left, node.right);
        } else {
            node.value = value;
        }
        return node;
    }

    private Node<K, V> merge(Node<K, V> left, Node<K, V> right) {
        if (left == null || right == null) {
            return left == null ? right : left;
        }
        if (left.priority > right.priority) {
            left.right = merge(left.right, right);
            return left;
        }
        right.left = merge(left, right.left);
        return right;
    }

    private Node<K, V> rotateRight(Node<K, V> node) {
        Node<K, V> left = node.left;
        node.left = left.right;
        left.right = node;
        return left;
    }

    private Node<K, V> rotateLeft(Node<K, V> node) {
        Node<K, V> right = node.right;
        node.right = right.left;
        right.left = node;
        return right;
    }

    private static final class Node<K, V> {
        K key;
        V value;
        int priority;
        Node<K, V> left, right;

        Node(K key, V value, int priority) {
            this.key = key;
            this.value = value;
            this.priority = priority;
        }
    }

}
