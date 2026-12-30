package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekmm.api.datamaps.IMoreMachineDataMapTypes;
import com.jerry.mekmm.api.datamaps.ItemReplicatorRecipe;
import com.jerry.mekmm.api.recipes.basic.MMBasicItemStackChemicalToItemStackRecipe;
import com.jerry.mekmm.api.recipes.cache.ReplicatorCachedRecipe;
import com.jerry.mekmm.client.recipe_viewer.MoreMachineRecipeViewerRecipeType;
import com.jerry.mekmm.common.recipe.impl.ReplicatorIRecipeSingle;
import com.jerry.mekmm.common.registries.MoreMachineChemicals;
import java.util.List;
import java.util.Set;
import lombok.Generated;
import mekanism.api.IContentsListener;
import mekanism.api.chemical.BasicChemicalTank;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import mekanism.api.recipes.inputs.ILongInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.holder.chemical.ChemicalTankHelper;
import mekanism.common.capabilities.holder.chemical.IChemicalTankHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.lookup.IDoubleRecipeLookupHandler.ItemChemicalRecipeLookupHandler;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraReplicatingFactory
   extends TileEntityExtraMoreMachineItemToItemFactory<MMBasicItemStackChemicalToItemStackRecipe>
   implements IHasDumpButton,
   ItemChemicalRecipeLookupHandler<MMBasicItemStackChemicalToItemStackRecipe> {
   protected static final CheckRecipeType<ItemStack, ChemicalStack, MMBasicItemStackChemicalToItemStackRecipe, ItemStack> OUTPUT_CHECK = (recipe, input, extra, output) -> InventoryUtils.areItemsStackable(
         recipe.getOutput(input, extra), output
      );
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
   public static final long MAX_GAS = 10000L;
   private final ILongInputHandler<ChemicalStack> chemicalInputHandler;
   public IChemicalTank chemicalTank;
   ChemicalInventorySlot chemicalSlot;

   public TileEntityExtraReplicatingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES);
      this.configComponent.setupInputConfig(TransmissionType.CHEMICAL, this.chemicalTank);
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent.setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM});
      this.chemicalInputHandler = InputHelper.getConstantInputHandler(this.chemicalTank);
   }

   @Nullable
   public ChemicalInventorySlot getExtraSlot() {
      return this.chemicalSlot;
   }

   @Nullable
   public IChemicalTankHolder getInitialChemicalTanks(IContentsListener listener) {
      ChemicalTankHelper builder = ChemicalTankHelper.forSideWithConfig(this);
      this.chemicalTank = BasicChemicalTank.inputModern(
         2560000L * (long)this.tier.processes, TileEntityExtraReplicatingFactory::isValidChemicalInput, this.markAllMonitorsChanged(listener)
      );
      builder.addTank(this.chemicalTank);
      return builder.build();
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      super.addSlots(builder, listener, updateSortingListener);
      builder.addSlot(this.chemicalSlot = ChemicalInventorySlot.fillOrConvert(this.chemicalTank, this::getLevel, listener, 7, 57));
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<MMBasicItemStackChemicalToItemStackRecipe> cached, @NotNull ItemStack stack) {
      return cached != null && isValidChemicalInput(this.chemicalTank.getStack());
   }

   @Nullable
   protected MMBasicItemStackChemicalToItemStackRecipe findRecipe(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot
   ) {
      return null;
   }

   @Override
   protected void handleSecondaryFuel() {
      this.chemicalSlot.fillTankOrConvert();
   }

   protected int getNeededInput(MMBasicItemStackChemicalToItemStackRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getItemInput().getNeededAmount(inputStack));
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return true;
   }

   public static boolean isValidChemicalInput(ChemicalStack stack) {
      return stack.is(MoreMachineChemicals.UU_MATTER);
   }

   @Override
   public boolean isValidInputItem(ItemStack stack) {
      return IMoreMachineDataMapTypes.INSTANCE.getItemReplicatorRecipe(stack.getItemHolder()) != null;
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, MMBasicItemStackChemicalToItemStackRecipe, ItemChemical<MMBasicItemStackChemicalToItemStackRecipe>> getRecipeType() {
      return null;
   }

   @Nullable
   public MMBasicItemStackChemicalToItemStackRecipe getRecipe(int cacheIndex) {
      return getRecipe((ItemStack)this.inputHandlers[cacheIndex].getInput(), (ChemicalStack)this.chemicalInputHandler.getInput());
   }

   @NotNull
   public CachedRecipe<MMBasicItemStackChemicalToItemStackRecipe> createNewCachedRecipe(
      @NotNull MMBasicItemStackChemicalToItemStackRecipe recipe, int cacheIndex
   ) {
      return ReplicatorCachedRecipe.createItemReplicator(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.inputHandlers[cacheIndex], this.chemicalInputHandler, this.outputHandlers[cacheIndex]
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

   @Nullable
   public IRecipeViewerRecipeType<MMBasicItemStackChemicalToItemStackRecipe> recipeViewerType() {
      return MoreMachineRecipeViewerRecipeType.REPLICATOR;
   }

   public static MMBasicItemStackChemicalToItemStackRecipe getRecipe(ItemStack itemStack, ChemicalStack chemicalStack) {
      if (!chemicalStack.isEmpty() && !itemStack.isEmpty()) {
         Holder<Item> itemHolder = itemStack.getItemHolder();
         ItemReplicatorRecipe itemReplicatorRecipe = IMoreMachineDataMapTypes.INSTANCE.getItemReplicatorRecipe(itemHolder);
         return itemReplicatorRecipe != null
            ? new ReplicatorIRecipeSingle(
               (ItemStackIngredient)IngredientCreatorAccess.item().fromHolder(itemHolder, 1),
               IngredientCreatorAccess.chemicalStack().fromHolder(MoreMachineChemicals.UU_MATTER, itemReplicatorRecipe.UUAmount()),
               new ItemStack(itemHolder, 1)
            )
            : null;
      } else {
         return null;
      }
   }

   @Override
   public boolean hasSecondaryResourceBar() {
      return true;
   }

   @Override
   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof AdvancedMachineUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.chemicalTank.deserializeNBT(provider, data.stored.serializeNBT(provider));
         this.chemicalSlot.deserializeNBT(provider, data.chemicalSlot.serializeNBT(provider));
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @Nullable
   public AdvancedMachineUpgradeData getUpgradeData(Provider provider) {
      return new AdvancedMachineUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         null,
         this.chemicalTank,
         this.chemicalSlot,
         this.energySlot,
         this.inputSlots,
         this.outputSlots,
         this.isSorting(),
         this.getComponents()
      );
   }

   public void dump() {
      this.chemicalTank.setEmpty();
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
}
