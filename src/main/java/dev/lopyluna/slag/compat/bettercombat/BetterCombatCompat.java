package dev.lopyluna.slag.compat.bettercombat;

import dev.lopyluna.slag.content.types.ModularType;
import net.bettercombat.api.component.BetterCombatDataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;

public class BetterCombatCompat {
    public static final boolean LOADED = ModList.get().isLoaded("bettercombat");

    public static void apply(ItemStack stack, @Nullable ModularType type) {
        if (LOADED && type != null && type.betterCombatPreset.isPresent()) stack.set(BetterCombatDataComponents.WEAPON_PRESET_ID, type.betterCombatPreset.get());
    }

    public static boolean missing(ItemStack stack) {
        return LOADED && !stack.has(BetterCombatDataComponents.WEAPON_PRESET_ID);
    }
}
