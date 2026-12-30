package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToItemAdvancedFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.ItemStackConstantChemicalToObjectCachedRecipe;
import mekanism.api.recipes.cache.TwoInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.cache.ItemStackConstantChemicalToObjectCachedRecipe.ChemicalUsageMultiplier;
import mekanism.api.recipes.inputs.ILongInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.vanilla_input.SingleItemChemicalRecipeInput;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerChemicalTankWrapper;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper;
import mekanism.common.integration.computer.annotation.WrappingComputerMethod;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler.ItemChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.IRecipeLookupHandler.ConstantUsageRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache.CheckRecipeType;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemChemical;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.interfaces.IHasDumpButton;
import mekanism.common.upgrade.AdvancedMachineUpgradeData;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.InventoryUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraPaintingFactory
   extends TileEntityExtraItemToItemAdvancedFactory<ItemStackChemicalToItemStackRecipe, AdvancedFactoryType>
   implements ConstantUsageRecipeLookupHandler,
   ItemChemicalRecipeLookupHandler<ItemStackChemicalToItemStackRecipe>,
   IHasDumpButton {
   private static final CheckRecipeType<ItemStack, ChemicalStack, ItemStackChemicalToItemStackRecipe, ItemStack> OUTPUT_CHECK = (recipe, input, extra, output) -> InventoryUtils.areItemsStackable(
         (ItemStack)recipe.getOutput(input, extra), output
      );
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   @WrappingComputerMethod(
      wrapper = ComputerChemicalTankWrapper.class,
      methodNames = {"getChemicalInput", "getChemicalInputCapacity", "getChemicalInputNeeded", "getChemicalInputFilledPercentage"},
      docPlaceholder = "chemical tank"
   )
   public IChemicalTank chemicalTank;
   private final ChemicalUsageMultiplier chemicalUsageMultiplier = ChemicalUsageMultiplier.constantUse(this::getTicksRequired, this::getTicksRequired);
   private final long[] usedSoFar;
   private final ILongInputHandler<ChemicalStack> chemicalInputHandler;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getInputChemicalItem"},
      docPlaceholder = "chemical slot"
   )
   ChemicalInventorySlot chemicalInputSlot;

   public TileEntityExtraPaintingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      this.configComponent.setupInputConfig(TransmissionType.CHEMICAL, this.chemicalTank);
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent.setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL});
      this.usedSoFar = new long[this.tier.processes];
      this.chemicalInputHandler = InputHelper.getInputHandler(this.chemicalTank, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   }

   @Override
   protected void addTanks(ChemicalTankHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      builder.addTank(
         this.chemicalTank = BasicChemicalTank.inputModern(2560000L * (long)this.tier.processes, this::containsRecipeB, this.markAllMonitorsChanged(listener))
      );
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      super.addSlots(builder, listener, updateSortingListener);
      builder.addSlot(this.chemicalInputSlot = ChemicalInventorySlot.fillOrConvert(this.chemicalTank, this::getLevel, listener, 7, 57));
   }

   @Nullable
   @Override
   protected IInventorySlot getExtraSlot() {
      return this.chemicalInputSlot;
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<ItemStackChemicalToItemStackRecipe> cached, @NotNull ItemStack stack) {
      if (cached == null) {
         return false;
      } else {
         ItemStackChemicalToItemStackRecipe cachedRecipe = (ItemStackChemicalToItemStackRecipe)cached.getRecipe();
         return cachedRecipe.getItemInput().testType(stack)
            && (this.chemicalTank.isEmpty() || cachedRecipe.getChemicalInput().testType(this.chemicalTank.getTypeHolder()));
      }
   }

   @Nullable
   protected ItemStackChemicalToItemStackRecipe findRecipe(int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot) {
      return (ItemStackChemicalToItemStackRecipe)((ItemChemical)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(this.level, fallbackInput, this.chemicalTank.getStack(), outputSlot.getStack(), OUTPUT_CHECK);
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return this.containsRecipeBA(stack, this.chemicalTank.getStack());
   }

   @Override
   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipeA(stack);
   }

   protected int getNeededInput(ItemStackChemicalToItemStackRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getItemInput().getNeededAmount(inputStack));
   }

   @Override
   public IChemicalTank getChemicalTankBar() {
      return this.chemicalTank;
   }

   @Override
   public boolean hasExtraResourceBar() {
      return true;
   }

   @NotNull
   public IMekanismRecipeTypeProvider<SingleItemChemicalRecipeInput, ItemStackChemicalToItemStackRecipe, ItemChemical<ItemStackChemicalToItemStackRecipe>> getRecipeType() {
      return MekanismRecipeType.PAINTING;
   }

   public IRecipeViewerRecipeType<ItemStackChemicalToItemStackRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.PAINTING;
   }

   @Nullable
   public ItemStackChemicalToItemStackRecipe getRecipe(int cacheIndex) {
      return (ItemStackChemicalToItemStackRecipe)this.findFirstRecipe(this.itemInputHandlers[cacheIndex], this.chemicalInputHandler);
   }

   @NotNull
   public CachedRecipe<ItemStackChemicalToItemStackRecipe> createNewCachedRecipe(@NotNull ItemStackChemicalToItemStackRecipe recipe, int cacheIndex) {
      CachedRecipe<ItemStackChemicalToItemStackRecipe> cachedRecipe;
      if (recipe.perTickUsage()) {
         cachedRecipe = ItemStackConstantChemicalToObjectCachedRecipe.toItem(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.itemInputHandlers[cacheIndex],
            this.chemicalInputHandler,
            this.chemicalUsageMultiplier,
            used -> this.usedSoFar[cacheIndex] = used,
            this.itemOutputHandlers[cacheIndex]
         );
      } else {
         cachedRecipe = TwoInputCachedRecipe.itemChemicalToItem(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.itemInputHandlers[cacheIndex], this.chemicalInputHandler, this.itemOutputHandlers[cacheIndex]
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

   @NotNull
   public CompoundTag getUpdateTag(@NotNull Provider provider) {
      return super.getUpdateTag(provider);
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
      if (upgradeData instanceof AdvancedMachineUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.chemicalTank.deserializeNBT(provider, data.stored.serializeNBT(provider));
         this.chemicalInputSlot.deserializeNBT(provider, data.chemicalSlot.serializeNBT(provider));
         System.arraycopy(data.usedSoFar, 0, this.usedSoFar, 0, data.usedSoFar.length);
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @NotNull
   public AdvancedMachineUpgradeData getUpgradeData(Provider provider) {
      return new AdvancedMachineUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.usedSoFar,
         this.chemicalTank,
         this.chemicalInputSlot,
         this.energySlot,
         this.inputItemSlots,
         this.outputItemSlots,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.chemicalTank.setEmpty();
   }
}
