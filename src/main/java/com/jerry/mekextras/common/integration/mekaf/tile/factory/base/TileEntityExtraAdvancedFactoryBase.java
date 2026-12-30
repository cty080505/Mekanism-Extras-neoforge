package com.jerry.mekextras.common.integration.mekaf.tile.factory.base;

import com.jerry.mekaf.common.content.blocktype.IAdvancedFactoryType;
import com.jerry.mekaf.common.tile.IFactoryStyle;
import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.api.mixin.IMixinMachineEnergyContainer;
import com.jerry.mekextras.common.block.attribute.ExtraAttribute;
import com.jerry.mekextras.common.integration.mekaf.capabilities.energy.ExtraAdvancedFactoryEnergyContainer;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraUpgradeUtils;
import com.jerry.mekmm.common.util.MoreMachineUtils;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import lombok.Generated;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.integration.computer.annotation.WrappingComputerMethod;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableInt;
import mekanism.common.inventory.container.sync.SyncableLong;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.lookup.IRecipeLookupHandler;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.registries.MekanismDataComponents;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.tile.prefab.TileEntityRecipeMachine;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.NBTUtils;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponentMap.Builder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class TileEntityExtraAdvancedFactoryBase<RECIPE extends MekanismRecipe<?>, TYPE extends IAdvancedFactoryType<?>>
   extends TileEntityConfigurableMachine
   implements IRecipeLookupHandler<RECIPE>,
   IFactoryStyle {
   protected static final int BASE_TICKS_REQUIRED = 200;
   public static final long MAX_CHEMICAL = 10000L;
   public static final int MAX_FLUID = 10000;
   protected static final int BASE_X = 27;
   protected static final int BASE_X_MULT = 19;
   protected FactoryRecipeCacheLookupMonitor<RECIPE>[] recipeCacheLookupMonitors;
   protected BooleanSupplier[] recheckAllRecipeErrors;
   protected final TileEntityExtraAdvancedFactoryBase.ErrorTracker errorTracker;
   private final boolean[] activeStates;
   protected int upgradeMaxOperations = 1;
   public ExtraFactoryTier tier;
   public final int[] progress;
   private int ticksRequired = 200;
   private int operationsPerTick = 1;
   protected boolean sorting;
   private boolean sortingNeeded = true;
   private long lastUsage = 0L;
   @NotNull
   protected final TYPE type;
   protected ExtraAdvancedFactoryEnergyContainer energyContainer;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getEnergyItem"},
      docPlaceholder = "energy slot"
   )
   protected EnergyInventorySlot energySlot;
   protected IInputHandler<ChemicalStack>[] chemicalInputHandlers;
   protected IOutputHandler<ChemicalStack>[] chemicalOutputHandlers;
   protected IInputHandler<ItemStack>[] itemInputHandlers;
   protected IOutputHandler<ItemStack>[] itemOutputHandlers;
   protected IInputHandler<FluidStack>[] fluidInputHandlers;
   protected IOutputHandler<FluidStack>[] fluidOutputHandlers;

   protected TileEntityExtraAdvancedFactoryBase(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes, TYPE type
   ) {
      super(blockProvider, pos, state);
      this.type = Objects.requireNonNull(type, "IAdvancedFactoryType can not be null.");
      this.configComponent.setupInputConfig(TransmissionType.ENERGY, this.energyContainer);
      this.progress = new int[this.tier.processes];
      this.activeStates = new boolean[this.tier.processes];
      this.recheckAllRecipeErrors = new BooleanSupplier[this.tier.processes];

      for (int i = 0; i < this.recheckAllRecipeErrors.length; i++) {
         this.recheckAllRecipeErrors[i] = TileEntityRecipeMachine.shouldRecheckAllErrors(this);
      }

      this.errorTracker = new TileEntityExtraAdvancedFactoryBase.ErrorTracker(errorTypes, globalErrorTypes, this.tier.processes);
      this.ticksRequired = this.getBaseTicksRequired();
   }

   public int getBaseTicksRequired() {
      return 200;
   }

   protected IContentsListener markAllMonitorsChanged(IContentsListener listener) {
      return () -> {
         listener.onContentsChanged();

         for (FactoryRecipeCacheLookupMonitor<RECIPE> cacheLookupMonitor : this.recipeCacheLookupMonitors) {
            cacheLookupMonitor.onChange();
         }
      };
   }

   protected void presetVariables() {
      super.presetVariables();
      this.tier = ExtraAttribute.getAdvancedTier(this.getBlockHolder(), ExtraFactoryTier.class);
      Runnable setSortingNeeded = () -> this.sortingNeeded = true;
      this.recipeCacheLookupMonitors = new FactoryRecipeCacheLookupMonitor[this.tier.processes];

      for (int i = 0; i < this.recipeCacheLookupMonitors.length; i++) {
         this.recipeCacheLookupMonitors[i] = new FactoryRecipeCacheLookupMonitor(this, i, setSortingNeeded);
      }
   }

   @Nullable
   public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
      ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
      this.addTanks(builder, listener, () -> {
         listener.onContentsChanged();
         this.sortingNeeded = true;
      });
      return builder.build();
   }

   @NotNull
   protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
      EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
      builder.addContainer(this.energyContainer = ExtraAdvancedFactoryEnergyContainer.input(this, () -> {
         listener.onContentsChanged();

         for (FactoryRecipeCacheLookupMonitor<RECIPE> cacheLookupMonitor : this.recipeCacheLookupMonitors) {
            cacheLookupMonitor.unpause();
         }
      }));
      return builder.build();
   }

   @NotNull
   protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
      InventorySlotHelper builder = InventorySlotHelper.forSideWithConfig(this);
      this.addSlots(builder, listener, () -> {
         listener.onContentsChanged();
         this.sortingNeeded = true;
      });
      builder.addSlot(this.energySlot = EnergyInventorySlot.fillOrConvert(this.energyContainer, this::getLevel, listener, 7, 13));
      return builder.build();
   }

   protected abstract void addTanks(ChemicalTankHelper var1, IContentsListener var2, IContentsListener var3);

   protected abstract void addSlots(InventorySlotHelper var1, IContentsListener var2, IContentsListener var3);

   public int getXPos(int index) {
      return 27 + index * 19;
   }

   public IChemicalTank getChemicalTankBar() {
      return null;
   }

   @Nullable
   protected IInventorySlot getExtraSlot() {
      return null;
   }

   public TYPE getAdvancedFactoryType() {
      return this.type;
   }

   public long getRecipeEnergyRequired() {
      return 0L;
   }

   protected boolean onUpdateServer() {
      boolean sendUpdatePacket = super.onUpdateServer();
      this.energySlot.fillContainerOrConvert();
      this.handleSecondaryFuel();
      if (this.sortingNeeded && this.isSorting()) {
         this.sortingNeeded = false;
         this.sortInventoryOrTank();
      } else if (!this.sortingNeeded && CommonWorldTickHandler.flushTagAndRecipeCaches) {
         this.sortingNeeded = true;
      }

      long prev = this.energyContainer.getEnergy();

      for (int i = 0; i < this.recipeCacheLookupMonitors.length; i++) {
         if (!this.recipeCacheLookupMonitors[i].updateAndProcess()) {
            this.activeStates[i] = false;
         }
      }

      boolean isActive = false;

      for (boolean state : this.activeStates) {
         if (state) {
            isActive = true;
            break;
         }
      }

      this.setActive(isActive);
      this.lastUsage = isActive ? prev - this.energyContainer.getEnergy() : 0L;
      return sendUpdatePacket;
   }

   @Nullable
   protected CachedRecipe<RECIPE> getCachedRecipe(int cacheIndex) {
      return this.recipeCacheLookupMonitors[cacheIndex].getCachedRecipe(cacheIndex);
   }

   public BooleanSupplier getWarningCheck(RecipeError error, int processIndex) {
      return this.errorTracker.getWarningCheck(error, processIndex);
   }

   public void clearRecipeErrors(int cacheIndex) {
      Arrays.fill(this.errorTracker.trackedErrors[cacheIndex], false);
   }

   protected void setActiveState(boolean state, int cacheIndex) {
      this.activeStates[cacheIndex] = state;
   }

   protected void handleSecondaryFuel() {
   }

   public int getProgress(int cacheIndex) {
      return this.progress[cacheIndex];
   }

   public int getSavedOperatingTicks(int cacheIndex) {
      return this.getProgress(cacheIndex);
   }

   public double getScaledProgress(int i, int process) {
      return (double)this.getProgress(process) * (double)i / (double)this.ticksRequired;
   }

   public void toggleSorting() {
      this.sorting = !this.isSorting();
      this.markForSave();
   }

   @ComputerMethod(
      nameOverride = "isAutoSortEnabled"
   )
   public boolean isSorting() {
      return this.sorting;
   }

   @ComputerMethod(
      nameOverride = "getEnergyUsage",
      methodDescription = "Get the energy used in the last tick by the machine"
   )
   public long getLastUsage() {
      return this.lastUsage;
   }

   @ComputerMethod(
      methodDescription = "Total number of ticks it takes currently for the recipe to complete"
   )
   public int getTicksRequired() {
      return this.upgradeComponent.isUpgradeInstalled(ExtraUpgrade.CREATIVE) ? 0 : this.ticksRequired;
   }

   public int getChemicalTicksRequired() {
      return this.ticksRequired;
   }

   public void loadAdditional(@NotNull CompoundTag nbt, @NotNull Provider provider) {
      super.loadAdditional(nbt, provider);
      if (nbt.contains("progress", 11)) {
         int[] savedProgress = nbt.getIntArray("progress");
         if (this.tier.processes != savedProgress.length) {
            Arrays.fill(this.progress, 0);
         }

         for (int i = 0; i < this.tier.processes && i < savedProgress.length; i++) {
            this.progress[i] = savedProgress[i];
         }
      }
   }

   public void saveAdditional(@NotNull CompoundTag nbtTags, @NotNull Provider provider) {
      super.saveAdditional(nbtTags, provider);
      nbtTags.putIntArray("progress", Arrays.copyOf(this.progress, this.progress.length));
   }

   public void writeSustainedData(Provider provider, CompoundTag data) {
      super.writeSustainedData(provider, data);
      data.putBoolean("sorting", this.isSorting());
   }

   public void readSustainedData(Provider provider, @NotNull CompoundTag data) {
      super.readSustainedData(provider, data);
      NBTUtils.setBooleanIfPresent(data, "sorting", value -> this.sorting = value);
   }

   protected void collectImplicitComponents(@NotNull Builder builder) {
      super.collectImplicitComponents(builder);
      builder.set(MekanismDataComponents.SORTING, this.isSorting());
   }

   protected void applyImplicitComponents(@NotNull DataComponentInput input) {
      super.applyImplicitComponents(input);
      this.sorting = (Boolean)input.getOrDefault(MekanismDataComponents.SORTING, this.sorting);
   }

   public void recalculateUpgrades(Upgrade upgrade) {
      ((IMixinMachineEnergyContainer)this.getEnergyContainer()).mekextras$extraRecalculateUpgrades(upgrade);
      if (upgrade == Upgrade.SPEED) {
         int baseTicks = this.getBaseTicksRequired();
         this.ticksRequired = MekanismUtils.getTicks(this, baseTicks);
         this.operationsPerTick = MekanismUtils.getOperationsPerTick(this, baseTicks, this.upgradeMaxOperations);
      } else if (upgrade == ExtraUpgrade.STACK) {
         this.upgradeMaxOperations = (int)Math.pow(2.0, (double)this.upgradeComponent.getUpgrades(ExtraUpgrade.STACK));
         this.operationsPerTick = MekanismUtils.getOperationsPerTick(this, this.getBaseTicksRequired(), this.upgradeMaxOperations);
      }
   }

   @NotNull
   public List<Component> getInfo(@NotNull Upgrade upgrade) {
      List<Component> ret = UpgradeUtils.getMultScaledInfo(this, upgrade);
      return ExtraUpgradeUtils.getExpScaledInfo(ret, this, upgrade);
   }

   public boolean isConfigurationDataCompatible(Block blockType) {
      return super.isConfigurationDataCompatible(blockType) || MoreMachineUtils.isSameAFTypeFactory(this.getBlockHolder(), blockType);
   }

   public boolean hasExtraResourceBar() {
      return false;
   }

   public void addContainerTrackers(MekanismContainer container) {
      super.addContainerTrackers(container);
      container.trackArray(this.progress);
      this.errorTracker.track(container);
      container.track(SyncableLong.create(this::getLastUsage, value -> this.lastUsage = value));
      container.track(SyncableBoolean.create(this::isSorting, value -> this.sorting = value));
      container.track(SyncableInt.create(this::getTicksRequired, value -> this.ticksRequired = value));
   }

   protected void validateValidProcess(int process) throws ComputerException {
      if (process < 0 || process >= this.progress.length) {
         throw new ComputerException(
            "Process: '%d' is out of bounds, as this factory only has '%d' processes (zero indexed).", new Object[]{process, this.progress.length}
         );
      }
   }

   @ComputerMethod(
      requiresPublicSecurity = true
   )
   void setAutoSort(boolean enabled) throws ComputerException {
      this.validateSecurityIsPublic();
      if (this.sorting != enabled) {
         this.sorting = enabled;
         this.markForSave();
      }
   }

   @ComputerMethod
   int getRecipeProgress(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.getProgress(process);
   }

   protected abstract void sortInventoryOrTank();

   @Generated
   public void setTicksRequired(int ticksRequired) {
      this.ticksRequired = ticksRequired;
   }

   @Generated
   public void setOperationsPerTick(int operationsPerTick) {
      this.operationsPerTick = operationsPerTick;
   }

   @Generated
   public int getOperationsPerTick() {
      return this.operationsPerTick;
   }

   @Generated
   public ExtraAdvancedFactoryEnergyContainer getEnergyContainer() {
      return this.energyContainer;
   }

   protected static class ErrorTracker {
      private final List<RecipeError> errorTypes;
      private final IntSet globalTypes;
      private final boolean[][] trackedErrors;
      private final int processes;

      public ErrorTracker(List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes, int processes) {
         this.errorTypes = List.copyOf(errorTypes);
         this.globalTypes = new IntArraySet(globalErrorTypes.size());

         for (int i = 0; i < this.errorTypes.size(); i++) {
            RecipeError error = this.errorTypes.get(i);
            if (globalErrorTypes.contains(error)) {
               this.globalTypes.add(i);
            }
         }

         this.processes = processes;
         this.trackedErrors = new boolean[this.processes][];
         int errors = this.errorTypes.size();

         for (int ix = 0; ix < this.trackedErrors.length; ix++) {
            this.trackedErrors[ix] = new boolean[errors];
         }
      }

      private void track(MekanismContainer container) {
         container.trackArray(this.trackedErrors);
      }

      public void onErrorsChanged(Set<RecipeError> errors, int processIndex) {
         boolean[] processTrackedErrors = this.trackedErrors[processIndex];

         for (int i = 0; i < processTrackedErrors.length; i++) {
            processTrackedErrors[i] = errors.contains(this.errorTypes.get(i));
         }
      }

      private BooleanSupplier getWarningCheck(RecipeError error, int processIndex) {
         if (processIndex >= 0 && processIndex < this.processes) {
            int errorIndex = this.errorTypes.indexOf(error);
            if (errorIndex >= 0) {
               if (this.globalTypes.contains(errorIndex)) {
                  return () -> {
                     for (boolean[] tracked : this.trackedErrors) {
                        if (tracked[errorIndex]) {
                           return true;
                        }
                     }

                     return false;
                  };
               }

               return () -> this.trackedErrors[processIndex][errorIndex];
            }
         }

         return () -> false;
      }
   }
}
