package dev.tavernjuice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Shares(List<Maker> makers) {
    public static final int SCALE = 1_000_000;
    public static final int BOTTLE_MB = 250;
    public static final int BUCKET_MB = 1000;
    public static final int MAX_STORED_MAKERS = 128;

    public Shares {
        makers = makers.stream().sorted(Comparator.comparing(Maker::key)).toList();
        if (makers.isEmpty() || makers.size() > MAX_STORED_MAKERS
                || makers.stream().map(Maker::key).distinct().count() != makers.size()
                || makers.stream().mapToLong(Maker::parts).sum() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid maker shares");
        }
    }

    public record Maker(UUID id, String entityType, String name, int parts) {
        public Maker {
            if ((id == null && entityType == null) || (id != null) != (name != null)
                    || (name != null && name.length() > 256) || parts <= 0) {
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

    public static Shares combine(Shares first, int firstAmount, Shares second, int secondAmount, int maxMakers) {
        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, firstAmount);
        add(weights, second, secondAmount);
        return allocate(weights, (long) firstAmount + secondAmount, maxMakers);
    }

    public static Shares combineCocktail(Shares first, int firstMb, Shares second, int secondMb,
                                         Shares third, int thirdMb, int maxMakers) {
        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, firstMb);
        add(weights, second, secondMb);
        add(weights, third, thirdMb);
        return allocate(weights, BOTTLE_MB, maxMakers);
    }

    static Shares fromVolume(List<Maker> makers, int referenceMb) {
        Shares original = new Shares(makers);
        if (referenceMb == SCALE) return original;
        Map<String, Weight> weights = new HashMap<>();
        add(weights, original, SCALE);
        return allocate(weights, referenceMb, MAX_STORED_MAKERS);
    }

    private static Shares allocate(Map<String, Weight> weights, long referenceMb, int maxMakers) {
        if (weights.isEmpty()) return null;
        List<Weight> retained = new ArrayList<>(weights.values());
        BigDecimal signedWeight = retained.stream().map(Weight::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        int signedParts = signedWeight.divide(BigDecimal.valueOf(referenceMb), 0, RoundingMode.HALF_UP).intValueExact();
        if (signedParts == 0) return null;

        retained.sort(Comparator.comparing(Weight::weight).reversed().thenComparing(weight -> weight.maker.key()));
        retained = retained.subList(0, Math.min(retained.size(), maxMakers));
        BigDecimal retainedWeight = retained.stream().map(Weight::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Allocation> allocations = new ArrayList<>();
        int remaining = signedParts;
        for (Weight weight : retained) {
            BigDecimal scaled = weight.weight.multiply(BigDecimal.valueOf(signedParts));
            BigDecimal[] division = scaled.divideAndRemainder(retainedWeight);
            int parts = division[0].intValueExact();
            allocations.add(new Allocation(weight, parts, division[1]));
            remaining -= parts;
        }
        allocations.sort(Comparator.comparing(Allocation::remainder).reversed()
                .thenComparing(allocation -> allocation.weight.maker.key()));
        List<Maker> makers = new ArrayList<>();
        for (int i = 0; i < allocations.size(); i++) {
            Allocation allocation = allocations.get(i);
            int parts = allocation.parts + (i < remaining ? 1 : 0);
            if (parts > 0) makers.add(allocation.weight.maker.withParts(parts));
        }
        return new Shares(makers);
    }

    private static void add(Map<String, Weight> weights, Shares shares, int amount) {
        if (shares == null || amount == 0) return;
        for (Maker maker : shares.makers) {
            BigDecimal weight = BigDecimal.valueOf((long) maker.parts * amount);
            weights.merge(maker.key(), new Weight(maker, weight), (old, added) -> new Weight(
                    preferredMaker(old.maker, maker), old.weight.add(added.weight)));
        }
    }

    private static Maker preferredMaker(Maker first, Maker second) {
        if (first.id == null) return first;
        if (first.entityType == null && second.entityType != null) return second;
        if (second.entityType == null && first.entityType != null) return first;
        return first.name.compareTo(second.name) <= 0 ? first : second;
    }

    private record Weight(Maker maker, BigDecimal weight) {}
    private record Allocation(Weight weight, int parts, BigDecimal remainder) {}
}
