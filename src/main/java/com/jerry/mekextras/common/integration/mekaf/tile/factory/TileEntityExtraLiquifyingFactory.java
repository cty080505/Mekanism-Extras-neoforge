package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.NutritionLiquifyingUpgradeData;
import com.jerry.mekextras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryInputInventorySlot;
import com.jerry.mekextras.common.integration.mekaf.inventory.slot.ExtraAdvancedFactoryOutputInventorySlot;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.ToIntBiFunction;
import mekanism.api.Action;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ItemStackToFluidOptionalItemRecipe.FluidOptionalItemOutput;
import mekanism.api.recipes.basic.BasicItemStackToFluidOptionalItemRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.recipes.outputs.OutputHelper;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.impl.NutritionalLiquifierIRecipe;
import mekanism.common.recipe.lookup.ISingleRecipeLookupHandler.ItemRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleItem;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.registries.MekanismFluids;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.ItemStackMap;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraLiquifyingFactory
   extends TileEntityExtraAdvancedFactoryBase<BasicItemStackToFluidOptionalItemRecipe, AdvancedFactoryType>
   implements ItemRecipeLookupHandler<BasicItemStackToFluidOptionalItemRecipe> {
   public static final RecipeError NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR = RecipeError.create();
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_OUTPUT_SPACE);
   private TileEntityExtraLiquifyingFactory.NLProcessInfo[] processInfoSlots;
   public IExtendedFluidTank fluidTank;
   private FluidInventorySlot fluidDrainSlot;
   private OutputInventorySlot fluidOutputSlot;
   protected IOutputHandler<FluidOptionalItemOutput>[] liquifiesOutputHandler;
   protected final List<IInventorySlot> inputItemSlots = new ArrayList<>();
   protected final List<IInventorySlot> outputItemSlots = new ArrayList<>();

   public TileEntityExtraLiquifyingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);

      for (TileEntityExtraLiquifyingFactory.NLProcessInfo info : this.processInfoSlots) {
         this.inputItemSlots.add(info.inputSlot());
         this.outputItemSlots.add(info.outputSlot());
      }

      this.inputItemSlots.addFirst(this.fluidDrainSlot);
      this.outputItemSlots.addFirst(this.fluidOutputSlot);
      this.configComponent.setupItemIOConfig(this.inputItemSlots, this.outputItemSlots, this.energySlot, false);
      this.configComponent.setupOutputConfig(TransmissionType.FLUID, this.fluidTank, new RelativeSide[]{RelativeSide.RIGHT});
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent
         .setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.FLUID})
         .setCanTankEject(tank -> tank == this.fluidTank);
   }

   @Override
   public int getBaseTicksRequired() {
      return 100;
   }

   @Nullable
   protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
      FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
      builder.addTank(this.fluidTank = BasicFluidTank.output(10000 * this.tier.processes * this.tier.processes, this.markAllMonitorsChanged(listener)));
      return builder.build();
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
   }

   @Override
   protected void handleSecondaryFuel() {
      this.fluidDrainSlot.drainTank(this.fluidOutputSlot);
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.itemInputHandlers = new IInputHandler[this.tier.processes];
      this.liquifiesOutputHandler = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraLiquifyingFactory.NLProcessInfo[this.tier.processes];
      int containerSlotX = 214 + 38 * (this.tier.ordinal() + 1);
      builder.addSlot(this.fluidDrainSlot = FluidInventorySlot.drain(this.fluidTank, listener, containerSlotX, 71));
      builder.addSlot(this.fluidOutputSlot = OutputInventorySlot.at(listener, containerSlotX, 102));

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<BasicItemStackToFluidOptionalItemRecipe> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         ExtraAdvancedFactoryOutputInventorySlot outputSlot = ExtraAdvancedFactoryOutputInventorySlot.at(this, updateSortingAndUnpause, this.getXPos(i), 57);
         ExtraAdvancedFactoryInputInventorySlot inputSlot = ExtraAdvancedFactoryInputInventorySlot.create(
            this, i, outputSlot, this.fluidTank, this.recipeCacheLookupMonitors[i], this.getXPos(i), 13
         );
         int index = i;
         ((ExtraAdvancedFactoryInputInventorySlot)builder.addSlot(inputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(RecipeError.NOT_ENOUGH_INPUT, index)));
         ((ExtraAdvancedFactoryOutputInventorySlot)builder.addSlot(outputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR, index)));
         this.itemInputHandlers[i] = InputHelper.getInputHandler(inputSlot, RecipeError.NOT_ENOUGH_INPUT);
         this.liquifiesOutputHandler[i] = OutputHelper.getOutputHandler(
            this.fluidTank, RecipeError.NOT_ENOUGH_OUTPUT_SPACE, outputSlot, NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR
         );
         this.processInfoSlots[i] = new TileEntityExtraLiquifyingFactory.NLProcessInfo(i, inputSlot, outputSlot);
      }
   }

   public static boolean isValidInputStatic(ItemStack stack) {
      FoodProperties food = stack.getFoodProperties(null);
      return food != null && food.nutrition() > 0;
   }

   public boolean isValidInputItem(ItemStack stack) {
      FoodProperties food = stack.getFoodProperties(null);
      return food != null && food.nutrition() > 0;
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, BasicItemStackToFluidOptionalItemRecipe, SingleItem<BasicItemStackToFluidOptionalItemRecipe>> getRecipeType() {
      return null;
   }

   @Nullable
   public BasicItemStackToFluidOptionalItemRecipe getRecipe(int cacheIndex) {
      return getRecipe((ItemStack)this.itemInputHandlers[cacheIndex].getInput());
   }

   @Nullable
   public static BasicItemStackToFluidOptionalItemRecipe getRecipe(ItemStack stack) {
      if (stack.isEmpty()) {
         return null;
      } else {
         FoodProperties food = stack.getFoodProperties(null);
         return food != null && food.nutrition() > 0
            ? new NutritionalLiquifierIRecipe(
               IngredientCreatorAccess.item().from(stack, 1),
               MekanismFluids.NUTRITIONAL_PASTE.asStack(food.nutrition() * 50),
               food.usingConvertsTo().orElse(ItemStack.EMPTY)
            )
            : null;
      }
   }

   @NotNull
   public CachedRecipe<BasicItemStackToFluidOptionalItemRecipe> createNewCachedRecipe(@NotNull BasicItemStackToFluidOptionalItemRecipe recipe, int cacheIndex) {
      return OneInputCachedRecipe.itemToFluidOptionalItem(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.itemInputHandlers[cacheIndex], this.liquifiesOutputHandler[cacheIndex]
         )
         .setErrorsChanged(errors -> this.errorTracker.onErrorsChanged(errors, cacheIndex))
         .setCanHolderFunction(this::canFunction)
         .setActive(active -> this.setActiveState(active, cacheIndex))
         .setEnergyRequirements(this.energyContainer::getEnergyPerTick, this.energyContainer)
         .setRequiredTicks(this::getTicksRequired)
         .setOnFinish(this::markForSave)
         .setOperatingTicksChanged(operatingTicks -> this.progress[cacheIndex] = operatingTicks)
         .setBaselineMaxOperations(this::getOperationsPerTick);
   }

   public boolean inputProducesOutput(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @NotNull IExtendedFluidTank outputTank, boolean updateCache
   ) {
      return outputTank.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputSlot, outputTank, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<BasicItemStackToFluidOptionalItemRecipe> cached, @NotNull ItemStack stack) {
      return cached != null && isValidInputStatic(stack);
   }

   @Nullable
   protected BasicItemStackToFluidOptionalItemRecipe getRecipeForInput(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @NotNull IExtendedFluidTank outputTank, boolean updateCache
   ) {
      if (!CommonWorldTickHandler.flushTagAndRecipeCaches) {
         CachedRecipe<BasicItemStackToFluidOptionalItemRecipe> cached = this.getCachedRecipe(process);
         if (this.isCachedRecipeValid(cached, fallbackInput)) {
            return (BasicItemStackToFluidOptionalItemRecipe)cached.getRecipe();
         }
      }

      BasicItemStackToFluidOptionalItemRecipe foundRecipe = this.findRecipe(process, fallbackInput, outputSlot, outputTank);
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
   protected BasicItemStackToFluidOptionalItemRecipe findRecipe(
      int process, @NotNull ItemStack fallbackInput, IInventorySlot outputSlot, @NotNull IExtendedFluidTank inputTank
   ) {
      return null;
   }

   protected int getNeededInput(BasicItemStackToFluidOptionalItemRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getInput().getNeededAmount(inputStack));
   }

   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return true;
   }

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof NutritionLiquifyingUpgradeData data) {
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

         this.fluidTank.deserializeNBT(provider, data.fluidTank.serializeNBT(provider));
         this.fluidDrainSlot.deserializeNBT(provider, data.fluidInputSlot.serializeNBT(provider));
         this.fluidOutputSlot.deserializeNBT(provider, data.fluidOutputSlot.serializeNBT(provider));
      } else {
         super.parseUpgradeData(provider, upgradeData);
      }
   }

   @Nullable
   public NutritionLiquifyingUpgradeData getUpgradeData(Provider provider) {
      return new NutritionLiquifyingUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.fluidDrainSlot,
         this.fluidOutputSlot,
         this.inputItemSlots,
         this.outputItemSlots,
         this.fluidTank,
         this.isSorting(),
         this.getComponents()
      );
   }

   @ComputerMethod
   ItemStack getInput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].inputSlot().getStack();
   }

   @ComputerMethod
   ItemStack getOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      return this.processInfoSlots[process].inputSlot().getStack();
   }

   @Override
   protected void sortInventoryOrTank() {
      Map<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> processes = ItemStackMap.createTypeAndTagMap();
      List<TileEntityExtraLiquifyingFactory.NLProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraLiquifyingFactory.NLProcessInfo processInfo : this.processInfoSlots) {
         IInventorySlot inputSlot = processInfo.inputSlot();
         if (inputSlot.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ItemStack inputStack = inputSlot.getStack();
            TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo()
            );
            recipeProcessInfo.processes.add(processInfo);
            recipeProcessInfo.totalCount = recipeProcessInfo.totalCount + inputStack.getCount();
            if (recipeProcessInfo.lazyMinPerSlot == null && !CommonWorldTickHandler.flushTagAndRecipeCaches) {
               CachedRecipe<BasicItemStackToFluidOptionalItemRecipe> cachedRecipe = this.getCachedRecipe(processInfo.process());
               if (this.isCachedRecipeValid(cachedRecipe, inputStack)) {
                  recipeProcessInfo.item = inputStack;
                  recipeProcessInfo.recipe = (BasicItemStackToFluidOptionalItemRecipe)cachedRecipe.getRecipe();
                  recipeProcessInfo.lazyMinPerSlot = (info, factory) -> factory.getNeededInput(info.recipe, (ItemStack)info.item);
               }
            }
         }
      }

      if (!processes.isEmpty()) {
         for (Entry<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> entry : processes.entrySet()) {
            TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerSlot == null) {
               recipeProcessInfo.item = entry.getKey();
               recipeProcessInfo.lazyMinPerSlot = (info, factory) -> {
                  ItemStack item = (ItemStack)info.item;
                  ItemStack largerInput = item.copyWithCount(Math.min(item.getMaxStackSize() * 8 << this.tier.ordinal(), info.totalCount));
                  TileEntityExtraLiquifyingFactory.NLProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(processInfox.process(), largerInput, processInfox.outputSlot(), this.fluidTank, true);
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
      Map<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> processes, List<TileEntityExtraLiquifyingFactory.NLProcessInfo> emptyProcesses
   ) {
      for (Entry<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> entry : processes.entrySet()) {
         TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo recipeProcessInfo = entry.getValue();
         int minPerSlot = recipeProcessInfo.getMinPerSlot(this);
         int maxSlots = recipeProcessInfo.totalCount / minPerSlot;
         if (maxSlots > 1) {
            int processCount = recipeProcessInfo.processes.size();
            if (maxSlots > processCount) {
               ItemStack sourceStack = entry.getKey();
               int emptyToAdd = maxSlots - processCount;
               int added = 0;
               List<TileEntityExtraLiquifyingFactory.NLProcessInfo> toRemove = new ArrayList<>();
               Iterator var13 = emptyProcesses.iterator();

               while (true) {
                  if (var13.hasNext()) {
                     TileEntityExtraLiquifyingFactory.NLProcessInfo emptyProcess = (TileEntityExtraLiquifyingFactory.NLProcessInfo)var13.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputSlot(), this.fluidTank, true)) {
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

   private void distributeItems(Map<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> processes) {
      for (Entry<ItemStack, TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo> entry : processes.entrySet()) {
         TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo recipeProcessInfo = entry.getValue();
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
                  TileEntityExtraLiquifyingFactory.NLProcessInfo processInfo = recipeProcessInfo.processes.get(i);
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

   public static record NLProcessInfo(int process, @NotNull ExtraAdvancedFactoryInputInventorySlot inputSlot, @NotNull IInventorySlot outputSlot) {
   }

   protected static class NLRecipeProcessInfo {
      private final List<TileEntityExtraLiquifyingFactory.NLProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraLiquifyingFactory.NLRecipeProcessInfo, TileEntityExtraLiquifyingFactory> lazyMinPerSlot;
      private Object item;
      private BasicItemStackToFluidOptionalItemRecipe recipe;
      private int minPerSlot = 1;
      private int totalCount;

      public int getMinPerSlot(TileEntityExtraLiquifyingFactory factory) {
         if (this.lazyMinPerSlot != null) {
            this.minPerSlot = Math.max(1, this.lazyMinPerSlot.applyAsInt(this, factory));
            this.lazyMinPerSlot = null;
         }

         return this.minPerSlot;
      }
   }
}
