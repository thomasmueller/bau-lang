package org.bau.stdlib.collections;

import java.util.ArrayList;
import java.util.List;

public class ScapegoatTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private static final int ALPHA = 66;
    private static final double LOG_ALPHA = Math.log(100.0 / ALPHA);
    private Node<K, V> root;
    private int size;
    private int maxSize;
    private boolean unbalanced;

    @Override
    public int size() {
        return size;
    }

    @Override
    public void clear() {
        root = null;
        size = maxSize = 0;
        unbalanced = false;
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
        if (candidate == null) {
            return null;
        }
        return candidate.key;
    }

    @Override
    public void put(K key, V value) {
        if (key == null) {
            throw new NullPointerException("key must not be null");
        }
        unbalanced = false;
        root = insert(root, key, value, 0);
    }

    private Node<K, V> insert(Node<K, V> node, K key, V value, int depth) {
        if (node == null) {
            maxSize = Math.max(maxSize, ++size);
            unbalanced = depth > (int) (Math.log(maxSize) / LOG_ALPHA);
            return new Node<>(key, value);
        }
        int cmp = key.compareTo(node.key);
        if (cmp < 0) {
            node.left = insert(node.left, key, value, depth + 1);
        } else if (cmp > 0) {
            node.right = insert(node.right, key, value, depth + 1);
        } else {
            node.value = value;
        }
        if (unbalanced) {
            int leftSize = size(node.left), rightSize = size(node.right);
            if (Math.max(leftSize, rightSize) * 100L > ALPHA * (1L + leftSize + rightSize)) {
                node = rebuildTree(node);
                unbalanced = false;
            }
        }
        return node;
    }

    @Override
    public void remove(K key) {
        root = delete(root, key);
        if (size * 100L < ALPHA * (long) maxSize) {
            root = rebuildTree(root);
            maxSize = size;
        }
    }

    private Node<K, V> delete(Node<K, V> node, K key) {
        if (node == null) {
            return null;
        }
        int cmp = key.compareTo(node.key);
        if (cmp < 0) {
            node.left = delete(node.left, key);
        } else if (cmp > 0) {
            node.right = delete(node.right, key);
        } else {
            if (node.left == null || node.right == null) {
                size--;
                return node.left == null ? node.right : node.left;
            }
            Node<K, V> successor = node.right;
            while (successor.left != null) {
                successor = successor.left;
            }
            node.key = successor.key;
            node.value = successor.value;
            node.right = delete(node.right, successor.key);
        }
        return node;
    }

    private int size(Node<K, V> node) {
        return node == null ? 0 : 1 + size(node.left) + size(node.right);
    }

    private Node<K, V> rebuildTree(Node<K, V> node) {
        List<Node<K, V>> nodes = new ArrayList<>();
        flatten(node, nodes);
        return buildBalanced(nodes, 0, nodes.size());
    }

    private void flatten(Node<K, V> node, List<Node<K, V>> nodes) {
        if (node != null) {
            flatten(node.left, nodes);
            nodes.add(node);
            flatten(node.right, nodes);
        }
    }

    private Node<K, V> buildBalanced(List<Node<K, V>> nodes, int lo, int hi) {
        if (lo == hi) {
            return null;
        }
        int mid = (lo + hi) >>> 1;
        Node<K, V> node = nodes.get(mid);
        node.left = buildBalanced(nodes, lo, mid);
        node.right = buildBalanced(nodes, mid + 1, hi);
        return node;
    }

    private static class Node<K, V> {
        K key;
        V value;
        Node<K, V> left, right;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }
}
