package dev.lopyluna.slag.content.types;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.fluids.MoltenFluid;
import dev.lopyluna.slag.content.fluids.MoltenFluids;
import dev.lopyluna.slag.content.traits.TraitType;
import dev.lopyluna.slag.register.AllFluids;
import dev.lopyluna.slag.register.AllTags;
import dev.lopyluna.slag.register.AllTraits;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BiConsumer;

public class MaterialGenerator {
    private static final String INGOTS = AllTags.CAST_INGOTS.location().toString();
    private static final String GEMS = AllTags.CAST_GEMS.location().toString();

    public static Map<String, Generated> generate() {
        var all = new TreeMap<String, Generated>();
        var made = new HashSet<String>();
        read("slag/materials", (file, json) -> {
            if (json.has("molten_fluid")) made.add(ResourceLocation.parse(json.get("molten_fluid").getAsString()).getPath().replaceFirst("^" + AllFluids.MOLTEN, ""));
        });
        GearStats.collect().forEach((name, stats) -> add(all, made, List.of(name), stats));
        read("silentgear_materials", (file, json) -> {
            var main = child(child(json, "properties"), "silentgear:main");
            if (main.has("durability")) add(all, made, names(file, child(json, "crafting").get("ingredient")), silentGear(main));
        });
        read("materials", (file, json) -> {
            if (json.has("primary") && json.has("durability")) add(all, made, names(file, json.get("material")), tetra(json));
        });
        read("tinkering/materials/stats", (file, json) -> {
            var head = child(child(json, "stats"), "tconstruct:head");
            if (head.has("durability")) add(all, made, names(file, null), tinkers(head));
        });
        all.values().removeIf(material -> !material.stats.keySet().containsAll(List.of(AllTraits.DURABILITY, AllTraits.ATTACK_DAMAGE, AllTraits.MINING_SPEED, AllTraits.MINING_TIER)));
        for (var material : all.values()) {
            var tier = material.stats.get(AllTraits.MINING_TIER);
            if (material.stats.putIfAbsent(AllTraits.ARMOR, Math.clamp(tier * 2 - 2, 1, 8)) == null) material.stats.putIfAbsent(AllTraits.ARMOR_TOUGHNESS, tier > 4 ? tier - 3 : 0);
            material.stats.putIfAbsent(AllTraits.ENCHANTABILITY, 14f);
        }
        if (!all.isEmpty()) SlagEmbers.LOGGER.info("Generated {} materials from the gear and materials of other mods", all.size());
        return all;
    }

    private static void add(Map<String, Generated> all, Set<String> made, List<String> names, Map<TraitType, Float> stats) {
        var name = names.stream().map(MoltenFluids::find).filter(Objects::nonNull).findFirst().orElse(null);
        if (name == null || made.contains(name)) return;
        if (all.containsKey(name)) {
            stats.forEach(all.get(name).stats::putIfAbsent);
            return;
        }
        var fluid = MoltenFluids.ALL.get(name);
        for (var recipe : fluid.recipes(name).stream().sorted(Comparator.comparing(recipe -> !fluid.entries().contains(recipe.entry()))).toList()) {
            if (recipe.casting() == null || !INGOTS.equals(recipe.cast()) && !GEMS.equals(recipe.cast())) continue;
            if (recipe.entry().item().isPresent() && !BuiltInRegistries.ITEM.containsKey(recipe.entry().id())) continue;
            all.put(name, new Generated(recipe.entry(), GEMS.equals(recipe.cast()), new LinkedHashMap<>(stats)));
            return;
        }
    }

    private static Map<TraitType, Float> silentGear(JsonObject main) {
        var tier = child(main, "harvest_tier");
        var hint = tier.has("level_hint") ? tier.get("level_hint").getAsString() : "";
        var level = hint.matches("[0-4]") ? List.of(1, 3, 4, 5, 6).get(Integer.parseInt(hint)) : 4;
        var stats = tool(number(main, "durability", 1), number(main, "harvest_speed", 1), number(main, "attack_damage", 0) + 3, level);
        stats.put(AllTraits.ENCHANTABILITY, number(main, "enchantment_value", 1));
        stats.put(AllTraits.ARMOR, number(main, "armor/chestplate", number(main, "armor", 0) * .4f));
        stats.put(AllTraits.ARMOR_TOUGHNESS, number(main, "armor_toughness", 0) / 4);
        return stats;
    }

    private static Map<TraitType, Float> tetra(JsonObject json) {
        var stats = tool(number(json, "durability", 1), number(json, "toolEfficiency", 1), number(json, "primary", 1), tier(json, "toolLevel"));
        stats.put(AllTraits.ENCHANTABILITY, number(json, "magicCapacity", 84) / 6);
        return stats;
    }

    private static Map<TraitType, Float> tinkers(JsonObject head) {
        return tool(number(head, "durability", 1), number(head, "miningSpeed", 1), number(head, "attack", 0) + 3, tier(head, "harvestTier"));
    }

    static Map<TraitType, Float> tool(float durability, float speed, float damage, float tier) {
        var stats = new LinkedHashMap<TraitType, Float>();
        stats.put(AllTraits.DURABILITY, durability);
        stats.put(AllTraits.MINING_SPEED, speed);
        stats.put(AllTraits.ATTACK_DAMAGE, damage);
        stats.put(AllTraits.MINING_TIER, tier);
        return stats;
    }

    private static int tier(JsonObject json, String key) {
        var name = json.has(key) ? json.get(key).getAsString() : "iron";
        return tier(name.substring(name.indexOf(':') + 1));
    }

    static int tier(String name) {
        return switch (name) {
            case "wood", "wooden" -> 1;
            case "gold" -> 2;
            case "stone" -> 3;
            case "iron" -> 4;
            case "diamond" -> 5;
            default -> 6;
        };
    }

    private static List<String> names(String file, @Nullable JsonElement ingredient) {
        var names = new ArrayList<String>();
        ids(ingredient, names);
        names.add(file);
        return names;
    }

    private static void ids(@Nullable JsonElement element, List<String> names) {
        if (element instanceof JsonArray array) for (var child : array) ids(child, names);
        else if (element instanceof JsonObject object) for (var key : List.of("item", "items", "tag")) ids(object.get(key), names);
        else if (element != null && element.isJsonPrimitive()) {
            names.add(name(element.getAsString()));
        }
    }

    static String name(String id) {
        return id.substring(Math.max(id.lastIndexOf('/'), id.indexOf(':')) + 1).replaceAll("^(ingot|gem)_|_(ingot|gem)$", "");
    }

    private static JsonObject child(JsonObject json, String key) {
        return json.get(key) instanceof JsonObject child ? child : new JsonObject();
    }

    private static float number(JsonObject json, String key, float fallback) {
        var value = json.get(key) instanceof JsonObject object ? object.get("value") : json.get(key);
        return value == null || !value.isJsonPrimitive() ? fallback : value.getAsFloat();
    }

    private static void read(String folder, BiConsumer<String, JsonObject> reader) {
        for (var info : ModList.get().getModFiles()) {
            var data = info.getFile().findResource("data");
            if (!Files.isDirectory(data)) continue;
            try (var namespaces = Files.list(data)) {
                for (var namespace : namespaces.sorted().toList()) {
                    if (folder.equals("materials") && !namespace.getFileName().toString().replace("/", "").equals("tetra")) continue;
                    var path = namespace.resolve(folder);
                    if (Files.isDirectory(path)) try (var files = Files.walk(path)) {
                        files.filter(file -> file.toString().endsWith(".json")).sorted().forEach(file -> read(file, reader));
                    }
                }
            } catch (IOException e) {
                SlagEmbers.LOGGER.error("Couldn't list the materials of {}", info.getFile().getFileName(), e);
            }
        }
    }

    private static void read(Path file, BiConsumer<String, JsonObject> reader) {
        try (var stream = Files.newBufferedReader(file)) {
            if (JsonParser.parseReader(stream) instanceof JsonObject json) reader.accept(file.getFileName().toString().replace(".json", ""), json);
        } catch (Exception e) {
            SlagEmbers.LOGGER.warn("Skipped material {}, {}", file, e.getMessage());
        }
    }

    public record Generated(MoltenFluid.Entry repair, boolean gem, Map<TraitType, Float> stats) {}
}
