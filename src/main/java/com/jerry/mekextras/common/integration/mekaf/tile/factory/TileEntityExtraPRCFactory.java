package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.PRCUpgradeData;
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
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.chemical.attribute.ChemicalAttributeValidator;
import mekanism.api.functions.ConstantPredicates;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.radiation.IRadiationManager;
import mekanism.api.recipes.PressurizedReactionRecipe;
import mekanism.api.recipes.PressurizedReactionRecipe.PressurizedReactionRecipeOutput;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.PressurizedReactionCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.api.recipes.outputs.OutputHelper;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.ITripleRecipeLookupHandler.ItemFluidChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemFluidChemical;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.tile.component.ITileComponent;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.MekanismUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.ItemStackMap;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraPRCFactory
   extends TileEntityExtraAdvancedFactoryBase<PressurizedReactionRecipe, AdvancedFactoryType>
   implements IHasDumpButton,
   ItemFluidChemicalRecipeLookupHandler<PressurizedReactionRecipe> {
   public static final RecipeError NOT_ENOUGH_ITEM_INPUT_ERROR = RecipeError.create();
   public static final RecipeError NOT_ENOUGH_FLUID_INPUT_ERROR = RecipeError.create();
   public static final RecipeError NOT_ENOUGH_CHEMICAL_INPUT_ERROR = RecipeError.create();
   public static final RecipeError NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR = RecipeError.create();
   public static final RecipeError NOT_ENOUGH_SPACE_GAS_OUTPUT_ERROR = RecipeError.create();
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      NOT_ENOUGH_ITEM_INPUT_ERROR,
      NOT_ENOUGH_FLUID_INPUT_ERROR,
      NOT_ENOUGH_CHEMICAL_INPUT_ERROR,
      NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR,
      NOT_ENOUGH_SPACE_GAS_OUTPUT_ERROR,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(
      RecipeError.NOT_ENOUGH_ENERGY, NOT_ENOUGH_FLUID_INPUT_ERROR, NOT_ENOUGH_CHEMICAL_INPUT_ERROR, NOT_ENOUGH_SPACE_GAS_OUTPUT_ERROR
   );
   private static final int BASE_DURATION = 100;
   private int baseTicksRequired = 100;
   private TileEntityExtraPRCFactory.PRCProcessInfo[] processInfoSlots;
   public BasicFluidTank inputFluidTank;
   public IChemicalTank inputChemicalTank;
   public IChemicalTank outputChemicalTank;
   private long recipeEnergyRequired = 0L;
   private final IInputHandler<FluidStack> fluidInputHandler;
   private final IInputHandler<ChemicalStack> chemicalInputHandler;
   protected IOutputHandler<PressurizedReactionRecipeOutput>[] reactionOutputHandlers;
   protected final List<IInventorySlot> inputItemSlots;
   protected final List<IInventorySlot> outputItemSlots;

   public TileEntityExtraPRCFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      this.setTicksRequired(this.baseTicksRequired);
      this.inputItemSlots = new ArrayList<>();
      this.outputItemSlots = new ArrayList<>();

      for (TileEntityExtraPRCFactory.PRCProcessInfo info : this.processInfoSlots) {
         this.inputItemSlots.add(info.inputSlot());
         this.outputItemSlots.add(info.outputSlot());
      }

      this.configComponent.setupItemIOConfig(this.inputItemSlots, this.outputItemSlots, this.energySlot, false);
      this.configComponent.setupInputConfig(TransmissionType.FLUID, this.inputFluidTank);
      ConfigInfo config = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (config != null) {
         config.addSlotInfo(DataType.INPUT, new ChemicalSlotInfo(true, true, new IChemicalTank[]{this.inputChemicalTank}));
         config.addSlotInfo(DataType.OUTPUT, new ChemicalSlotInfo(false, true, new IChemicalTank[]{this.outputChemicalTank}));
         config.addSlotInfo(DataType.INPUT_OUTPUT, new ChemicalSlotInfo(true, true, List.of(this.inputChemicalTank, this.outputChemicalTank)));
      }

      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent
         .setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL})
         .setCanTankEject(tank -> tank != this.inputChemicalTank);
      this.fluidInputHandler = InputHelper.getInputHandler(this.inputFluidTank, NOT_ENOUGH_FLUID_INPUT_ERROR);
      this.chemicalInputHandler = InputHelper.getInputHandler(this.inputChemicalTank, NOT_ENOUGH_CHEMICAL_INPUT_ERROR);
   }

   @Override
   public int getBaseTicksRequired() {
      return this.baseTicksRequired;
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      builder.addTank(
         this.inputChemicalTank = BasicChemicalTank.createModern(
            2560000L * (long)this.tier.processes,
            ChemicalTankHelper.radioactiveInputTankPredicate(() -> this.outputChemicalTank),
            ConstantPredicates.alwaysTrueBi(),
            this::containsRecipeC,
            ChemicalAttributeValidator.ALWAYS_ALLOW,
            this.markAllMonitorsChanged(listener)
         )
      );
      builder.addTank(
         this.outputChemicalTank = BasicChemicalTank.output(
            10000L * (long)this.tier.processes * (long)this.tier.processes, this.markAllMonitorsChanged(listener)
         )
      );
   }

   @Nullable
   protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
      FluidTankHelper builder = FluidTankHelper.forSideWithConfig(this);
      builder.addTank(
         this.inputFluidTank = BasicFluidTank.input(
            2560000 * this.tier.processes, ConstantPredicates.alwaysTrue(), this::containsRecipeB, this.markAllMonitorsChanged(listener)
         )
      );
      return builder.build();
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.itemInputHandlers = new IInputHandler[this.tier.processes];
      this.reactionOutputHandlers = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraPRCFactory.PRCProcessInfo[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<PressurizedReactionRecipe> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         ExtraAdvancedFactoryOutputInventorySlot outputSlot = ExtraAdvancedFactoryOutputInventorySlot.at(this, updateSortingAndUnpause, this.getXPos(i), 57);
         ExtraAdvancedFactoryInputInventorySlot inputSlot = ExtraAdvancedFactoryInputInventorySlot.create(
            this, i, outputSlot, this.outputChemicalTank, this.recipeCacheLookupMonitors[i], this.getXPos(i), 13
         );
         int index = i;
         ((ExtraAdvancedFactoryInputInventorySlot)builder.addSlot(inputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(NOT_ENOUGH_ITEM_INPUT_ERROR, index)));
         ((ExtraAdvancedFactoryOutputInventorySlot)builder.addSlot(outputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR, index)));
         this.itemInputHandlers[i] = InputHelper.getInputHandler(inputSlot, NOT_ENOUGH_ITEM_INPUT_ERROR);
         this.reactionOutputHandlers[i] = OutputHelper.getOutputHandler(
            outputSlot, NOT_ENOUGH_SPACE_ITEM_OUTPUT_ERROR, this.outputChemicalTank, NOT_ENOUGH_SPACE_GAS_OUTPUT_ERROR
         );
         this.processInfoSlots[i] = new TileEntityExtraPRCFactory.PRCProcessInfo(i, inputSlot, outputSlot);
      }
   }

   public int getBarCount() {
      return 2;
   }

   public void onCachedRecipeChanged(@Nullable CachedRecipe<PressurizedReactionRecipe> cachedRecipe, int cacheIndex) {
      super.onCachedRecipeChanged(cachedRecipe, cacheIndex);
      int recipeDuration;
      if (cachedRecipe == null) {
         recipeDuration = 100;
         this.recipeEnergyRequired = 0L;
      } else {
         PressurizedReactionRecipe recipe = (PressurizedReactionRecipe)cachedRecipe.getRecipe();
         recipeDuration = recipe.getDuration();
         this.recipeEnergyRequired = recipe.getEnergyRequired();
      }

      boolean update = this.baseTicksRequired != recipeDuration;
      this.baseTicksRequired = recipeDuration;
      if (update) {
         this.recalculateUpgrades(Upgrade.SPEED);
      }

      this.energyContainer.updateEnergyPerTick();
   }

   @Override
   public long getRecipeEnergyRequired() {
      return this.recipeEnergyRequired;
   }

   @Override
   public IChemicalTank getChemicalTankBar() {
      return this.inputChemicalTank;
   }

   public BasicFluidTank getFluidTankBar() {
      return this.inputFluidTank;
   }

   @Override
   public boolean hasExtraResourceBar() {
      return true;
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, PressurizedReactionRecipe, ItemFluidChemical<PressurizedReactionRecipe>> getRecipeType() {
      return MekanismRecipeType.REACTION;
   }

   @Nullable
   public IRecipeViewerRecipeType<PressurizedReactionRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.REACTION;
   }

   @Nullable
   public PressurizedReactionRecipe getRecipe(int cacheIndex) {
      return (PressurizedReactionRecipe)this.findFirstRecipe(this.itemInputHandlers[cacheIndex], this.fluidInputHandler, this.chemicalInputHandler);
   }

   @NotNull
   public CachedRecipe<PressurizedReactionRecipe> createNewCachedRecipe(@NotNull PressurizedReactionRecipe recipe, int cacheIndex) {
      return new PressurizedReactionCachedRecipe(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.itemInputHandlers[cacheIndex],
            this.fluidInputHandler,
            this.chemicalInputHandler,
            this.reactionOutputHandlers[cacheIndex]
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
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @NotNull IChemicalTank outputTank, boolean updateCache
   ) {
      return outputTank.isEmpty() || this.getRecipeForInput(process, fallbackInput, outputSlot, outputTank, updateCache) != null;
   }

   @Contract("null, _ -> false")
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<PressurizedReactionRecipe> cached, @NotNull ItemStack stack) {
      if (cached == null) {
         return false;
      } else {
         PressurizedReactionRecipe cachedRecipe = (PressurizedReactionRecipe)cached.getRecipe();
         return cachedRecipe.getInputSolid().testType(stack)
            && (this.inputFluidTank.isEmpty() || cachedRecipe.getInputFluid().testType(this.inputFluidTank.getFluid()))
            && (this.inputChemicalTank.isEmpty() || cachedRecipe.getInputChemical().testType(this.inputChemicalTank.getStack()));
      }
   }

   @Nullable
   protected PressurizedReactionRecipe getRecipeForInput(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @NotNull IChemicalTank outputTank, boolean updateCache
   ) {
      if (!CommonWorldTickHandler.flushTagAndRecipeCaches) {
         CachedRecipe<PressurizedReactionRecipe> cached = this.getCachedRecipe(process);
         if (this.isCachedRecipeValid(cached, fallbackInput)) {
            return (PressurizedReactionRecipe)cached.getRecipe();
         }
      }

      PressurizedReactionRecipe foundRecipe = this.findRecipe(process, fallbackInput, outputSlot, outputTank);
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
   protected PressurizedReactionRecipe findRecipe(int process, @NotNull ItemStack fallbackInput, IInventorySlot outputSlot, @NotNull IChemicalTank inputTank) {
      return (PressurizedReactionRecipe)((ItemFluidChemical)this.getRecipeType().getInputCache())
         .findFirstRecipe(this.level, fallbackInput, this.inputFluidTank.getFluid(), this.inputChemicalTank.getStack());
   }

   protected int getNeededInput(PressurizedReactionRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getInputSolid().getNeededAmount(inputStack));
   }

   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return this.containsRecipeBAC(stack, this.inputFluidTank.getFluid(), this.inputChemicalTank.getStack())
         || this.containsRecipeCAB(stack, this.inputFluidTank.getFluid(), this.inputChemicalTank.getStack());
   }

   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipeA(stack);
   }

   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof PRCUpgradeData data) {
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

         this.inputChemicalTank.deserializeNBT(provider, data.inputChemicalTank.serializeNBT(provider));
         this.inputFluidTank.deserializeNBT(provider, data.inputFluidTank.serializeNBT(provider));
         this.outputChemicalTank.deserializeNBT(provider, data.outputTank.serializeNBT(provider));
      } else {
         super.parseUpgradeData(provider, upgradeData);
      }
   }

   @Nullable
   public IUpgradeData getUpgradeData(Provider provider) {
      return new PRCUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.inputChemicalTank,
         this.inputFluidTank,
         this.inputItemSlots,
         this.outputItemSlots,
         this.outputChemicalTank,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.inputFluidTank.setStack(FluidStack.EMPTY);
      if (!this.isRemote() && IRadiationManager.INSTANCE.isRadiationEnabled() && this.shouldDumpRadiation()) {
         IRadiationManager.INSTANCE.dumpRadiation(this.getWorldNN(), this.worldPosition, List.of(this.inputChemicalTank), false);
      }

      this.inputChemicalTank.setEmpty();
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
      Map<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> processes = ItemStackMap.createTypeAndTagMap();
      List<TileEntityExtraPRCFactory.PRCProcessInfo> emptyProcesses = new ArrayList<>();

      for (TileEntityExtraPRCFactory.PRCProcessInfo processInfo : this.processInfoSlots) {
         IInventorySlot inputSlot = processInfo.inputSlot();
         if (inputSlot.isEmpty()) {
            emptyProcesses.add(processInfo);
         } else {
            ItemStack inputStack = inputSlot.getStack();
            TileEntityExtraPRCFactory.PRCRecipeProcessInfo recipeProcessInfo = processes.computeIfAbsent(
               inputStack, i -> new TileEntityExtraPRCFactory.PRCRecipeProcessInfo()
            );
            recipeProcessInfo.processes.add(processInfo);
            recipeProcessInfo.totalCount = recipeProcessInfo.totalCount + inputStack.getCount();
            if (recipeProcessInfo.lazyMinPerSlot == null && !CommonWorldTickHandler.flushTagAndRecipeCaches) {
               CachedRecipe<PressurizedReactionRecipe> cachedRecipe = this.getCachedRecipe(processInfo.process());
               if (this.isCachedRecipeValid(cachedRecipe, inputStack)) {
                  recipeProcessInfo.item = inputStack;
                  recipeProcessInfo.recipe = (PressurizedReactionRecipe)cachedRecipe.getRecipe();
                  recipeProcessInfo.lazyMinPerSlot = (info, factory) -> factory.getNeededInput(info.recipe, (ItemStack)info.item);
               }
            }
         }
      }

      if (!processes.isEmpty()) {
         for (Entry<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> entry : processes.entrySet()) {
            TileEntityExtraPRCFactory.PRCRecipeProcessInfo recipeProcessInfo = entry.getValue();
            if (recipeProcessInfo.lazyMinPerSlot == null) {
               recipeProcessInfo.item = entry.getKey();
               recipeProcessInfo.lazyMinPerSlot = (info, factory) -> {
                  ItemStack item = (ItemStack)info.item;
                  ItemStack largerInput = item.copyWithCount(Math.min(item.getMaxStackSize() * 8 << this.tier.ordinal(), info.totalCount));
                  TileEntityExtraPRCFactory.PRCProcessInfo processInfox = info.processes.getFirst();
                  info.recipe = factory.getRecipeForInput(processInfox.process(), largerInput, processInfox.outputSlot(), this.outputChemicalTank, true);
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

   protected void addEmptySlotsAsTargets(
      Map<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> processes, List<TileEntityExtraPRCFactory.PRCProcessInfo> emptyProcesses
   ) {
      for (Entry<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> entry : processes.entrySet()) {
         TileEntityExtraPRCFactory.PRCRecipeProcessInfo recipeProcessInfo = entry.getValue();
         int minPerSlot = recipeProcessInfo.getMinPerSlot(this);
         int maxSlots = recipeProcessInfo.totalCount / minPerSlot;
         if (maxSlots > 1) {
            int processCount = recipeProcessInfo.processes.size();
            if (maxSlots > processCount) {
               ItemStack sourceStack = entry.getKey();
               int emptyToAdd = maxSlots - processCount;
               int added = 0;
               List<TileEntityExtraPRCFactory.PRCProcessInfo> toRemove = new ArrayList<>();
               Iterator var13 = emptyProcesses.iterator();

               while (true) {
                  if (var13.hasNext()) {
                     TileEntityExtraPRCFactory.PRCProcessInfo emptyProcess = (TileEntityExtraPRCFactory.PRCProcessInfo)var13.next();
                     if (!this.inputProducesOutput(emptyProcess.process(), sourceStack, emptyProcess.outputSlot(), this.outputChemicalTank, true)) {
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

   protected void distributeItems(Map<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> processes) {
      for (Entry<ItemStack, TileEntityExtraPRCFactory.PRCRecipeProcessInfo> entry : processes.entrySet()) {
         TileEntityExtraPRCFactory.PRCRecipeProcessInfo recipeProcessInfo = entry.getValue();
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
                  TileEntityExtraPRCFactory.PRCProcessInfo processInfo = recipeProcessInfo.processes.get(i);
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

   public static record PRCProcessInfo(int process, @NotNull ExtraAdvancedFactoryInputInventorySlot inputSlot, @NotNull IInventorySlot outputSlot) {
   }

   protected static class PRCRecipeProcessInfo {
      private final List<TileEntityExtraPRCFactory.PRCProcessInfo> processes = new ArrayList<>();
      @Nullable
      private ToIntBiFunction<TileEntityExtraPRCFactory.PRCRecipeProcessInfo, TileEntityExtraPRCFactory> lazyMinPerSlot;
      private Object item;
      private PressurizedReactionRecipe recipe;
      private int minPerSlot = 1;
      private int totalCount;

      public int getMinPerSlot(TileEntityExtraPRCFactory factory) {
         if (this.lazyMinPerSlot != null) {
            this.minPerSlot = Math.max(1, this.lazyMinPerSlot.applyAsInt(this, factory));
            this.lazyMinPerSlot = null;
         }

         return this.minPerSlot;
      }
   }
}
