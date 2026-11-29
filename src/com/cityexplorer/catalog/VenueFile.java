package com.cityexplorer.catalog;

import com.cityexplorer.model.Venue;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

final class VenueFile {
    private static final String DEMO_VENDOR = "demo-vendor";
    private static final String DELETED_PREFIX = "# deleted-venue: ";

    private final Path file;
    private final Map<String, Venue> venues = new LinkedHashMap<>();
    private final Map<String, Integer> venueLines = new LinkedHashMap<>();
    private final Set<String> vendorIds = new LinkedHashSet<>();
    private final Set<String> deletedIds = new LinkedHashSet<>();
    private byte[] snapshot;
    private List<String> lines;
    private boolean invalidRows;

    VenueFile(Path file, PrintStream errors) {
        this.file = file.toAbsolutePath().normalize();
        try {
            snapshot = Files.readAllBytes(this.file);
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(snapshot)).toString();
            if (text.startsWith("\uFEFF")) {
                text = text.substring(1);
            }
            lines = new ArrayList<>(Arrays.asList(text.split("\\r\\n|\\n|\\r", -1)));
            if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
                lines.remove(lines.size() - 1);
            }
        } catch (IOException exception) {
            errors.println("Could not read " + file + ": " + exception.getMessage());
            return;
        }

        for (int index = 0; index < lines.size(); index++) {
            String row = lines.get(index).trim();
            if (row.startsWith(DELETED_PREFIX)) {
                deletedIds.add(Catalog.key(row.substring(DELETED_PREFIX.length())));
            }
        }
        for (int index = 0; index < lines.size(); index++) {
            String row = lines.get(index).trim();
            if (row.isEmpty() || row.startsWith("#")) {
                continue;
            }
            try {
                loadVenue(row, index);
            } catch (IllegalArgumentException exception) {
                invalidRows = true;
                errors.printf("%s line %d: %s%n", file, index + 1, exception.getMessage());
            }
        }
    }

    List<Venue> venues() {
        return new ArrayList<>(venues.values());
    }

    List<Venue> vendorVenues() {
        return vendorIds.stream().map(venues::get).collect(Collectors.toList());
    }

    Venue find(String id) {
        return venues.get(Catalog.key(id));
    }

    boolean isDeleted(String id) {
        return deletedIds.contains(Catalog.key(id));
    }

    boolean idInUse(String id) {
        return find(id) != null || isDeleted(id);
    }

    void add(Venue venue) throws IOException {
        String id = Catalog.key(venue.getVenueID());
        if (id.isEmpty() || idInUse(id)) {
            throw new IllegalArgumentException("Venue ID is already in use or retired.");
        }
        List<String> updated = editableLines();
        int index = updated.size();
        updated.add(format(venue, venue.getDescription(), venue.getOpeningHours()));
        save(updated);
        venues.put(id, venue);
        venueLines.put(id, index);
        vendorIds.add(id);
    }

    void update(Venue venue, String value, boolean updateHours) throws IOException {
        String id = ownedId(venue);
        String description = updateHours ? venue.getDescription() : value;
        String hours = updateHours ? value : venue.getOpeningHours();
        Venue checked = new Venue(venue.getVenueID(), venue.getName(), description,
                venue.getImageUrls(), venue.getInterestCategories(), hours, venue.getAverageRating());
        List<String> updated = editableLines();
        updated.set(venueLines.get(id),
                format(checked, checked.getDescription(), checked.getOpeningHours()));
        save(updated);
        if (updateHours) {
            venue.updateOperatingHours(checked.getOpeningHours());
        } else {
            venue.updateDescription(checked.getDescription());
        }
    }

    void delete(Venue venue) throws IOException {
        String id = ownedId(venue);
        List<String> updated = editableLines();
        updated.set(venueLines.get(id), DELETED_PREFIX + venue.getVenueID());
        save(updated);
        venueLines.remove(id);
        venues.remove(id);
        vendorIds.remove(id);
        deletedIds.add(id);
    }

    private String ownedId(Venue venue) {
        String id = Catalog.key(venue.getVenueID());
        if (venues.get(id) != venue || !vendorIds.contains(id)) {
            throw new IllegalArgumentException("Venue is not assigned to this vendor.");
        }
        return id;
    }

    private void loadVenue(String row, int index) {
        String[] fields = row.split("\\s*\\|\\s*", -1);
        if (fields.length != 8 || fields[0].isEmpty() || fields[1].isEmpty() || fields[6].isEmpty()) {
            throw new IllegalArgumentException("Expected eight fields with a venue ID, name, and owner.");
        }
        String id = Catalog.key(fields[0]);
        if (idInUse(id)) {
            throw new IllegalArgumentException("Duplicate or retired venue ID " + fields[0] + ".");
        }
        Venue venue = new Venue(fields[0], fields[1], fields[2], Catalog.categories(fields[7]),
                Catalog.categories(fields[4]), fields[3], Float.parseFloat(fields[5]));
        venues.put(id, venue);
        venueLines.put(id, index);
        if (DEMO_VENDOR.equalsIgnoreCase(fields[6])) {
            vendorIds.add(id);
        }
    }

    private String format(Venue venue, String description, String hours) {
        List<String> fields = Arrays.asList(venue.getVenueID(), venue.getName(), description, hours,
                String.join(",", venue.getInterestCategories()), Float.toString(venue.getAverageRating()),
                DEMO_VENDOR, String.join(",", venue.getImageUrls()));
        if (fields.stream().anyMatch(value -> value.contains("|") || value.contains("\n") || value.contains("\r"))
                || venue.getVenueID().startsWith("#")) {
            throw new IllegalArgumentException("Venue fields cannot contain | or line breaks. IDs cannot start with #.");
        }
        return String.join(" | ", fields);
    }

    private List<String> editableLines() throws IOException {
        if (lines == null || invalidRows) {
            throw new IOException("Fix or restore " + file + " and restart before editing venues.");
        }
        return new ArrayList<>(lines);
    }

    private void save(List<String> updated) throws IOException {
        byte[] bytes = (String.join("\n", updated) + "\n").getBytes(StandardCharsets.UTF_8);
        Path lockFile = file.resolveSibling("." + file.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.lock()) {
            if (!lock.isValid() || !Arrays.equals(snapshot, Files.readAllBytes(file))) {
                throw new IOException("The venue file changed since launch. Restart and retry.");
            }
            Path temporary = Files.createTempFile(file.getParent(), ".venues-", ".tmp");
            try {
                Files.write(temporary, bytes);
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                lines = updated;
                snapshot = bytes;
            } finally {
                Files.deleteIfExists(temporary);
            }
        }
    }
}
