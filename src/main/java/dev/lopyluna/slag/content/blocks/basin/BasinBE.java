package dev.lopyluna.slag.content.blocks.basin;

import dev.lopyluna.slag.content.blocks.casting.CastingBE;
import dev.lopyluna.slag.content.blocks.casting.CastingInventory;
import dev.lopyluna.slag.content.utils.FluidInput;
import dev.lopyluna.slag.register.AllRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;
import java.util.*;

public class BasinBE extends CastingBE {
    public static final float COOLING_RATE = 0.5f;

    private static final Handlers SERVER = new Handlers(), CLIENT = new Handlers();

    private static final class Handlers {
        private final Map<Fluid, BasinCastingRecipe> fluids = new IdentityHashMap<>();
        private final List<BasinCastingRecipe> items = new ArrayList<>();
        private @Nullable Collection<RecipeHolder<?>> source;
    }

    public BasinBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, 1000);
        coolingRate = COOLING_RATE;
        maxLight = 12;
    }

    @Override
    protected CastingInventory createInventory() {
        return new BasinInventory(this);
    }

    @Override
    protected @Nullable Handler findHandler(Fluid fluid) {
        if (level == null) return null;
        var cache = handlers(level);
        var placed = itemInventory.getItem(CAST);
        var full = !itemInventory.getItem(RESULT).isEmpty();
        if (!placed.isEmpty()) {
            for (var recipe : cache.items) {
                var castItem = recipe.getCastItem();
                if (castItem == null || (full && !castItem.popResult()) || !FluidInput.test(recipe.getInput(), fluid) || !castItem.matches(placed)) continue;
                return handler(recipe.getInput().amount(), recipe.getDuration(), recipe.getSpeed(), recipe.getResult(), castItem);
            }
            return null;
        }
        if (full) return null;
        var recipe = cache.fluids.get(fluid);
        if (recipe == null || recipe.getOutput().isEmpty()) return null;
        return handler(recipe.getInput().amount(), recipe.getDuration(), recipe.getSpeed(), recipe.getResult(), null);
    }

    @Override
    public boolean isCastItem(ItemStack stack) {
        if (level == null || stack.isEmpty()) return false;
        for (var recipe : handlers(level).items) {
            var castItem = recipe.getCastItem();
            if (castItem != null && castItem.matches(stack)) return true;
        }
        return false;
    }

    private static Handlers handlers(Level level) {
        var cache = level.isClientSide ? CLIENT : SERVER;
        var manager = level.getRecipeManager();
        if (manager.getRecipes() == cache.source) return cache;
        cache.source = manager.getRecipes();
        cache.fluids.clear();
        cache.items.clear();
        for (var holder : manager.getAllRecipesFor(AllRecipes.BASIN_CASTING.get())) {
            var recipe = holder.value();
            if (recipe.getCastItem() != null) cache.items.add(recipe);
            else for (var fluid : recipe.getInput().getFluids()) {
                var known = cache.fluids.get(fluid.getFluid());
                if (FluidInput.narrower(recipe.getInput(), known == null ? null : known.getInput())) cache.fluids.put(fluid.getFluid(), recipe);
            }
        }
        return cache;
    }
}
