package org.bau.stdlib.sort;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;

public class FileSort {

    public static void main(String... args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: FileSort <file> "
                    + "[arrays|merge|intro|shell|heap|insertion|binary-insertion]");
        }
        String fileName = args[0];
        String algorithm = args[1];
        sort(fileName, algorithm);
    }

    private static void sort(String fileName, String algorithm) throws IOException {
        Comparator<String> comp = Comparator.naturalOrder();
        System.out.println("file " + fileName);
        String[] lines = Files.readAllLines(Path.of(fileName)).toArray(String[]::new);
        // String algorithm = args.length == 2 ? args[1] : "arrays";
        long time = System.currentTimeMillis();
        switch (algorithm) {
        case "arrays" -> Arrays.sort(lines, comp);
        case "merge" -> MergeSort.sort(lines, comp);
        case "intro" -> IntroSort.sort(lines, comp);
        case "shell" -> ShellSort.sort(lines, comp);
        case "heap" -> HeapSort.sort(lines, comp);
        case "insertion" -> InsertionSort.insertionSort(lines, 0, lines.length - 1, comp);
        case "binary-insertion" -> InsertionSort.binaryInsertionSort(lines, 0, lines.length - 1, comp);
        default -> throw new IllegalArgumentException("Unknown algorithm: " + algorithm);
        }
        time = System.currentTimeMillis() - time;
        System.out.println("algo: " + algorithm + " time " + time);
    }
}
