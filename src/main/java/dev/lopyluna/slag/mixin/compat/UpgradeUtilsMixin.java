package dev.lopyluna.slag.mixin.compat;

import dev.lopyluna.slag.content.traits.Traits;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.util.UpgradeUtils", remap = false)
public class UpgradeUtilsMixin {
    @Inject(method = "getRelevantEquipmentSlot", at = @At("HEAD"), cancellable = true, require = 0)
    private static void modularSlot(ItemStack stack, CallbackInfoReturnable<String> cir) {
        var slot = Traits.of(stack).equipmentSlot;
        if (slot != null) cir.setReturnValue(slot.getName());
    }
}
