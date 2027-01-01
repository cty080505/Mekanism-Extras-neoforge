package com.jerry.mekextras.client.recipe_viewer.jei;

import com.jerry.genextras.common.GenExtraLang;
import com.jerry.genextras.common.registries.GenExtraFluids;
import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.api.ExtraFluidConversions;
import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.mekextras.client.recipe_viewer.ExtrasRVRecipeType;
import com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe;
import com.jerry.mekmm.client.recipe_viewer.MoreMachineRecipeViewerRecipeType;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.client.recipe_viewer.jei.RecipeRegistryHelper;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
@NothingNullByDefault
public class ExtrasJEI implements IModPlugin {
   public ResourceLocation getPluginUid() {
      return ResourceLocation.fromNamespaceAndPath("mekanism_extras", "jei_plugin");
   }

    public void registerRecipes(IRecipeRegistration registration) {
        if (MekanismJEI.shouldLoad()) {
           if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
              //The naquadah reactor's blocks only exist when Mekanism Generators is loaded.
              RecipeRegistryHelper.register(registration, ExtrasRVRecipeType.NAQUADAH_REACTOR,
                    NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes());
         //Every registered coolant gets an explanation of what it produces and how fast it is used up.
         for (ExtraReactorSettings.CoolantSpec spec : ExtraReactorSettings.currentSettings().coolants().values()) {
            Fluid coolant = BuiltInRegistries.FLUID.get(ResourceLocation.parse(spec.coolant()));
            if (coolant == null || coolant == Fluids.EMPTY) {
               continue;
            }
            registration.addIngredientInfo(
               new FluidStack(coolant, 1000),
               NeoForgeTypes.FLUID_STACK,
               NaquadahReactorRecipeViewerRecipe.describeCoolant(spec).toArray(new Component[0])
            );
         }
           }
          //Every active ionic membrane conversion gets an explanation on its output fluid.
          //The list comes from the conversion table itself, so a conversion the script disabled
          //no longer shows a hint saying that it can still be made.
          for (ExtraFluidConversions.Rule rule : ExtraFluidConversions.activeRules()) {
             Fluid output = BuiltInRegistries.FLUID.getHolder(rule.output()).map(Holder::value).orElse(null);
             if (output == null || output == Fluids.EMPTY) {
                continue;
             }
             registration.addIngredientInfo(
                new FluidStack(output, 1000),
                NeoForgeTypes.FLUID_STACK,
                NaquadahReactorRecipeViewerRecipe.describeConversion(rule).toArray(new Component[0])
             );
          }
         if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
            registration.addIngredientInfo(
               GenExtraFluids.POLONIUM_CONTAINING_SOLUTION.asStack(1000),
               NeoForgeTypes.FLUID_STACK,
               new Component[]{GenExtraLang.RECIPE_VIEWER_INFO_POLONIUM_CONTAINING_SOLUTION.translate()}
            );
         }
      }
   }

    public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        if (MekanismJEI.shouldLoad()) {
           if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
              //Mekanism's own helper is used here on purpose: the extras helper only registers the factory tiers,
              //which the naquadah reactor's blocks are not part of.
              mekanism.client.recipe_viewer.jei.CatalystRegistryHelper.register(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR);
           }
          ExtraCatalystRegistryHelper.register(
            registry,
            RecipeViewerRecipeType.ENRICHING,
            RecipeViewerRecipeType.CRUSHING,
            RecipeViewerRecipeType.COMBINING,
            RecipeViewerRecipeType.PURIFYING,
            RecipeViewerRecipeType.COMPRESSING,
            RecipeViewerRecipeType.INJECTING,
            RecipeViewerRecipeType.SAWING,
            RecipeViewerRecipeType.METALLURGIC_INFUSING,
            RecipeViewerRecipeType.SMELTING,
            RecipeViewerRecipeType.CHEMICAL_CONVERSION
         );
         ExtraCatalystRegistryHelper.register(registry, RecipeTypes.SMELTING, RecipeViewerRecipeType.VANILLA_SMELTING.workstations());
         if (MekanismExtras.hooks.mekmm.isLoaded()) {
            ExtraMMCatalystRegistryHelper.register(
               registry,
               MoreMachineRecipeViewerRecipeType.RECYCLER,
               MoreMachineRecipeViewerRecipeType.PLANTING_STATION,
               MoreMachineRecipeViewerRecipeType.REPLICATOR,
               MoreMachineRecipeViewerRecipeType.FLUID_REPLICATOR,
               MoreMachineRecipeViewerRecipeType.CHEMICAL_REPLICATOR,
               MoreMachineRecipeViewerRecipeType.STAMPING,
               MoreMachineRecipeViewerRecipeType.LATHE,
               MoreMachineRecipeViewerRecipeType.ROLLING_MILL,
               MoreMachineRecipeViewerRecipeType.PRESSING
            );
            ExtraAFCatalystRegistryHelper.register(
               registry,
               RecipeViewerRecipeType.OXIDIZING,
               RecipeViewerRecipeType.DISSOLUTION,
               RecipeViewerRecipeType.WASHING,
               RecipeViewerRecipeType.CRYSTALLIZING,
               RecipeViewerRecipeType.REACTION,
               RecipeViewerRecipeType.CENTRIFUGING,
               RecipeViewerRecipeType.NUTRITIONAL_LIQUIFICATION,
               RecipeViewerRecipeType.PIGMENT_EXTRACTING,
               RecipeViewerRecipeType.PAINTING
            );
       }
    }
   }

    public void registerCategories(IRecipeCategoryRegistration registry) {
        if (MekanismJEI.shouldLoad() && MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
           registry.addRecipeCategories(new NaquadahReactorRecipeCategory(registry.getJeiHelpers().getGuiHelper(),
                 ExtrasRVRecipeType.NAQUADAH_REACTOR));
        }
    }
}
