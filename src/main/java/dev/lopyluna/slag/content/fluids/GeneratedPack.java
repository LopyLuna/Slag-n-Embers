package dev.lopyluna.slag.content.fluids;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.register.AllTraits;
import dev.lopyluna.slag.config.SlagCommonConfigs;
import dev.lopyluna.slag.content.blocks.melter.MelterBE;
import dev.lopyluna.slag.content.fluids.MoltenFluid.Alloy;
import dev.lopyluna.slag.content.fluids.MoltenFluid.Entry;
import dev.lopyluna.slag.content.fluids.MoltenFluid.Recipe;
import dev.lopyluna.slag.content.fluids.MoltenFluid.Type;
import dev.lopyluna.slag.content.traits.TraitType;
import dev.lopyluna.slag.content.types.MaterialGenerator;
import dev.lopyluna.slag.content.types.MaterialGenerator.Generated;
import dev.lopyluna.slag.register.AllDynamicTypes;
import dev.lopyluna.slag.register.AllFluids;
import dev.lopyluna.slag.register.AllItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@SuppressWarnings("NullableProblems")
@ParametersAreNonnullByDefault
public class GeneratedPack extends AbstractPackResources {
    private final Map<PackType, Map<ResourceLocation, JsonElement>> files = new EnumMap<>(PackType.class);

    public GeneratedPack(PackLocationInfo location) {
        super(location);
    }

    private synchronized Map<ResourceLocation, JsonElement> files(PackType type) {
        return files.computeIfAbsent(type, key -> key == PackType.CLIENT_RESOURCES ? assets() : data());
    }

    private static Map<ResourceLocation, JsonElement> assets() {
        var files = new HashMap<ResourceLocation, JsonElement>();
        var lang = new JsonObject();
        MoltenFluids.ALL.forEach((name, fluid) -> {
            var id = AllFluids.MOLTEN + name;
            files.put(SlagEmbers.loc("blockstates/" + id + ".json"), object("variants", object("", object("model", "slag:block/" + id))));
            files.put(SlagEmbers.loc("models/block/" + id + ".json"), object("textures", object("particle", "slag:fluid/" + id + "_still")));
            var bucket = object("parent", "minecraft:item/generated");
            bucket.add("textures", object("layer0", "slag:item/" + id + "_bucket"));
            files.put(SlagEmbers.loc("models/item/" + id + "_bucket.json"), bucket);
            var title = "Molten " + fluid.title(name);
            lang.addProperty("material.slag." + name, fluid.title(name));
            lang.addProperty("block.slag." + id, title);
            lang.addProperty("fluid.slag." + id, title);
            lang.addProperty("item.slag." + id + "_bucket", title + " Bucket");
        });
        files.put(SlagEmbers.loc("lang/en_us.json"), lang);
        return files;
    }

    private static Map<ResourceLocation, JsonElement> data() {
        var files = new HashMap<ResourceLocation, JsonElement>();
        MoltenFluids.ALL.forEach((name, fluid) -> {
            var id = AllFluids.MOLTEN + name;
            var source = SlagEmbers.MOD_ID + ":" + id;
            var flowing = SlagEmbers.MOD_ID + ":flowing_" + id;
            tag(files, "c", "fluid/molten/" + name, source);
            tag(files, "c", "fluid/" + id, flowing, source);
            tag(files, "c", "item/buckets/" + id, source + "_bucket");
            for (var alias : fluid.aliases()) {
                tag(files, "c", "fluid/molten/" + alias, source);
                tag(files, "c", "fluid/" + AllFluids.MOLTEN + alias, flowing, source);
                tag(files, "c", "item/buckets/" + AllFluids.MOLTEN + alias, source + "_bucket");
            }
            tag(files, "minecraft", fluid.hot() ? "fluid/lava" : "fluid/water", flowing, source);
            if (fluid.hot()) {
                tag(files, SlagEmbers.MOD_ID, "fluid/hot_fluids", flowing, source);
                tag(files, SlagEmbers.MOD_ID, "block/heated_fluids", source);
            }
            if (fluid.type().group != null) tag(files, SlagEmbers.MOD_ID, "fluid/" + fluid.type().group, source);
            for (var recipe : fluid.recipes(name)) {
                if (recipe.melting() != null) files.put(SlagEmbers.loc("recipe/melting/" + recipe.melting() + ".json"), melting(fluid, source, recipe));
                if (recipe.casting() != null) files.put(SlagEmbers.loc("recipe/casting/" + (Type.BASIN.equals(recipe.cast()) ? "basin/" : "table/") + recipe.casting() + ".json"), casting(object("tag", "c:molten/" + name), recipe.amount(), recipe));
            }
            fluid.alloy().filter(alloy -> alloy.parts().keySet().stream().allMatch(part -> part.contains(":") || MoltenFluids.ALL.containsKey(part))).ifPresent(alloy -> files.put(SlagEmbers.loc("recipe/alloying/" + id + ".json"), alloying(fluid, source, alloy)));
            for (var other : fluid.others(name)) for (var recipe : fluid.forms(name)) {
                if (recipe.casting() != null) files.put(SlagEmbers.loc("recipe/casting/compat/" + other.fluid().toString().replace(':', '/') + "/" + recipe.casting() + ".json"), casting(object("fluid", other.fluid().toString()), other.amount(recipe.amount()), recipe));
            }
        });
        if (!SlagCommonConfigs.SPEC.isLoaded() || SlagCommonConfigs.GENERATED_MATERIALS.get()) MaterialGenerator.generate().forEach((name, material) -> material(files, name, material));
        return files;
    }

    private static void material(Map<ResourceLocation, JsonElement> files, String name, Generated material) {
        var id = SlagEmbers.MOD_ID + ":" + name;
        var fluid = SlagEmbers.MOD_ID + ":" + AllFluids.MOLTEN + name;
        var repair = object(material.repair().item().isPresent() ? "item" : "tag", material.repair().id().toString());
        var traits = new JsonArray();
        material.stats().forEach((type, value) -> trait(traits, type, value));

        var json = object("id", id);
        json.addProperty("sort_order", 1000);
        json.add("traits", traits);
        json.add("conditions", array(exists(material.repair())));
        if (material.gem()) json.addProperty("texture", "shiny");
        json.add("repair_ingredient", repair);
        json.addProperty("molten_fluid", fluid);
        files.put(SlagEmbers.loc("slag/materials/" + name + ".json"), json);

        var tier = round(AllTraits.MINING_TIER, material.stats().get(AllTraits.MINING_TIER));
        for (var part : AllDynamicTypes.getAllParts()) {
            var cast = AllItems.getCast(part);
            var amount = AllItems.getSize(part) * MelterBE.INGOT_SIZE;
            if (cast == null || amount <= 0) continue;
            var file = part.id.getPath() + "_" + name + ".json";
            var stack = object("id", SlagEmbers.MOD_ID + ":dynamic_part");
            var components = object(SlagEmbers.MOD_ID + ":material_type", id);
            components.addProperty(SlagEmbers.MOD_ID + ":part_type", part.id.toString());
            stack.addProperty("count", 1);
            stack.add("components", components);

            var casting = object("type", "slag:table_casting");
            casting.add("neoforge:conditions", array(exists(material.repair())));
            casting.addProperty("cast", cast.location().toString());
            var input = object("tag", "c:molten/" + name);
            input.addProperty("amount", amount);
            casting.add("ingredient", input);
            casting.add("result", stack);
            files.put(SlagEmbers.loc("recipe/casting/table/" + file), casting);

            var melting = object("type", "slag:melting");
            melting.add("neoforge:conditions", array(exists(material.repair())));
            melting.add("ingredients", array(stack));
            var result = object("id", fluid);
            result.addProperty("amount", amount);
            melting.add("result", array(result));
            files.put(SlagEmbers.loc("recipe/melting/" + file), melting);

            var castOnly = object("type", "slag:cast_only");
            castOnly.addProperty("tier", tier);
            var crafting = object("type", "minecraft:crafting_shaped");
            crafting.add("neoforge:conditions", array(exists(material.repair()), castOnly));
            crafting.addProperty("category", "equipment");
            var keys = object("M", repair);
            keys.add("R", object("item", "minecraft:paper"));
            crafting.add("key", keys);
            var pattern = new JsonArray();
            AllItems.getPattern(part).forEach(pattern::add);
            crafting.add("pattern", pattern);
            crafting.add("result", stack);
            files.put(SlagEmbers.loc("recipe/crafting/parts/" + file), crafting);
        }
    }

    private static void trait(JsonArray traits, TraitType type, float value) {
        var rounded = round(type, value);
        if (rounded == 0) return;
        if (type == AllTraits.UNBREAKABLE) {
            traits.add(type.id.toString());
            return;
        }
        var json = object("trait", type.id.toString());
        json.addProperty("value", rounded);
        traits.add(json);
    }

    private static float round(TraitType type, float value) {
        var steps = type == AllTraits.DURABILITY || type == AllTraits.MINING_TIER || type == AllTraits.ENCHANTABILITY ? 1 : type == AllTraits.KNOCKBACK_RESISTANCE ? 100 : 10;
        return (float) Math.round(value * steps) / steps;
    }

    private static JsonObject melting(MoltenFluid fluid, String source, Recipe recipe) {
        var json = object("type", "slag:melting");
        json.add("neoforge:conditions", array(exists(recipe.entry())));
        json.add("ingredient", recipe.entry().item().isPresent() ? object("item", recipe.entry().id().toString()) : object("tag", recipe.entry().id().toString()));
        json.add("ingredients", new JsonArray());
        var result = object("id", source);
        result.addProperty("amount", recipe.amount());
        json.add("result", array(result));
        fluid.heat().ifPresent(tier -> json.addProperty("temperature", tier.name()));
        return json;
    }

    private static JsonObject casting(JsonObject ingredient, int amount, Recipe recipe) {
        var basin = Type.BASIN.equals(recipe.cast());
        var json = object("type", basin ? "slag:basin_casting" : "slag:table_casting");
        json.add("neoforge:conditions", recipe.unless() == null ? array(exists(recipe.entry())) : array(exists(recipe.entry()), not(exists(recipe.unless()))));
        if (!basin && !"table".equals(recipe.cast())) json.addProperty("cast", recipe.cast());
        ingredient.addProperty("amount", amount);
        json.add("ingredient", ingredient);
        var result = object(recipe.entry().item().isPresent() ? "id" : "tag", recipe.entry().id().toString());
        if (recipe.entry().item().isPresent()) result.addProperty("count", 1);
        json.add("result", result);
        return json;
    }

    private static JsonObject alloying(MoltenFluid fluid, String source, Alloy alloy) {
        var json = object("type", "slag:alloying");
        var conditions = array(any(fluid));
        var ingredients = new JsonArray();
        alloy.parts().forEach((part, count) -> {
            var custom = part.contains(":");
            if (!custom) conditions.add(any(MoltenFluids.ALL.get(part)));
            var ingredient = object(custom ? "fluid" : "tag", custom ? part : "c:molten/" + part);
            ingredient.addProperty("amount", count * MelterBE.NUGGET_SIZE);
            ingredients.add(ingredient);
        });
        json.add("neoforge:conditions", conditions);
        json.add("ingredients", ingredients);
        var result = object("id", source);
        result.addProperty("amount", alloy.makes() * MelterBE.NUGGET_SIZE);
        json.add("result", result);
        json.addProperty("temperature", alloy.heat().name());
        json.addProperty("strict_temperature", alloy.strict());
        return json;
    }

    private static JsonObject any(MoltenFluid fluid) {
        var json = object("type", "neoforge:or");
        json.add("values", array(fluid.entries().stream().filter(entry -> entry.texture().isEmpty()).map(GeneratedPack::exists).toArray(JsonElement[]::new)));
        return json;
    }

    private static JsonObject exists(Entry entry) {
        if (entry.tag().isPresent()) return not(condition("tag_empty", "tag", entry));
        return condition("item_exists", "item", entry);
    }

    private static JsonObject condition(String type, String key, Entry entry) {
        var json = object("type", "neoforge:" + type);
        json.addProperty(key, entry.id().toString());
        return json;
    }

    private static JsonObject not(JsonObject condition) {
        var json = object("type", "neoforge:not");
        json.add("value", condition);
        return json;
    }

    private static void tag(Map<ResourceLocation, JsonElement> files, String namespace, String path, String... values) {
        var file = files.computeIfAbsent(ResourceLocation.fromNamespaceAndPath(namespace, "tags/" + path + ".json"), key -> {
            var json = new JsonObject();
            json.add("values", new JsonArray());
            return json;
        });
        for (var value : values) file.getAsJsonObject().getAsJsonArray("values").add(value);
    }

    private static JsonObject object(String key, String value) {
        var json = new JsonObject();
        json.addProperty(key, value);
        return json;
    }

    private static JsonObject object(String key, JsonElement value) {
        var json = new JsonObject();
        json.add(key, value);
        return json;
    }

    private static JsonArray array(JsonElement... values) {
        var json = new JsonArray();
        for (var value : values) json.add(value);
        return json;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... elements) {
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        var file = files(type).get(location);
        return file == null ? null : supplier(file);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        files(type).forEach((location, file) -> {
            if (location.getNamespace().equals(namespace) && location.getPath().startsWith(path + "/")) output.accept(location, supplier(file));
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return files(type).keySet().stream().map(ResourceLocation::getNamespace).collect(Collectors.toSet());
    }

    private static IoSupplier<InputStream> supplier(JsonElement json) {
        return () -> new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {}
}
