package dev.lopyluna.slag.content.jei.category;

import com.mojang.serialization.Codec;
import dev.lopyluna.slag.content.blocks.forge.DoubleSmeltingRecipe;
import dev.lopyluna.slag.content.jei.EmbersRecipesJEI;
import dev.lopyluna.slag.register.AllBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.ICodecHelper;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import javax.annotation.Nonnull;

public class DoubleSmeltingCategory extends AbstractRecipeCategory<RecipeHolder<DoubleSmeltingRecipe>> {
    public DoubleSmeltingCategory(IGuiHelper guiHelper) {
        super(EmbersRecipesJEI.DOUBLE_SMELTING.get(), Component.translatableWithFallback("gui.slag.category.double_smelting", "Double Smelting"), guiHelper.createDrawableItemLike(AllBlocks.FORGE), 82, 54);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<DoubleSmeltingRecipe> holder, @Nonnull IFocusGroup group) {
        var recipe = holder.value();

        builder.addInputSlot(1, 1)
                .setStandardSlotBackground()
                .addIngredients(recipe.getInputA());

        builder.addInputSlot(20, 1)
                .setStandardSlotBackground()
                .addIngredients(recipe.getInputB());

        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 1, 37).setStandardSlotBackground();

        builder.addOutputSlot(61, 19)
                .setOutputSlotBackground()
                .addItemStack(recipe.getResultItem(RegistryAccess.EMPTY));
    }

    @Override
    public void createRecipeExtras(@Nonnull IRecipeExtrasBuilder builder, RecipeHolder<DoubleSmeltingRecipe> holder, @Nonnull IFocusGroup group) {
        var recipe = holder.value();
        int cookTime = recipe.getCookingTime();
        if (cookTime <= 0) cookTime = 200;

        builder.addAnimatedRecipeArrow(cookTime).setPosition(26, 17);
        builder.addAnimatedRecipeFlame(300).setPosition(1, 20);
    }

    @Override
    public void draw(RecipeHolder<DoubleSmeltingRecipe> holder, @Nonnull IRecipeSlotsView view, @Nonnull GuiGraphics g, double mouseX, double mouseY) {
        var recipe = holder.value();
        var experience = recipe.getExperience();
        var cookTime = recipe.getCookingTime();
        if (cookTime <= 0) cookTime = 200;
        if (experience > 0) drawRight(g, Component.translatable("gui.jei.category.smelting.experience", experience), 0);
        drawRight(g, Component.translatable("gui.jei.category.smelting.time.seconds", cookTime / 20), getHeight() - 9);
    }

    private void drawRight(GuiGraphics g, Component text, int y) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, text, getWidth() - font.width(text), y, 0xFF808080, false);
    }

    @Override
    public boolean isHandled(RecipeHolder<DoubleSmeltingRecipe> holder) {
        var recipe = holder.value();
        if (recipe.isSpecial()) return false;
        if (recipe.getInputA().hasNoItems()) return false;
        return !recipe.getInputB().hasNoItems();
    }
    @Override
    public ResourceLocation getRegistryName(RecipeHolder<DoubleSmeltingRecipe> recipe) {
        return recipe.id();
    }
    @Override
    public @Nonnull Codec<RecipeHolder<DoubleSmeltingRecipe>> getCodec(ICodecHelper helper, @Nonnull IRecipeManager manager) {
        return helper.getRecipeHolderCodec();
    }
}
