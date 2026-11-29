package com.cityexplorer.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import java.util.function.Function;

import com.cityexplorer.catalog.Catalog;

public final class ConsoleSupport {
    private final Scanner input;

    public ConsoleSupport(Scanner input) {
        this.input = input;
    }

    public String read(String prompt) {
        System.out.print(prompt);
        if (!input.hasNextLine()) {
            return null;
        }
        String line = input.nextLine().trim();
        return line.equalsIgnoreCase(":back") ? null : line;
    }

    public <T> T select(String label, List<T> options, Function<T, String> id,
                        Function<T, String> name, Function<T, String> display) {
        while (true) {
            String query = read(label + " (Enter lists options, :back cancels): ");
            if (query == null) {
                return null;
            }
            List<T> matches = matchingOptions(options, query, id, name);
            if (matches.size() == 1) {
                return matches.get(0);
            }
            if (matches.isEmpty()) {
                System.out.println("No matches. Try a different name or enter a listed option.");
            } else {
                printOptions(matches, display);
            }
        }
    }

    public static <T> List<T> matchingOptions(List<T> options, String query,
                                               Function<T, String> id,
                                               Function<T, String> name) {
        String key = Catalog.key(query);
        List<T> matches = new ArrayList<>();
        for (T option : options) {
            if (Catalog.key(id.apply(option)).equals(key)) {
                return Collections.singletonList(option);
            }
        }
        List<T> partialMatches = new ArrayList<>();
        for (T option : options) {
            String optionName = Catalog.key(name.apply(option));
            if (optionName.equals(key)) {
                matches.add(option);
            } else if (optionName.contains(key)) {
                partialMatches.add(option);
            }
        }
        return matches.isEmpty() ? partialMatches : matches;
    }

    public static <T> void printOptions(List<T> options, Function<T, String> display) {
        for (T option : options) {
            System.out.println("  " + display.apply(option));
        }
    }
}
