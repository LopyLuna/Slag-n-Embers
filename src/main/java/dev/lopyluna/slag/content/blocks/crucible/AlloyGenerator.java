package dev.lopyluna.slag.content.blocks.crucible;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.config.SlagCommonConfigs;
import dev.lopyluna.slag.content.blocks.melter.MelterBE;
import dev.lopyluna.slag.content.blocks.melter.MeltingRecipe;
import dev.lopyluna.slag.content.fluids.MoltenFluid;
import dev.lopyluna.slag.content.fluids.MoltenFluids;
import dev.lopyluna.slag.content.temperature.Temperatures.Tiers;
import dev.lopyluna.slag.content.utils.FluidInput;
import dev.lopyluna.slag.content.utils.SlagFolder;
import dev.lopyluna.slag.register.AllFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import javax.annotation.Nullable;
import java.math.BigInteger;
import java.util.*;

public class AlloyGenerator {
    private static final int MAX_PARTS = 16;
    private static final List<String> COUNTS = List.of("count", "amount");
    private static final List<String> FLUIDS = List.of("fluid", "tag", "name", "id");
    private static final List<String> CHANCES = List.of("chance", "probability");
    private static final List<String> WRAPPERS = List.of("basePredicate", "ingredient", "input");
    private static final Map<String, Source> SOURCES = SlagFolder.load("alloying", "alloying source", Source.CODEC, source -> true);

    private static List<Found> unloaded = List.of();

    public static void prepare(Map<ResourceLocation, JsonElement> recipes) {
        var found = new ArrayList<Found>();
        var types = new HashMap<String, Source>();
        for (var source : SOURCES.values()) if (source.always && !BuiltInRegistries.RECIPE_TYPE.containsKey(source.type)) types.put(source.type.toString(), source);
        if (!types.isEmpty()) recipes.forEach((id, element) -> {
            if (!(element instanceof JsonObject json) || !(json.get("type") instanceof JsonPrimitive type)) return;
            var source = types.get(type.getAsString());
            if (source != null && !source.skip.contains(id)) found.add(new Found(id, source, json));
        });
        unloaded = found;
    }

    public static List<RecipeHolder<?>> generate(Collection<RecipeHolder<?>> recipes, HolderLookup.Provider registries) {
        if (SlagCommonConfigs.SPEC.isLoaded() && !SlagCommonConfigs.GENERATED_ALLOYS.get()) return List.of();
        var types = new IdentityHashMap<RecipeType<?>, Source>();
        for (var source : SOURCES.values()) BuiltInRegistries.RECIPE_TYPE.getOptional(source.type).ifPresent(type -> types.put(type, source));
        if (types.isEmpty() && unloaded.isEmpty()) return List.of();

        var melts = new IdentityHashMap<Item, Melt>();
        var made = Collections.<Fluid>newSetFromMap(new IdentityHashMap<>());
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var sources = new ArrayList<>(unloaded);
        for (var holder : recipes) {
            var recipe = holder.value();
            if (recipe instanceof AlloyingRecipe alloying) made.add(alloying.getOutput().getFluid());
            else if (recipe instanceof MeltingRecipe melting) index(melts, melting);
            else {
                var source = types.get(recipe.getType());
                if (source != null && !source.skip.contains(holder.id()) && encode(holder, ops) instanceof JsonObject json) sources.add(new Found(holder.id(), source, json));
            }
        }
        sources.sort(Comparator.comparing(found -> found.id.toString()));

        var best = new LinkedHashMap<Fluid, Alloy>();
        for (var found : sources) {
            var alloy = alloy(found, melts, ops);
            if (alloy == null || made.contains(alloy.result)) continue;
            var known = best.get(alloy.result);
            if (known == null || alloy.yield() > known.yield()) best.put(alloy.result, alloy);
        }
        if (!best.isEmpty()) SlagEmbers.LOGGER.info("Generated {} alloying recipes from other mods' alloy recipes", best.size());
        return best.values().stream().<RecipeHolder<?>>map(Alloy::holder).toList();
    }

    private static void index(Map<Item, Melt> melts, MeltingRecipe recipe) {
        var outputs = recipe.getOutputs();
        if (outputs.size() != 1 || AllFluids.commonTag(outputs.getFirst().getFluid()) == null) return;
        var melt = new Melt(outputs.getFirst().getFluid(), outputs.getFirst().getAmount(), recipe.temperature);
        for (var stack : recipe.getInputs()) melts.merge(stack.getItem(), melt, Melt::smaller);
        for (var stack : recipe.getInput().getItems()) melts.merge(stack.getItem(), melt, Melt::smaller);
    }

    private static @Nullable JsonElement encode(RecipeHolder<?> holder, DynamicOps<JsonElement> ops) {
        try { return Recipe.CODEC.encodeStart(ops, holder.value()).result().orElse(null); }
        catch (Exception e) { return null; }
    }

    private static @Nullable Alloy alloy(Found found, Map<Item, Melt> melts, DynamicOps<JsonElement> ops) {
        var source = found.source;
        var results = list(found.json.get(source.result));
        if (results.size() != 1) return null;
        var result = source.fluids ? fluid(results.get(0)) : melt(results.get(0), melts, ops);
        if (result == null) return null;

        var parts = new LinkedHashMap<Fluid, Integer>();
        var tier = result.tier.compareTo(Tiers.HEATED) > 0 ? result.tier : Tiers.HEATED;
        var total = 0;
        for (var key : source.inputs) for (var input : list(found.json.get(key))) {
            var melt = source.fluids ? fluid(input) : melt(input, melts, ops);
            if (melt == null) return null;
            parts.merge(melt.fluid, melt.amount, Integer::sum);
            total += melt.amount;
            if (melt.tier.compareTo(tier) > 0) tier = melt.tier;
        }
        if (parts.size() < 2 || parts.containsKey(result.fluid) || result.amount > total) return null;
        return new Alloy(found.id, parts, result.fluid, result.amount, total, tier);
    }

    private static JsonArray list(@Nullable JsonElement element) {
        if (element instanceof JsonArray array) return array;
        var array = new JsonArray();
        if (element != null && !element.isJsonNull()) array.add(element);
        return array;
    }

    private static @Nullable Melt fluid(JsonElement element) {
        if (!(element instanceof JsonObject json) || !json.has("amount")) return null;
        for (var key : FLUIDS) {
            if (!(json.get(key) instanceof JsonPrimitive value)) continue;
            var id = ResourceLocation.tryParse(value.getAsString());
            var name = id == null ? null : MoltenFluids.find(id);
            if (name == null) return null;
            var fluid = MoltenFluids.ALL.get(name);
            if (fluid.type() != MoltenFluid.Type.METAL || !fluid.present(name)) return null;
            var block = fluid.fluids().stream().filter(other -> other.fluid().equals(id)).map(MoltenFluid.Compat::block).findFirst().orElse(MoltenFluid.Compat.BLOCK);
            var amount = json.get("amount").getAsInt() * MelterBE.BLOCK_SIZE / block;
            return amount <= 0 ? null : new Melt(AllFluids.FLUIDS.get(name).getSource(), amount, fluid.heat().orElse(Tiers.HEATED));
        }
        return null;
    }

    private static @Nullable Melt melt(JsonElement element, Map<Item, Melt> melts, DynamicOps<JsonElement> ops) {
        var count = 1;
        while (element instanceof JsonObject object) {
            object = object.deepCopy();
            for (var key : CHANCES) if (object.has(key) && object.remove(key).getAsDouble() < 1) return null;
            for (var key : COUNTS) if (object.has(key)) count *= object.remove(key).getAsInt();
            if (object.has("id")) object.add("item", object.remove("id"));
            element = object;
            var inner = object;
            var wrapper = WRAPPERS.stream().filter(inner::has).findFirst().orElse(null);
            if (wrapper == null) break;
            element = object.get(wrapper);
        }
        var ingredient = Ingredient.CODEC_NONEMPTY.parse(ops, element).result().orElse(null);
        if (ingredient == null || count <= 0) return null;
        var found = (Melt) null;
        for (var stack : ingredient.getItems()) {
            if (raw(stack)) return null;
            var melt = melts.get(stack.getItem());
            if (melt == null) continue;
            if (found != null && found.fluid != melt.fluid) return null;
            found = found == null ? melt : found.smaller(melt);
        }
        return found == null ? null : new Melt(found.fluid, found.amount * count, found.tier);
    }

    private static boolean raw(ItemStack stack) {
        return stack.is(Tags.Items.RAW_MATERIALS) || stack.is(Tags.Items.ORES);
    }

    private record Found(ResourceLocation id, Source source, JsonObject json) {}

    private record Melt(Fluid fluid, int amount, Tiers tier) {
        private Melt smaller(Melt other) {
            return other.amount < amount ? other : this;
        }
    }

    private record Alloy(ResourceLocation id, Map<Fluid, Integer> parts, Fluid result, int amount, int total, Tiers tier) {
        private float yield() {
            return (float) amount / total;
        }

        private RecipeHolder<?> holder() {
            var divisor = BigInteger.valueOf(amount);
            for (var part : parts.values()) divisor = divisor.gcd(BigInteger.valueOf(part));
            var unit = divisor.intValue();
            var scale = Math.max(amount, Collections.max(parts.values())) / unit > MAX_PARTS ? 1 : MelterBE.NUGGET_SIZE;
            var inputs = new ArrayList<SizedFluidIngredient>();
            parts.forEach((fluid, part) -> inputs.add(FluidInput.of(fluid, part / unit * scale)));
            var recipe = new AlloyingRecipe("", inputs, new FluidStack(result, amount / unit * scale), tier, Optional.empty(), false, 0, 1f);
            return new RecipeHolder<>(SlagEmbers.loc("alloying/generated/" + id.getNamespace() + "/" + id.getPath()), recipe);
        }
    }

    private record Source(ResourceLocation type, List<String> inputs, String result, List<ResourceLocation> skip, boolean fluids, boolean always) {
        private static final Codec<Source> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("type").forGetter(Source::type),
                Codec.STRING.listOf().fieldOf("inputs").forGetter(Source::inputs),
                Codec.STRING.fieldOf("result").forGetter(Source::result),
                ResourceLocation.CODEC.listOf().optionalFieldOf("skip", List.of()).forGetter(Source::skip),
                Codec.BOOL.optionalFieldOf("fluids", false).forGetter(Source::fluids),
                Codec.BOOL.optionalFieldOf("always", false).forGetter(Source::always)
        ).apply(i, Source::new));
    }
}
