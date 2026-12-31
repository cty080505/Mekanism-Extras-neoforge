package com.jerry.mekextras.client.recipe_viewer;

import com.jerry.genextras.common.GenExtraLang;
import com.jerry.genextras.common.registries.GenExtraBlocks;
import com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe;
import mekanism.client.recipe_viewer.type.FakeRVRecipeType;
import net.minecraft.resources.ResourceLocation;

public class ExtrasRVRecipeType {

    public static final FakeRVRecipeType<NaquadahReactorRecipeViewerRecipe> NAQUADAH_REACTOR =
            new FakeRVRecipeType<>(
                    ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah_reactor"),
                    GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,
                    GenExtraLang.NAQUADAH_REACTOR,
                    NaquadahReactorRecipeViewerRecipe.class,
                    -6, -13, 182, 60,
                    //The controller is already listed below, so it must not be added a second time as the icon.
                    false,
                    GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,
                    GenExtraBlocks.NAQUADAH_REACTOR_CASING,
                    GenExtraBlocks.NAQUADAH_REACTOR_PORT,
                    GenExtraBlocks.NAQUADAH_REACTOR_LOGIC_ADAPTER);

    private ExtrasRVRecipeType() {
    }
}
