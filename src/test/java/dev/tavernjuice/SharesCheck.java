package dev.tavernjuice;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

public final class SharesCheck {
    public static void main(String[] args) {
        Shares player = Shares.individual(new UUID(0, 1), "Player");
        Shares villager = Shares.individual(new UUID(0, 2), "Villager");
        Shares half = Shares.combine(player, 1000, villager, 1000, 16);
        check(parts(half.atVolume(2000)).equals(List.of(1000, 1000)), "equal inputs");
        check(half.equals(Shares.combine(villager, 1000, player, 1000, 16)), "merge ordering");
        check(parts(Shares.combine(half, 500, null, 500, 1)).equals(List.of(500)),
                "lowered limit preserves unsigned share");
        check(parts(Shares.combine(half, 1000, half, 1000, 1)).equals(List.of(1000)),
                "identical batches apply lowered limit");
        check(parts(Shares.combine(half, 1000, null, 0, 1)).equals(List.of(1000)),
                "single existing batch applies lowered limit");
        check(Shares.combine(crowd(17), 1000, null, 0, 20).makers().size() == 17, "raised limit");
        check(parts(Shares.combine(half, 500, null, 500, 16)).equals(List.of(250, 250)), "boots or legacy juice");
        check(parts(Shares.combine(player, 250, villager, 750, 16)).equals(List.of(250, 750)), "volume weighting");
        check(Shares.combine(null, 250, null, 750, 16) == null, "all unsigned");
        check(Shares.combine(null, 0, player, 1000, 16).equals(player.reduced()), "empty tank");
        check(Shares.combine(half, 1000, half, 1000, 16).equals(half), "identical batches");

        Shares bottle = player.atVolume(250);
        Shares cocktail = Shares.combineCocktail(bottle, bottle, villager.atVolume(250), 16);
        check(cocktail.referenceMb() == 250 && cocktail.makers().stream().map(Shares.Maker::parts).toList()
                .equals(List.of(500, 250)), "cocktail adds all contributions");
        check(cocktail.atVolume(125).makers().getFirst().parts() == 250, "concentrate preserves its ratio when portioned");

        Shares crowded = new Shares(IntStream.rangeClosed(1, 16)
                .mapToObj(i -> new Shares.Maker(new UUID(0, i), Integer.toString(i), 50)).toList(), 1000);
        Shares overflow = Shares.combine(crowded, 900, Shares.individual(new UUID(0, 17), "Seventeen"), 100, 16);
        check(overflow.makers().size() == 16, "maker limit");
        check(overflow.makers().stream().noneMatch(maker -> maker.id().equals(new UUID(0, 16))), "stable tie break");
        check(parts(overflow).stream().mapToInt(Integer::intValue).sum() == 820, "preserve unsigned share");
    }

    private static Shares crowd(int count) {
        return new Shares(IntStream.rangeClosed(1, count)
                .mapToObj(i -> new Shares.Maker(new UUID(0, i), Integer.toString(i), 20)).toList(), 1000);
    }

    private static List<Integer> parts(Shares shares) {
        return shares.atVolume(shares.referenceMb() < 1000 ? 1000 : shares.referenceMb()).makers().stream().map(Shares.Maker::parts).toList();
    }

    private static void check(boolean condition, String caseName) {
        if (!condition) throw new AssertionError(caseName);
    }
}
