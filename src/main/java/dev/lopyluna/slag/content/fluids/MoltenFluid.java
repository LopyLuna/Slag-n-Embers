package dev.lopyluna.slag.content.fluids;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.blocks.melter.MelterBE;
import dev.lopyluna.slag.content.temperature.Temperatures.Tiers;
import dev.lopyluna.slag.register.AllTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record MoltenFluid(Optional<String> name, Type type, List<Entry> entries, Textures textures, Optional<Integer> color, int light, int temperature, Optional<Tiers> heat, boolean ores, boolean recipes, List<Form> forms, List<String> mods, List<String> aliases, List<Compat> fluids, boolean compat, Optional<Alloy> alloy) {
    public static final MoltenFluid DEFAULT = new MoltenFluid(Optional.empty(), Type.OTHER, List.of(), Textures.NONE, Optional.empty(), 12, 1000, Optional.empty(), false, true, List.of(), List.of(), List.of(), List.of(), true, Optional.empty());

    private static final Codec<Integer> COLOR = Codec.STRING.comapFlatMap(text -> {
        try { return DataResult.success(Integer.parseInt(text.replaceFirst("^(#|0[xX])", ""), 16) & 0xFFFFFF); }
        catch (NumberFormatException e) { return DataResult.error(() -> text + " isn't a hex color, it should look like #88AACC"); }
    }, color -> String.format("#%06X", color));
    private static final Codec<Tiers> HEAT = Codec.STRING.comapFlatMap(text -> Arrays.stream(Tiers.values()).filter(tier -> tier.id.equalsIgnoreCase(text)).findFirst().map(DataResult::success).orElseGet(() -> DataResult.error(() -> text + " isn't a heat tier")), tier -> tier.id);

    public static final Codec<MoltenFluid> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("name").forGetter(MoltenFluid::name),
            StringRepresentable.fromEnum(Type::values).optionalFieldOf("type", Type.OTHER).forGetter(MoltenFluid::type),
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(MoltenFluid::entries),
            Textures.CODEC.optionalFieldOf("textures", Textures.NONE).forGetter(MoltenFluid::textures),
            COLOR.optionalFieldOf("color").forGetter(MoltenFluid::color),
            Codec.intRange(0, 15).optionalFieldOf("light", DEFAULT.light).forGetter(MoltenFluid::light),
            Codec.INT.optionalFieldOf("temperature", DEFAULT.temperature).forGetter(MoltenFluid::temperature),
            HEAT.optionalFieldOf("heat").forGetter(MoltenFluid::heat),
            Codec.BOOL.optionalFieldOf("ores", DEFAULT.ores).forGetter(MoltenFluid::ores),
            Codec.BOOL.optionalFieldOf("recipes", DEFAULT.recipes).forGetter(MoltenFluid::recipes),
            Form.CODEC.listOf().optionalFieldOf("forms", List.of()).forGetter(MoltenFluid::forms),
            Codec.STRING.listOf().optionalFieldOf("mods", List.of()).forGetter(MoltenFluid::mods),
            Codec.STRING.listOf().optionalFieldOf("aliases", List.of()).forGetter(MoltenFluid::aliases),
            Compat.CODEC.listOf().optionalFieldOf("fluids", List.of()).forGetter(MoltenFluid::fluids),
            Codec.BOOL.optionalFieldOf("compat", DEFAULT.compat).forGetter(MoltenFluid::compat),
            Alloy.CODEC.optionalFieldOf("alloy").forGetter(MoltenFluid::alloy)
    ).apply(i, MoltenFluid::new));

    public boolean loaded() {
        return mods.isEmpty() || mods.stream().anyMatch(ModList.get()::isLoaded);
    }

    public boolean hot() {
        return temperature >= 1000;
    }

    public boolean present(String id) {
        var sources = entries.stream().filter(entry -> entry.texture.isEmpty()).toList();
        return sources.isEmpty() || sources.stream().anyMatch(Entry::present) || castable(id).stream().anyMatch(Entry::present);
    }

    public List<Entry> castable(String id) {
        return recipes(id).stream().filter(recipe -> recipe.casting != null).map(Recipe::entry).toList();
    }

    public String title(String id) {
        return name.orElseGet(() -> Arrays.stream(id.split("_")).filter(word -> !word.isEmpty()).map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1)).collect(Collectors.joining(" ")));
    }

    public List<Recipe> recipes(String id) {
        var all = forms(id);
        return recipes ? all : all.subList(all.size() - forms.size(), all.size());
    }

    public List<Recipe> forms(String id) {
        var all = new ArrayList<>(type.recipes(id, ores));
        var known = List.copyOf(all);
        for (var form : forms) {
            var path = form.entry.id().getPath().replace('/', '_');
            var unless = known.stream().filter(recipe -> recipe.cast != null && recipe.cast.equals(form.cast.orElse(null))).map(recipe -> recipe.entry).findFirst().orElse(null);
            all.add(new Recipe(id + "_" + path, form.cast.isEmpty() ? null : id + "_" + path, form.entry, form.amount, form.cast.orElse(null), unless));
        }
        return all;
    }

    public List<Compat> others(String id) {
        if (!compat || type != Type.METAL) return List.of();
        var all = new ArrayList<>(fluids.stream().filter(other -> BuiltInRegistries.FLUID.containsKey(other.fluid)).toList());
        var names = Stream.concat(Stream.of(id), aliases.stream()).flatMap(name -> Stream.of("molten_" + name, "still_molten_" + name, "molten_" + name + "_source", "molten_" + name + "_still")).collect(Collectors.toSet());
        for (var entry : BuiltInRegistries.FLUID.entrySet()) {
            var other = entry.getKey().location();
            if (other.getNamespace().equals(SlagEmbers.MOD_ID) || !names.contains(other.getPath()) || !entry.getValue().defaultFluidState().isSource()) continue;
            if (fluids.stream().noneMatch(known -> known.fluid.equals(other))) all.add(new Compat(other, Compat.BLOCK));
        }
        return all;
    }

    public record Alloy(Map<String, Integer> parts, int makes, Tiers heat, boolean strict) {
        public static final Codec<Alloy> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, Codec.intRange(1, 100)).fieldOf("parts").forGetter(Alloy::parts),
                Codec.intRange(1, 100).fieldOf("makes").forGetter(Alloy::makes),
                HEAT.optionalFieldOf("heat", Tiers.HEATED).forGetter(Alloy::heat),
                Codec.BOOL.optionalFieldOf("strict", false).forGetter(Alloy::strict)
        ).apply(i, Alloy::new));
    }

    public record Compat(ResourceLocation fluid, int block) {
        public static final int BLOCK = 810;
        public static final Codec<Compat> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("fluid").forGetter(Compat::fluid),
                Codec.intRange(MelterBE.BLOCK_SIZE, 100000).optionalFieldOf("block", BLOCK).forGetter(Compat::block)
        ).apply(i, Compat::new));

        public int amount(int own) {
            return Math.ceilDiv(own * block, MelterBE.BLOCK_SIZE);
        }
    }

    public record Entry(Optional<ResourceLocation> item, Optional<ResourceLocation> tag, Optional<ResourceLocation> texture) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.<Entry>create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("item").forGetter(Entry::item),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Entry::tag),
                ResourceLocation.CODEC.optionalFieldOf("texture").forGetter(Entry::texture)
        ).apply(i, Entry::new)).validate(entry -> Stream.of(entry.item, entry.tag, entry.texture).filter(Optional::isPresent).count() == 1 ? DataResult.success(entry) : DataResult.error(() -> "An entry needs exactly one of item, tag or texture"));

        public static Entry common(String path) {
            return new Entry(Optional.empty(), Optional.of(ResourceLocation.fromNamespaceAndPath("c", path)), Optional.empty());
        }

        public static Entry item(Item item) {
            return new Entry(Optional.of(BuiltInRegistries.ITEM.getKey(item)), Optional.empty(), Optional.empty());
        }

        public ResourceLocation id() {
            return item.or(() -> tag).or(() -> texture).orElseThrow();
        }

        private boolean present() {
            return item.map(BuiltInRegistries.ITEM::containsKey).orElseGet(() -> tag.flatMap(id -> BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id))).map(items -> items.size() > 0).orElse(false));
        }
    }

    public record Textures(Optional<ResourceLocation> still, Optional<ResourceLocation> flow, Optional<ResourceLocation> bucket) {
        public static final Textures NONE = new Textures(Optional.empty(), Optional.empty(), Optional.empty());
        public static final Codec<Textures> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("still").forGetter(Textures::still),
                ResourceLocation.CODEC.optionalFieldOf("flow").forGetter(Textures::flow),
                ResourceLocation.CODEC.optionalFieldOf("bucket").forGetter(Textures::bucket)
        ).apply(i, Textures::new));
    }

    public record Form(Entry entry, int amount, Optional<String> cast) {
        public static final Codec<Form> CODEC = RecordCodecBuilder.<Form>create(i -> i.group(
                ResourceLocation.CODEC.optionalFieldOf("item").forGetter(form -> form.entry.item),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(form -> form.entry.tag),
                Codec.intRange(1, MelterBE.CAPACITY).optionalFieldOf("amount", MelterBE.INGOT_SIZE).forGetter(Form::amount),
                Codec.STRING.optionalFieldOf("cast").forGetter(Form::cast)
        ).apply(i, (item, tag, amount, cast) -> new Form(new Entry(item, tag, Optional.empty()), amount, cast)))
                .validate(form -> form.entry.item.isPresent() != form.entry.tag.isPresent() ? DataResult.success(form) : DataResult.error(() -> "A form needs either an item or a tag"));
    }

    public record Recipe(@Nullable String melting, @Nullable String casting, Entry entry, int amount, @Nullable String cast, @Nullable Entry unless) {}

    @SuppressWarnings("NullableProblems")
    public enum Type implements StringRepresentable {
        METAL("molten_metals"), GEM("molten_gems"), CRYSTAL("molten_crystals"), DUST("molten_dusts"), SMALL_DUST("molten_dusts_small"), BALL("molten_balls"), SMALL_BALL("molten_balls_small"), ROD("molten_rods"), OTHER(null);

        public static final String BASIN = "basin";
        public final @Nullable String group;

        Type(@Nullable String group) { this.group = group; }

        private List<Recipe> recipes(String id, boolean ores) {
            if (this == BALL || this == SMALL_BALL || this == ROD || this == OTHER) return List.of();
            var list = new ArrayList<Recipe>();
            var small = this == CRYSTAL || this == SMALL_DUST;
            var block = small ? MelterBE.SMALL_BLOCK_SIZE : MelterBE.BLOCK_SIZE;
            list.add(recipe(this == GEM ? null : id + "_blocks", id + "_block", "storage_blocks/" + id, block, BASIN));
            list.add(recipe(id + "_dusts", id + "_dust", "dusts/" + id, MelterBE.INGOT_SIZE, AllTags.CAST_DUSTS));
            if (this == DUST || this == SMALL_DUST) return list;
            list.add(recipe(id + "_plates", null, "plates/" + id, MelterBE.INGOT_SIZE, (String) null));
            list.add(recipe(id + "_rods", id + "_rod", "rods/" + id, MelterBE.INGOT_SIZE / 2, AllTags.CAST_RODS));
            if (this == METAL) {
                var ore = MelterBE.INGOT_SIZE + MelterBE.NUGGET_SIZE * 3;
                list.add(recipe(id + "_ingots", id + "_ingot", "ingots/" + id, MelterBE.INGOT_SIZE, AllTags.CAST_INGOTS));
                list.add(recipe(id + "_nuggets", id + "_nugget", "nuggets/" + id, MelterBE.NUGGET_SIZE, AllTags.CAST_NUGGETS));
                list.add(recipe(id + "_wires", null, "wires/" + id, MelterBE.INGOT_SIZE / 4, (String) null));
                if (!ores) return list;
                list.add(recipe(id + "_clumps", null, "clumps/" + id, ore, (String) null));
                list.add(recipe("raw_" + id + "_blocks", null, "storage_blocks/raw_" + id, MelterBE.BLOCK_SIZE + MelterBE.INGOT_SIZE * 3, (String) null));
                list.add(recipe("raw_" + id + "_materials", null, "raw_materials/" + id, ore, (String) null));
                list.add(recipe(id + "_ores", null, "ores/" + id, ore, (String) null));
                return list;
            }
            list.add(recipe(id + "_gems", id + "_gem", "gems/" + id, MelterBE.INGOT_SIZE, AllTags.CAST_GEMS));
            if (ores) list.add(recipe(id + "_ores", null, "ores/" + id, MelterBE.INGOT_SIZE + MelterBE.SHARD_SIZE * 2, (String) null));
            return list;
        }

        private static Recipe recipe(@Nullable String melting, @Nullable String casting, String tag, int amount, TagKey<Item> cast) {
            return recipe(melting, casting, tag, amount, cast.location().toString());
        }

        private static Recipe recipe(@Nullable String melting, @Nullable String casting, String tag, int amount, @Nullable String cast) {
            return new Recipe(melting, casting, Entry.common(tag), amount, cast, null);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
