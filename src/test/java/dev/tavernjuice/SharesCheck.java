package dev.tavernjuice;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

public final class SharesCheck {
    public static void main(String[] args) {
        Shares player = Shares.individual(new UUID(0, 1), "Player");
        Shares villager = Shares.individual(new UUID(0, 2), "Villager");
        Shares half = Shares.combine(player, 1000, villager, 1000);
        check(parts(half).equals(List.of(500_000, 500_000)), "equal inputs");
        check(half.equals(Shares.combine(villager, 1000, player, 1000)), "merge ordering");
        check(parts(Shares.combine(half, 500, null, 500)).equals(List.of(250_000, 250_000)), "boots or legacy juice");
        check(parts(Shares.combine(player, 250, villager, 750)).equals(List.of(250_000, 750_000)), "volume weighting");
        check(Shares.combine(null, 250, null, 750) == null, "all unsigned");
        check(Shares.combine(null, 0, player, 1000).equals(player), "empty tank");
        check(Shares.combine(half, 1000, half, 1000).equals(half), "identical batches");

        Shares crowded = new Shares(IntStream.rangeClosed(1, 16)
                .mapToObj(i -> new Shares.Maker(new UUID(0, i), Integer.toString(i), 50_000)).toList());
        Shares overflow = Shares.combine(crowded, 900, Shares.individual(new UUID(0, 17), "Seventeen"), 100);
        check(overflow.makers().size() == 16, "maker limit");
        check(overflow.makers().stream().noneMatch(maker -> maker.id().equals(new UUID(0, 16))), "stable tie break");
        check(parts(overflow).stream().mapToInt(Integer::intValue).sum() == 820_000, "preserve unsigned share");
    }

    private static List<Integer> parts(Shares shares) {
        return shares.makers().stream().map(Shares.Maker::parts).toList();
    }

    private static void check(boolean condition, String caseName) {
        if (!condition) throw new AssertionError(caseName);
    }
}
