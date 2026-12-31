package dev.lopyluna.slag.content.types;

import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.fluids.MoltenFluids;
import dev.lopyluna.slag.content.traits.TraitType;
import dev.lopyluna.slag.register.AllTraits;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Pattern;

@SuppressWarnings({"DeconstructionCanBeUsed", "deprecation"})
public class GearStats {
    private static final Pattern KINDS = Pattern.compile("(^|_)(armor|sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)(?=_|$)");
    private static final Pattern LEVEL = Pattern.compile("minecraft:incorrect_for_(\\w+)_tool");
    private static final List<ArmorItem.Type> SLOTS = List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS);
    private static final float[] SHARES = {.36f, 1, .75f, .325f};
    private static final float UNBREAKABLE = 10000;

    public static Map<String, Map<TraitType, Float>> collect() {
        var found = new TreeMap<String, Map<String, List<Item>>>();
        for (var tools : List.of(true, false)) gather(tools).forEach((name, mods) -> mods.forEach((mod, items) -> found.computeIfAbsent(name, key -> new TreeMap<>()).computeIfAbsent(mod, key -> new ArrayList<>()).addAll(items)));

        var all = new TreeMap<String, Map<TraitType, Float>>();
        found.forEach((name, mods) -> {
            var values = new LinkedHashMap<TraitType, List<Float>>();
            for (var items : mods.values()) stats(items).forEach((trait, value) -> values.computeIfAbsent(trait, key -> new ArrayList<>()).add(value));
            var stats = new LinkedHashMap<TraitType, Float>();
            values.forEach((trait, list) -> stats.put(trait, average(list)));
            if (stats.getOrDefault(AllTraits.UNBREAKABLE, 0f) < 1) stats.remove(AllTraits.UNBREAKABLE);
            if (!stats.isEmpty()) all.put(name, stats);
        });
        return all;
    }

    private static Map<String, Map<String, List<Item>>> gather(boolean tools) {
        var named = new TreeMap<String, Map<String, List<Item>>>();
        var repaired = new TreeMap<String, Map<String, List<Item>>>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            var item = entry.getValue();
            var id = entry.getKey().location();
            if (!(tools ? item instanceof TieredItem : item instanceof ArmorItem) || id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || id.getNamespace().equals(SlagEmbers.MOD_ID)) continue;
            var name = named(id.getPath());
            var group = name == null ? repaired : named;
            if (name == null) name = repaired(item);
            if (name != null) group.computeIfAbsent(name, key -> new TreeMap<>()).computeIfAbsent(id.getNamespace(), key -> new ArrayList<>()).add(item);
        }
        repaired.putAll(named);
        return repaired;
    }

    private static @Nullable String named(String path) {
        var name = KINDS.matcher(path).replaceAll("");
        return name.equals(path) ? null : MoltenFluids.find(MaterialGenerator.name(name.replaceFirst("^_", "")));
    }

    private static @Nullable String repaired(Item item) {
        try {
            var repair = item instanceof TieredItem tiered ? tiered.getTier().getRepairIngredient() : ((ArmorItem) item).getMaterial().value().repairIngredient().get();
            if (repair.isCustom()) return null;
            for (var value : repair.getValues()) {
                var id = value instanceof Ingredient.TagValue tag ? tag.tag().location() : value instanceof Ingredient.ItemValue stack ? BuiltInRegistries.ITEM.getKey(stack.item().getItem()) : null;
                var name = id == null ? null : MoltenFluids.find(MaterialGenerator.name(id.toString()));
                if (name != null) return name;
            }
        } catch (Exception e) {
            SlagEmbers.LOGGER.debug("Couldn't read what repairs {}", item, e);
        }
        return null;
    }

    private static Map<TraitType, Float> stats(List<Item> items) {
        var values = new LinkedHashMap<TraitType, List<Float>>();
        var bonus = new ArrayList<Float>();
        var unbreakable = new TreeMap<Boolean, List<Float>>();
        var swing = new TreeMap<Float, List<Float>>();
        var armor = new EnumMap<ArmorItem.Type, List<Float>>(ArmorItem.Type.class);
        for (var item : items) try {
            var stack = item.getDefaultInstance();
            if (item instanceof ArmorItem piece) {
                if (!SLOTS.contains(piece.getType())) continue;
                var defense = attribute(stack, Attributes.ARMOR);
                var worn = defense > 0;
                if (!worn) defense = piece.getDefense();
                if (defense <= 0) continue;
                unbreakable.computeIfAbsent(true, key -> new ArrayList<>()).add(stack.getMaxDamage() > 0 ? 0f : 1f);
                armor.computeIfAbsent(piece.getType(), key -> new ArrayList<>()).add(defense);
                put(values, AllTraits.ARMOR_TOUGHNESS, worn ? attribute(stack, Attributes.ARMOR_TOUGHNESS) : piece.getToughness());
                put(values, AllTraits.KNOCKBACK_RESISTANCE, worn ? attribute(stack, Attributes.KNOCKBACK_RESISTANCE) : piece.getMaterial().value().knockbackResistance());
                continue;
            }
            var tier = ((TieredItem) item).getTier();
            unbreakable.computeIfAbsent(false, key -> new ArrayList<>()).add(stack.getMaxDamage() > 0 ? 0f : 1f);
            put(values, AllTraits.DURABILITY, stack.getMaxDamage() > 0 ? stack.getMaxDamage() : UNBREAKABLE);
            if (tier.getSpeed() > 0) put(values, AllTraits.MINING_SPEED, tier.getSpeed());
            put(values, AllTraits.ENCHANTABILITY, tier.getEnchantmentValue());
            put(values, AllTraits.MINING_TIER, level(tier.getIncorrectBlocksForDrops().location()));
            bonus.add(tier.getAttackDamageBonus() + 3);
            var damage = attribute(stack, Attributes.ATTACK_DAMAGE);
            var base = item instanceof SwordItem ? 2.4f : item instanceof PickaxeItem ? 2.8f : item instanceof AxeItem ? 3 : 0;
            if (base == 0 || damage <= 0) continue;
            if (item instanceof SwordItem) put(values, AllTraits.ATTACK_DAMAGE, damage);
            swing.computeIfAbsent(base, key -> new ArrayList<>()).add(-attribute(stack, Attributes.ATTACK_SPEED) - base);
        } catch (Exception e) {
            SlagEmbers.LOGGER.debug("Couldn't read the stats of {}", item, e);
        }

        var stats = new LinkedHashMap<TraitType, Float>();
        values.forEach((trait, list) -> stats.put(trait, trait == AllTraits.ARMOR_TOUGHNESS || trait == AllTraits.KNOCKBACK_RESISTANCE ? average(list) : median(list)));
        stats.put(AllTraits.UNBREAKABLE, unbreakable.values().stream().anyMatch(list -> median(list) > 0) ? 1f : 0f);
        if (!bonus.isEmpty()) stats.putIfAbsent(AllTraits.ATTACK_DAMAGE, median(bonus));
        var speed = average(swing.values().stream().map(GearStats::median).toList());
        if (!swing.isEmpty()) stats.put(AllTraits.ATTACK_SPEED, Math.abs(speed) < .15f ? 0 : speed);
        if (armor.size() == SLOTS.size()) stats.put(AllTraits.ARMOR, armor(SLOTS.stream().map(slot -> median(armor.get(slot))).toList()));
        else if (armor.containsKey(ArmorItem.Type.CHESTPLATE)) stats.put(AllTraits.ARMOR, median(armor.get(ArmorItem.Type.CHESTPLATE)));
        return stats;
    }

    private static float armor(List<Float> pieces) {
        var best = 0f;
        var least = Float.MAX_VALUE;
        for (var value = .5f; value <= 50; value += .5f) {
            var error = 0f;
            var difference = 0f;
            for (var i = 0; i < SHARES.length; i++) {
                var gap = Math.round(value * SHARES[i]) - pieces.get(i);
                error += Math.abs(gap);
                difference += gap;
            }
            error += Math.abs(difference);
            if (error >= least) continue;
            least = error;
            best = value;
        }
        return best;
    }

    private static int level(ResourceLocation tag) {
        var level = LEVEL.matcher(tag.toString());
        if (level.matches()) return MaterialGenerator.tier(level.group(1));
        var found = 6;
        for (var info : ModList.get().getModFiles()) {
            var file = info.getFile().findResource("data", tag.getNamespace(), "tags", "block", tag.getPath() + ".json");
            if (!Files.isRegularFile(file)) continue;
            try {
                var text = Files.readString(file);
                for (level = LEVEL.matcher(text); level.find();) found = Math.min(found, MaterialGenerator.tier(level.group(1)));
                if (text.contains("neoforge:needs_netherite_tool")) found = Math.min(found, 5);
            } catch (IOException e) {
                SlagEmbers.LOGGER.debug("Couldn't read {}", file, e);
            }
        }
        return found;
    }

    private static float attribute(ItemStack stack, Holder<Attribute> attribute) {
        var total = 0d;
        for (var entry : modifiers(stack).modifiers()) if (entry.attribute().is(attribute)) total += entry.modifier().amount();
        return (float) total;
    }

    private static ItemAttributeModifiers modifiers(ItemStack stack) {
        try { return stack.getAttributeModifiers(); }
        catch (Exception e) { return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY); }
    }

    private static void put(Map<TraitType, List<Float>> values, TraitType trait, float value) {
        values.computeIfAbsent(trait, key -> new ArrayList<>()).add(value);
    }

    private static float median(List<Float> values) {
        var sorted = values.stream().sorted().toList();
        return sorted.get((sorted.size() - 1) / 2);
    }

    private static float average(Collection<Float> values) {
        return (float) values.stream().mapToDouble(Float::doubleValue).average().orElse(0);
    }
}
