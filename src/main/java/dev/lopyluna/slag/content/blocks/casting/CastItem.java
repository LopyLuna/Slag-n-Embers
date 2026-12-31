package dev.lopyluna.slag.content.blocks.casting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import javax.annotation.Nonnull;

public record CastItem(Ingredient input, Mode mode, ItemStack replacement, int damage, boolean imprint, boolean fireproof, boolean popCast, boolean popResult) {
    public static final Codec<CastItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(CastItem::input),
            Mode.CODEC.optionalFieldOf("mode", Mode.CONSUME).forGetter(CastItem::mode),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("replacement", ItemStack.EMPTY).forGetter(CastItem::replacement),
            Codec.INT.optionalFieldOf("damage", 0).forGetter(CastItem::damage),
            Codec.BOOL.optionalFieldOf("imprint", false).forGetter(CastItem::imprint),
            Codec.BOOL.optionalFieldOf("keep_fireproof", false).forGetter(CastItem::fireproof),
            Codec.BOOL.optionalFieldOf("pop_cast", false).forGetter(CastItem::popCast),
            Codec.BOOL.optionalFieldOf("pop_result", false).forGetter(CastItem::popResult)
    ).apply(instance, CastItem::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CastItem> STREAM_CODEC = StreamCodec.of((buf, item) -> {
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, item.input);
        Mode.STREAM_CODEC.encode(buf, item.mode);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, item.replacement);
        buf.writeVarInt(item.damage);
        buf.writeBoolean(item.imprint);
        buf.writeBoolean(item.fireproof);
        buf.writeBoolean(item.popCast);
        buf.writeBoolean(item.popResult);
    }, buf -> new CastItem(Ingredient.CONTENTS_STREAM_CODEC.decode(buf), Mode.STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
            buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));

    public static CastItem of(Ingredient input, Mode mode) {
        return new CastItem(input, mode, ItemStack.EMPTY, 0, false, false, false, false);
    }

    public static CastItem imprint(Ingredient input) {
        return new CastItem(input, Mode.CONSUME, ItemStack.EMPTY, 0, true, true, false, false);
    }

    public Component describe() {
        return switch (mode) {
            case CONSUME -> fireproof
                    ? Component.translatableWithFallback("gui.slag.cast_item.consume_fireproof", "Consumed unless fire resistant")
                    : Component.translatableWithFallback("gui.slag.cast_item.consume", "Consumed when cast");
            case KEEP -> damage > 0
                    ? Component.translatableWithFallback("gui.slag.cast_item.keep_damage", "Reusable, loses %s durability", damage)
                    : Component.translatableWithFallback("gui.slag.cast_item.keep", "Reusable");
            case REPLACE -> Component.translatableWithFallback("gui.slag.cast_item.replace", "Turns into %s", replacement.getHoverName());
        };
    }

    public boolean matches(ItemStack stack) {
        return !stack.isEmpty() && input.test(stack);
    }

    public ItemStack leftover(ItemStack stack) {
        if (fireproof && stack.has(DataComponents.FIRE_RESISTANT)) return stack.copyWithCount(1);
        return switch (mode) {
            case CONSUME -> ItemStack.EMPTY;
            case REPLACE -> replacement.copy();
            case KEEP -> {
                var kept = stack.copyWithCount(1);
                if (damage <= 0 || !kept.isDamageableItem()) yield kept;
                var damaged = kept.getDamageValue() + damage;
                if (damaged >= kept.getMaxDamage()) yield ItemStack.EMPTY;
                kept.setDamageValue(damaged);
                yield kept;
            }
        };
    }

    public enum Mode implements StringRepresentable {
        CONSUME("consume"), KEEP("keep"), REPLACE("replace");

        public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);
        public static final StreamCodec<RegistryFriendlyByteBuf, Mode> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[i], Mode::ordinal).cast();

        private final String name;

        Mode(String name) {
            this.name = name;
        }

        @Override
        public @Nonnull String getSerializedName() {
            return name;
        }
    }
}
