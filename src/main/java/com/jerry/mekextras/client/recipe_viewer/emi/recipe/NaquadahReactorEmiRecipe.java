package com.jerry.mekextras.client.recipe_viewer.emi.recipe;

import dev.emi.emi.api.widget.WidgetHolder;
import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.recipe_viewer.emi.recipe.MekanismEmiRecipe;
import mekanism.client.recipe_viewer.emi.MekanismEmiRecipeCategory;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public class NaquadahReactorEmiRecipe extends MekanismEmiRecipe<NaquadahReactorRecipeViewerRecipe> {

    public NaquadahReactorEmiRecipe(MekanismEmiRecipeCategory category, ResourceLocation id, NaquadahReactorRecipeViewerRecipe recipe) {
        super(category, id, recipe);
        addInputDefinition(recipe.coolant());
        addInputDefinition(recipe.fuel());
        addChemicalOutputDefinition(List.of(recipe.output()));
        settings = ExtraReactorSettings.currentSettings();
    }

    private final ExtraReactorSettings.Settings settings;

    @Override
    public void addWidgets(WidgetHolder widgetHolder) {
        addElement(widgetHolder, new GuiInnerScreen(this, 45, 17, 105, 56, () -> NaquadahReactorRecipeViewerRecipe.describeSettings(settings)).spacing(1));
        initTank(widgetHolder, GuiFluidGauge.getDummy(GaugeType.STANDARD, this, 6, 13), input(0));
        initTank(widgetHolder, GuiChemicalGauge.getDummy(GaugeType.STANDARD, this, 25, 13), input(1));
        initTank(widgetHolder, GuiChemicalGauge.getDummy(GaugeType.STANDARD, this, 152, 13), output(0)).recipeContext(this);
    }
}
