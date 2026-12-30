package com.jerry.mekextras.common.integration.mekaf.tile.factory.base;

import com.jerry.mekaf.common.content.blocktype.IAdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.ChemicalToChemicalUpgradeData;
import com.jerry.mekmm.common.util.ChemicalStackMap;
import java.util.ArrayList;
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
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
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
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class TileEntityExtraChemicalToChemicalFactory<RECIPE extends MekanismRecipe<?>, TYPE extends IAdvancedFactoryType<?>>
   extends TileEntityExtraAdvancedFactoryBase<RECIPE, TYPE> {
   protected TileEntityExtraChemicalToChemicalFactory.CCProcessInfo[] processInfoSlots;
   protected IChemicalTank[] outputTank;
   protected IChemicalTank[] inputTank;
   protected int baselineMaxOperations = 1;
   public List<IChemicalTank> inputChemicalTanks = new ArrayList<>();
   public List<IChemicalTank> outputChemicalTanks = new ArrayList<>();

   protected TileEntityExtraChemicalToChemicalFactory(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes, TYPE type
   ) {
      super(blockProvider, pos, state, errorTypes, globalErrorTypes, type);

      for (TileEntityExtraChemicalToChemicalFactory.CCProcessInfo info : this.processInfoSlots) {
         this.inputChemicalTanks.add(info.inputTank());
         this.outputChemicalTanks.add(info.outputTank());
      }

      ConfigInfo config = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (config != null) {
         config.addSlotInfo(DataType.OUTPUT, new ChemicalSlotInfo(false, true, this.outputChemicalTanks));
      }

      ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
      if (itemConfig != null) {
         itemConfig.addSlotInfo(DataType.ENERGY, new InventorySlotInfo(true, true, new IInventorySlot[]{this.energySlot}));
      }
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.inputTank = new IChemicalTank[this.tier.processes];
      this.outputTank = new IChemicalTank[this.tier.processes];
      this.chemicalInputHandlers = new IInputHandler[this.tier.processes];
      this.chemicalOutputHandlers = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraChemicalToChemicalFactory.CCProcessInfo[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<RECIPE> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         int index = i;
         this.outputTank[i] = BasicChemicalTank.output(10000L * (long)this.tier.processes, updateSortingAndUnpause);
         this.inputTank[i] = BasicChemicalTank.createModern(
            10000L * (long)this.tier.processes,
            ChemicalTankHelper.radioactiveInputTankPredicate(() -> this.outputTank[index]),
            (stack, type) -> this.isValidInputChemical(stack),
            stack -> this.isChemicalValidForTank(stack) && this.inputProducesOutput(index, stack, this.outputTank[index], false),
            ChemicalAttributeValidator.ALWAYS_ALLOW,
            this.recipeCacheLookupMonitors[index]
         );
         builder.addTank(this.inputTank[i]);
         builder.addTank(this.outputTank[i]);
         this.chemicalInputHandlers[i] = InputHelper.getInputHandler(this.inputTank[i], RecipeError.NOT_ENOUGH_INPUT);
         this.chemicalOutputHandlers[i] = OutputHelper.getOutputHandler(this.outputTank[i], RecipeError.NOT_ENOUGH_OUTPUT_SPACE);
         this.processInfoSlots[i] = new TileEntityExtraChemicalToChemicalFactory.CCProcessInfo(i, this.inputTank[i], this.outputTank[i]);
      }
   }

   public int UpperTankCount() {
      return 1;
   }

   public int getTankCount() {
      return 2;
   }

   public boolean inputProducesOutput(int process, @NotNull ChemicalStack fallbackInput, @NotNull IChemicalTank outputTank, boolean updateCache) {
      return outputTank.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputTank, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected abstract boolean isCachedRecipeValid(@Nullable CachedRecipe<RECIPE> var1, @NotNull ChemicalStack var2);

   @Nullable
   protected RECIPE getRecipeForInput(int process, @NotNull ChemicalStack fallbackInput, @NotNull IChemicalTank outputTank, boolean updateCache) {
      if (!CommonWorldTickHandler.flushTagAndRecipeCaches) {
         CachedRecipe<RECIPE> cached = this.getCachedRecipe(process);
         if (this.isCachedRecipeValid(cached, fallbackInput)) {
            return (RECIPE)cached.getRecipe();
         }
      }

      RECIPE foundRecipe = this.findRecipe(process, fallbackInput, outputTank);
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
   protected abstract RECIPE findRecipe(int var1, @NotNull ChemicalStack var2, @NotNull IChemicalTank var3);

   public abstract boolean isChemicalValidForTank(@NotNull ChemicalStack var1);

   public abstract boolean isValidInputChemical(@NotNull ChemicalStack var1);

   protected abstract int getNeededInput(RECIPE var1, ChemicalStack var2);

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof ChemicalToChemicalUpgradeData data) {
         this.redstone = data.redstone;
         this.setControlType(data.controlType);
         this.getEnergyContainer().setEnergy(data.energyContainer.getEnergy());
         this.sorting = data.sorting;
         this.energySlot.deserializeNBT(provider, data.energySlot.serializeNBT(provider));
         System.arraycopy(data.progress, 0, this.progress, 0, data.progress.length);

         for (int i = 0; i < data.inputTanks.size(); i++) {
            this.inputChemicalTanks.get(i).deserializeNBT(provider, ((IChemicalTank)data.inputTanks.get(i)).serializeNBT(provider));
         }

         for (int i = 0; i < data.outputTanks.size(); i++) {
            this.outputChemicalTanks.get(i).setStack(((IChemicalTank)data.outputTanks.get(i)).getStack());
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
   ChemicalStack getOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].outputTank().getStack();
   }

   @ComputerMethod
   IChemicalTank getOutputTank(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.outputTank[process];
   }

   @Override
   protected void sortInventoryOrTank() {
      Map<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> processes = ChemicalStackMap.createTypeAndComponentsMap();
      List<TileEntityExtraChemicalToChemicalFactory.CCProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraChemicalToChemicalFactory.CCProcessInfo processInfo : this.processInfoSlots) {
         IChemicalTank inputTank = processInfo.inputTank();
         if (inputTank.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ChemicalStack inputStack = inputTank.getStack();
            TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE> recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<>()
            );
            recipeProcessInfo.processes.add(processInfo);
            recipeProcessInfo.totalAmount = recipeProcessInfo.totalAmount + inputStack.getAmount();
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
         for (Entry<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
            TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerTank == null) {
               recipeProcessInfo.chemical = entry.getKey();
               recipeProcessInfo.lazyMinPerTank = (info, factory) -> {
                  ChemicalStack item = (ChemicalStack)info.chemical;
                  ChemicalStack largerInput = item.copyWithAmount(Math.min(10000L * (long)this.tier.processes, info.totalAmount));
                  TileEntityExtraChemicalToChemicalFactory.CCProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(processInfox.process(), largerInput, processInfox.outputTank(), true);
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
      Map<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> processes,
      List<TileEntityExtraChemicalToChemicalFactory.CCProcessInfo> emptyProcesses
   ) {
      for (Entry<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         long minPerTank = recipeProcessInfo.getMinPerTank(this);
         long maxTanks = recipeProcessInfo.totalAmount / minPerTank;
         if (maxTanks > 1L) {
            int processAmount = recipeProcessInfo.processes.size();
            if (maxTanks > (long)processAmount) {
               ChemicalStack sourceStack = entry.getKey();
               long emptyToAdd = maxTanks - (long)processAmount;
               int added = 0;
               List<TileEntityExtraChemicalToChemicalFactory.CCProcessInfo> toRemove = new ArrayList<>();
               Iterator var16 = emptyProcesses.iterator();

               while (true) {
                  if (var16.hasNext()) {
                     TileEntityExtraChemicalToChemicalFactory.CCProcessInfo emptyProcess = (TileEntityExtraChemicalToChemicalFactory.CCProcessInfo)var16.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputTank(), true)) {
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

   protected void distributeItems(Map<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> processes) {
      for (Entry<ChemicalStack, TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>> entry : processes.entrySet()) {
         TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE> recipeProcessInfo = entry.getValue();
         long processAmount = (long)recipeProcessInfo.processes.size();
         if (processAmount != 1L) {
            ChemicalStack item = entry.getKey();
            long maxAmount = 10000L * (long)this.tier.processes;
            long numberPerTank = recipeProcessInfo.totalAmount / processAmount;
            if (numberPerTank != maxAmount) {
               long remainder = recipeProcessInfo.totalAmount % processAmount;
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
                  TileEntityExtraChemicalToChemicalFactory.CCProcessInfo processInfo = recipeProcessInfo.processes.get(i);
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

   public static record CCProcessInfo(int process, @NotNull IChemicalTank inputTank, @NotNull IChemicalTank outputTank) {
   }

   protected static class CCRecipeProcessInfo<RECIPE extends MekanismRecipe<?>> {
      private final List<TileEntityExtraChemicalToChemicalFactory.CCProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraChemicalToChemicalFactory.CCRecipeProcessInfo<RECIPE>, TileEntityExtraChemicalToChemicalFactory<RECIPE, ?>> lazyMinPerTank;
      private Object chemical;
      private RECIPE recipe;
      private long minPerTank = 1L;
      private long totalAmount;

      public long getMinPerTank(TileEntityExtraChemicalToChemicalFactory<RECIPE, ?> factory) {
         if (this.lazyMinPerTank != null) {
            this.minPerTank = (long)Math.max(1, this.lazyMinPerTank.applyAsInt(this, factory));
            this.lazyMinPerTank = null;
         }

         return this.minPerTank;
      }
   }
}
