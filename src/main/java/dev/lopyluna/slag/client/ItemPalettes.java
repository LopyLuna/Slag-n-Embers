package dev.lopyluna.slag.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.fluids.MoltenFluid.Entry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagFile;
import net.minecraft.util.GsonHelper;

import javax.annotation.Nullable;
import java.util.*;

public class ItemPalettes {
    private static final FileToIdConverter TAGS = FileToIdConverter.json(Registries.tagsDirPath(Registries.ITEM));
    private static final FileToIdConverter MODELS = FileToIdConverter.json("models");
    private static final int SIZE = 16;

    private final ResourceManager assets;
    private final ResourceManager data;

    public ItemPalettes(ResourceManager assets) {
        this.assets = assets;
        this.data = new MultiPackResourceManager(PackType.SERVER_DATA, assets.listPacks().toList());
    }

    public @Nullable List<Integer> get(List<Entry> entries) {
        var mods = new TreeMap<String, List<List<Integer>>>();
        for (var entry : entries) {
            if (entry.texture().isPresent()) {
                var ramp = MaterialTextures.ramp(assets, entry.id());
                if (ramp != null) mods.computeIfAbsent(entry.id().getNamespace(), mod -> new ArrayList<>()).add(ramp);
                continue;
            }
            var ramps = new TreeMap<String, List<List<Integer>>>();
            for (var item : entry.tag().isPresent() ? items(entry.id(), new HashSet<>()) : Set.of(entry.id())) {
                var ramp = BuiltInRegistries.ITEM.containsKey(item) ? item(item) : null;
                if (ramp != null) ramps.computeIfAbsent(item.getNamespace(), mod -> new ArrayList<>()).add(ramp);
            }
            ramps.forEach((mod, list) -> mods.computeIfAbsent(mod, key -> new ArrayList<>()).add(blend(list)));
        }
        return blend(mods.values().stream().map(ItemPalettes::blend).toList());
    }

    public int alpha(List<Entry> entries) {
        return (int) Math.round(entries.stream().map(this::alpha).filter(OptionalDouble::isPresent).mapToDouble(OptionalDouble::getAsDouble).average().orElse(0xFF));
    }

    private OptionalDouble alpha(Entry entry) {
        if (entry.texture().isPresent()) return MaterialTextures.alpha(assets, entry.id());
        var items = entry.tag().isPresent() ? items(entry.id(), new HashSet<>()) : Set.of(entry.id());
        return items.stream().filter(BuiltInRegistries.ITEM::containsKey).flatMap(item -> textures(item).stream()).map(texture -> MaterialTextures.alpha(assets, texture)).filter(OptionalDouble::isPresent).mapToDouble(OptionalDouble::getAsDouble).average();
    }

    private Set<ResourceLocation> items(ResourceLocation tag, Set<ResourceLocation> visited) {
        var items = new LinkedHashSet<ResourceLocation>();
        if (!visited.add(tag)) return items;
        for (var resource : data.getResourceStack(TAGS.idToFile(tag))) {
            try (var reader = resource.openAsReader()) {
                var file = TagFile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                if (file.replace()) items.clear();
                for (var entry : file.entries()) if (entry.isTag()) items.addAll(items(entry.getId(), visited)); else items.add(entry.getId());
                for (var entry : file.remove()) if (entry.isTag()) items.removeAll(items(entry.getId(), new HashSet<>())); else items.remove(entry.getId());
            } catch (Exception e) {
                SlagEmbers.LOGGER.error("Couldn't read item tag {} from {}", tag, resource.sourcePackId(), e);
            }
        }
        return items;
    }

    private @Nullable List<Integer> item(ResourceLocation item) {
        return blend(textures(item).stream().map(texture -> MaterialTextures.ramp(assets, texture)).toList());
    }

    private Set<ResourceLocation> textures(ResourceLocation item) {
        var visited = new HashSet<ResourceLocation>();
        for (var model = item.withPrefix("item/"); model != null && visited.add(model); ) {
            var resource = assets.getResource(MODELS.idToFile(model)).orElse(null);
            if (resource == null) return Set.of();
            try (var reader = resource.openAsReader()) {
                var json = GsonHelper.parse(reader);
                var textures = new LinkedHashSet<ResourceLocation>();
                for (var entry : GsonHelper.getAsJsonObject(json, "textures", new JsonObject()).entrySet()) {
                    var texture = entry.getValue().getAsString();
                    if (!entry.getKey().equals("particle") && !texture.startsWith("#")) textures.add(ResourceLocation.parse(texture));
                }
                if (!textures.isEmpty()) return textures;
                model = json.has("parent") ? ResourceLocation.parse(GsonHelper.getAsString(json, "parent")) : null;
            } catch (Exception e) {
                SlagEmbers.LOGGER.error("Couldn't read model {} from {}", model, resource.sourcePackId(), e);
                return Set.of();
            }
        }
        return Set.of();
    }

    private static @Nullable List<Integer> blend(List<List<Integer>> ramps) {
        var found = ramps.stream().filter(Objects::nonNull).toList();
        if (found.size() < 2) return found.isEmpty() ? null : found.getFirst();
        return PaletteHelper.blend(SIZE, found);
    }
}
