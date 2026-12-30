package com.jerry.mekextras.common.integration.mekaf.tile.factory.base;

import com.jerry.mekaf.common.content.blocktype.IAdvancedFactoryType;
import com.jerry.mekextras.api.recipes.outputs.ExtraOutputHelper;
import com.jerry.mekextras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryInputInventorySlot;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.ToIntBiFunction;
import mekanism.api.Action;
import mekanism.api.IContentsListener;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.upgrade.MachineUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.ItemStackMap;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class TileEntityExtraItemToItemAdvancedFactory<RECIPE extends MekanismRecipe<?>, TYPE extends IAdvancedFactoryType<?>>
   extends TileEntityExtraAdvancedFactoryBase<RECIPE, TYPE> {
   private TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo[] processInfoSlots;
   protected final List<IInventorySlot> inputItemSlots = new ArrayList<>();
   protected final List<IInventorySlot> outputItemSlots = new ArrayList<>();

   protected TileEntityExtraItemToItemAdvancedFactory(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes, TYPE type
   ) {
      super(blockProvider, pos, state, errorTypes, globalErrorTypes, type);

      for (TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo info : this.processInfoSlots) {
         this.inputItemSlots.add(info.inputSlot());
         this.outputItemSlots.add(info.outputSlot());
      }

      this.configComponent.setupItemIOConfig(this.inputItemSlots, this.outputItemSlots, this.energySlot, false);
      IInventorySlot extraSlot = this.getExtraSlot();
      if (extraSlot != null) {
         ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
         if (itemConfig != null) {
            itemConfig.addSlotInfo(DataType.EXTRA, new InventorySlotInfo(true, true, new IInventorySlot[]{extraSlot}));
         }
      }
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.itemInputHandlers = new IInputHandler[this.tier.processes];
      this.itemOutputHandlers = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<RECIPE> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         OutputInventorySlot outputSlot = OutputInventorySlot.at(updateSortingAndUnpause, this.getXPos(i), 57);
         ExtraAdvancedFactoryInputInventorySlot inputSlot = ExtraAdvancedFactoryInputInventorySlot.create(
            this, i, outputSlot, this.recipeCacheLookupMonitors[i], this.getXPos(i), 13
         );
         int index = i;
         ((ExtraAdvancedFactoryInputInventorySlot)builder.addSlot(inputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(RecipeError.NOT_ENOUGH_INPUT, index)));
         ((OutputInventorySlot)builder.addSlot(outputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, index)));
         this.itemInputHandlers[i] = InputHelper.getInputHandler(inputSlot, RecipeError.NOT_ENOUGH_INPUT);
         this.itemOutputHandlers[i] = ExtraOutputHelper.getOutputHandler(outputSlot, RecipeError.NOT_ENOUGH_OUTPUT_SPACE, this::getOperationsPerTick);
         this.processInfoSlots[i] = new TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo(i, inputSlot, outputSlot);
      }
   }

   public boolean inputProducesOutput(int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, boolean updateCache) {
      return outputSlot.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputSlot, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected abstract boolean isCachedRecipeValid(@Nullable CachedRecipe<RECIPE> var1, @NotNull ItemStack var2);

   @Nullable
   protected RECIPE getRecipeForInput(int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, boolean updateCache) {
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
   protected abstract RECIPE findRecipe(int var1, @NotNull ItemStack var2, @NotNull IInventorySlot var3);

   public abstract boolean isItemValidForSlot(@NotNull ItemStack var1);

   public abstract boolean isValidInputItem(@NotNull ItemStack var1);

   protected abstract int getNeededInput(RECIPE var1, ItemStack var2);

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof MachineUpgradeData data) {
         this.redstone = data.redstone;
         this.setControlType(data.controlType);
         this.getEnergyContainer().setEnergy(data.energyContainer.getEnergy());
         this.sorting = data.sorting;
         this.energySlot.deserializeNBT(provider, data.energySlot.serializeNBT(provider));
         System.arraycopy(data.progress, 0, this.progress, 0, data.progress.length);

         for (int i = 0; i < data.inputSlots.size(); i++) {
            this.inputItemSlots.get(i).deserializeNBT(provider, ((IInventorySlot)data.inputSlots.get(i)).serializeNBT(provider));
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
   ItemStack getInput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].inputSlot().getStack();
   }

   @ComputerMethod
   ItemStack getOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].outputSlot().getStack();
   }

   @Override
   protected void sortInventoryOrTank() {
      Map<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> processes = ItemStackMap.createTypeAndTagMap();
      List<TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo processInfo : this.processInfoSlots) {
         IInventorySlot inputSlot = processInfo.inputSlot();
         if (inputSlot.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ItemStack inputStack = inputSlot.getStack();
            TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE> recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<>()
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
         for (Entry<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
            TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerSlot == null) {
               recipeProcessInfo.item = entry.getKey();
               recipeProcessInfo.lazyMinPerSlot = (info, factory) -> {
                  ItemStack item = (ItemStack)info.item;
                  ItemStack largerInput = item.copyWithCount(Math.min(item.getMaxStackSize(), info.totalCount));
                  TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(processInfox.process(), largerInput, processInfox.outputSlot(), true);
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
      Map<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> processes,
      List<TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo> emptyProcesses
   ) {
      for (Entry<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         int minPerSlot = recipeProcessInfo.getMinPerSlot(this);
         int maxSlots = recipeProcessInfo.totalCount / minPerSlot;
         if (maxSlots > 1) {
            int processCount = recipeProcessInfo.processes.size();
            if (maxSlots > processCount) {
               ItemStack sourceStack = entry.getKey();
               int emptyToAdd = maxSlots - processCount;
               int added = 0;
               List<TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo> toRemove = new ArrayList<>();
               Iterator var13 = emptyProcesses.iterator();

               while (true) {
                  if (var13.hasNext()) {
                     TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo emptyProcess = (TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo)var13.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputSlot(), true)) {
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

   private void distributeItems(Map<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> processes) {
      for (Entry<ItemStack, TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         int processCount = recipeProcessInfo.processes.size();
         if (processCount != 1) {
            ItemStack item = entry.getKey();
            int maxStackSize = item.getMaxStackSize();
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
                  TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo processInfo = recipeProcessInfo.processes.get(i);
                  ExtraAdvancedFactoryInputInventorySlot inputSlot = processInfo.inputSlot();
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

   public static record IIProcessInfo(int process, @NotNull ExtraAdvancedFactoryInputInventorySlot inputSlot, @NotNull IInventorySlot outputSlot) {
   }

   protected static class IIRecipeProcessInfo<RECIPE extends MekanismRecipe<?>> {
      private final List<TileEntityExtraItemToItemAdvancedFactory.IIProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraItemToItemAdvancedFactory.IIRecipeProcessInfo<RECIPE>, TileEntityExtraItemToItemAdvancedFactory<RECIPE, ?>> lazyMinPerSlot;
      private Object item;
      private RECIPE recipe;
      private int minPerSlot = 1;
      private int totalCount;

      public int getMinPerSlot(TileEntityExtraItemToItemAdvancedFactory<RECIPE, ?> factory) {
         if (this.lazyMinPerSlot != null) {
            this.minPerSlot = Math.max(1, this.lazyMinPerSlot.applyAsInt(this, factory));
            this.lazyMinPerSlot = null;
         }

         return this.minPerSlot;
      }
   }
}
