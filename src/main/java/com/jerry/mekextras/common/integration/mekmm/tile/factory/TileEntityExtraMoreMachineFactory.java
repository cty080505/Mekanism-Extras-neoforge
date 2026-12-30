package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.api.mixin.IMixinMachineEnergyContainer;
import com.jerry.mekextras.common.block.attribute.ExtraAttribute;
import com.jerry.mekextras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryInputInventorySlot;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraUpgradeUtils;
import com.jerry.mekmm.common.block.attribute.MoreMachineAttributeFactoryType;
import com.jerry.mekmm.common.content.blocktype.MoreMachineFactoryType;
import com.jerry.mekmm.common.util.MoreMachineUtils;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.BooleanSupplier;
import java.util.function.ToIntBiFunction;
import lombok.Generated;
import mekanism.api.Action;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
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
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.tile.prefab.TileEntityRecipeMachine;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.upgrade.MachineUpgradeData;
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
import net.neoforged.neoforge.common.util.ItemStackMap;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class TileEntityExtraMoreMachineFactory<RECIPE extends MekanismRecipe<?>>
   extends TileEntityConfigurableMachine
   implements IRecipeLookupHandler<RECIPE> {
   protected static final int BASE_TICKS_REQUIRED = 200;
   protected static final int BASE_X = 27;
   protected static final int BASE_X_MULT = 19;
   protected FactoryRecipeCacheLookupMonitor<RECIPE>[] recipeCacheLookupMonitors;
   protected BooleanSupplier[] recheckAllRecipeErrors;
   protected final TileEntityExtraMoreMachineFactory.ErrorTracker errorTracker;
   private final boolean[] activeStates;
   protected TileEntityExtraMoreMachineFactory.ProcessInfo[] processInfoSlots;
   protected int upgradeMaxOperations = 1;
   public ExtraFactoryTier tier;
   public final int[] progress;
   private int ticksRequired = 200;
   private int operationsPerTick = 1;
   private boolean sorting;
   private boolean sortingNeeded = true;
   private long lastUsage = 0L;
   @NotNull
   protected final MoreMachineFactoryType type;
   protected MachineEnergyContainer<TileEntityExtraMoreMachineFactory<?>> energyContainer;
   protected final List<IInventorySlot> inputSlots;
   protected final List<IInventorySlot> outputSlots;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getEnergyItem"},
      docPlaceholder = "energy slot"
   )
   EnergyInventorySlot energySlot;

   protected TileEntityExtraMoreMachineFactory(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes
   ) {
      super(blockProvider, pos, state);
      this.type = ((MoreMachineAttributeFactoryType)Attribute.getOrThrow(blockProvider, MoreMachineAttributeFactoryType.class)).getMoreMachineFactoryType();
      this.inputSlots = new ArrayList<>();
      this.outputSlots = new ArrayList<>();

      for (TileEntityExtraMoreMachineFactory.ProcessInfo info : this.processInfoSlots) {
         this.inputSlots.add(info.inputSlot());
         this.outputSlots.add(info.outputSlot());
         if (info.secondaryOutputSlot() != null) {
            this.outputSlots.add(info.secondaryOutputSlot());
         }
      }

      if (this.defaultsIOConfig()) {
         this.configComponent.setupItemIOConfig(this.inputSlots, this.outputSlots, this.energySlot, false);
      }

      IInventorySlot extraSlot = this.getExtraSlot();
      if (extraSlot != null) {
         ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
         if (itemConfig != null) {
            itemConfig.addSlotInfo(DataType.EXTRA, new InventorySlotInfo(true, true, new IInventorySlot[]{extraSlot}));
         }
      }

      this.configComponent.setupInputConfig(TransmissionType.ENERGY, this.energyContainer);
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent.setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM});
      this.progress = new int[this.tier.processes];
      this.activeStates = new boolean[this.tier.processes];
      this.recheckAllRecipeErrors = new BooleanSupplier[this.tier.processes];

      for (int i = 0; i < this.recheckAllRecipeErrors.length; i++) {
         this.recheckAllRecipeErrors[i] = TileEntityRecipeMachine.shouldRecheckAllErrors(this);
      }

      this.errorTracker = new TileEntityExtraMoreMachineFactory.ErrorTracker(errorTypes, globalErrorTypes, this.tier.processes);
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

   @NotNull
   protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
      EnergyContainerHelper builder = EnergyContainerHelper.forSideWithConfig(this);
      builder.addContainer(this.energyContainer = MachineEnergyContainer.input(this, () -> {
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

   protected abstract void addSlots(InventorySlotHelper var1, IContentsListener var2, IContentsListener var3);

   public int getXPos(int index) {
      return 27 + index * 19;
   }

   @Nullable
   protected IInventorySlot getExtraSlot() {
      return null;
   }

   protected boolean defaultsIOConfig() {
      return true;
   }

   public MoreMachineFactoryType getMMFactoryType() {
      return this.type;
   }

   protected boolean onUpdateServer() {
      boolean sendUpdatePacket = super.onUpdateServer();
      this.energySlot.fillContainerOrConvert();
      this.handleSecondaryFuel();
      if (this.sortingNeeded && this.isSorting()) {
         this.sortingNeeded = false;
         this.sortInventory();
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

   public boolean inputProducesOutput(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot, boolean updateCache
   ) {
      return outputSlot.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputSlot, secondaryOutputSlot, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected abstract boolean isCachedRecipeValid(@Nullable CachedRecipe<RECIPE> var1, @NotNull ItemStack var2);

   @Nullable
   protected RECIPE getRecipeForInput(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot, boolean updateCache
   ) {
      if (!CommonWorldTickHandler.flushTagAndRecipeCaches) {
         CachedRecipe<RECIPE> cached = this.getCachedRecipe(process);
         if (this.isCachedRecipeValid(cached, fallbackInput)) {
            return (RECIPE)cached.getRecipe();
         }
      }

      RECIPE foundRecipe = this.findRecipe(process, fallbackInput, outputSlot, secondaryOutputSlot);
      if (foundRecipe == null) {
         return null;
      } else {
         if (updateCache) {
            this.recipeCacheLookupMonitors[process].updateCachedRecipe(foundRecipe);
         }

         return foundRecipe;
      }
   }

   @Nullable
   protected abstract RECIPE findRecipe(int var1, @NotNull ItemStack var2, @NotNull IInventorySlot var3, @Nullable IInventorySlot var4);

   protected abstract int getNeededInput(RECIPE var1, ItemStack var2);

   @Nullable
   private CachedRecipe<RECIPE> getCachedRecipe(int cacheIndex) {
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

   public abstract boolean isItemValidForSlot(@NotNull ItemStack var1);

   public abstract boolean isValidInputItem(@NotNull ItemStack var1);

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
         this.ticksRequired = MekanismUtils.getTicks(this, 200);
         this.operationsPerTick = MekanismUtils.getOperationsPerTick(this, 200, this.upgradeMaxOperations);
      } else if (upgrade == ExtraUpgrade.STACK) {
         this.upgradeMaxOperations = (int)Math.pow(2.0, (double)this.upgradeComponent.getUpgrades(ExtraUpgrade.STACK));
         this.operationsPerTick = MekanismUtils.getOperationsPerTick(this, 200, this.upgradeMaxOperations);
      }
   }

   @NotNull
   public List<Component> getInfo(@NotNull Upgrade upgrade) {
      List<Component> ret = UpgradeUtils.getMultScaledInfo(this, upgrade);
      return ExtraUpgradeUtils.getExpScaledInfo(ret, this, upgrade);
   }

   public boolean isConfigurationDataCompatible(Block blockType) {
      return super.isConfigurationDataCompatible(blockType) || MoreMachineUtils.isSameMMTypeFactory(this.getBlockHolder(), blockType);
   }

   public boolean hasSecondaryResourceBar() {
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

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof MachineUpgradeData data) {
         this.redstone = data.redstone;
         this.setControlType(data.controlType);
         this.getEnergyContainer().setEnergy(data.energyContainer.getEnergy());
         this.sorting = data.sorting;
         this.energySlot.deserializeNBT(provider, data.energySlot.serializeNBT(provider));
         System.arraycopy(data.progress, 0, this.progress, 0, data.progress.length);

         for (int i = 0; i < data.inputSlots.size(); i++) {
            this.inputSlots.get(i).deserializeNBT(provider, ((IInventorySlot)data.inputSlots.get(i)).serializeNBT(provider));
         }

         for (int i = 0; i < data.outputSlots.size(); i++) {
            this.outputSlots.get(i).setStack(((IInventorySlot)data.outputSlots.get(i)).getStack());
         }

         for (ITileComponent component : this.getComponents()) {
            component.read(data.components, provider);
         }
      } else {
         super.parseUpgradeData(provider, upgradeData);
      }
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

   @ComputerMethod
   ItemStack getInput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].inputSlot().getStack();
   }

   @ComputerMethod
   ItemStack getOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].outputSlot().getStack();
   }

   private void sortInventory() {
      Map<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> processes = ItemStackMap.createTypeAndTagMap();
      List<TileEntityExtraMoreMachineFactory.ProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraMoreMachineFactory.ProcessInfo processInfo : this.processInfoSlots) {
         IInventorySlot inputSlot = processInfo.inputSlot();
         if (inputSlot.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ItemStack inputStack = inputSlot.getStack();
            TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE> recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraMoreMachineFactory.RecipeProcessInfo<>()
            );
            recipeProcessInfo.processes.add(processInfo);
            recipeProcessInfo.totalCount = recipeProcessInfo.totalCount + inputStack.getCount();
            if (recipeProcessInfo.lazyMinPerSlot == null && !CommonWorldTickHandler.flushTagAndRecipeCaches) {
               CachedRecipe<RECIPE> cachedRecipe = this.getCachedRecipe(processInfo.process());
               if (this.isCachedRecipeValid(cachedRecipe, inputStack)) {
                  recipeProcessInfo.item = inputStack;
                  recipeProcessInfo.recipe = (RECIPE)cachedRecipe.getRecipe();
                  recipeProcessInfo.lazyMinPerSlot = (info, factory) -> factory.getNeededInput(info.recipe, (ItemStack)info.item);
               }
            }
         }
      }

      if (!processes.isEmpty()) {
         for (Entry<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
            TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerSlot == null) {
               recipeProcessInfo.item = entry.getKey();
               recipeProcessInfo.lazyMinPerSlot = (info, factory) -> {
                  ItemStack item = (ItemStack)info.item;
                  ItemStack largerInput = item.copyWithCount(Math.min(item.getMaxStackSize() * 8 << this.tier.ordinal(), info.totalCount));
                  TileEntityExtraMoreMachineFactory.ProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(
                     processInfox.process(), largerInput, processInfox.outputSlot(), processInfox.secondaryOutputSlot(), true
                  );
                  return info.recipe != null ? factory.getNeededInput(info.recipe, largerInput) : 1;
               };
            }
         }

         if (!emptyProcesses.isEmpty()) {
            this.addEmptySlotsAsTargets(processes, emptyProcesses);
         }

         this.distributeItems(processes);
      }
   }

   private void addEmptySlotsAsTargets(
      Map<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> processes, List<TileEntityExtraMoreMachineFactory.ProcessInfo> emptyProcesses
   ) {
      for (Entry<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         int minPerSlot = recipeProcessInfo.getMinPerSlot(this);
         int maxSlots = recipeProcessInfo.totalCount / minPerSlot;
         if (maxSlots > 1) {
            int processCount = recipeProcessInfo.processes.size();
            if (maxSlots > processCount) {
               ItemStack sourceStack = entry.getKey();
               int emptyToAdd = maxSlots - processCount;
               int added = 0;
               List<TileEntityExtraMoreMachineFactory.ProcessInfo> toRemove = new ArrayList<>();
               Iterator var13 = emptyProcesses.iterator();

               while (true) {
                  if (var13.hasNext()) {
                     TileEntityExtraMoreMachineFactory.ProcessInfo emptyProcess = (TileEntityExtraMoreMachineFactory.ProcessInfo)var13.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputSlot(), emptyProcess.secondaryOutputSlot(), true)) {
                        continue;
                     }

                     recipeProcessInfo.processes.add(emptyProcess);
                     toRemove.add(emptyProcess);
                     if (++added < emptyToAdd) {
                        continue;
                     }
                  }

                  emptyProcesses.removeAll(toRemove);
                  if (emptyProcesses.isEmpty()) {
                     return;
                  }
                  break;
               }
            }
         }
      }
   }

   private void distributeItems(Map<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> processes) {
      for (Entry<ItemStack, TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         int processCount = recipeProcessInfo.processes.size();
         if (processCount != 1) {
            ItemStack item = entry.getKey();
            int maxStackSize = item.getMaxStackSize() * 8 << this.tier.ordinal();
            int numberPerSlot = recipeProcessInfo.totalCount / processCount;
            if (numberPerSlot != maxStackSize) {
               int remainder = recipeProcessInfo.totalCount % processCount;
               int minPerSlot = recipeProcessInfo.getMinPerSlot(this);
               if (minPerSlot > 1) {
                  int perSlotRemainder = numberPerSlot % minPerSlot;
                  if (perSlotRemainder > 0) {
                     numberPerSlot -= perSlotRemainder;
                     remainder += perSlotRemainder * processCount;
                  }

                  if (numberPerSlot + minPerSlot > maxStackSize) {
                     minPerSlot = maxStackSize - numberPerSlot;
                  }
               }

               for (int i = 0; i < processCount; i++) {
                  TileEntityExtraMoreMachineFactory.ProcessInfo processInfo = recipeProcessInfo.processes.get(i);
                  ExtraMoreMachineFactoryInputInventorySlot inputSlot = processInfo.inputSlot();
                  int sizeForSlot = numberPerSlot;
                  if (remainder > 0) {
                     if (remainder > minPerSlot) {
                        sizeForSlot = numberPerSlot + minPerSlot;
                        remainder -= minPerSlot;
                     } else {
                        sizeForSlot = numberPerSlot + remainder;
                        remainder = 0;
                     }
                  }

                  if (inputSlot.isEmpty()) {
                     if (sizeForSlot > 0) {
                        inputSlot.setStackUnchecked(item.copyWithCount(sizeForSlot));
                     }
                  } else if (sizeForSlot == 0) {
                     inputSlot.setEmpty();
                  } else if (inputSlot.getCount() != sizeForSlot) {
                     MekanismUtils.logMismatchedStackSize((long)sizeForSlot, (long)inputSlot.setStackSize(sizeForSlot, Action.EXECUTE));
                  }
               }
            }
         }
      }
   }

   @Generated
   public int getOperationsPerTick() {
      return this.operationsPerTick;
   }

   @Generated
   public MachineEnergyContainer<TileEntityExtraMoreMachineFactory<?>> getEnergyContainer() {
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

   public static record ProcessInfo(
      int process,
      @NotNull ExtraMoreMachineFactoryInputInventorySlot inputSlot,
      @NotNull IInventorySlot outputSlot,
      @Nullable IInventorySlot secondaryOutputSlot
   ) {
   }

   private static class RecipeProcessInfo<RECIPE extends MekanismRecipe<?>> {
      private final List<TileEntityExtraMoreMachineFactory.ProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraMoreMachineFactory.RecipeProcessInfo<RECIPE>, TileEntityExtraMoreMachineFactory<RECIPE>> lazyMinPerSlot;
      private Object item;
      private RECIPE recipe;
      private int minPerSlot = 1;
      private int totalCount;

      public int getMinPerSlot(TileEntityExtraMoreMachineFactory<RECIPE> factory) {
         if (this.lazyMinPerSlot != null) {
            this.minPerSlot = Math.max(1, this.lazyMinPerSlot.applyAsInt(this, factory));
            this.lazyMinPerSlot = null;
         }

         return this.minPerSlot;
      }
   }
}
