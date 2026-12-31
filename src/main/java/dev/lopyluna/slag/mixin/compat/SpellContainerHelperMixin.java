package dev.lopyluna.slag.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import dev.lopyluna.slag.content.items.modular.ModularItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "net.spell_engine.api.spell.container.SpellContainerHelper", remap = false)
public class SpellContainerHelperMixin {
    @ModifyArg(method = "containerFromItemStack", at = @At(value = "INVOKE", target = "Lnet/spell_engine/internals/container/SpellAssignments;containerForItem(Lnet/minecraft/resources/ResourceLocation;)Lnet/spell_engine/api/spell/container/SpellContainer;"), require = 0)
    private static ResourceLocation modularId(ResourceLocation id, @Local(argsOnly = true) ItemStack stack) {
        if (!(stack.getItem() instanceof ModularItem item)) return id;
        var type = item.getModularType(stack);
        return type == null ? id : type.id;
    }
}
