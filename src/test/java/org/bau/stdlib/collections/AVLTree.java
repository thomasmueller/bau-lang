package org.bau.stdlib.collections;

public class AVLTree<K extends Comparable<K>, V> implements SortedMap<K, V> {

    private TreeNode<K, V> root;
    private int size;

    @Override
    public V get(K key) {
        TreeNode<K, V> n = root;
        while (n != null) {
            int compare = key.compareTo(n.key);
            if (compare == 0) {
                return n.value;
            }
            n = child(n, compare < 0);
        }
        return null;
    }

    @Override
    public K higherKey(K key) {
        TreeNode<K, V> n = root, candidate = null;
        while (n != null) {
            if (key == null || key.compareTo(n.key) < 0) {
                candidate = n;
                n = n.left;
            } else {
                n = n.right;
            }
        }
        if (candidate == null) {
            return null;
        }
        return candidate.key;
    }

    @Override
    public void put(K key, V value) {
        root = put(root, key, value, false);
    }

    @Override
    public void remove(K key) {
        root = put(root, key, null, true);
    }

    private TreeNode<K, V> put(TreeNode<K, V> n, K key, V value, boolean remove) {
        if (n == null) {
            if (remove) {
                return null;
            }
            size++;
            return new TreeNode<>(key, value);
        }
        int compare = key.compareTo(n.key);
        int oldHeight = height(child(n, compare < 0));
        if (compare < 0) {
            n.left = put(n.left, key, value, remove);
        } else if (compare > 0) {
            n.right = put(n.right, key, value, remove);
        } else if (!remove) {
            n.value = value;
            return n;
        } else {
            if (n.left == null || n.right == null) {
                size--;
                return child(n, n.left != null);
            }
            TreeNode<K, V> successor = n.right;
            while (successor.left != null) {
                successor = successor.left;
            }
            n.key = successor.key;
            n.value = successor.value;
            n.right = put(n.right, successor.key, null, true);
        }
        if (height(child(n, compare < 0)) == oldHeight) {
            return n;
        }
        return balance(n);
    }

    private TreeNode<K, V> child(TreeNode<K, V> x, boolean isLeft) {
        return isLeft ? x.left : x.right;
    }

    private int height(TreeNode<K, V> n) {
        if (n == null) {
            return 0;
        }
        return n.height;
    }

    private void updateHeight(TreeNode<K, V> n) {
        n.height = 1 + Math.max(height(n.left), height(n.right));
    }

    private TreeNode<K, V> balance(TreeNode<K, V> n) {
        updateHeight(n);
        int balance = height(n.left) - height(n.right);
        if (balance > 1) {
            if (height(n.left.left) < height(n.left.right)) {
                n.left = rotateLeft(n.left);
            }
            return rotateRight(n);
        }
        if (balance < -1) {
            if (height(n.right.right) < height(n.right.left)) {
                n.right = rotateRight(n.right);
            }
            return rotateLeft(n);
        }
        return n;
    }

    private TreeNode<K, V> rotateLeft(TreeNode<K, V> n) {
        TreeNode<K, V> r = n.right;
        n.right = r.left;
        r.left = n;
        updateHeight(n);
        updateHeight(r);
        return r;
    }

    private TreeNode<K, V> rotateRight(TreeNode<K, V> n) {
        TreeNode<K, V> l = n.left;
        n.left = l.right;
        l.right = n;
        updateHeight(n);
        updateHeight(l);
        return l;
    }

    @Override
    public void clear() {
        root = null;
        size = 0;
    }

    @Override
    public int size() {
        return size;
    }

    static class TreeNode<K, V> {
        K key;
        V value;
        int height = 1;
        TreeNode<K, V> left;
        TreeNode<K, V> right;

        TreeNode(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

}
