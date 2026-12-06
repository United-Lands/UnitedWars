package org.unitedlands.wars.utils;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.unitedlands.classes.database.Identifiable;
import org.unitedlands.utils.United;

public class ReferenceSet<T extends Identifiable> {

    private final String serialized;
    private final Function<UUID, T> lookup;
    private final String description;

    private Set<T> resolved;
    private final Set<UUID> unresolved = new LinkedHashSet<>();

    public ReferenceSet(String serialized, Function<UUID, T> lookup, String description) {
        this.serialized = serialized;
        this.lookup = lookup;
        this.description = description;
    }

    public Set<T> get() {
        if (resolved == null)
            load();
        else if (!unresolved.isEmpty())
            retryUnresolved();
        return resolved;
    }

    public String replace(Set<T> items) {
        resolved = items;
        return serialize();
    }

    public void forget(UUID id) {
        unresolved.remove(id);
    }

    private void load() {
        resolved = new HashSet<>();
        if (serialized == null || serialized.isBlank())
            return;

        Set<String> invalid = new LinkedHashSet<>();
        for (var part : serialized.split("#")) {
            UUID id;
            try {
                id = UUID.fromString(part);
            } catch (IllegalArgumentException ex) {
                invalid.add(part);
                continue;
            }
            var value = lookup.apply(id);
            if (value != null)
                resolved.add(value);
            else
                unresolved.add(id);
        }

        if (!invalid.isEmpty())
            United.logger().warning("Dropping " + invalid.size() + " malformed entr(y/ies) of " + description + ": "
                    + String.join(", ", invalid), "UnitedWars");
        if (!unresolved.isEmpty())
            United.logger().warning("Could not resolve " + unresolved.size() + " entr(y/ies) of " + description
                    + ", keeping them for later: " + unresolved.stream().map(UUID::toString).collect(Collectors.joining(", ")),
                    "UnitedWars");
    }

    private void retryUnresolved() {
        Iterator<UUID> iterator = unresolved.iterator();
        while (iterator.hasNext()) {
            var id = iterator.next();
            var value = lookup.apply(id);
            if (value != null) {
                resolved.add(value);
                iterator.remove();
                United.logger().info("Resolved " + id + " of " + description + " after a failed lookup.", "UnitedWars");
            }
        }
    }

    private String serialize() {
        var ids = Stream.concat(
                resolved == null ? Stream.empty() : resolved.stream().map(item -> item.getUuid()),
                unresolved.stream())
                .distinct()
                .map(UUID::toString)
                .collect(Collectors.joining("#"));
        return ids.isEmpty() ? null : ids;
    }
}
