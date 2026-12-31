package dev.lopyluna.slag.mixin;

import com.google.gson.JsonElement;
import dev.lopyluna.slag.content.blocks.crucible.AlloyGenerator;
import dev.lopyluna.slag.content.blocks.melter.Recycling;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(RecipeManager.class)
public class RecipeManagerMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V", at = @At("TAIL"))
    private void slag$prepareMelting(Map<ResourceLocation, JsonElement> object, ResourceManager manager, ProfilerFiller profiler, CallbackInfo ci) {
        Recycling.prepare(manager);
        AlloyGenerator.prepare(object);
    }
}
