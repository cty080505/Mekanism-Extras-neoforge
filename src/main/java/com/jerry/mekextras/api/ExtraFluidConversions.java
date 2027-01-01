package com.jerry.mekextras.api;

import com.jerry.mekextras.common.registries.ExtraFluids;
import mekanism.common.registries.MekanismFluids;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 先进电动泵「离子膜升级」的可编程流体转换表。
 * <p>
 * 模组内置两条转换：
 * <ul>
 *     <li>{@code mekanism_extras:naquadah_hexafluoride} → {@code mekanism_extras:rich_naquadah_fuel}（1000 mB）</li>
 *     <li>{@code mekanism:uranium_hexafluoride} → {@code mekanism_extras:rich_uranium_fuel}（1000 mB）</li>
 * </ul>
 * 通过本类可以在运行时注册、覆盖或禁用任意转换，因此调整机器行为时无需重新打包模组。
 * <p>
 * KubeJS 用法示例（放在 {@code kubejs/server_scripts/}）：
 * <pre>{@code
 * const Conv = Java.loadClass('com.jerry.mekextras.api.ExtraFluidConversions')
 *
 * // 新增一条转换：六氟化硅岩 → 熔岩，2000 mB
 * Conv.register('mekanism_extras:naquadah_hexafluoride', 'minecraft:lava', 2000)
 *
 * // 禁用内置转换（富铀燃料不再产出，离子膜升级仍可用于其它源流体）
 * Conv.disable('mekanism:uranium_hexafluoride')
 *
 * // 恢复内置转换
 * Conv.remove('mekanism:uranium_hexafluoride')
 *
 * console.info(Conv.all())
 * }</pre>
 * 模组自带 {@code kubejs.classfilter.txt}，脚本无需额外配置即可访问本类。
 */
public final class ExtraFluidConversions {

    /**
     * 一条转换规则：目标流体及其数量（mB）。
     */
    public record Conversion(ResourceLocation output, int amount) {
    }

    /**
     * 一条<b>生效</b>的转换规则：源流体、目标流体、产出数量（mB）。
     * <p>
     * 和 {@link Conversion} 的区别是这个带上了源流体 —— 界面上的提示需要说清
     * 「用什么东西能换来这个」，只有目标流体是不够的。
     */
    public record Rule(ResourceLocation source, ResourceLocation output, int amount) {
    }

    /**
     * 脚本自定义的条目。{@code disabled} 为 true 表示显式禁用该源流体的转换。
     */
    private record Entry(@Nullable Conversion conversion, boolean disabled) {
    }

    /**
     * 脚本注册的转换，键为源流体对象。
     */
    private static final Map<Fluid, Entry> CUSTOM = new ConcurrentHashMap<>();

    /**
     * 模组内置的转换，作为脚本未覆盖时的默认行为。
     */
    private static final Map<Fluid, Conversion> DEFAULTS = new LinkedHashMap<>();

    private static volatile boolean defaultsLoaded;

    private ExtraFluidConversions() {
    }

    // ------------------------------------------------------------------ 脚本 API

    /**
     * 注册一条转换，会覆盖同源流体的已有规则。
     *
     * @param sourceFluid 源流体 id，例如 {@code mekanism_extras:naquadah_hexafluoride}
     * @param outputFluid 目标流体 id，例如 {@code mekanism_extras:rich_naquadah_fuel}
     * @param amount      产出数量（mB），小于 1 时按 1 处理
     * @return 注册成功返回 true；流体 id 不合法或未注册返回 false
     */
    public static boolean register(String sourceFluid, String outputFluid, int amount) {
        Fluid source = fluid(sourceFluid);
        Fluid output = fluid(outputFluid);
        if (source == null || output == null) {
            return false;
        }
        ResourceLocation outputId = BuiltInRegistries.FLUID.getKey(output);
        if (outputId == null) {
            return false;
        }
        CUSTOM.put(source, new Entry(new Conversion(outputId, Math.max(1, amount)), false));
        return true;
    }

    /**
     * 注册一条转换，数量默认 1000 mB。
     */
    public static boolean register(String sourceFluid, String outputFluid) {
        return register(sourceFluid, outputFluid, 1000);
    }

    /**
     * 禁用某个源流体的转换，离子膜抽取它时将原样输出而不做转换。
     * 内置转换同样可以被禁用。
     */
    public static boolean disable(String sourceFluid) {
        Fluid source = fluid(sourceFluid);
        if (source == null) {
            return false;
        }
        CUSTOM.put(source, new Entry(null, true));
        return true;
    }

    /**
     * 移除某个源流体的自定义规则，使其恢复为内置行为。
     */
    public static boolean remove(String sourceFluid) {
        Fluid source = fluid(sourceFluid);
        return source != null && CUSTOM.remove(source) != null;
    }

    /**
     * 清除所有自定义规则，内置转换会恢复。
     */
    public static void clear() {
        CUSTOM.clear();
    }

    /**
     * 查询某个源流体当前的转换规则。
     */
    @Nullable
    public static Conversion get(String sourceFluid) {
        Fluid source = fluid(sourceFluid);
        return source == null ? null : getFluid(source);
    }

    /**
     * 某个源流体的转换是否被显式禁用。
     */
    public static boolean isDisabled(String sourceFluid) {
        Fluid source = fluid(sourceFluid);
        return source != null && isDisabledFluid(source);
    }

    /**
     * 列出当前生效的所有转换。
     * <p>
     * 被禁用的源流体不出现。脚本的规则覆盖内置规则 —— 同一个源流体只算一条，
     * 用脚本的那条（包括「禁用」这种覆盖）。
     * <p>
     * 界面上的提示必须基于这个列表，而不是写死每种产物的说明 ——
     * 否则脚本禁用了一条转换，玩家看到的提示却在说还能转换。
     *
     * @return 生效的转换规则
     */
    public static List<Rule> activeRules() {
        ensureDefaults();
        List<Rule> result = new ArrayList<>();
        Set<Fluid> sources = new LinkedHashSet<>();
        sources.addAll(DEFAULTS.keySet());
        sources.addAll(CUSTOM.keySet());
        for (Fluid source : sources) {
            Entry custom = CUSTOM.get(source);
            Conversion conversion;
            if (custom != null) {
                if (custom.disabled()) {
                    continue;
                }
                conversion = custom.conversion();
            } else {
                conversion = DEFAULTS.get(source);
            }
            if (conversion == null) {
                continue;
            }
            ResourceLocation sourceId = BuiltInRegistries.FLUID.getKey(source);
            if (sourceId == null) {
                continue;
            }
            result.add(new Rule(sourceId, conversion.output(), conversion.amount()));
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * 列出当前生效的所有转换，形式为「源流体 id -> 目标流体 id x数量」。
     * <p>
     * 返回列表而不是 Map，是因为脚本环境里直接遍历 Map 不太方便。
     */
    public static List<String> all() {
        ensureDefaults();
        List<String> result = new ArrayList<>();
        for (Map.Entry<Fluid, Conversion> entry : DEFAULTS.entrySet()) {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(entry.getKey());
            if (id != null) {
                result.add(id + " -> " + describe(entry.getValue()));
            }
        }
        for (Map.Entry<Fluid, Entry> entry : CUSTOM.entrySet()) {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(entry.getKey());
            if (id == null) {
                continue;
            }
            result.add(id + " -> " + (entry.getValue().disabled() ? "<disabled>" : describe(entry.getValue().conversion())));
        }
        return Collections.unmodifiableList(result);
    }

    // ------------------------------------------------------------------ 内部使用

    /**
     * 查找源流体对应的转换规则，脚本规则优先于内置规则。
     */
    @Nullable
    public static Conversion getFluid(Fluid source) {
        ensureDefaults();
        Entry custom = CUSTOM.get(source);
        if (custom != null) {
            return custom.conversion();
        }
        return DEFAULTS.get(source);
    }

    /**
     * 源流体的转换是否被显式禁用。
     */
    public static boolean isDisabledFluid(Fluid source) {
        ensureDefaults();
        Entry custom = CUSTOM.get(source);
        return custom != null && custom.disabled();
    }

    /**
     * 将源流体按当前规则转换为目标流体。没有对应规则时返回 null。
     */
    @Nullable
    public static FluidStack convertFluid(Fluid source) {
        ensureDefaults();
        Entry custom = CUSTOM.get(source);
        Conversion conversion;
        if (custom != null) {
            if (custom.disabled()) {
                return null;
            }
            conversion = custom.conversion();
        } else {
            conversion = DEFAULTS.get(source);
        }
        if (conversion == null) {
            return null;
        }
        Fluid output = BuiltInRegistries.FLUID.getHolder(conversion.output()).map(Holder::value).orElse(null);
        return output == null ? null : new FluidStack(output, conversion.amount());
    }

    @Nullable
    private static Fluid fluid(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return null;
        }
        return BuiltInRegistries.FLUID.getHolder(location).map(Holder::value).orElse(null);
    }

    private static String describe(Conversion conversion) {
        return conversion.output() + " x" + conversion.amount();
    }

    /**
     * 延迟加载内置规则，确保流体注册完成后再读取。
     */
    private static void ensureDefaults() {
        if (defaultsLoaded) {
            return;
        }
        synchronized (ExtraFluidConversions.class) {
            if (defaultsLoaded) {
                return;
            }
            defaultsLoaded = true;
            DEFAULTS.put(ExtraFluids.NAQUADAH_HEXAFLUORIDE.get(),
                    new Conversion(ResourceLocation.fromNamespaceAndPath("mekanism_extras", "rich_naquadah_fuel"), 1000));
            DEFAULTS.put(MekanismFluids.URANIUM_HEXAFLUORIDE.get(),
                    new Conversion(ResourceLocation.fromNamespaceAndPath("mekanism_extras", "rich_uranium_fuel"), 1000));
        }
    }
}
