package com.jerry.mekextras.api;

import com.jerry.genextras.common.GeneratorExtraTags;
import com.jerry.mekextras.MekanismExtras;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 硅岩反应堆的可编程配置。
 * <p>
 * 覆盖三件事：
 * <ul>
 *     <li><b>燃料与发电量</b> —— 每种燃料化学品可以单独设定能量倍率，也可以全局设定倍率</li>
 *     <li><b>液冷模式</b> —— 冷却液消耗什么流体、产出什么化学品</li>
 *     <li><b>新增燃料</b> —— 允许注册新的化学品作为反应堆燃料</li>
 * </ul>
 * 全部通过脚本在运行时修改，改完执行 {@code /reload} 即可生效。
 * <p>
 * KubeJS 用法示例（放在 {@code kubejs/server_scripts/}）：
 * <pre>{@code
 * const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
 *
 * // 燃料发电量：全局倍率（1.0 = 原始行为）
 * R.setEnergyMultiplier(2.0)
 *
 * // 燃料发电量：按燃料单独设定（倍率相对于全局倍率）
 * R.setFuelEnergy('mekanism_extras:naquadah_uranium_fuel', 3.0)
 *
 * // 新增燃料：让某化学品也能在反应堆里燃烧
 * R.registerFuel('mekanism:uranium_oxide', 0.5)
 *
 * // 液冷模式：消耗什么、产出什么
 * R.setCoolant('minecraft:lava')
 * R.setCoolantOutput('mekanism_extras:polonium_containing_steam')
 *
 * console.info(R.describe())
 * }</pre>
 * 模组自带 {@code kubejs.classfilter.txt}，脚本无需额外配置即可访问本类。
 */
public final class ExtraReactorSettings {

    /**
     * 一种燃料的定义。
     *
     * @param chemicalId 化学品 id
     * @param energy     能量倍率，相对于全局倍率再乘一次
     */
    public record Fuel(String chemicalId, double energy) {
    }

    /**
     * 反应堆设置的快照。
     * <p>
     * 脚本在服务端改设置，而 JEI 页面和反应堆 GUI 在客户端渲染，两者不在同一个进程里。
     * 这个 record 就是服务端发给客户端的那份数据的形状。
     *
     * @param energyMultiplier   全局能量倍率
     * @param airCoolingEnabled 是否允许空冷
     * @param coolantFluid      冷却液流体 id
     * @param coolantOutput     冷却液产出化学品 id
     * @param fuelEnergy        逐燃料设定的能量倍率
     * @param registeredFuels   脚本注册的额外燃料
     * @param disabledFuels     被脚本禁用的燃料
     */
    public record Settings(double energyMultiplier, boolean airCoolingEnabled, String coolantFluid, String coolantOutput,
                           Map<String, Double> fuelEnergy, Map<String, Double> registeredFuels, Set<String> disabledFuels) {
    }

    /**
     * 脚本注册的燃料，键为化学品 id。
     */
    private static final Map<String, Double> CUSTOM_FUEL_ENERGY = new ConcurrentHashMap<>();

    /**
     * 脚本注册的额外燃料（可作为反应堆燃料的化学品），值为能量倍率。
     */
    private static final Map<String, Double> REGISTERED_FUELS = new ConcurrentHashMap<>();

    /**
     * 被脚本明确禁用的燃料。这些化学品既不会被反应堆的燃料罐接收，也无法被点燃。
     */
    private static final Set<String> DISABLED_FUELS = ConcurrentHashMap.newKeySet();

    /**
     * 冷却液流体 id，默认 {@code minecraft:water}。
     */
    private static volatile String coolantFluid = "minecraft:water";

    /**
     * 冷却液产出的化学品 id，默认 {@code mekanism_extras:polonium_containing_steam}。
     */
    private static volatile String coolantOutput = "mekanism_extras:polonium_containing_steam";

    /**
     * 全局能量倍率，默认 1.0。
     */
    private static volatile double energyMultiplier = 1.0D;

    /**
     * 是否允许空冷。关闭后反应堆不再向环境散热，也不再被动发电。
     */
    private static volatile boolean airCoolingEnabled = true;

    /**
     * 脚本是否显式设置过空冷开关。显式设置过的脚本值优先于配置默认值。
     */
    private static volatile boolean airCoolingOverridden = false;

    /**
     * 配置项 {@code allowAirCooling} 的值，供 {@link #reset()} 恢复默认时使用。
     */
    private static volatile boolean airCoolingConfigDefault = true;

    private ExtraReactorSettings() {
    }

    // ------------------------------------------------------------------ 发电量

    /**
     * 设置全局发电量倍率。1.0 表示与原版一致，2.0 表示翻倍，0 表示不发电。
     *
     * @return 参数合法返回 true
     */
    public static boolean setEnergyMultiplier(double multiplier) {
        if (multiplier < 0 || !Double.isFinite(multiplier)) {
            return false;
        }
        energyMultiplier = multiplier;
        return true;
    }

    /**
     * 当前全局发电量倍率。
     */
    public static double getEnergyMultiplier() {
        return energyMultiplier;
    }

    // ------------------------------------------------------------------ 空冷模式

    /**
     * 设置是否允许空冷。
     * <p>
     * 关闭后反应堆<b>不再</b>把外壳的热量散向环境，也<b>不再</b>用这部分热量被动发电。
     * 反应堆只能靠水冷把热带走，于是它变成一台纯粹的加工设备。
     * <p>
     * 这个设置会覆盖配置项 {@code allowAirCooling}，且优先于它 —— 配置重载不会把脚本的设置冲掉。
     *
     * @param enabled 是否允许空冷
     * @return 总是返回 true
     */
    public static boolean setAirCoolingEnabled(boolean enabled) {
        airCoolingEnabled = enabled;
        airCoolingOverridden = true;
        return true;
    }

    /**
     * 当前是否允许空冷。
     */
    public static boolean getAirCoolingEnabled() {
        return airCoolingEnabled;
    }

    /**
     * 应用配置项 {@code allowAirCooling} 的默认值。
     * <p>
     * 只有在脚本没有显式设置过时才会写入 —— 脚本的显式设置优先于配置。
     *
     * @param allowAirCooling 配置项的值
     */
    public static void applyAirCoolingConfig(boolean allowAirCooling) {
        airCoolingConfigDefault = allowAirCooling;
        if (!airCoolingOverridden) {
            airCoolingEnabled = allowAirCooling;
        }
    }

    /**
     * 为某一种燃料单独设定能量倍率，会与全局倍率相乘。
     * <p>
     * 这是对单个燃料的<b>显式覆盖</b>：如果同一种燃料也用 {@link #registerFuel} 注册过，
     * 以这里设置的值为准。传入 1.0 可取消该燃料的单独设置（此时会回落到注册值）。
     */
    public static boolean setFuelEnergy(String chemicalId, double multiplier) {
        if (chemicalId == null || multiplier < 0 || !Double.isFinite(multiplier)) {
            MekanismExtras.LOGGER.warn("setFuelEnergy was called with an invalid chemical id '{}' or multiplier {}; the setting was not applied.", chemicalId, multiplier);
            return false;
        }
        if (multiplier == 1.0D) {
            CUSTOM_FUEL_ENERGY.remove(chemicalId);
        } else {
            CUSTOM_FUEL_ENERGY.put(chemicalId, multiplier);
        }
        return true;
    }

    /**
     * 查询某一种燃料最终生效的单独倍率。
     * <p>
     * 优先级：{@link #setFuelEnergy} 的显式设置 &gt; {@link #registerFuel} 注册时给的值 &gt; 1.0。
     * <p>
     * 这是该化学品自己的绝对倍率，与其它燃料无关；最终能量还要再乘全局倍率，
     * 见 {@link #getEffectiveEnergy(String)}。
     */
    public static double getFuelEnergy(String chemicalId) {
        return resolveFuelEnergy(chemicalId);
    }

    /**
     * 某燃料最终生效的能量倍率（全局倍率 x 单独倍率）。
     */
    public static double getEffectiveEnergy(String chemicalId) {
        return energyMultiplier * getFuelEnergy(chemicalId);
    }

    // ------------------------------------------------------------------ 新增燃料

    /**
     * 注册一种新的反应堆燃料。
     * <p>
     * 注册后该化学品可以直接放进反应堆的燃料罐并被燃烧。
     * <p>
     * {@code energy} 是<b>绝对</b>倍率：它乘的是配置项 {@code energyPerReactorFuel}
     * （每 mB 燃料的基础能量），再乘全局倍率。它<b>不</b>是相对于某个参照燃料的百分比，
     * 所以各燃料之间互不影响 —— 把内置的
     * {@code mekanism_extras:naquadah_uranium_fuel} 设成 0 并不会改变这里注册的值。
     * <p>
     * 举例：配置里 {@code energyPerReactorFuel} 是 10000000 时，
     * {@code registerFuel("kubejs:my_fuel", 2.0)} 表示每 mB 提供 20000000 的基础能量。
     *
     * @param chemicalId 化学品 id，例如 {@code mekanism:uranium_oxide}
     * @param energy      能量倍率，必须大于 0
     * @return 注册成功返回 true；化学品不存在返回 false
     */
    public static boolean registerFuel(String chemicalId, double energy) {
        if (chemicalId == null || energy <= 0 || !Double.isFinite(energy)) {
            MekanismExtras.LOGGER.warn("registerFuel was called with an invalid chemical id '{}' or energy {}; the fuel was not registered.", chemicalId, energy);
            return false;
        }
        if (chemical(chemicalId) == null) {
            MekanismExtras.LOGGER.warn("registerFuel could not find the chemical '{}'; the fuel was not registered.", chemicalId);
            return false;
        }
        REGISTERED_FUELS.put(chemicalId, energy);
        return true;
    }

    /**
     * 移除一个已注册的燃料。
     */
    public static boolean removeFuel(String chemicalId) {
        return chemicalId != null && REGISTERED_FUELS.remove(chemicalId) != null;
    }

    /**
     * 禁用一种燃料：反应堆的燃料罐不再接收它，它也无法被点燃。
     * <p>
     * 这与把能量倍率设成 0 不同 —— 倍率为 0 只是让燃料不产生热量，
     * 燃料罐依然会接收它、它依然会被白白消耗掉，而反应堆还会用余温继续发电。
     * 想要「完全不能用这个燃料」，请用这个方法。
     *
     * @param chemicalId 化学品 id
     * @return 参数合法返回 true
     */
    public static boolean disableFuel(String chemicalId) {
        if (chemicalId == null) {
            MekanismExtras.LOGGER.warn("disableFuel was called with a null chemical id; nothing was disabled.");
            return false;
        }
        DISABLED_FUELS.add(chemicalId);
        return true;
    }

    /**
     * 取消禁用一种燃料（不会影响它注册时的能量倍率）。
     */
    public static boolean enableFuel(String chemicalId) {
        return chemicalId != null && DISABLED_FUELS.remove(chemicalId);
    }

    /**
     * 某化学品当前是否被禁用。
     */
    public static boolean isFuelDisabled(String chemicalId) {
        return chemicalId != null && DISABLED_FUELS.contains(chemicalId);
    }

    /**
     * 某化学品是否是可用的反应堆燃料（内置的硅铀燃料或脚本注册的燃料）。
     */
    public static boolean isFuel(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Chemical chemical = stack.getChemical();
        String id = chemicalId(chemical);
        return id != null && !isFuelDisabled(id) && (REGISTERED_FUELS.containsKey(id) || isBuiltInFuel(stack));
    }

    /**
     * 某化学品是否是可用的反应堆燃料（内置的硅铀燃料或脚本注册的燃料）。
     */
    public static boolean isFuel(String chemicalId) {
        if (chemicalId == null) {
            return false;
        }
        if (REGISTERED_FUELS.containsKey(chemicalId)) {
            return true;
        }
        Chemical chemical = chemical(chemicalId);
        return chemical != null && isBuiltInFuel(new ChemicalStack(chemical.getAsHolder(), 1));
    }

    /**
     * 查询某化学品的燃料能量倍率，未注册时返回 1.0。
     */
    public static double getFuelEnergyMultiplier(Chemical chemical) {
        if (chemical == null) {
            return 1.0D;
        }
        String id = chemicalId(chemical);
        if (id == null) {
            return 1.0D;
        }
        return resolveFuelEnergy(id);
    }

    // ------------------------------------------------------------------ 液冷模式

    /**
     * 设置液冷模式消耗的流体，默认 {@code minecraft:water}。
     *
     * @return 流体存在返回 true
     */
    public static boolean setCoolant(String fluidId) {
        if (fluidId == null) {
            MekanismExtras.LOGGER.warn("setCoolant was called with a null fluid id; the coolant was not changed.");
            return false;
        }
        ResourceLocation location = ResourceLocation.tryParse(fluidId);
        if (location == null || fluid(location) == null) {
            MekanismExtras.LOGGER.warn("setCoolant could not find the fluid '{}'; the coolant was not changed. Note that the coolant must be a FLUID, not a chemical.", fluidId);
            return false;
        }
        coolantFluid = fluidId;
        return true;
    }

    /**
     * 当前液冷模式消耗的流体。
     */
    public static String getCoolant() {
        return coolantFluid;
    }

    /**
     * 设置液冷模式产出的化学品，默认 {@code mekanism_extras:polonium_containing_steam}。
     *
     * @return 化学品存在返回 true
     */
    public static boolean setCoolantOutput(String chemicalId) {
        if (chemicalId == null) {
            MekanismExtras.LOGGER.warn("setCoolantOutput was called with a null chemical id; the coolant output was not changed.");
            return false;
        }
        ResourceLocation location = ResourceLocation.tryParse(chemicalId);
        if (location == null || chemical(location) == null) {
            MekanismExtras.LOGGER.warn("setCoolantOutput could not find the chemical '{}'; the coolant output was not changed.", chemicalId);
            return false;
        }
        coolantOutput = chemicalId;
        return true;
    }

    /**
     * 当前液冷模式产出的化学品。
     */
    public static String getCoolantOutput() {
        return coolantOutput;
    }

    /**
     * 当前液冷模式产出的化学品栈，供反应堆写入产出罐。
     *
 * @param amount 数量（mB）
     * @return 化学品栈；配置的化学品不存在时返回空栈
     */
    public static ChemicalStack getCoolantOutputStack(long amount) {
        Chemical chemical = chemical(coolantOutput);
        return chemical == null ? ChemicalStack.EMPTY : new ChemicalStack(chemical.getAsHolder(), amount);
    }

    /**
     * 恢复液冷模式的默认行为（消耗水，产出含钋蒸汽）。
     */
    public static void resetCoolant() {
        coolantFluid = "minecraft:water";
        coolantOutput = "mekanism_extras:polonium_containing_steam";
    }

    /**
     * 恢复所有默认值：倍率 1.0、无自定义燃料、液冷为默认行为。
     */
    public static void reset() {
        energyMultiplier = 1.0D;
        CUSTOM_FUEL_ENERGY.clear();
        REGISTERED_FUELS.clear();
        DISABLED_FUELS.clear();
        resetCoolant();
        airCoolingEnabled = airCoolingConfigDefault;
        airCoolingOverridden = false;
    }

    // ------------------------------------------------------------------ 查询

    /**
     * 列出当前所有设置，便于脚本调试。
     */
    public static List<String> describe() {
        List<String> result = new ArrayList<>();
        result.add("energyMultiplier = " + energyMultiplier);
        result.add("airCooling = " + airCoolingEnabled);
        result.add("coolant = " + coolantFluid);
        result.add("coolantOutput = " + coolantOutput);
        for (Map.Entry<String, Double> entry : REGISTERED_FUELS.entrySet()) {
            result.add("fuel: " + entry.getKey() + " x" + entry.getValue());
        }
        for (Map.Entry<String, Double> entry : CUSTOM_FUEL_ENERGY.entrySet()) {
            result.add("fuelEnergy: " + entry.getKey() + " x" + entry.getValue());
        }
        for (String disabled : DISABLED_FUELS) {
            result.add("fuelDisabled: " + disabled);
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * 以「化学品 id -> 倍率」形式列出已注册的额外燃料。
     */
    public static Map<String, Double> fuels() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(REGISTERED_FUELS));
    }

    // ------------------------------------------------------------------ 同步

    /**
     * 当前设置的快照，用于同步到客户端。
     */
    public static Settings currentSettings() {
        return new Settings(energyMultiplier, airCoolingEnabled, coolantFluid, coolantOutput,
                Collections.unmodifiableMap(new LinkedHashMap<>(CUSTOM_FUEL_ENERGY)),
                Collections.unmodifiableMap(new LinkedHashMap<>(REGISTERED_FUELS)),
                Collections.unmodifiableSet(new LinkedHashSet<>(DISABLED_FUELS)));
    }

    /**
     * 用服务端发来的设置覆盖本地状态。
     * <p>
     * 三个集合是<b>整体替换</b>而不是往里合并 —— 客户端要反映服务端的真实状态，
     * 而不是把两边的内容混在一起。
     *
     * @param settings 服务端发来的设置
     */
    public static void applyFromServer(Settings settings) {
        if (settings == null) {
            return;
        }
        energyMultiplier = settings.energyMultiplier();
        airCoolingEnabled = settings.airCoolingEnabled();
        //The server is authoritative, so a synced value must not be overwritten by the config default later on.
        airCoolingOverridden = true;
        coolantFluid = settings.coolantFluid();
        coolantOutput = settings.coolantOutput();
        CUSTOM_FUEL_ENERGY.clear();
        CUSTOM_FUEL_ENERGY.putAll(settings.fuelEnergy());
        REGISTERED_FUELS.clear();
        REGISTERED_FUELS.putAll(settings.registeredFuels());
        DISABLED_FUELS.clear();
        DISABLED_FUELS.addAll(settings.disabledFuels());
    }

    // ------------------------------------------------------------------ 内部使用

    /**
     * 内置燃料：硅铀燃料（带 naquadah_uranium_fuel 标签的化学品）。
     * <p>
     * 注意必须用 {@link ChemicalStack#is} 而不是 {@link Chemical#is}：后者的
     * {@code getAsHolder()} 返回的是 intrusive holder（{@code Holder.Direct}），
     * 而 direct holder 不会接收 tag 绑定，判定结果恒为 false。
     */
    public static boolean isBuiltInFuel(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String id = chemicalId(stack.getChemical());
        return id != null && !isFuelDisabled(id) && stack.is(GeneratorExtraTags.Chemicals.NAQUADAH_URANIUM_FUEL);
    }

    /**
     * 当前冷却液流体的过滤器，供反应堆的冷却液罐使用。
     */
    public static boolean isCoolant(net.neoforged.neoforge.fluids.FluidStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation location = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return location != null && location.toString().equals(coolantFluid);
    }

    /**
     * 当前冷却液产出化学品的过滤器，供反应堆的产出罐使用。
     */
    public static boolean isCoolantOutput(ChemicalStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Chemical chemical = stack.getChemical();
        String id = chemicalId(chemical);
        return id != null && id.equals(coolantOutput);
    }

    @Nullable
    private static Chemical chemical(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location == null ? null : chemical(location);
    }

    @Nullable
    private static Chemical chemical(ResourceLocation location) {
        return MekanismAPI.CHEMICAL_REGISTRY.getHolder(location).map(Holder::value).orElse(null);
    }

    @Nullable
    private static net.minecraft.world.level.material.Fluid fluid(ResourceLocation location) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.getHolder(location).map(Holder::value).orElse(null);
    }

    @Nullable
    private static String chemicalId(Chemical chemical) {
        ResourceLocation location = MekanismAPI.CHEMICAL_REGISTRY.getKey(chemical);
        return location == null ? null : location.toString();
    }

    /**
     * 解析某化学品最终生效的单独能量倍率。
     * <p>
     * 优先级：{@code setFuelEnergy} 的显式覆盖 &gt; {@code registerFuel} 注册时给的值 &gt; 1.0。
     */
    private static double resolveFuelEnergy(String chemicalId) {
        if (chemicalId == null) {
            return 1.0D;
        }
        Double custom = CUSTOM_FUEL_ENERGY.get(chemicalId);
        if (custom != null) {
            return custom;
        }
        return REGISTERED_FUELS.getOrDefault(chemicalId, 1.0D);
    }
}
