package com.jerry.mekextras.common.recipe_viewer.recipe;

import com.jerry.mekextras.api.ExtraReactorSettings;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 硅岩反应堆在配方查看器里的配方。
 * <p>
 * 反应堆没有真正的 recipe type —— 它吃什么、产出什么完全由脚本决定，所以这里的配方是
 * 在运行时按当前设置算出来的。
 * <p>
 * 这个类刻意放在 common 包里而不是 client 包，这样服务端也能加载它（配方查看器只用到它，
 * 但让生成逻辑能在服务端被测试覆盖）。
 *
 * @param id     配方的合成 id
 * @param coolant 冷却液
 * @param fuel   燃料
 * @param output 产出
 */
public record NaquadahReactorRecipeViewerRecipe(
        ResourceLocation id,
        FluidStackIngredient coolant,
        ChemicalStackIngredient fuel,
        ChemicalStack output) {

    /**
     * 内置燃料：硅铀燃料。
     */
    private static final String BUILT_IN_FUEL = "mekanism_extras:naquadah_uranium_fuel";

    /**
     * 按当前设置生成反应堆的配方列表。
     * <p>
     * 每种可用的燃料各出一条配方。已经被禁用的燃料不会出现。
     */
    public static List<NaquadahReactorRecipeViewerRecipe> getNaquadahReactorRecipes() {
        List<NaquadahReactorRecipeViewerRecipe> recipes = new ArrayList<>();
        ExtraReactorSettings.Settings settings = ExtraReactorSettings.currentSettings();

        Fluid coolantFluid = fluid(settings.coolantFluid());
        Chemical outputChemical = chemical(settings.coolantOutput());
        if (coolantFluid == null || outputChemical == null) {
            //The coolant or the output does not exist, so there is nothing sensible to show.
            return recipes;
        }
        FluidStackIngredient coolant = IngredientCreatorAccess.fluid().from(coolantFluid, 1);
        ChemicalStack output = new ChemicalStack(outputChemical.getAsHolder(), 1);

        for (String fuelId : availableFuels()) {
            Chemical fuelChemical = chemical(fuelId);
            if (fuelChemical == null) {
                continue;
            }
            ChemicalStackIngredient fuel = IngredientCreatorAccess.chemicalStack().fromHolder(fuelChemical.getAsHolder(), 1);
            recipes.add(new NaquadahReactorRecipeViewerRecipe(
                    syntheticId(fuelId),
                    coolant, fuel, output));
        }
        return recipes;
    }

    /**
     * 生成配方的合成 id。
     * <p>
     * 合成 id 只需要全局唯一，不需要对应真实的数据包文件。这里照 Mekanism 自己的
     * {@code RecipeViewerUtils.synthetic} 的格式生成，但不复用那个类 —— 它在 client 包里，
     * 而这个类要能在服务端被加载。
     */
    private static ResourceLocation syntheticId(String fuelId) {
        return ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah/" + fuelId.replace(':', '_'));
    }

    /**
     * 当前所有可用的燃料 id —— 内置燃料加上脚本注册的燃料，去掉被禁用的。
     */
    private static Set<String> availableFuels() {
        Set<String> fuels = new LinkedHashSet<>();
        if (!ExtraReactorSettings.isFuelDisabled(BUILT_IN_FUEL)) {
            fuels.add(BUILT_IN_FUEL);
        }
        for (String registered : ExtraReactorSettings.fuels().keySet()) {
            if (!ExtraReactorSettings.isFuelDisabled(registered)) {
                fuels.add(registered);
            }
        }
        return fuels;
    }

    @Nullable
    private static Fluid fluid(String id) {
        if (id == null) {
            return null;
        }
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location == null ? null : BuiltInRegistries.FLUID.get(location);
    }

    @Nullable
    private static Chemical chemical(String id) {
        if (id == null) {
            return null;
        }
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return null;
        }
        return mekanism.api.MekanismAPI.CHEMICAL_REGISTRY.getHolder(location).map(Holder::value).orElse(null);
    }
}
