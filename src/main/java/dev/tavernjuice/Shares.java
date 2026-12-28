package dev.tavernjuice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Shares(List<Maker> makers, int referenceMb) {
    public static final int LEGACY_SCALE = 1_000_000;
    public static final int BOTTLE_MB = 250;
    public static final int BUCKET_MB = 1000;
    public static final int MAX_STORED_MAKERS = 128;

    public Shares {
        makers = makers.stream().sorted(Comparator.comparing(Maker::key)).toList();
        if (makers.isEmpty() || makers.size() > MAX_STORED_MAKERS
                || makers.stream().map(Maker::key).distinct().count() != makers.size()
                || referenceMb <= 0 || makers.stream().mapToLong(Maker::parts).sum() > Integer.MAX_VALUE) {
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
        return new Shares(List.of(new Maker(id, entityType, name.substring(0, end), BUCKET_MB)), BUCKET_MB);
    }

    public static Shares entity(String entityType) {
        return new Shares(List.of(new Maker(null, entityType, null, BUCKET_MB)), BUCKET_MB);
    }

    public static Shares combine(Shares first, int firstAmount, Shares second, int secondAmount, int maxMakers) {
        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, firstAmount);
        add(weights, second, secondAmount);
        Shares result = allocate(weights, Math.addExact(firstAmount, secondAmount), maxMakers);
        return result == null ? null : result.reduced();
    }

    public static Shares combineCocktail(Shares first, Shares second, Shares third, int maxMakers) {
        Map<String, Weight> weights = new HashMap<>();
        add(weights, first, first == null ? 0 : first.referenceMb);
        add(weights, second, second == null ? 0 : second.referenceMb);
        add(weights, third, third == null ? 0 : third.referenceMb);
        return allocate(weights, BOTTLE_MB, maxMakers);
    }

    public Shares atVolume(int amount) {
        if (amount == referenceMb) return this;
        Map<String, Weight> weights = new HashMap<>();
        add(weights, this, amount);
        return allocate(weights, amount, MAX_STORED_MAKERS);
    }

    public Shares reduced() {
        int divisor = referenceMb;
        for (Maker maker : makers) divisor = gcd(divisor, maker.parts);
        if (divisor == 1) return this;
        int common = divisor;
        return new Shares(makers.stream().map(maker -> maker.withParts(maker.parts / common)).toList(),
                referenceMb / common);
    }

    private static int gcd(int first, int second) {
        while (second != 0) {
            int remainder = first % second;
            first = second;
            second = remainder;
        }
        return first;
    }

    private static Shares allocate(Map<String, Weight> weights, int referenceMb, int maxMakers) {
        if (weights.isEmpty()) return null;
        List<Weight> retained = new ArrayList<>(weights.values());
        BigDecimal signedWeight = retained.stream().map(Weight::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        int signedParts = signedWeight.setScale(0, RoundingMode.HALF_UP).intValueExact();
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
        return new Shares(makers, referenceMb);
    }

    private static void add(Map<String, Weight> weights, Shares shares, int amount) {
        if (shares == null || amount == 0) return;
        for (Maker maker : shares.makers) {
            BigDecimal weight = BigDecimal.valueOf((long) maker.parts * amount)
                    .divide(BigDecimal.valueOf(shares.referenceMb), 24, RoundingMode.HALF_EVEN);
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
