package dev.tavernjuice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Shares(List<Maker> makers) {
    public static final int SCALE = 1_000_000;
    public static final int MAX_STORED_MAKERS = 128;

    public Shares {
        makers = makers.stream().sorted(Comparator.comparing(Maker::key)).toList();
        if (makers.isEmpty() || makers.size() > MAX_STORED_MAKERS
                || makers.stream().map(Maker::key).distinct().count() != makers.size()
                || makers.stream().mapToLong(Maker::parts).sum() > SCALE) {
            throw new IllegalArgumentException("Invalid maker shares");
        }
    }

    public record Maker(UUID id, String entityType, String name, int parts) {
        public Maker {
            if ((id == null && entityType == null) || (id != null) != (name != null)
                    || (name != null && name.length() > 256) || parts <= 0 || parts > SCALE) {
                throw new IllegalArgumentException("Invalid maker");
            }
        }
        public Maker(UUID id, String name, int parts) {
            this(id, null, name, parts);
        }

        public String key() {
            return id == null ? "entity/" + entityType : "uuid/" + id;
        }

        private Maker withParts(int parts) {
            return new Maker(id, entityType, name, parts);
        }
    }

    public static Shares individual(UUID id, String name) {
        return individual(id, name, null);
    }

    public static Shares individual(UUID id, String name, String entityType) {
        int end = Math.min(name.length(), 256);
        if (end < name.length() && Character.isHighSurrogate(name.charAt(end - 1))) end--;
        return new Shares(List.of(new Maker(id, entityType, name.substring(0, end), SCALE)));
    }

    public static Shares entity(String entityType) {
        return new Shares(List.of(new Maker(null, entityType, null, SCALE)));
    }

    // Missing shares represent unsigned juice. Use the total liquid volume as
    // the denominator even when one of the batches has no signed makers.
    public static Shares combine(Shares first, int firstAmount, Shares second, int secondAmount, int maxMakers) {
        if (firstAmount == 0) first = null;
        if (secondAmount == 0) second = null;
        if (first == null && second == null) return null;
        if (firstAmount == 0 && second.makers.size() <= maxMakers) return second;
        if (secondAmount == 0 && first.makers.size() <= maxMakers) return first;
        if (first != null && first.equals(second) && first.makers.size() <= maxMakers) return first;

        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, firstAmount);
        add(weights, second, secondAmount);
        return allocate(weights, (long) firstAmount + secondAmount, maxMakers);
    }

    public static Shares combineCocktail(Shares first, Shares second, Shares third, int maxMakers) {
        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, 1);
        add(weights, second, 1);
        add(weights, third, 1);
        return allocate(weights, 3, maxMakers);
    }

    private static Shares allocate(Map<String, Weight> weights, long volume, int maxMakers) {
        if (weights.isEmpty()) return null;
        List<Weight> retained = new ArrayList<>(weights.values());
        long signedWeight = retained.stream().mapToLong(Weight::weight).sum();
        int signedParts = (int) ((signedWeight + volume / 2) / volume);
        retained.sort(Comparator.comparingLong(Weight::weight).reversed().thenComparing(weight -> weight.maker.key()));
        retained = retained.subList(0, Math.min(retained.size(), maxMakers));
        long retainedWeight = retained.stream().mapToLong(Weight::weight).sum();
        List<Allocation> allocations = new ArrayList<>();
        int remaining = signedParts;
        for (Weight weight : retained) {
            long scaled = weight.weight * signedParts;
            int parts = (int) (scaled / retainedWeight);
            allocations.add(new Allocation(weight, parts, scaled % retainedWeight));
            remaining -= parts;
        }
        allocations.sort(Comparator.comparingLong(Allocation::remainder).reversed()
                .thenComparing(allocation -> allocation.weight.maker.key()));
        List<Maker> makers = new ArrayList<>();
        for (int i = 0; i < allocations.size(); i++) {
            Allocation allocation = allocations.get(i);
            int parts = allocation.parts + (i < remaining ? 1 : 0);
            if (parts > 0) makers.add(allocation.weight.maker.withParts(parts));
        }
        return makers.isEmpty() ? null : new Shares(makers);
    }

    private static void add(Map<String, Weight> weights, Shares shares, int amount) {
        if (shares == null) return;
        for (Maker maker : shares.makers) {
            Weight weight = new Weight(maker, (long) maker.parts * amount);
            weights.merge(maker.key(), weight, (old, added) -> new Weight(
                    preferredMaker(old.maker, maker),
                    old.weight + added.weight));
        }
    }

    private static Maker preferredMaker(Maker first, Maker second) {
        if (first.id == null) return first;
        if (first.entityType == null && second.entityType != null) return second;
        if (second.entityType == null && first.entityType != null) return first;
        return first.name.compareTo(second.name) <= 0 ? first : second;
    }

    private record Weight(Maker maker, long weight) {}
    private record Allocation(Weight weight, int parts, long remainder) {}
}
