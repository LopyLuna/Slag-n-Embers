package dev.lopyluna.slag.mixin.compat;

import dev.lopyluna.slag.content.traits.Traits;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.jewelry.gems.GemSockets", remap = false)
public class GemSocketsMixin {
    @Inject(method = "appliesTo", at = @At("HEAD"), cancellable = true, require = 0)
    private static void modularSlot(ItemStack stack, EquipmentSlot slot, CallbackInfoReturnable<Boolean> cir) {
        var worn = Traits.of(stack).equipmentSlot;
        if (worn != null) cir.setReturnValue(worn == slot);
    }
}
