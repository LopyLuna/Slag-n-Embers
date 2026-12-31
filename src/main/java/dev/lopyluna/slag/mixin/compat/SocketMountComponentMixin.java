package dev.lopyluna.slag.mixin.compat;

import dev.lopyluna.slag.content.items.modular.ModularItem;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.jewelry.gems.SocketMountComponent", remap = false)
public class SocketMountComponentMixin {
    @Shadow @Final private HolderSet<Item> targets;

    @Inject(method = "fits", at = @At("HEAD"), cancellable = true, require = 0)
    private void fitsModular(ItemStack target, CallbackInfoReturnable<Boolean> cir) {
        if (target.getItem() instanceof ModularItem && target.is(targets)) cir.setReturnValue(true);
    }
}
