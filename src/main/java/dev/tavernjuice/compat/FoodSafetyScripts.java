package dev.tavernjuice.compat;

import com.github.ysbbbbbb.kaleidoscopetavern.item.CocktailBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.JuiceBucketItem;
import com.mojang.logging.LogUtils;
import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import dev.tavernjuice.TavernJuice;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class FoodSafetyScripts {
    public static final FoodSafetyScripts API = new FoodSafetyScripts();
    private static final String PLAYER_TYPE = "minecraft:player";
    private static final String PLAYER_SELECTOR_PREFIX = PLAYER_TYPE + "/";
    private static final String MAID_SELECTOR_PREFIX = JuiceData.MAID_TYPE + "/";

    private final List<Recipe> recipes = new CopyOnWriteArrayList<>();
    private final List<Consumer<Batch>> mixerCallbacks = new CopyOnWriteArrayList<>();
    private final List<Consumer<Batch>> filterCallbacks = new CopyOnWriteArrayList<>();
    private final List<Consumer<Drink>> drinkCallbacks = new CopyOnWriteArrayList<>();
    private final Object makerEffectLock = new Object();
    private final Map<String, MakerEffect> keyedMakerEffects = new LinkedHashMap<>();
    private volatile List<MakerEffect> makerEffects = List.of();
    private int legacyRuleIndex;
    private boolean loadingScripts;
    private boolean makerEffectsChanged;
    private volatile Runnable makerEffectListener = () -> {};
    private volatile List<MakerEffect> makerEffectPreview;

    private FoodSafetyScripts() {}

    void beforeScriptsLoaded() {
        recipes.clear();
        mixerCallbacks.clear();
        filterCallbacks.clear();
        drinkCallbacks.clear();
        synchronized (makerEffectLock) {
            loadingScripts = true;
        }
        resetMakerEffects(MakerEffectConfig.load());
    }

    void resetMakerEffects(Map<String, MakerEffect> initialRules) {
        synchronized (makerEffectLock) {
            keyedMakerEffects.clear();
            keyedMakerEffects.putAll(initialRules);
            legacyRuleIndex = 0;
            publishMakerEffects();
        }
    }

    void afterScriptsLoaded() {
        synchronized (makerEffectLock) {
            loadingScripts = false;
        }
    }

    List<MakerEffect> takePendingMakerEffects() {
        synchronized (makerEffectLock) {
            if (loadingScripts || !makerEffectsChanged) return null;
            makerEffectsChanged = false;
            return makerEffects();
        }
    }

    void resyncMakerEffects() {
        synchronized (makerEffectLock) {
            makerEffectsChanged = true;
        }
    }

    public void mixer(String left, int leftMb, String right, int rightMb, String output, int outputMb) {
        recipes.add(new Recipe(fluid(left), volume(leftMb, 1000), fluid(right), volume(rightMb, 1000),
                fluid(output), volume(outputMb, 2000)));
    }

    public void filter(String input, int inputMb, String output, int outputMb) {
        recipes.add(new Recipe(fluid(input), volume(inputMb, 1000), null, 0, fluid(output), volume(outputMb, 1000)));
    }

    public void onMix(Consumer<Batch> callback) { mixerCallbacks.add(callback); }

    public void onFilter(Consumer<Batch> callback) { filterCallbacks.add(callback); }

    public void onDrink(Consumer<Drink> callback) { drinkCallbacks.add(callback); }

    @Deprecated
    public void makerEffect(List<String> itemIds, String makerId, double minimumShare,
                            String effectId, int ticks, int amplifier) {
        MakerEffect rule = createMakerEffect(itemIds, makerId, minimumShare, effectId, ticks, amplifier);
        synchronized (makerEffectLock) {
            if (keyedMakerEffects.containsValue(rule)) return;
            String id;
            do {
                id = TavernJuice.ID + ":legacy/" + ++legacyRuleIndex;
            } while (keyedMakerEffects.containsKey(id));
            keyedMakerEffects.put(id, rule);
            publishMakerEffects();
        }
    }

    public boolean addMakerEffect(String ruleId, List<String> itemIds, String makerId, double minimumShare,
                                  String effectId, int ticks, int amplifier) {
        String id = normalizeRuleId(ruleId);
        synchronized (makerEffectLock) {
            if (keyedMakerEffects.containsKey(id)) return false;
            keyedMakerEffects.put(id, createMakerEffect(itemIds, makerId, minimumShare, effectId, ticks, amplifier));
            publishMakerEffects();
            return true;
        }
    }

    public boolean updateMakerEffect(String ruleId, List<String> itemIds, String makerId, double minimumShare,
                                     String effectId, int ticks, int amplifier) {
        String id = normalizeRuleId(ruleId);
        synchronized (makerEffectLock) {
            if (!keyedMakerEffects.containsKey(id)) return false;
            keyedMakerEffects.put(id, createMakerEffect(itemIds, makerId, minimumShare, effectId, ticks, amplifier));
            publishMakerEffects();
            return true;
        }
    }

    public void setMakerEffect(String ruleId, List<String> itemIds, String makerId, double minimumShare,
                               String effectId, int ticks, int amplifier) {
        String id = normalizeRuleId(ruleId);
        MakerEffect rule = createMakerEffect(itemIds, makerId, minimumShare, effectId, ticks, amplifier);
        synchronized (makerEffectLock) {
            if (!rule.equals(keyedMakerEffects.put(id, rule))) publishMakerEffects();
        }
    }

    public boolean removeMakerEffect(String ruleId) {
        String id = normalizeRuleId(ruleId);
        synchronized (makerEffectLock) {
            if (keyedMakerEffects.remove(id) == null) return false;
            publishMakerEffects();
            return true;
        }
    }

    public MakerEffect getMakerEffect(String ruleId) {
        String id = normalizeRuleId(ruleId);
        synchronized (makerEffectLock) {
            return keyedMakerEffects.get(id);
        }
    }

    public Map<String, MakerEffect> listMakerEffects() {
        synchronized (makerEffectLock) {
            return Collections.unmodifiableMap(new LinkedHashMap<>(keyedMakerEffects));
        }
    }

    static String normalizeRuleId(String ruleId) {
        ResourceLocation id = ResourceLocation.parse(ruleId);
        if (id.getPath().isEmpty()) throw new IllegalArgumentException("Maker effect rule ID has an empty path");
        return id.toString();
    }

    private void publishMakerEffects() {
        List<MakerEffect> snapshot = keyedMakerEffects.values().stream().distinct().toList();
        if (!snapshot.equals(makerEffects)) {
            makerEffects = snapshot;
            makerEffectsChanged = true;
        }
    }

    static MakerEffect createMakerEffect(List<String> itemIds, String makerId, double minimumShare,
                                                String effectId, int ticks, int amplifier) {
        List<String> drinks = itemIds.stream().map(FoodSafetyScripts::normalizeDrinkSelector).distinct().toList();
        if (drinks.size() != itemIds.size()) {
            throw new IllegalArgumentException("Drink selectors must be unique");
        }
        String maker = normalizeMakerId(makerId);
        ResourceLocation effect = ResourceLocation.parse(effectId);
        if (BuiltInRegistries.MOB_EFFECT.getHolder(effect).isEmpty()) {
            throw new IllegalArgumentException("Unknown effect " + effectId);
        }
        if (!Double.isFinite(minimumShare) || minimumShare < 0 || ticks < 1 || amplifier < 0 || amplifier > 255) {
            throw new IllegalArgumentException("Invalid maker effect threshold or effect parameters");
        }
        return new MakerEffect(drinks, maker, minimumShare, effect.toString(), ticks, amplifier);
    }

    private static String normalizeDrinkSelector(String selector) {
        if (selector.startsWith("#")) {
            return "#" + ResourceLocation.parse(selector.substring(1));
        }
        if (selector.equals("*")) return "*:*";
        if (selector.contains("*")) {
            if (!selector.contains(":")) selector = "minecraft:" + selector;
            ResourceLocation.parse(selector.replace('*', 'a'));
            return selector;
        }
        ResourceLocation item = ResourceLocation.parse(selector);
        if (BuiltInRegistries.ITEM.getOptional(item).isEmpty()) {
            throw new IllegalArgumentException("Unknown drink item " + selector);
        }
        return item.toString();
    }

    private static boolean matchesDrinkSelector(String selector, Item item, ResourceLocation id) {
        if (selector.startsWith("#")) {
            var tag = TagKey.create(Registries.ITEM, ResourceLocation.parse(selector.substring(1)));
            return item.builtInRegistryHolder().is(tag);
        }
        if (selector.contains("*")) {
            String glob = Pattern.quote(selector).replace("*", "\\E[^:]*\\Q");
            return id.toString().matches(glob);
        }
        return selector.equals(id.toString());
    }

    private static String normalizeMakerId(String makerId) {
        if (makerId.startsWith(PLAYER_SELECTOR_PREFIX) || makerId.startsWith(MAID_SELECTOR_PREFIX)) {
            int uuidStart = makerId.indexOf('/') + 1;
            return makerId.substring(0, uuidStart) + UUID.fromString(makerId.substring(uuidStart));
        }
        if (!makerId.contains(":")) {
            try {
                return UUID.fromString(makerId).toString();
            } catch (IllegalArgumentException ignored) {
                // Unqualified entity IDs use the default Minecraft namespace.
            }
        }
        ResourceLocation entityType = ResourceLocation.parse(makerId);
        if (BuiltInRegistries.ENTITY_TYPE.getOptional(entityType).isEmpty()) {
            throw new IllegalArgumentException("Unknown maker entity type: " + makerId);
        }
        return entityType.toString();
    }

    public List<MakerEffect> makerEffects() { return makerEffects; }

    public static List<MakerEffect> applicableMakerEffects(ItemStack item, Shares shares) {
        if (shares == null || !isSupportedDrink(item)) return List.of();
        return API.makerEffects.stream().filter(rule -> rule.appliesTo(item.getItem(), shares)).toList();
    }

    public List<MakerEffect> makerEffectsForJei() {
        List<MakerEffect> preview = makerEffectPreview;
        return preview == null ? makerEffects() : preview;
    }

    public void setMakerEffectListener(Runnable listener) { makerEffectListener = listener; }

    public void setMakerEffectPreview(List<MakerEffect> effects) {
        makerEffectPreview = List.copyOf(effects);
        refreshMakerEffectPreview();
    }

    void refreshMakerEffectPreview() {
        makerEffectListener.run();
    }

    public static Recipe findRecipe(boolean mixer, FluidStack first, FluidStack second) {
        for (Recipe recipe : API.recipes) {
            if ((recipe.second() != null) != mixer) continue;
            if (first.is(recipe.first()) && (!mixer || second.is(recipe.second()))) return recipe;
            if (mixer && first.is(recipe.second()) && second.is(recipe.first())) {
                return new Recipe(recipe.second(), recipe.secondMb(), recipe.first(), recipe.firstMb(),
                        recipe.output(), recipe.outputMb());
            }
        }
        return null;
    }

    public static FluidStack process(boolean mixer, FluidStack first, FluidStack second, FluidStack result) {
        List<Consumer<Batch>> callbacks = mixer ? API.mixerCallbacks : API.filterCallbacks;
        if (callbacks.isEmpty()) return result;
        Batch batch = new Batch(first, second, result);
        for (var callback : callbacks) {
            try {
                callback.accept(batch);
            } catch (RuntimeException exception) {
                LogUtils.getLogger().error("FoodSafety machine callback failed", exception);
                return FluidStack.EMPTY;
            }
        }
        return batch.output;
    }

    public static void finishDrink(LivingEntityUseItemEvent.Finish event) {
        LivingEntity consumer = event.getEntity();
        ItemStack item = event.getItem();
        if ((API.drinkCallbacks.isEmpty() && API.makerEffects.isEmpty()) || consumer.level().isClientSide
                || !isSupportedDrink(item)) return;

        Drink drink = new Drink(consumer, item);
        for (MakerEffect rule : applicableMakerEffects(item, drink.shares)) {
            drink.effect(rule.effectId(), rule.ticks(), rule.amplifier());
        }
        for (var callback : API.drinkCallbacks) {
            try {
                callback.accept(drink);
            } catch (RuntimeException exception) {
                LogUtils.getLogger().error("FoodSafety drink callback failed", exception);
            }
        }
    }

    private static boolean isSupportedDrink(ItemStack item) {
        return isSupportedDrink(item.getItem());
    }

    static boolean isSupportedDrink(Item item) {
        return item instanceof JuiceBucketItem || item instanceof DrinkBlockItem || item instanceof CocktailBlockItem;
    }

    private static boolean matchesMaker(String makerId, Shares.Maker maker) {
        if (makerId.equals(maker.entityType())) return true;
        if (maker.id() == null) return false;
        return makerId.equals(maker.id().toString())
                || (PLAYER_TYPE.equals(maker.entityType()) && makerId.equals(PLAYER_SELECTOR_PREFIX + maker.id()))
                || (JuiceData.MAID_TYPE.equals(maker.entityType()) && makerId.equals(MAID_SELECTOR_PREFIX + maker.id()));
    }

    private static double makerShare(List<Shares.Maker> makers, String makerId) {
        int parts = makers.stream().filter(maker -> matchesMaker(makerId, maker)).mapToInt(Shares.Maker::parts).sum();
        return (double) parts / Shares.SCALE;
    }

    public record MakerEffect(List<String> drinkItemIds, String makerId, double minimumShare,
                              String effectId, int ticks, int amplifier) {
        public MakerEffect {
            drinkItemIds = List.copyOf(drinkItemIds);
        }

        public boolean isMaidRule() {
            return makerId.equals(JuiceData.MAID_TYPE) || makerId.startsWith(MAID_SELECTOR_PREFIX);
        }

        public boolean isSpecificPlayerRule() {
            return makerId.startsWith(PLAYER_SELECTOR_PREFIX);
        }

        public UUID makerUuid() {
            if (isSpecificPlayerRule() || makerId.startsWith(MAID_SELECTOR_PREFIX)) {
                return UUID.fromString(makerId.substring(makerId.indexOf('/') + 1));
            }
            return makerId.contains(":") ? null : UUID.fromString(makerId);
        }

        boolean matchesDrink(Item item) {
            if (!isSupportedDrink(item)) return false;
            if (drinkItemIds.isEmpty()) return true;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            return drinkItemIds.stream().anyMatch(selector -> matchesDrinkSelector(selector, item, id));
        }

        private boolean appliesTo(Item item, Shares shares) {
            if (!matchesDrink(item)) return false;
            double share = makerShare(shares.makers(), makerId);
            return share > 0 && share >= minimumShare;
        }

        public boolean matchesMaker(Shares.Maker maker) {
            return FoodSafetyScripts.matchesMaker(makerId, maker);
        }

        public Component displayName() {
            Component name = BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.parse(effectId))
                    .map(MobEffect::getDisplayName).orElseGet(() -> Component.literal(effectId));
            if (amplifier == 0) return name;
            return Component.translatable("potion.withAmplifier", name,
                    Component.translatableWithFallback("potion.potency." + amplifier, Integer.toString(amplifier + 1)));
        }

        public String displayDuration() {
            int seconds = ticks / 20;
            return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        }
    }

    public record Recipe(Fluid first, int firstMb, Fluid second, int secondMb, Fluid output, int outputMb) {
        public FluidStack createResult(FluidStack left, FluidStack right) {
            FluidStack result = new FluidStack(output.builtInRegistryHolder(), outputMb, left.getComponentsPatch());
            result.remove(JuiceData.component());
            if (second != null) {
                Shares shares = Shares.combine(JuiceData.makers(left), firstMb, JuiceData.makers(right), secondMb,
                        FoodSafetyConfig.MAX_MAKERS.get());
                if (shares != null) result.set(JuiceData.component(), shares);
            }
            return result;
        }
    }

    public static final class Batch {
        private final FluidStack first;
        private final FluidStack second;
        private FluidStack output;

        private Batch(FluidStack first, FluidStack second, FluidStack output) {
            this.first = first;
            this.second = second;
            this.output = output;
        }

        public String getFirstFluidId() { return BuiltInRegistries.FLUID.getKey(first.getFluid()).toString(); }

        public String getSecondFluidId() { return BuiltInRegistries.FLUID.getKey(second.getFluid()).toString(); }

        public FluidStack getFirst() { return first.copy(); }

        public FluidStack getSecond() { return second.copy(); }

        public FluidStack getOutput() { return output.copy(); }

        public void setOutput(FluidStack stack) { output = stack.copy(); }

        public void setOutput(String id, int amount) {
            output = new FluidStack(fluid(id).builtInRegistryHolder(), volume(amount, 2000), output.getComponentsPatch());
        }

        public void cancel() { output = FluidStack.EMPTY; }
    }

    public static final class Drink {
        private final LivingEntity consumer;
        private final ItemStack item;
        private final Shares shares;

        private Drink(LivingEntity consumer, ItemStack item) {
            this.consumer = consumer;
            this.item = item.copy();
            this.shares = JuiceData.itemMakers(item);
        }

        public ItemStack getItem() { return item.copy(); }

        public String getItemId() { return BuiltInRegistries.ITEM.getKey(item.getItem()).toString(); }

        public int getTotalParts() { return JuiceData.servingMb(item); }

        public double getUnsignedParts() {
            return contributionMb(Math.max(0, Shares.SCALE - getMakers().stream().mapToInt(Shares.Maker::parts).sum()));
        }

        public List<Shares.Maker> getMakers() { return shares == null ? List.of() : shares.makers(); }

        public Map<String, Double> getEntityParts() {
            Map<String, Integer> ratios = new LinkedHashMap<>();
            for (var maker : getMakers()) {
                if (maker.entityType() != null) ratios.merge(maker.entityType(), maker.parts(), Integer::sum);
            }
            Map<String, Double> contributions = new LinkedHashMap<>();
            ratios.forEach((type, ratio) -> contributions.put(type, contributionMb(ratio)));
            return contributions;
        }

        public double parts(String entityType) { return getEntityParts().getOrDefault(entityType, 0.0); }

        public double makerShare(String makerId) {
            if (getTotalParts() == 0) return 0;
            try {
                return FoodSafetyScripts.makerShare(getMakers(), normalizeMakerId(makerId));
            } catch (IllegalArgumentException ignored) {
                return 0;
            }
        }

        private double contributionMb(int ratio) {
            return (long) ratio * getTotalParts() / (double) Shares.SCALE;
        }

        public void effect(String id, int ticks, int amplifier) {
            if (ticks <= 0 || amplifier < 0 || amplifier > 255) throw new IllegalArgumentException("Invalid effect duration or amplifier");
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(id))
                    .orElseThrow(() -> new IllegalArgumentException("Unknown effect " + id));
            consumer.addEffect(new MobEffectInstance(effect, ticks, amplifier));
        }
    }

    private static Fluid fluid(String id) {
        Fluid fluid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(id)).orElse(Fluids.EMPTY);
        if (fluid == Fluids.EMPTY) throw new IllegalArgumentException("Unknown or empty fluid " + id);
        return fluid;
    }

    private static int volume(int amount, int capacity) {
        if (amount < 1 || amount > capacity) throw new IllegalArgumentException("Fluid amount must be 1–" + capacity);
        return amount;
    }
}
