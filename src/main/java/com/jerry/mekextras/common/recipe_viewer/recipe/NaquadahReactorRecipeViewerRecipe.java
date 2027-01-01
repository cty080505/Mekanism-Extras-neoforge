package com.jerry.mekextras.common.recipe_viewer.recipe;

import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.genextras.common.GenExtraLang;
import mekanism.api.text.EnumColor;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import mekanism.common.util.text.BooleanStateDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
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
     * 每种可用燃料与每种已注册冷却剂的组合各出一条配方。已经被禁用的燃料不会出现。
     * <p>
     * 冷却剂或产出不存在时跳过那一条组合，而不是让整个列表空掉 —— 一个失效的冷却剂
     * 不应该让其它冷却剂也查不到。
     */
    public static List<NaquadahReactorRecipeViewerRecipe> getNaquadahReactorRecipes() {
        List<NaquadahReactorRecipeViewerRecipe> recipes = new ArrayList<>();
        ExtraReactorSettings.Settings settings = ExtraReactorSettings.currentSettings();

        for (String fuelId : availableFuels()) {
            Chemical fuelChemical = chemical(fuelId);
            if (fuelChemical == null) {
                continue;
            }
            ChemicalStackIngredient fuel = IngredientCreatorAccess.chemicalStack().fromHolder(fuelChemical.getAsHolder(), 1);
            for (ExtraReactorSettings.CoolantSpec spec : settings.coolants().values()) {
                Fluid coolantFluid = fluid(spec.coolant());
                Chemical outputChemical = chemical(spec.output());
                if (coolantFluid == null || outputChemical == null) {
                    //This coolant or its output does not exist, so there is nothing sensible to show for it.
                    continue;
                }
                FluidStackIngredient coolant = IngredientCreatorAccess.fluid().from(coolantFluid, 1);
                ChemicalStack output = new ChemicalStack(outputChemical.getAsHolder(), 1);
                recipes.add(new NaquadahReactorRecipeViewerRecipe(
                        syntheticId(fuelId, spec.coolant()),
                        coolant, fuel, output));
            }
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
    private static ResourceLocation syntheticId(String fuelId, String coolantId) {
        return ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah/" + fuelId.replace(':', '_') + "_" + coolantId.replace(':', '_'));
    }

    /**
     * 当前所有可用的燃料 id —— 内置燃料加上脚本注册的燃料，去掉被禁用的。
     */
    public static Set<String> availableFuels() {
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

    /**
     * 描述当前反应堆的设置，用于配方查看器的状态面板。
     * <p>
     * 面板上的数字必须是真实配置，不能是占位值 —— 否则玩家会把示意值当成实际值。
     * <p>
     * 这里用的是<b>调用时</b>的设置快照，而不是实时读取。配方查看器只在建立页面时注册一次配方，
     * 配方罐里的内容也是那时的快照，所以面板必须同源 —— 否则同一页面上会出现
     * 「面板写着新冷却液、罐子里却画着旧冷却液」的自相矛盾。
     * 改了脚本之后需要重进游戏才能看到新的页面。
     *
     * @param settings 要描述的设置快照
     */
    public static List<Component> describeSettings(ExtraReactorSettings.Settings settings) {
        List<Component> lines = new ArrayList<>();
        lines.add(GenExtraLang.NAQUADAH_REACTOR_COOLANT.translateColored(EnumColor.AQUA, fluidName(settings.coolants().values().stream().findFirst().map(ExtraReactorSettings.CoolantSpec::coolant).orElse(null))));
        lines.add(GenExtraLang.NAQUADAH_REACTOR_OUTPUT.translateColored(EnumColor.GRAY, chemicalName(settings.coolants().values().stream().findFirst().map(ExtraReactorSettings.CoolantSpec::output).orElse(null))));
        lines.add(GenExtraLang.NAQUADAH_REACTOR_AIR_COOLING.translateColored(EnumColor.DARK_GREEN, BooleanStateDisplay.OnOff.of(settings.airCoolingEnabled())));
        lines.add(GenExtraLang.NAQUADAH_REACTOR_FUEL_COUNT.translateColored(EnumColor.BRIGHT_GREEN, availableFuels().size()));
        return lines;
    }

    /**
     * 流体 id 对应的显示名。
     */
    private static Component fluidName(String id) {
        Fluid fluid = fluid(id);
        if (fluid == null) {
            return Component.literal(id == null ? "?" : id);
        }
        String descriptionId = fluid.getFluidType().getDescriptionId();
        if (descriptionId.startsWith("fluid_type.")) {
            //A fluid type without its own description id falls back to the raw key, so use the block style id instead.
            ResourceLocation location = BuiltInRegistries.FLUID.getKey(fluid);
            descriptionId = location == null ? descriptionId : "block." + location.getNamespace() + "." + location.getPath();
        }
        return Component.translatable(descriptionId);
    }

    /**
     * 化学品 id 对应的显示名。
     */
    private static Component chemicalName(String id) {
        Chemical chemical = chemical(id);
        return chemical == null ? Component.literal(id == null ? "?" : id) : Component.translatable(chemical.getTranslationKey());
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
