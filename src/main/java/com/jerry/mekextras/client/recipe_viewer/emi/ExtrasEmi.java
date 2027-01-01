package com.jerry.mekextras.client.recipe_viewer.emi;

import com.jerry.genextras.common.GenExtraLang;
import com.jerry.genextras.common.registries.GenExtraFluids;
import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.mekextras.client.recipe_viewer.ExtrasRVRecipeType;
import com.jerry.mekextras.client.recipe_viewer.emi.recipe.NaquadahReactorEmiRecipe;
import com.jerry.mekextras.common.ExtraLang;
import com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe;
import com.jerry.mekextras.common.integration.mekaf.registries.ExtraAdvancedFactoryBlocks;
import com.jerry.mekextras.common.integration.mekmm.registries.ExtraMoreMachineBlocks;
import com.jerry.mekextras.common.registries.ExtraBlocks;
import com.jerry.mekextras.common.registries.ExtraFluids;
import com.jerry.mekextras.common.registries.ExtraItems;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiStack;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import mekanism.client.recipe_viewer.emi.MekanismEmi;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

@EmiEntrypoint
public class ExtrasEmi implements EmiPlugin {
   public void register(EmiRegistry registry) {
      this.addCategories(registry);
      MekanismEmi.registerItemSubtypes(registry, ExtraItems.EXTRA_ITEMS.getEntries());
      MekanismEmi.registerItemSubtypes(registry, ExtraBlocks.EXTRA_BLOCKS.getSecondaryEntries());
      if (MekanismExtras.hooks.mekmm.isLoaded()) {
         MekanismEmi.registerItemSubtypes(registry, ExtraMoreMachineBlocks.MM_BLOCKS.getSecondaryEntries());
         MekanismEmi.registerItemSubtypes(registry, ExtraAdvancedFactoryBlocks.AF_BLOCKS.getSecondaryEntries());
      }
   }

   private void addCategories(EmiRegistry registry) {
      if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
         //The naquadah reactor's blocks only exist when Mekanism Generators is loaded.
         //The map overload is used on purpose: the list overload requires the recipe to implement INamedRVRecipe,
         //which lives in a client only package and would keep this class from being loaded on the server.
         Map<ResourceLocation, NaquadahReactorRecipeViewerRecipe> reactorRecipes = new LinkedHashMap<>();
         for (NaquadahReactorRecipeViewerRecipe recipe : NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes()) {
            reactorRecipes.put(recipe.id(), recipe);
         }
         MekanismEmi.addCategoryAndRecipes(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR,
            NaquadahReactorEmiRecipe::new, reactorRecipes);
         //Every registered coolant gets an explanation of what it produces and how fast it is used up.
         for (ExtraReactorSettings.CoolantSpec spec : ExtraReactorSettings.currentSettings().coolants().values()) {
            Fluid coolant = BuiltInRegistries.FLUID.get(ResourceLocation.parse(spec.coolant()));
            if (coolant == null || coolant == Fluids.EMPTY) {
               continue;
            }
            registry.addRecipe(
               new EmiInfoRecipe(
                  List.of(EmiStack.of(coolant)),
                  NaquadahReactorRecipeViewerRecipe.describeCoolant(spec),
                  MekanismExtras.rl("info/coolant/" + spec.coolant().replace(':', '_'))
               )
            );
         }
      }
      registry.addRecipe(
         new EmiInfoRecipe(
            List.of(EmiStack.of((Fluid)ExtraFluids.RICH_NAQUADAH_FUEL.value())),
            List.of(ExtraLang.RECIPE_VIEWER_INFO_RICH_NAQUADAH_FUEL.translate()),
            MekanismExtras.rl("info/rich_naquadah_fuel")
         )
      );
      registry.addRecipe(
         new EmiInfoRecipe(
            List.of(EmiStack.of((Fluid)ExtraFluids.RICH_URANIUM_FUEL.value())),
            List.of(ExtraLang.RECIPE_VIEWER_INFO_RICH_URANIUM_FUEL.translate()),
            MekanismExtras.rl("info/rich_uranium_fuel")
         )
      );
      if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
         registry.addRecipe(
            new EmiInfoRecipe(
               List.of(EmiStack.of((Fluid)GenExtraFluids.POLONIUM_CONTAINING_SOLUTION.value())),
               List.of(GenExtraLang.RECIPE_VIEWER_INFO_POLONIUM_CONTAINING_SOLUTION.translate()),
               MekanismExtras.rl("info/polonium_containing_solution")
            )
         );
      }

   }
}
