package dev.tavernjuice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record Shares(List<Maker> makers) {
    public static final int SCALE = 1_000_000;
    public static final int MAX_MAKERS = 16;

    public Shares {
        makers = makers.stream().sorted(Comparator.comparing(Maker::id)).toList();
        if (makers.isEmpty() || makers.size() > MAX_MAKERS
                || makers.stream().map(Maker::id).distinct().count() != makers.size()
                || makers.stream().mapToLong(Maker::parts).sum() > SCALE) {
            throw new IllegalArgumentException("Invalid maker shares");
        }
    }

    public record Maker(UUID id, String name, int parts) {
        public Maker {
            if (name.length() > 256 || parts <= 0 || parts > SCALE) {
                throw new IllegalArgumentException("Invalid maker");
            }
        }
    }

    public static Shares single(UUID id, String name) {
        return new Shares(List.of(new Maker(id, name.substring(0, Math.min(256, name.length())), SCALE)));
    }

    // Missing shares represent unsigned juice. Use the total liquid volume as
    // the denominator even when one of the batches has no signed makers.
    public static Shares combine(Shares first, int firstAmount, Shares second, int secondAmount) {
        if (firstAmount == 0) return secondAmount == 0 ? null : second;
        if (secondAmount == 0) return first;
        if (first == null && second == null) return null;
        if (first != null && first.equals(second)) return first;

        Map<UUID, Weight> weights = new HashMap<>();
        add(weights, first, firstAmount);
        add(weights, second, secondAmount);
        List<Weight> retained = new ArrayList<>(weights.values());
        long signedWeight = retained.stream().mapToLong(Weight::weight).sum();
        long volume = (long) firstAmount + secondAmount;
        int signedParts = (int) ((signedWeight + volume / 2) / volume);
        retained.sort(Comparator.comparingLong(Weight::weight).reversed().thenComparing(Weight::id));
        retained = retained.subList(0, Math.min(retained.size(), MAX_MAKERS));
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
                .thenComparing(allocation -> allocation.weight.id));
        List<Maker> makers = new ArrayList<>();
        for (int i = 0; i < allocations.size(); i++) {
            Allocation allocation = allocations.get(i);
            int parts = allocation.parts + (i < remaining ? 1 : 0);
            if (parts > 0) makers.add(new Maker(allocation.weight.id, allocation.weight.name, parts));
        }
        return makers.isEmpty() ? null : new Shares(makers);
    }

    private static void add(Map<UUID, Weight> weights, Shares shares, int amount) {
        if (shares == null) return;
        for (Maker maker : shares.makers) {
            Weight weight = new Weight(maker.id, maker.name, (long) maker.parts * amount);
            weights.merge(maker.id, weight, (old, added) -> new Weight(old.id,
                    old.name.compareTo(added.name) <= 0 ? old.name : added.name, old.weight + added.weight));
        }
    }

    private record Weight(UUID id, String name, long weight) {}
    private record Allocation(Weight weight, int parts, long remainder) {}
}
