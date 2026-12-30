package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekextras.api.recipes.cache.StackableItemStackConstantChemicalToObjectCachedRecipe;
import com.jerry.mekextras.api.recipes.cache.StackablePlantingCachedRecipe;
import com.jerry.mekextras.api.recipes.outputs.ExtraOutputHelper;
import com.jerry.mekextras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryInputInventorySlot;
import com.jerry.mekextras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryOutputInventorySlot;
import com.jerry.mekmm.api.recipes.PlantingRecipe;
import com.jerry.mekmm.api.recipes.cache.PlantingNoPerTickUsageCacheRecipe;
import com.jerry.mekmm.client.recipe_viewer.MoreMachineRecipeViewerRecipeType;
import com.jerry.mekmm.common.recipe.MoreMachineRecipeType;
import com.jerry.mekmm.common.tile.machine.TileEntityPlantingStation;
import com.jerry.mekmm.common.upgrade.PlantingUpgradeData;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.Generated;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.SawmillRecipe.ChanceOutput;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.ILongInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.config.MekanismConfig;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler.ItemChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.IRecipeLookupHandler.ConstantUsageRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache.CheckRecipeType;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemChemical;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import mekanism.common.tile.interfaces.IBoundingBlock;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.InventoryUtils;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.StatUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraPlantingFactory
   extends TileEntityExtraMoreMachineFactory<PlantingRecipe>
   implements IBoundingBlock,
   IHasDumpButton,
   ConstantUsageRecipeLookupHandler,
   ItemChemicalRecipeLookupHandler<PlantingRecipe> {
   protected static final CheckRecipeType<ItemStack, ChemicalStack, PlantingRecipe, TileEntityExtraPlantingFactory.PackedStack> OUTPUT_CHECK = (recipe, itemStack, chemicalStack, output) -> {
      ChanceOutput chanceOutput = recipe.getOutput(itemStack, chemicalStack);
      ItemStack firstStack = output.firstStack;
      ItemStack secondaryStack = output.secondaryStack;
      if (InventoryUtils.areItemsStackable(chanceOutput.getMainOutput(), firstStack)) {
         if (secondaryStack.isEmpty()) {
            return true;
         } else {
            ItemStack secondaryOutput = chanceOutput.getMaxSecondaryOutput();
            return secondaryOutput.isEmpty() || ItemStack.isSameItemSameComponents(secondaryOutput, secondaryStack);
         }
      } else {
         return false;
      }
   };
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      TileEntityPlantingStation.NOT_ENOUGH_SPACE_SECONDARY_OUTPUT_ERROR,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   private IInputHandler<ItemStack>[] inputHandlers;
   private final ILongInputHandler<ChemicalStack> chemicalInputHandler;
   private IOutputHandler<ChanceOutput>[] outputHandlers;
   ChemicalInventorySlot chemicalSlot;
   IChemicalTank chemicalTank;
   private final StackableItemStackConstantChemicalToObjectCachedRecipe.StackableChemicalUsageMultiplier chemicalUsageMultiplier;
   private double chemicalPerTickMeanMultiplier = 1.0;
   private long baseTotalUsage;
   private final long[] usedSoFar;

   public TileEntityExtraPlantingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES);
      this.configComponent.setupInputConfig(TransmissionType.CHEMICAL, this.chemicalTank);
      this.configComponent.addDisabledSides(new RelativeSide[]{RelativeSide.TOP});
      this.chemicalInputHandler = InputHelper.getConstantInputHandler(this.chemicalTank);
      this.baseTotalUsage = 200L;
      this.usedSoFar = new long[this.tier.processes];
      if (this.useStatisticalMechanics()) {
         this.chemicalUsageMultiplier = (usedSoFar, operatingTicks, operationsSoFar) -> (long)StatUtils.inversePoisson(this.chemicalPerTickMeanMultiplier);
      } else {
         this.chemicalUsageMultiplier = StackableItemStackConstantChemicalToObjectCachedRecipe.StackableChemicalUsageMultiplier.constantUse(
            () -> this.baseTotalUsage, this::getChemicalTicksRequired
         );
      }
   }

   @Nullable
   public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
      ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
      this.chemicalTank = BasicChemicalTank.inputModern(53760L * (long)this.tier.processes, this::containsRecipeB, this.markAllMonitorsChanged(listener));
      builder.addTank(this.chemicalTank);
      return builder.build();
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.inputHandlers = new IInputHandler[this.tier.processes];
      this.outputHandlers = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraMoreMachineFactory.ProcessInfo[this.tier.processes];

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<PlantingRecipe> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         ExtraMoreMachineFactoryOutputInventorySlot outputSlot = ExtraMoreMachineFactoryOutputInventorySlot.at(
            this, updateSortingAndUnpause, this.getXPos(i), 57
         );
         ExtraMoreMachineFactoryOutputInventorySlot secondaryOutputSlot = ExtraMoreMachineFactoryOutputInventorySlot.at(
            this, updateSortingAndUnpause, this.getXPos(i), 77
         );
         ExtraMoreMachineFactoryInputInventorySlot inputSlot = ExtraMoreMachineFactoryInputInventorySlot.create(
            this, i, outputSlot, secondaryOutputSlot, lookupMonitor, this.getXPos(i), 13
         );
         int index = i;
         ((ExtraMoreMachineFactoryInputInventorySlot)builder.addSlot(inputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(RecipeError.NOT_ENOUGH_INPUT, index)));
         ((ExtraMoreMachineFactoryOutputInventorySlot)builder.addSlot(outputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, index)));
         ((ExtraMoreMachineFactoryOutputInventorySlot)builder.addSlot(secondaryOutputSlot))
            .tracksWarnings(
               slot -> slot.warning(
                     WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(TileEntityPlantingStation.NOT_ENOUGH_SPACE_SECONDARY_OUTPUT_ERROR, index)
                  )
            );
         this.inputHandlers[i] = InputHelper.getInputHandler(inputSlot, RecipeError.NOT_ENOUGH_INPUT);
         this.outputHandlers[i] = ExtraOutputHelper.getOutputHandler(
            outputSlot,
            RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
            secondaryOutputSlot,
            TileEntityPlantingStation.NOT_ENOUGH_SPACE_SECONDARY_OUTPUT_ERROR,
            this::getOperationsPerTick
         );
         this.processInfoSlots[i] = new TileEntityExtraMoreMachineFactory.ProcessInfo(i, inputSlot, outputSlot, secondaryOutputSlot);
      }

      builder.addSlot(this.chemicalSlot = ChemicalInventorySlot.fillOrConvert(this.chemicalTank, this::getLevel, listener, 7, 77));
   }

   protected boolean useStatisticalMechanics() {
      return MekanismConfig.usage.randomizedConsumption.get();
   }

   @Nullable
   public ChemicalInventorySlot getExtraSlot() {
      return this.chemicalSlot;
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, PlantingRecipe, ItemChemical<PlantingRecipe>> getRecipeType() {
      return MoreMachineRecipeType.PLANTING_STATION;
   }

   @Nullable
   public IRecipeViewerRecipeType<PlantingRecipe> recipeViewerType() {
      return MoreMachineRecipeViewerRecipeType.PLANTING_STATION;
   }

   @Nullable
   public PlantingRecipe getRecipe(int cacheIndex) {
      return (PlantingRecipe)this.findFirstRecipe(this.inputHandlers[cacheIndex], this.chemicalInputHandler);
   }

   @NotNull
   public CachedRecipe<PlantingRecipe> createNewCachedRecipe(@NotNull PlantingRecipe recipe, int cacheIndex) {
      CachedRecipe<PlantingRecipe> cachedRecipe;
      if (recipe.perTickUsage()) {
         cachedRecipe = StackablePlantingCachedRecipe.planting(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.inputHandlers[cacheIndex],
            this.chemicalInputHandler,
            this.chemicalUsageMultiplier,
            used -> this.usedSoFar[cacheIndex] = used,
            this.outputHandlers[cacheIndex]
         );
      } else {
         cachedRecipe = PlantingNoPerTickUsageCacheRecipe.planting(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.inputHandlers[cacheIndex], this.chemicalInputHandler, this.outputHandlers[cacheIndex]
         );
      }

      return cachedRecipe.setErrorsChanged(errors -> this.errorTracker.onErrorsChanged(errors, cacheIndex))
         .setCanHolderFunction(this::canFunction)
         .setActive(active -> this.setActiveState(active, cacheIndex))
         .setEnergyRequirements(this.energyContainer::getEnergyPerTick, this.energyContainer)
         .setRequiredTicks(this::getTicksRequired)
         .setOnFinish(this::markForSave)
         .setOperatingTicksChanged(operatingTicks -> this.progress[cacheIndex] = operatingTicks)
         .setBaselineMaxOperations(this::getOperationsPerTick);
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<PlantingRecipe> cached, @NotNull ItemStack stack) {
      if (cached == null) {
         return false;
      } else {
         PlantingRecipe cachedRecipe = (PlantingRecipe)cached.getRecipe();
         return cachedRecipe.getItemInput().testType(stack)
            && (this.chemicalTank.isEmpty() || cachedRecipe.getChemicalInput().testType(this.chemicalTank.getTypeHolder()));
      }
   }

   @Nullable
   protected PlantingRecipe findRecipe(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot
   ) {
      ItemStack extra = secondaryOutputSlot == null ? ItemStack.EMPTY : secondaryOutputSlot.getStack();
      return (PlantingRecipe)((ItemChemical)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(
            this.level, fallbackInput, this.chemicalTank.getStack(), new TileEntityExtraPlantingFactory.PackedStack(outputSlot.getStack(), extra), OUTPUT_CHECK
         );
   }

   @Override
   protected void handleSecondaryFuel() {
      this.chemicalSlot.fillTankOrConvert();
   }

   protected int getNeededInput(PlantingRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getItemInput().getNeededAmount(inputStack));
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return this.containsRecipeAB(stack, this.chemicalTank.getStack());
   }

   @Override
   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipeA(stack);
   }

   @Override
   public boolean hasSecondaryResourceBar() {
      return true;
   }

   @Override
   public void loadAdditional(@NotNull CompoundTag nbt, @NotNull Provider provider) {
      super.loadAdditional(nbt, provider);
      if (nbt.contains("used_so_far", 12)) {
         long[] savedUsed = nbt.getLongArray("used_so_far");
         if (this.tier.processes != savedUsed.length) {
            Arrays.fill(this.usedSoFar, 0L);
         }

         for (int i = 0; i < this.tier.processes && i < savedUsed.length; i++) {
            this.usedSoFar[i] = savedUsed[i];
         }
      } else {
         Arrays.fill(this.usedSoFar, 0L);
      }
   }

   @Override
   public void saveAdditional(@NotNull CompoundTag nbtTags, @NotNull Provider provider) {
      super.saveAdditional(nbtTags, provider);
      nbtTags.putLongArray("used_so_far", Arrays.copyOf(this.usedSoFar, this.usedSoFar.length));
   }

   public long getSavedUsedSoFar(int cacheIndex) {
      return this.usedSoFar[cacheIndex];
   }

   @Override
   public void recalculateUpgrades(Upgrade upgrade) {
      super.recalculateUpgrades(upgrade);
      if (upgrade == Upgrade.SPEED || upgrade == Upgrade.CHEMICAL) {
         if (this.useStatisticalMechanics()) {
            this.chemicalPerTickMeanMultiplier = MekanismUtils.getGasPerTickMeanMultiplier(this);
         } else {
            this.baseTotalUsage = MekanismUtils.getBaseUsage(this, 200);
         }
      }
   }

   @Override
   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof PlantingUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.chemicalTank.deserializeNBT(provider, data.stored.serializeNBT(provider));
         this.chemicalSlot.deserializeNBT(provider, data.chemicalSlot.serializeNBT(provider));
         System.arraycopy(data.usedSoFar, 0, this.usedSoFar, 0, data.usedSoFar.length);
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @NotNull
   public PlantingUpgradeData getUpgradeData(Provider provider) {
      return new PlantingUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.usedSoFar,
         this.chemicalTank,
         this.energySlot,
         this.chemicalSlot,
         this.inputSlots,
         this.outputSlots,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.chemicalTank.setEmpty();
   }

   @ComputerMethod
   ItemStack getSecondaryOutput(int process) throws ComputerException {
      this.validateValidProcess(process);
      IInventorySlot secondaryOutputSlot = this.processInfoSlots[process].secondaryOutputSlot();
      return secondaryOutputSlot == null ? ItemStack.EMPTY : secondaryOutputSlot.getStack();
   }

   @ComputerMethod(
      requiresPublicSecurity = true,
      methodDescription = "Empty the contents of the chemical tank into the environment"
   )
   void dumpChemical() throws ComputerException {
      this.validateSecurityIsPublic();
      this.dump();
   }

   @Generated
   public IChemicalTank getChemicalTank() {
      return this.chemicalTank;
   }

   protected static record PackedStack(ItemStack firstStack, ItemStack secondaryStack) {
   }
}
