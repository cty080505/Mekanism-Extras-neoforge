package com.jerry.mekextras.common.integration.mekaf.tile.factory.base;

import com.jerry.mekaf.common.content.blocktype.IAdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.ChemicalToItemUpgradeData;
import com.jerry.mekextras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryOutputInventorySlot;
import com.jerry.mekmm.common.util.ChemicalStackMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.ToIntBiFunction;
import mekanism.api.Action;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.recipes.outputs.OutputHelper;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class TileEntityExtraChemicalToItemFactory<RECIPE extends MekanismRecipe<?>, TYPE extends IAdvancedFactoryType<?>>
   extends TileEntityExtraAdvancedFactoryBase<RECIPE, TYPE> {
   protected TileEntityExtraChemicalToItemFactory.CIProcessInfo[] processInfoSlots;
   public ExtraAdvancedFactoryOutputInventorySlot[] outputSlot;
   public IChemicalTank[] inputTank;
   public List<IChemicalTank> inputChemicalTanks = new ArrayList<>();
   public List<IInventorySlot> outputItemSlots = new ArrayList<>();

   protected TileEntityExtraChemicalToItemFactory(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes, TYPE type
   ) {
      super(blockProvider, pos, state, errorTypes, globalErrorTypes, type);
      this.processInfoSlots = new TileEntityExtraChemicalToItemFactory.CIProcessInfo[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         this.processInfoSlots[i] = new TileEntityExtraChemicalToItemFactory.CIProcessInfo(i, this.inputTank[i], this.outputSlot[i]);
      }

      for (TileEntityExtraChemicalToItemFactory.CIProcessInfo info : this.processInfoSlots) {
         this.inputChemicalTanks.add(info.inputTank());
         this.outputItemSlots.add(info.outputSlot());
      }

      this.configComponent.setupItemIOConfig(Collections.emptyList(), this.outputItemSlots, this.energySlot, false);
      ConfigInfo chemicalConfig = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (chemicalConfig != null) {
         chemicalConfig.addSlotInfo(DataType.INPUT, new ChemicalSlotInfo(true, false, this.inputChemicalTanks));
      }
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.inputTank = new IChemicalTank[this.tier.processes];
      this.chemicalInputHandlers = new IInputHandler[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         int index = i;
         this.inputTank[i] = BasicChemicalTank.inputModern(
            10000L * (long)this.tier.processes,
            this::isValidInputChemical,
            stack -> this.isChemicalValidForTank(stack) && this.inputProducesOutput(index, stack, this.outputSlot[index], false),
            this.recipeCacheLookupMonitors[index]
         );
         builder.addTank(this.inputTank[i]);
         this.chemicalInputHandlers[i] = InputHelper.getInputHandler(this.inputTank[i], RecipeError.NOT_ENOUGH_INPUT);
      }
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.outputSlot = new ExtraAdvancedFactoryOutputInventorySlot[this.tier.processes];
      this.itemOutputHandlers = new IOutputHandler[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<RECIPE> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         int index = i;
         this.outputSlot[i] = ExtraAdvancedFactoryOutputInventorySlot.at(this, updateSortingAndUnpause, this.getXPos(i), 70);
         ((ExtraAdvancedFactoryOutputInventorySlot)builder.addSlot(this.outputSlot[i]))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, index)));
         this.itemOutputHandlers[i] = OutputHelper.getOutputHandler(this.outputSlot[i], RecipeError.NOT_ENOUGH_OUTPUT_SPACE);
      }
   }

   public int UpperTankCount() {
      return 1;
   }

   public int getTankCount() {
      return 1;
   }

   public boolean inputProducesOutput(int process, @NotNull ChemicalStack fallbackInput, @NotNull IInventorySlot outputSlot, boolean updateCache) {
      return outputSlot.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputSlot, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected abstract boolean isCachedRecipeValid(@Nullable CachedRecipe<RECIPE> var1, @NotNull ChemicalStack var2);

   @Nullable
   protected RECIPE getRecipeForInput(int process, @NotNull ChemicalStack fallbackInput, @NotNull IInventorySlot outputSlot, boolean updateCache) {
      if (!CommonWorldTickHandler.flushTagAndRecipeCaches) {
         CachedRecipe<RECIPE> cached = this.getCachedRecipe(process);
         if (this.isCachedRecipeValid(cached, fallbackInput)) {
            return (RECIPE)cached.getRecipe();
         }
      }

      RECIPE foundRecipe = this.findRecipe(process, fallbackInput, outputSlot);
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
   protected abstract RECIPE findRecipe(int var1, @NotNull ChemicalStack var2, @NotNull IInventorySlot var3);

   public abstract boolean isChemicalValidForTank(@NotNull ChemicalStack var1);

   public abstract boolean isValidInputChemical(@NotNull ChemicalStack var1);

   protected abstract int getNeededInput(RECIPE var1, ChemicalStack var2);

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof ChemicalToItemUpgradeData data) {
         this.redstone = data.redstone;
         this.setControlType(data.controlType);
         this.getEnergyContainer().setEnergy(data.energyContainer.getEnergy());
         this.sorting = data.sorting;
         this.energySlot.deserializeNBT(provider, data.energySlot.serializeNBT(provider));
         System.arraycopy(data.progress, 0, this.progress, 0, data.progress.length);

         for (int i = 0; i < data.inputTanks.size(); i++) {
            this.inputChemicalTanks.get(i).deserializeNBT(provider, ((IChemicalTank)data.inputTanks.get(i)).serializeNBT(provider));
         }

         for (int i = 0; i < data.outputSlots.size(); i++) {
            this.outputItemSlots.get(i).setStack(((IInventorySlot)data.outputSlots.get(i)).getStack());
         }

         for (ITileComponent component : this.getComponents()) {
            component.read(data.components, provider);
         }
      } else {
         super.parseUpgradeData(provider, upgradeData);
      }
   }

   @ComputerMethod
   ChemicalStack getInput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].inputTank().getStack();
   }

   @ComputerMethod
   IChemicalTank getInputTank(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.inputTank[process];
   }

   @ComputerMethod
   ItemStack getOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].outputSlot().getStack();
   }

   @Override
   protected void sortInventoryOrTank() {
      Map<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> processes = ChemicalStackMap.createTypeAndComponentsMap();
      List<TileEntityExtraChemicalToItemFactory.CIProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraChemicalToItemFactory.CIProcessInfo processInfo : this.processInfoSlots) {
         IChemicalTank inputTank = processInfo.inputTank();
         if (inputTank.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ChemicalStack inputStack = inputTank.getStack();
            TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE> recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<>()
            );
            recipeProcessInfo.processes.add(processInfo);
            recipeProcessInfo.totalCount = recipeProcessInfo.totalCount + inputStack.getAmount();
            if (recipeProcessInfo.lazyMinPerTank == null && !CommonWorldTickHandler.flushTagAndRecipeCaches) {
               CachedRecipe<RECIPE> cachedRecipe = this.getCachedRecipe(processInfo.process());
               if (this.isCachedRecipeValid(cachedRecipe, inputStack)) {
                  recipeProcessInfo.chemical = inputStack;
                  recipeProcessInfo.recipe = (RECIPE)cachedRecipe.getRecipe();
                  recipeProcessInfo.lazyMinPerTank = (info, factory) -> factory.getNeededInput(info.recipe, (ChemicalStack)info.chemical);
               }
            }
         }
      }

      if (!processes.isEmpty()) {
         for (Entry<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
            TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerTank == null) {
               recipeProcessInfo.chemical = entry.getKey();
               recipeProcessInfo.lazyMinPerTank = (info, factory) -> {
                  ChemicalStack item = (ChemicalStack)info.chemical;
                  ChemicalStack largerInput = item.copyWithAmount(Math.min(10000L * (long)this.tier.processes, info.totalCount));
                  TileEntityExtraChemicalToItemFactory.CIProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(processInfox.process(), largerInput, processInfox.outputSlot(), true);
                  return info.recipe != null ? factory.getNeededInput(info.recipe, largerInput) : 1;
               };
            }
         }

         if (!emptyProcesses.isEmpty()) {
            this.addEmptyTanksAsTargets(processes, emptyProcesses);
         }

         this.distributeItems(processes);
      }
   }

   protected void addEmptyTanksAsTargets(
      Map<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> processes,
      List<TileEntityExtraChemicalToItemFactory.CIProcessInfo> emptyProcesses
   ) {
      for (Entry<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         long minPerTank = recipeProcessInfo.getMinPerTank(this);
         long maxTanks = recipeProcessInfo.totalCount / minPerTank;
         if (maxTanks > 1L) {
            int processAmount = recipeProcessInfo.processes.size();
            if (maxTanks > (long)processAmount) {
               ChemicalStack sourceStack = entry.getKey();
               long emptyToAdd = maxTanks - (long)processAmount;
               int added = 0;
               List<TileEntityExtraChemicalToItemFactory.CIProcessInfo> toRemove = new ArrayList<>();
               Iterator var16 = emptyProcesses.iterator();

               while (true) {
                  if (var16.hasNext()) {
                     TileEntityExtraChemicalToItemFactory.CIProcessInfo emptyProcess = (TileEntityExtraChemicalToItemFactory.CIProcessInfo)var16.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputSlot(), true)) {
                        continue;
                     }

                     recipeProcessInfo.processes.add(emptyProcess);
                     toRemove.add(emptyProcess);
                     if ((long)(++added) < emptyToAdd) {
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

   protected void distributeItems(Map<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> processes) {
      for (Entry<ChemicalStack, TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         long processAmount = (long)recipeProcessInfo.processes.size();
         if (processAmount != 1L) {
            ChemicalStack item = entry.getKey();
            long maxAmount = 10000L * (long)this.tier.processes;
            long numberPerTank = recipeProcessInfo.totalCount / processAmount;
            if (numberPerTank != maxAmount) {
               long remainder = recipeProcessInfo.totalCount % processAmount;
               long minPerTank = recipeProcessInfo.getMinPerTank(this);
               if (minPerTank > 1L) {
                  long perSlotRemainder = numberPerTank % minPerTank;
                  if (perSlotRemainder > 0L) {
                     numberPerTank -= perSlotRemainder;
                     remainder += perSlotRemainder * processAmount;
                  }

                  if (numberPerTank + minPerTank > maxAmount) {
                     minPerTank = maxAmount - numberPerTank;
                  }
               }

               for (int i = 0; (long)i < processAmount; i++) {
                  TileEntityExtraChemicalToItemFactory.CIProcessInfo processInfo = recipeProcessInfo.processes.get(i);
                  IChemicalTank inputTank = processInfo.inputTank();
                  long sizeForTank = numberPerTank;
                  if (remainder > 0L) {
                     if (remainder > minPerTank) {
                        sizeForTank = numberPerTank + minPerTank;
                        remainder -= minPerTank;
                     } else {
                        sizeForTank = numberPerTank + remainder;
                        remainder = 0L;
                     }
                  }

                  if (inputTank.isEmpty()) {
                     if (sizeForTank > 0L) {
                        inputTank.setStackUnchecked(item.copyWithAmount(sizeForTank));
                     }
                  } else if (sizeForTank == 0L) {
                     inputTank.setEmpty();
                  } else if (inputTank.getCapacity() != sizeForTank) {
                     MekanismUtils.logMismatchedStackSize(sizeForTank, inputTank.setStackSize(sizeForTank, Action.EXECUTE));
                  }
               }
            }
         }
      }
   }

   public static record CIProcessInfo(int process, @NotNull IChemicalTank inputTank, @NotNull IInventorySlot outputSlot) {
   }

   protected static class CIRecipeProcessInfo<RECIPE extends MekanismRecipe<?>> {
      private final List<TileEntityExtraChemicalToItemFactory.CIProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraChemicalToItemFactory.CIRecipeProcessInfo<RECIPE>, TileEntityExtraChemicalToItemFactory<RECIPE, ?>> lazyMinPerTank;
      private Object chemical;
      private RECIPE recipe;
      private long minPerTank = 1L;
      private long totalCount;

      public long getMinPerTank(TileEntityExtraChemicalToItemFactory<RECIPE, ?> factory) {
         if (this.lazyMinPerTank != null) {
            this.minPerTank = (long)Math.max(1, this.lazyMinPerTank.applyAsInt(this, factory));
            this.lazyMinPerTank = null;
         }

         return this.minPerTank;
      }
   }
}
