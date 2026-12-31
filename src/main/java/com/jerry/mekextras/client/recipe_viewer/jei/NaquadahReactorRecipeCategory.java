package com.jerry.mekextras.client.recipe_viewer.jei;

import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.mekextras.client.recipe_viewer.ExtrasRVRecipeType;
import com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.gauge.GuiGauge;
import mekanism.client.recipe_viewer.jei.BaseRecipeCategory;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.common.util.text.EnergyDisplay;
import mekanism.common.util.text.TextUtils;
import mezz.jei.api.helpers.ICodecHelper;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class NaquadahReactorRecipeCategory extends BaseRecipeCategory<NaquadahReactorRecipeViewerRecipe> {

    private static final Codec<NaquadahReactorRecipeViewerRecipe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(NaquadahReactorRecipeViewerRecipe::id),
            FluidStackIngredient.CODEC.fieldOf("coolant").forGetter(NaquadahReactorRecipeViewerRecipe::coolant),
            ChemicalStackIngredient.CODEC.fieldOf("fuel").forGetter(NaquadahReactorRecipeViewerRecipe::fuel),
            ChemicalStack.CODEC.fieldOf("output").forGetter(NaquadahReactorRecipeViewerRecipe::output)
    ).apply(instance, NaquadahReactorRecipeViewerRecipe::new));

    private final GuiGauge<?> coolantTank;
    private final GuiGauge<?> fuelTank;
    private final GuiGauge<?> outputTank;

    public NaquadahReactorRecipeCategory(IGuiHelper helper, IRecipeViewerRecipeType<NaquadahReactorRecipeViewerRecipe> recipeType) {
        super(helper, recipeType);
        addElement(new GuiInnerScreen(this, 45, 17, 105, 56, () -> List.of(
                mekanism.common.MekanismLang.STATUS.translate(mekanism.api.text.EnumColor.BRIGHT_GREEN, mekanism.common.util.text.BooleanStateDisplay.ActiveDisabled.of(true)),
                mekanism.generators.common.GeneratorsLang.GAS_BURN_RATE.translate(0),
                mekanism.generators.common.GeneratorsLang.FISSION_HEATING_RATE.translate(0),
                mekanism.common.MekanismLang.TEMPERATURE.translate(mekanism.api.text.EnumColor.BRIGHT_GREEN, "0 K"),
                mekanism.generators.common.GeneratorsLang.REACTOR_PASSIVE_RATE.translate(EnergyDisplay.of(0))
        )).spacing(1));
        coolantTank = addElement(GuiFluidGauge.getDummy(GaugeType.STANDARD, this, 6, 13));
        fuelTank = addElement(GuiChemicalGauge.getDummy(GaugeType.STANDARD, this, 25, 13));
        outputTank = addElement(GuiChemicalGauge.getDummy(GaugeType.STANDARD, this, 152, 13));
    }

    @Override
    public void setRecipe(@NotNull IRecipeLayoutBuilder builder, NaquadahReactorRecipeViewerRecipe recipe, @NotNull IFocusGroup focusGroup) {
        initFluid(builder, RecipeIngredientRole.INPUT, coolantTank, recipe.coolant().getRepresentations());
        initChemical(builder, RecipeIngredientRole.INPUT, fuelTank, recipe.fuel().getRepresentations());
        initChemical(builder, RecipeIngredientRole.OUTPUT, outputTank, List.of(recipe.output()));
    }

    @Nullable
    @Override
    public ResourceLocation getRegistryName(@NotNull NaquadahReactorRecipeViewerRecipe recipe) {
        return recipe.id();
    }

    @NotNull
    @Override
    public Codec<NaquadahReactorRecipeViewerRecipe> getCodec(@NotNull ICodecHelper codecHelper, @NotNull IRecipeManager recipeManager) {
        return CODEC;
    }
}
