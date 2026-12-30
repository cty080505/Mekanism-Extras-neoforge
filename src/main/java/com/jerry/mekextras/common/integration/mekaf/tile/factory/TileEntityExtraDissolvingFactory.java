package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.ItemChemicalToChemicalUpgradeData;
import com.jerry.mekextras.api.recipes.cache.StackableItemStackConstantChemicalToObjectCachedRecipe;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToChemicalFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ChemicalDissolutionRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.TwoInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.ILongInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler.ItemChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.IRecipeLookupHandler.ConstantUsageRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache.CheckRecipeType;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemChemical;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.StatUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraDissolvingFactory
   extends TileEntityExtraItemToChemicalFactory<ChemicalDissolutionRecipe, AdvancedFactoryType>
   implements IHasDumpButton,
   ConstantUsageRecipeLookupHandler,
   ItemChemicalRecipeLookupHandler<ChemicalDissolutionRecipe> {
   private static final CheckRecipeType<ItemStack, ChemicalStack, ChemicalDissolutionRecipe, ChemicalStack> OUTPUT_CHECK = (recipe, input, extra, output) -> output.isEmpty()
         || ChemicalStack.isSameChemical((ChemicalStack)recipe.getOutput(input, extra), output);
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_ENERGY_REDUCED_RATE,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   private final ILongInputHandler<ChemicalStack> chemicalInputHandler;
   private final StackableItemStackConstantChemicalToObjectCachedRecipe.StackableChemicalUsageMultiplier injectUsageMultiplier;
   private double injectUsage = 1.0;
   private final long[] usedSoFar;
   public IChemicalTank chemicalTank;
   ChemicalInventorySlot chemicalInputSlot;

   public TileEntityExtraDissolvingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
      if (itemConfig != null) {
         itemConfig.addSlotInfo(DataType.EXTRA, new InventorySlotInfo(true, true, new IInventorySlot[]{this.chemicalInputSlot}));
      }

      ConfigInfo chemicalConfig = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (chemicalConfig != null) {
         chemicalConfig.addSlotInfo(DataType.INPUT, new ChemicalSlotInfo(true, false, new IChemicalTank[]{this.chemicalTank}));
         List<IChemicalTank> ioTank = new ArrayList<>(List.of(this.chemicalTank));
         ioTank.addAll(this.outputChemicalTanks);
         chemicalConfig.addSlotInfo(DataType.INPUT_OUTPUT, new ChemicalSlotInfo(true, true, ioTank));
      }

      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent
         .setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL})
         .setCanTankEject(tank -> tank != this.chemicalTank);
      this.usedSoFar = new long[this.tier.processes];
      this.chemicalInputHandler = InputHelper.getConstantInputHandler(this.chemicalTank);
      this.injectUsageMultiplier = (usedSoFar, operatingTicks, operationsSoFar) -> (long)StatUtils.inversePoisson(this.injectUsage);
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      super.addTanks(builder, listener, updateSortingListener);
      builder.addTank(
         this.chemicalTank = BasicChemicalTank.inputModern(2560000L * (long)this.tier.processes, this::containsRecipeB, this.markAllMonitorsChanged(listener))
      );
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      super.addSlots(builder, listener, updateSortingListener);
      builder.addSlot(this.chemicalInputSlot = ChemicalInventorySlot.fillOrConvert(this.chemicalTank, this::getLevel, listener, 7, 70));
   }

   @Override
   public IChemicalTank getChemicalTankBar() {
      return this.chemicalTank;
   }

   @Override
   protected void handleSecondaryFuel() {
      this.chemicalInputSlot.fillTankOrConvert();
   }

   @Override
   public boolean hasExtraResourceBar() {
      return true;
   }

   @Contract("null, _ -> false")
   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<ChemicalDissolutionRecipe> cached, @NotNull ItemStack stack) {
      if (cached == null) {
         return false;
      } else {
         ChemicalDissolutionRecipe cachedRecipe = (ChemicalDissolutionRecipe)cached.getRecipe();
         return cachedRecipe.getItemInput().testType(stack)
            && (this.chemicalTank.isEmpty() || cachedRecipe.getChemicalInput().testType(this.chemicalTank.getTypeHolder()));
      }
   }

   @Nullable
   protected ChemicalDissolutionRecipe findRecipe(int process, @NotNull ItemStack fallbackInput, @NotNull IChemicalTank outputSlot) {
      return (ChemicalDissolutionRecipe)((ItemChemical)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(this.level, fallbackInput, this.chemicalTank.getStack(), outputSlot.getStack(), OUTPUT_CHECK);
   }

   protected int getNeededInput(ChemicalDissolutionRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getItemInput().getNeededAmount(inputStack));
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return this.containsRecipeBA(stack, this.chemicalTank.getStack());
   }

   @Override
   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipeA(stack);
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, ChemicalDissolutionRecipe, ItemChemical<ChemicalDissolutionRecipe>> getRecipeType() {
      return MekanismRecipeType.DISSOLUTION;
   }

   @Nullable
   public IRecipeViewerRecipeType<ChemicalDissolutionRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.DISSOLUTION;
   }

   @Nullable
   public ChemicalDissolutionRecipe getRecipe(int cacheIndex) {
      return (ChemicalDissolutionRecipe)this.findFirstRecipe(this.itemInputHandlers[cacheIndex], this.chemicalInputHandler);
   }

   @NotNull
   public CachedRecipe<ChemicalDissolutionRecipe> createNewCachedRecipe(@NotNull ChemicalDissolutionRecipe recipe, int cacheIndex) {
      CachedRecipe<ChemicalDissolutionRecipe> cachedRecipe;
      if (recipe.perTickUsage()) {
         cachedRecipe = StackableItemStackConstantChemicalToObjectCachedRecipe.dissolution(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.itemInputHandlers[cacheIndex],
            this.chemicalInputHandler,
            this.injectUsageMultiplier,
            used -> this.usedSoFar[cacheIndex] = used,
            this.chemicalOutputHandlers[cacheIndex]
         );
      } else {
         cachedRecipe = TwoInputCachedRecipe.itemChemicalToChemical(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.itemInputHandlers[cacheIndex],
            this.chemicalInputHandler,
            this.chemicalOutputHandlers[cacheIndex]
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
   public int getBaseTicksRequired() {
      return 100;
   }

   @Override
   public void recalculateUpgrades(Upgrade upgrade) {
      super.recalculateUpgrades(upgrade);
      if (upgrade == Upgrade.CHEMICAL || upgrade == Upgrade.SPEED) {
         this.injectUsage = MekanismUtils.getGasPerTickMeanMultiplier(this);
      }
   }

   public long getSavedUsedSoFar(int cacheIndex) {
      return this.usedSoFar[cacheIndex];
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

   @Override
   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof ItemChemicalToChemicalUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.chemicalTank.deserializeNBT(provider, data.inputTank.serializeNBT(provider));
         this.chemicalInputSlot.deserializeNBT(provider, data.chemicalSlot.serializeNBT(provider));
         System.arraycopy(data.usedSoFar, 0, this.usedSoFar, 0, data.usedSoFar.length);
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @Nullable
   public IUpgradeData getUpgradeData(Provider provider) {
      return new ItemChemicalToChemicalUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.usedSoFar,
         this.energySlot,
         this.chemicalInputSlot,
         this.inputItemSlots,
         this.chemicalTank,
         this.outputChemicalTanks,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.chemicalTank.setEmpty();
   }
}
