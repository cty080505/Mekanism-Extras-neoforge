package com.jerry.genextras.common.content.naquadah;

import com.jerry.genextras.common.GeneratorExtraTags;
import com.jerry.genextras.common.item.ItemNaquadahHohlraum;
import com.jerry.genextras.common.registries.GenExtraChemicals;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorCasing;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorPort;
import com.jerry.mekextras.api.ExtraReactorSettings;
import com.jerry.mekextras.api.ExtraReactorSettings.CoolantSpec;
import com.jerry.mekextras.common.registries.ExtraChemicals;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.SerializationConstants;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.heat.HeatAPI;
import mekanism.api.heat.IHeatCapacitor;
import mekanism.api.math.MathUtils;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.capabilities.chemical.VariableCapacityChemicalTank;
import mekanism.common.capabilities.energy.VariableCapacityEnergyContainer;
import mekanism.common.capabilities.fluid.VariableCapacityFluidTank;
import mekanism.common.capabilities.heat.ITileHeatHandler;
import mekanism.common.capabilities.heat.VariableHeatCapacitor;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.integration.computer.annotation.SyntheticComputerMethod;
import mekanism.common.integration.computer.annotation.WrappingComputerMethod;
import mekanism.common.inventory.container.sync.dynamic.ContainerSync;
import mekanism.common.lib.multiblock.IValveHandler;
import mekanism.common.lib.multiblock.MultiblockData;
import mekanism.common.tile.prefab.TileEntityStructuralMultiblock;
import mekanism.common.util.*;
import com.jerry.genextras.common.config.GeneratorsExtraConfig;
import mekanism.generators.common.registries.GeneratorsDamageTypes;
import mekanism.generators.common.slot.ReactorInventorySlot;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class NaquadahReactorMultiblockData extends MultiblockData {

    public static final String HEAT_TAB = "heat";
    public static final String FUEL_TAB = "fuel";
    public static final String STATS_TAB = "stats";

    public static final int MAX_INJECTION = 9216; //The advanced electric pump's full speed output rate: 1024 * (1 + 8 speed upgrades)
    //Reaction characteristics
    private static final double burnTemperature = 400_000_000;
    private static final double burnRatio = 1;
    //Thermal characteristics
    private static final long plasmaHeatCapacity = 100;
    private static final double caseHeatCapacity = 1;
    private static final double inverseInsulation = 100_000;
    //Heat transfer metrics
    private static final double plasmaCaseConductivity = 0.2;

    private final List<EnergyOutputTarget> energyOutputTargets = new ArrayList<>();
    private final List<CapabilityOutputTarget<IChemicalHandler>> chemicalOutputTargets = new ArrayList<>();
    private final Set<ITileHeatHandler> heatHandlers = new ObjectOpenHashSet<>();

    @ContainerSync
    private boolean burning = false;

    @ContainerSync
    public IEnergyContainer energyContainer;
    public IHeatCapacitor heatCapacitor;

    @ContainerSync(tags = HEAT_TAB)
    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerFluidTankWrapper.class, methodNames = {"getWater", "getWaterCapacity", "getWaterNeeded",
            "getWaterFilledPercentage"}, docPlaceholder = "water tank")
    public IExtendedFluidTank waterTank;
    @ContainerSync(tags = HEAT_TAB)
    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerChemicalTankWrapper.class, methodNames = {"getSteam", "getSteamCapacity", "getSteamNeeded",
            "getSteamFilledPercentage"}, docPlaceholder = "steam tank")
    public IChemicalTank steamTank;

    private double biomeAmbientTemp;
    @ContainerSync(tags = HEAT_TAB)
    private double lastPlasmaTemperature;
    @ContainerSync
    private double lastCaseTemperature;
    @ContainerSync
    @SyntheticComputerMethod(getter = "getEnvironmentalLoss")
    public double lastEnvironmentLoss;
    @ContainerSync
    @SyntheticComputerMethod(getter = "getTransferLoss")
    public double lastTransferLoss;

    @ContainerSync(tags = FUEL_TAB)
    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerChemicalTankWrapper.class, methodNames = {"getNaquadah", "getNaquadahCapacity", "getNaquadahNeeded",
            "getNaquadahFilledPercentage"}, docPlaceholder = "naquadah tank")
    public IChemicalTank naquadahTank;
    @ContainerSync(tags = FUEL_TAB)
    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerChemicalTankWrapper.class, methodNames = {"getUranium", "getUraniumCapacity", "getUraniumNeeded",
            "getUraniumFilledPercentage"}, docPlaceholder = "uranium tank")
    public IChemicalTank uraniumTank;
    @ContainerSync(tags = FUEL_TAB)
    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerChemicalTankWrapper.class, methodNames = {"getNqUFuel", "getNqUFuelCapacity", "getNqUFuelNeeded",
            "getNqUFuelFilledPercentage"}, docPlaceholder = "fuel tank")
    public IChemicalTank fuelTank;
    @ContainerSync(tags = {FUEL_TAB, HEAT_TAB, STATS_TAB}, getter = "getInjectionRate", setter = "setInjectionRate")
    private int injectionRate = 2;
    @ContainerSync(tags = {FUEL_TAB, HEAT_TAB, STATS_TAB})
    private long lastBurned;

    public double plasmaTemperature;

    @WrappingComputerMethod(wrapper = SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper.class, methodNames = "getHohlraum", docPlaceholder = "Hohlraum slot")
    final ReactorInventorySlot reactorSlot;

    private boolean clientBurning;
    private double clientTemp;

    private long maxWater;
    private long coolantDemand;
    private long maxSteam;

    private AABB deathZone;

    public NaquadahReactorMultiblockData(TileEntityNaquadahReactorCasing tile) {
        super(tile);
        //Default biome temp to the ambient temperature at the block we are at
        biomeAmbientTemp = HeatAPI.getAmbientTemp(tile.getLevel(), tile.getBlockPos());
        lastPlasmaTemperature = biomeAmbientTemp;
        lastCaseTemperature = biomeAmbientTemp;
        plasmaTemperature = biomeAmbientTemp;
        chemicalTanks.add(naquadahTank = VariableCapacityChemicalTank.input(this, this::getMaxFuelTank,
                chemical -> chemical.is(GeneratorExtraTags.Chemicals.RICH_NAQUADAH_FUEL), this));
        chemicalTanks.add(uraniumTank = VariableCapacityChemicalTank.input(this, this::getMaxFuelTank,
                chemical -> chemical.is(GeneratorExtraTags.Chemicals.RICH_URANIUM_FUEL), this));
        chemicalTanks.add(fuelTank = VariableCapacityChemicalTank.input(this, this::getMaxFuelTank,
                ExtraReactorSettings::isFuel, createSaveAndComparator()));
        chemicalTanks.add(steamTank = VariableCapacityChemicalTank.output(this, this::getMaxSteam, ExtraReactorSettings::isCoolantOutput, this));
        fluidTanks.add(waterTank = VariableCapacityFluidTank.input(this, this::getMaxWater, ExtraReactorSettings::isCoolant, this));
        energyContainers.add(energyContainer = VariableCapacityEnergyContainer.output(GeneratorsExtraConfig.extraGenerators.reactorEnergyCapacity, this));
        heatCapacitors.add(heatCapacitor = VariableHeatCapacitor.create(caseHeatCapacity, NaquadahReactorMultiblockData::getInverseConductionCoefficient,
                () -> inverseInsulation, () -> biomeAmbientTemp, this));
        inventorySlots.add(reactorSlot = ReactorInventorySlot.at(stack -> stack.getItem() instanceof ItemNaquadahHohlraum, this, 85, 39));
    }

    @Override
    public void onCreated(Level world) {
        super.onCreated(world);
        for (IValveHandler.ValveData data : valves) {
            BlockEntity tile = WorldUtils.getTileEntity(world, data.location);
            if (tile instanceof TileEntityNaquadahReactorPort port) {
                heatHandlers.add(port);
            }
        }
        biomeAmbientTemp = calculateAverageAmbientTemperature(world);
        deathZone = AABB.encapsulatingFullBlocks(getMinPos().offset(1, 1, 1), getMaxPos().offset(-1, -1, -1));
    }

    @Override
    public boolean allowsStructuralGuiAccess(TileEntityStructuralMultiblock multiblock) {
        return false;
    }

    @Override
    public void readUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        super.readUpdateTag(tag, provider);
        NBTUtils.setDoubleIfPresent(tag, SerializationConstants.PLASMA_TEMP, this::setLastPlasmaTemp);
        NBTUtils.setBooleanIfPresent(tag, SerializationConstants.BURNING, this::setBurning);
    }

    @Override
    public void writeUpdateTag(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeUpdateTag(tag, provider);
        tag.putDouble(SerializationConstants.PLASMA_TEMP, getLastPlasmaTemp());
        tag.putBoolean(SerializationConstants.BURNING, isBurning());
    }

    public void addTemperatureFromEnergyInput(long energyAdded) {
        if (isBurning()) {
            setPlasmaTemp(getPlasmaTemp() + ((double) energyAdded / plasmaHeatCapacity));
        } else {
            setPlasmaTemp(getPlasmaTemp() + ((double) energyAdded / plasmaHeatCapacity) * 10);
        }
    }

    private boolean hasHohlraum() {
        if (!reactorSlot.isEmpty()) {
            ItemStack hohlraum = reactorSlot.getStack();
            if (hohlraum.getItem() instanceof ItemNaquadahHohlraum) {
                IChemicalHandler gasHandlerItem = Capabilities.CHEMICAL.getCapability(hohlraum);
                if (gasHandlerItem != null && gasHandlerItem.getChemicalTanks() > 0) {
                    //Validate something didn't go terribly wrong, and we actually do have the tank we expect to have
                    return gasHandlerItem.getChemicalInTank(0).getAmount() == gasHandlerItem.getChemicalTankCapacity(0);
                }
            }
        }
        return false;
    }

    @Override
    public boolean tick(Level world) {
        boolean needsPacket = super.tick(world);
        long fuelBurned = 0;
        //Only thermal transfer happens unless we're hot enough to burn.
        if (getPlasmaTemp() >= burnTemperature) {
            //If we're not burning, yet we need a hohlraum to ignite
            if (!burning && hasHohlraum()) {
                vaporiseHohlraum();
            }

            //Only inject fuel if we're burning
            if (isBurning()) {
                injectFuel();
                fuelBurned = burnFuel();
                if (fuelBurned == 0) {
                    setBurning(false);
                }
            }
        } else {
            setBurning(false);
        }

        if (lastBurned != fuelBurned) {
            lastBurned = fuelBurned;
        }

        //Perform the heat transfer calculations
        transferHeat();
        updateHeatCapacitors(null);
        updateTemperatures();

        if (!energyOutputTargets.isEmpty() && !energyContainer.isEmpty()) {
            CableUtils.emit(getActiveOutputs(energyOutputTargets), energyContainer);
        }

        if (!chemicalOutputTargets.isEmpty() && !steamTank.isEmpty()) {
            ChemicalUtil.emit(getActiveOutputs(chemicalOutputTargets), steamTank);
        }

        if (isBurning()) {
            kill(world);
        }

        if (isBurning() != clientBurning || Math.abs(getLastPlasmaTemp() - clientTemp) > 1_000_000) {
            clientBurning = isBurning();
            clientTemp = getLastPlasmaTemp();
            needsPacket = true;
        }
        return needsPacket;
    }

    @Override
    protected void updateEjectors(Level world) {
        energyOutputTargets.clear();
        chemicalOutputTargets.clear();
        for (IValveHandler.ValveData valve : valves) {
            TileEntityNaquadahReactorPort tile = WorldUtils.getTileEntity(TileEntityNaquadahReactorPort.class, world, valve.location);
            if (tile != null) {
                tile.addEnergyTargetCapability(energyOutputTargets, valve.side);
                tile.addGasTargetCapability(chemicalOutputTargets, valve.side);
            }
        }
    }

    public void updateTemperatures() {
        lastPlasmaTemperature = getPlasmaTemp();
        lastCaseTemperature = heatCapacitor.getTemperature();
    }

    private void kill(Level world) {
        if (world.getRandom().nextInt() % SharedConstants.TICKS_PER_SECOND != 0) {
            return;
        }
        List<Entity> entitiesToDie = world.getEntitiesOfClass(Entity.class, deathZone);
        if (!entitiesToDie.isEmpty()) {
            DamageSource damageSource = GeneratorsDamageTypes.FUSION.source(world, deathZone.getCenter());
            for (Entity entity : entitiesToDie) {
                entity.hurt(damageSource, 50_000F);
            }
        }
    }

    private void vaporiseHohlraum() {
        ItemStack hohlraum = reactorSlot.getStack();
        IChemicalHandler gasHandlerItem = Capabilities.CHEMICAL.getCapability(hohlraum);
        if (gasHandlerItem != null && gasHandlerItem.getChemicalTanks() > 0) {
            fuelTank.insert(gasHandlerItem.getChemicalInTank(0), Action.EXECUTE, AutomationType.INTERNAL);
            lastPlasmaTemperature = getPlasmaTemp();
            reactorSlot.setEmpty();
            setBurning(true);
        }
    }

    private void injectFuel() {
        //Don't inject the rich fuel mixture while the tank holds a different fuel that was loaded in from the outside.
        //The tank only accepts one chemical at a time, so the insert below would fail after the rich fuels were
        //already consumed.
        ChemicalStack currentFuel = fuelTank.getStack();
        if (!currentFuel.isEmpty() && !currentFuel.is(ExtraChemicals.NAQUADAH_URANIUM_FUEL.get())) {
            return;
        }
        long amountNeeded = fuelTank.getNeeded();
        long amountAvailable = 2 * Math.min(naquadahTank.getStored(), uraniumTank.getStored());
        long amountToInject = Math.min(amountNeeded, Math.min(amountAvailable, injectionRate));
        amountToInject -= amountToInject % 2;
        long injectingAmount = amountToInject / 2;
        MekanismUtils.logMismatchedStackSize(naquadahTank.shrinkStack(injectingAmount, Action.EXECUTE), injectingAmount);
        MekanismUtils.logMismatchedStackSize(uraniumTank.shrinkStack(injectingAmount, Action.EXECUTE), injectingAmount);
        fuelTank.insert(ExtraChemicals.NAQUADAH_URANIUM_FUEL.asStack(amountToInject), Action.EXECUTE, AutomationType.INTERNAL);
    }

   private long burnFuel() {
      //Read the energy before shrinking the tank, otherwise a tank that runs dry this tick would fall back to the
      //default multiplier for that tick.
      double energyPerFuel = getEffectiveEnergyPerFuel();
      if (energyPerFuel <= 0) {
         //The fuel would not heat the plasma at all, so burning it would only waste it.
         return 0;
      }
      //The burn rate is capped by the injection rate limit so that a tank loaded from the outside
      //cannot burn faster than the coolant tank is able to carry the heat away. Without that cap
      //the whole fuel tank would burn in a single tick, and the coolant would run out before it
      //could take the heat, sending the reactor into a runaway.
      long fuelBurned = MathUtils.clampToLong(Mth.clamp((lastPlasmaTemperature - burnTemperature) * burnRatio, 0, Math.min(fuelTank.getStored(), MAX_INJECTION)));
      MekanismUtils.logMismatchedStackSize(fuelTank.shrinkStack(fuelBurned, Action.EXECUTE), fuelBurned);
      setPlasmaTemp(getPlasmaTemp() + (energyPerFuel * fuelBurned / (double) plasmaHeatCapacity));
      return fuelBurned;
   }

    /**
     * 当前每 mB 燃料实际提供的能量。基础值来自配置，乘上脚本设定的全局倍率与该燃料自身的倍率。
     */
    private double getEffectiveEnergyPerFuel() {
      double base = GeneratorsExtraConfig.extraGenerators.energyPerReactorFuel.get();
      ChemicalStack fuel = fuelTank.getStack();
      if (!fuel.isEmpty()) {
         base *= ExtraReactorSettings.getFuelEnergyMultiplier(fuel.getChemical());
      }
      return base * ExtraReactorSettings.getEnergyMultiplier();
    }

    /**
     * 计算温度与发电量预测时使用的<b>水冷比例</b>。
     * <p>
     * 空冷被禁用时反应堆只剩水冷一种散热方式，所以不管调用方假设的是哪种冷却，
     * 都必须按水冷计算 —— 否则分母会变成 0，预测值直接发散。
     *
     * @param active 调用方假设的是水冷还是空冷
     * @return 有效的水冷比例
     */
    public static double effectiveWaterRatio(boolean active) {
       if (!ExtraReactorSettings.getAirCoolingEnabled()) {
          return GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get();
       }
       return active ? GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get() : 0;
    }

    /**
     * 计算温度与发电量预测时使用的<b>空气导热系数</b>。
     * <p>
     * 空冷被禁用时外壳不再向环境散热，空气这一路导热系数必须是 0。
     */
    public static double effectiveAirConductivity() {
       return ExtraReactorSettings.getAirCoolingEnabled()
              ? GeneratorsExtraConfig.extraGenerators.reactorCasingThermalConductivity.get()
              : 0;
    }

    /**
     * 当前是否还会进行被动发电。空冷被禁用时外壳不再向环境散热，热电偶也就没有热源了。
     */
    public static boolean passiveGenerationEnabled() {
       return ExtraReactorSettings.getAirCoolingEnabled();
    }

    /**
     * 冷却剂罐里当前装着的冷却剂配置。
     * <p>
     * 罐子一次只能装一种流体，所以配置是确定的。罐子空、或者装的是没注册过的流体时
     * 返回 null —— 那意味着不消耗冷却剂也不传热。
     */
    @Nullable
    private CoolantSpec currentCoolantSpec() {
       FluidStack inTank = waterTank.getFluid();
       if (inTank.isEmpty()) {
          return null;
       }
       ResourceLocation location = BuiltInRegistries.FLUID.getKey(inTank.getFluid());
       return location == null ? null : ExtraReactorSettings.getCoolantSpec(location.toString());
    }

    /**
     * 产出罐现在能接收多少产出。
     * <p>
     * 化学品罐一次只能装一种化学品，所以罐里还留着上一个冷却剂的产出时，
     * 新冷却剂的产出根本放不进去 —— 此时返回 0，让反应堆这一 tick 不消耗冷却剂，
     * 而不是消耗了却把产出丢掉。产出倍率为 0 时没有产出，不受这个限制。
     *
     * @param spec 当前冷却剂的配置
     * @return 可接收的产出量（mB）
     */
    private long availableOutputSpace(CoolantSpec spec) {
        if (spec.outputMultiplier() <= 0) {
            //Nothing is produced, so the tank contents do not matter.
            return steamTank.getNeeded();
        }
        if (steamTank.isEmpty()) {
            return steamTank.getNeeded();
        }
        ChemicalStack output = ExtraReactorSettings.getCoolantOutputStack(spec.coolant(), 1);
        return steamTank.isTypeEqual(output) ? steamTank.getNeeded() : 0;
    }

    /**
     * 计算这一 tick 能消耗多少冷却剂。
     * <p>
     * 消耗倍率说的是：<b>传走 1 mB 水等量的热，需要多少 mB 该种冷却剂</b>。
     * 所以它只放大消耗量，不改变冷却剂能带走多少热 —— 每 mB 该冷却剂带走的热
     * 是水的当量热除以这个倍率。
     * <p>
     * 于是稳态下：带走的热只由热力学基线决定（与倍率无关），而消耗量随倍率线性变化。
     * 调小倍率等于换一种更"高效"的冷却剂：反应堆的温度和散热量不变，用量变少。
     *
     * @param caseWaterHeat    壳体传给冷却剂的热量
     * @param spec             冷却剂配置；为 null 表示罐里没有已注册的冷却剂
     * @param coolantAvailable 冷却剂罐里现有的量
     * @param outputSpace      产出罐剩余空间
     * @return 消耗量（mB）；不能消耗时返回 0
     */
    public static int computeCoolantConsumption(double caseWaterHeat, @Nullable CoolantSpec spec,
                                                int coolantAvailable, long outputSpace) {
       if (spec == null) {
          //The tank holds a fluid that is not registered as a coolant, so nothing is consumed
          return 0;
       }
       if (caseWaterHeat <= HeatAPI.EPSILON) {
          //The case is not hotter than the environment, so there is nothing to give to the coolant
          return 0;
       }
       //The baseline says how much water it would take. This coolant needs that many times over.
       int amount = (int) (HeatUtils.getSteamEnergyEfficiency() * caseWaterHeat / HeatUtils.getWaterThermalEnthalpy()
               * spec.consumptionMultiplier());
       double outputMultiplier = spec.outputMultiplier();
       //The output tank has to fit what we produce, so the space is counted in consumption units.
       //A multiplier of zero produces nothing, so it does not limit the consumption at all.
       long capacity = outputMultiplier > 0 ? (long) Math.floor(outputSpace / outputMultiplier) : Long.MAX_VALUE;
       return (int) Math.max(0, Math.min(amount, Math.min(coolantAvailable, capacity)));
    }

    /**
     * 消耗掉的冷却剂实际带走了多少热。
     * <p>
     * 一 mB 水能带走 {@code 水当量热 / 蒸汽效率} 的热，这个冷却剂是水的
     * {@code 1 / 消耗倍率} 倍效率，所以带走的热也要除以消耗倍率。
     * <p>
     * 冷却剂不够用时带走的热比基线少 —— 这正是「冷却剂断料 → 反应堆过热」的机制。
     *
     * @param consumed            消耗量（mB）
     * @param consumptionMultiplier 消耗倍率
     * @return 带走的热量
     */
    public static double computeCoolantHeat(int consumed, double consumptionMultiplier) {
       if (consumed <= 0 || consumptionMultiplier <= 0) {
          return 0;
       }
       return consumed * HeatUtils.getWaterThermalEnthalpy() / HeatUtils.getSteamEnergyEfficiency() / consumptionMultiplier;
    }

    /**
     * 计算消耗一定量冷却剂后能产出多少化学品。
     *
     * @param consumed         消耗的冷却剂量
     * @param outputMultiplier 产出倍率
     * @return 产出量；倍率为 0 时返回 0
     */
    public static long computeCoolantOutput(int consumed, double outputMultiplier) {
       //The epsilon keeps a value like 100 * 0.1 from turning into 29.999999999999996
       return (long) Math.floor(consumed * outputMultiplier + 1e-9);
    }

    private void transferHeat() {
        //Transfer from plasma to casing
        double plasmaCaseHeat = plasmaCaseConductivity * (lastPlasmaTemperature - lastCaseTemperature);
        if (Math.abs(plasmaCaseHeat) > HeatAPI.EPSILON) {
            setPlasmaTemp(getPlasmaTemp() - plasmaCaseHeat / plasmaHeatCapacity);
            heatCapacitor.handleHeat(plasmaCaseHeat);
        }

        //Transfer from casing to the coolant if necessary
        if (canGenerateSteam()) {
            CoolantSpec spec = currentCoolantSpec();
            if (spec != null) {
                double caseWaterHeat = GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get() * (lastCaseTemperature - biomeAmbientTemp);
                int coolantConsumed = computeCoolantConsumption(caseWaterHeat, spec, waterTank.getFluidAmount(), availableOutputSpace(spec));
                if (coolantConsumed > 0) {
                    MekanismUtils.logMismatchedStackSize(waterTank.shrinkStack(coolantConsumed, Action.EXECUTE), coolantConsumed);
                    long outputAmount = computeCoolantOutput(coolantConsumed, spec.outputMultiplier());
                    if (outputAmount > 0) {
                        steamTank.insert(ExtraReactorSettings.getCoolantOutputStack(spec.coolant(), outputAmount), Action.EXECUTE, AutomationType.INTERNAL);
                    }
                   //The heat the coolant actually carried. It cannot be more than the case had to give,
                   //and it is less when the coolant ran out before it could take all of it.
                   caseWaterHeat = Math.min(caseWaterHeat, computeCoolantHeat(coolantConsumed, spec.consumptionMultiplier()));
                    heatCapacitor.handleHeat(-caseWaterHeat);
                }
            }
        }

        HeatAPI.HeatTransfer heatTransfer = simulate();
        lastEnvironmentLoss = heatTransfer.environmentTransfer();
        lastTransferLoss = heatTransfer.adjacentTransfer();

        //Passive energy generation. When air cooling is disabled the case no longer sheds heat to the environment,
        //which also means the thermocouple has nothing to convert into power. Both halves have to be disabled
        //together, otherwise the reactor would still bleed its heat away without getting any power for it.
        if (ExtraReactorSettings.getAirCoolingEnabled()) {
            double caseAirHeat = GeneratorsExtraConfig.extraGenerators.reactorCasingThermalConductivity.get() * (lastCaseTemperature - biomeAmbientTemp);
            if (Math.abs(caseAirHeat) > HeatAPI.EPSILON) {
                heatCapacitor.handleHeat(-caseAirHeat);
                energyContainer.insert(MathUtils.clampToLong(caseAirHeat * GeneratorsExtraConfig.extraGenerators.reactorThermocoupleEfficiency.get()), Action.EXECUTE, AutomationType.INTERNAL);
            }
        }
    }

    /**
     * Whether the reactor is currently allowed to produce steam. By default a reaction must actually be burning for steam to be generated, as otherwise
     residual casing heat would keep producing polonium containing steam indefinitely after the fuel has run out. Passive power generation is
     intentionally <em>not</em> gated by this, as that behavior is unchanged.
     */
    private boolean canGenerateSteam() {
        return !GeneratorsExtraConfig.extraGenerators.reactorRequireBurningForSteam.get() || isBurning();
    }

    @NotNull
    @Override
    public HeatAPI.HeatTransfer simulate() {
        double environmentTransfer = 0;
        double adjacentTransfer = 0;
        for (ITileHeatHandler source : heatHandlers) {
            HeatAPI.HeatTransfer heatTransfer = source.simulate();
            adjacentTransfer += heatTransfer.adjacentTransfer();
            environmentTransfer += heatTransfer.environmentTransfer();
        }
        return new HeatAPI.HeatTransfer(adjacentTransfer, environmentTransfer);
    }

    public void setLastPlasmaTemp(double temp) {
        lastPlasmaTemperature = temp;
    }

    @ComputerMethod(nameOverride = "getPlasmaTemperature")
    public double getLastPlasmaTemp() {
        return lastPlasmaTemperature;
    }

    @ComputerMethod(nameOverride = "getCaseTemperature")
    public double getLastCaseTemp() {
        return lastCaseTemperature;
    }

    public double getPlasmaTemp() {
        return plasmaTemperature;
    }

    public void setPlasmaTemp(double temp) {
        if (plasmaTemperature != temp) {
            plasmaTemperature = temp;
            markDirty();
        }
    }

    @ComputerMethod
    public int getInjectionRate() {
        return injectionRate;
    }

    public void setInjectionRate(int rate) {
        if (injectionRate != rate) {
            injectionRate = rate;
            //The product no longer fits into an int at high injection rates, and the fluid tank itself is limited to an int capacity.
            maxWater = (long) injectionRate * GeneratorsExtraConfig.extraGenerators.reactorWaterPerInjection.get();
            maxSteam = injectionRate * GeneratorsExtraConfig.extraGenerators.reactorSteamPerInjection.get();
            if (getLevel() != null && !isRemote()) {
               //The fuel tanks shrink with the injection rate, so anything above the new capacity has to go.
               for (IChemicalTank tank : List.of(naquadahTank, uraniumTank, fuelTank)) {
                  if (!tank.isEmpty()) {
                     tank.setStackSize(Math.min(tank.getStored(), tank.getCapacity()), Action.EXECUTE);
                  }
               }
                if (!waterTank.isEmpty()) {
                    waterTank.setStackSize(Math.min(waterTank.getFluidAmount(), waterTank.getCapacity()), Action.EXECUTE);
                }
                if (!steamTank.isEmpty()) {
                    steamTank.setStackSize(Math.min(steamTank.getStored(), steamTank.getCapacity()), Action.EXECUTE);
                }
            }
            markDirty();
        }
    }

    /**
     * 燃料罐的容量。
     * <p>
     * 取配置值与注入速率的<b>较大者</b> —— 燃料罐必须装得下一 tick 的最大燃烧量，
     * 否则燃烧量会被罐子的存量卡住，注入速率设得再大也没用。冷却剂罐和产出罐都是
     * 按注入速率缩放的，燃料罐同理，这样三个罐子和燃烧上限始终是配套的。
     *
     * @return 燃料罐容量（mB）
     */
    public long getMaxFuelTank() {
        return Math.max(GeneratorsExtraConfig.extraGenerators.reactorFuelCapacity.get(), injectionRate);
    }

    public int getMaxWater() {
        //The tank has to hold at least one tick worth of coolant, otherwise the coolant runs out
        //before it can take the heat away and the reactor runs away.
        long demand = requiredCoolantPerTick();
        if (demand > coolantDemand) {
            //The demand only ever grows. A script that changes the fuel or the cooling settings must not
            //shrink the tank below what it already holds, or the tank would end up over its capacity.
            coolantDemand = demand;
        }
        //Mekanism fluid tanks are limited to an int capacity, so anything above that could not be stored anyway.
        return (int) Math.min(Math.max(maxWater, coolantDemand), Integer.MAX_VALUE);
    }

    /**
     * 一 tick 的冷却剂消耗量。
     * <p>
     * 冷却剂罐必须装得下这么多，否则冷却剂一断反应堆就失控过热。空冷开着的时候，外壳散出去的
     * 热有一部分不经过冷却剂，所以冷却剂只承担其中一份。
     *
     * @return 一 tick 的消耗量（mB）
     */
    private long requiredCoolantPerTick() {
        long burn = Math.min(getMaxFuelTank(), MAX_INJECTION);
        double energy = getEffectiveEnergyPerFuel() * burn;
        double waterRatio = GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get();
        double airRatio = effectiveAirConductivity();
        double total = waterRatio + airRatio;
        if (total <= 0) {
           //Nothing heats the case, so there is no coolant to move.
           return 0;
        }
        double share = waterRatio / total;
        return (long) Math.ceil(HeatUtils.getSteamEnergyEfficiency() / HeatUtils.getWaterThermalEnthalpy() * share * energy);
    }

    public long getMaxSteam() {
        return maxSteam;
    }

    @ComputerMethod(nameOverride = "isIgnited", methodDescription = "Checks if a reaction is occurring.")
    public boolean isBurning() {
        return burning;
    }

    public void setBurning(boolean burn) {
        if (burning != burn) {
            burning = burn;
            markDirty();
        }
    }

    public double getCaseTemp() {
        return heatCapacitor.getTemperature();
    }

    @Override
    protected int getMultiblockRedstoneLevel() {
        return MekanismUtils.redstoneLevelFromContents(fuelTank.getStored(), fuelTank.getCapacity());
    }

    @ComputerMethod(methodDescription = "true -> water cooled, false -> air cooled (ignored when air cooling is disabled)")
    public int getMinInjectionRate(boolean active) {
      double k = effectiveWaterRatio(active);
      double caseAirConductivity = effectiveAirConductivity();
      double energyPerFuel = getEffectiveEnergyPerFuel();
     double aMin = burnTemperature * burnRatio * plasmaCaseConductivity * (k + caseAirConductivity) /
             (energyPerFuel * burnRatio * (plasmaCaseConductivity + k + caseAirConductivity) -
                     plasmaCaseConductivity * (k + caseAirConductivity));
      //The energy per fuel may be zero (or low enough to make the formula negative), in which case there is no
      //meaningful minimum injection rate, so clamp the result into the valid range.
      if (aMin <= 0 || !Double.isFinite(aMin)) {
         return MAX_INJECTION;
      }
      return Math.min(MAX_INJECTION, 2 * Mth.ceil(aMin / 2D));
    }

    @ComputerMethod(methodDescription = "true -> water cooled, false -> air cooled (ignored when air cooling is disabled)")
    public double getMaxPlasmaTemperature(boolean active) {
      double k = effectiveWaterRatio(active);
      double caseAirConductivity = effectiveAirConductivity();
      long injectionRate = Math.max(this.injectionRate, lastBurned);
      if (k + caseAirConductivity <= 0) {
         //Neither water nor air can carry the heat away, so there is no stable temperature.
         return 0;
      }
      return injectionRate * getEffectiveEnergyPerFuel() / plasmaCaseConductivity *
              (plasmaCaseConductivity + k + caseAirConductivity) / (k + caseAirConductivity);
    }

    @ComputerMethod(methodDescription = "true -> water cooled, false -> air cooled (ignored when air cooling is disabled)")
    public double getMaxCasingTemperature(boolean active) {
      double k = effectiveWaterRatio(active);
      long injectionRate = Math.max(this.injectionRate, lastBurned);
      if (k + effectiveAirConductivity() <= 0) {
         //Neither water nor air can carry the heat away, so there is no stable temperature.
         return 0;
      }
      return getEffectiveEnergyPerFuel() * injectionRate
              / (k + effectiveAirConductivity());
    }

    @ComputerMethod(methodDescription = "true -> water cooled, false -> air cooled (ignored when air cooling is disabled)")
    public double getIgnitionTemperature(boolean active) {
      double k = effectiveWaterRatio(active);
      double caseAirConductivity = effectiveAirConductivity();
      double energyPerFusionFuel = getEffectiveEnergyPerFuel();
        return burnTemperature * energyPerFusionFuel * burnRatio * (plasmaCaseConductivity + k + caseAirConductivity) /
                (energyPerFusionFuel * burnRatio * (plasmaCaseConductivity + k + caseAirConductivity) - plasmaCaseConductivity * (k + caseAirConductivity));
    }

    public long getPassiveGeneration(boolean active, boolean current) {
        if (!passiveGenerationEnabled()) {
            //Without air cooling the case does not shed heat to the environment, so the thermocouple has nothing to convert.
            return 0;
        }
        double temperature = current ? getLastCaseTemp() : getMaxCasingTemperature(active);
        return MathUtils.clampToLong(GeneratorsExtraConfig.extraGenerators.reactorThermocoupleEfficiency.get() *
                GeneratorsExtraConfig.extraGenerators.reactorCasingThermalConductivity.get() * temperature);
    }

    public long getSteamPerTick(boolean current) {
        double temperature = current ? getLastCaseTemp() : getMaxCasingTemperature(true);
        return MathUtils.clampToLong(HeatUtils.getSteamEnergyEfficiency() * GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get() * temperature / HeatUtils.getWaterThermalEnthalpy());
    }

    private static double getInverseConductionCoefficient() {
        return 1 / GeneratorsExtraConfig.extraGenerators.reactorCasingThermalConductivity.get();
    }

    //Computer related methods
    @ComputerMethod(nameOverride = "setInjectionRate")
    void computerSetInjectionRate(int rate) throws ComputerException {
        if (rate < 0 || rate > MAX_INJECTION) {
            //Validate bounds even though we can clamp
            throw new ComputerException("Injection Rate '%d' is out of range must be an even number between 0 and %d. (Inclusive)", rate, MAX_INJECTION);
        } else if (rate % 2 != 0) {
            //Validate it is even
            throw new ComputerException("Injection Rate '%d' must be an even number between 0 and %d. (Inclusive)", rate, MAX_INJECTION);
        }
        setInjectionRate(rate);
    }

    @ComputerMethod
    long getPassiveGeneration(boolean active) {
        return getPassiveGeneration(active, false);
    }

    @ComputerMethod
    long getProductionRate() {
        return getPassiveGeneration(false, true);
    }
}
