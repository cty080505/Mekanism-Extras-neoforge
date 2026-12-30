package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekmm.client.recipe_viewer.MoreMachineRecipeViewerRecipeType;
import com.jerry.mekmm.common.recipe.MoreMachineRecipeType;
import java.util.List;
import java.util.Set;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.lookup.ISingleRecipeLookupHandler.ItemRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleItem;
import mekanism.common.upgrade.MachineUpgradeData;
import mekanism.common.util.InventoryUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriPredicate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraMoreMachineItemStackToItemStackFactory
   extends TileEntityExtraMoreMachineItemToItemFactory<ItemStackToItemStackRecipe>
   implements ItemRecipeLookupHandler<ItemStackToItemStackRecipe> {
   private static final TriPredicate<ItemStackToItemStackRecipe, ItemStack, ItemStack> OUTPUT_CHECK = (recipe, input, output) -> InventoryUtils.areItemsStackable(
         recipe.getOutput(input), output
      );
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_INPUT, RecipeError.NOT_ENOUGH_OUTPUT_SPACE, RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY);

   public TileEntityExtraMoreMachineItemStackToItemStackFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES);
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return true;
   }

   @Override
   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipe(stack);
   }

   protected int getNeededInput(ItemStackToItemStackRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getInput().getNeededAmount(inputStack));
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<ItemStackToItemStackRecipe> cached, @NotNull ItemStack stack) {
      return cached != null && ((ItemStackToItemStackRecipe)cached.getRecipe()).getInput().testType(stack);
   }

   protected ItemStackToItemStackRecipe findRecipe(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot
   ) {
      return (ItemStackToItemStackRecipe)((SingleItem)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(this.level, fallbackInput, outputSlot.getStack(), OUTPUT_CHECK);
   }

   @NotNull
   public IMekanismRecipeTypeProvider<SingleRecipeInput, ItemStackToItemStackRecipe, SingleItem<ItemStackToItemStackRecipe>> getRecipeType() {
      return switch (this.type) {
         case CNC_LATHING -> MoreMachineRecipeType.LATHING;
         case CNC_ROLLING_MILL -> MoreMachineRecipeType.ROLLING_MILL;
         default -> throw new IllegalStateException("Unexpected more machine factory type: " + this.type);
      };
   }

   public IRecipeViewerRecipeType<ItemStackToItemStackRecipe> recipeViewerType() {
      return switch (this.type) {
         case CNC_LATHING -> MoreMachineRecipeViewerRecipeType.LATHE;
         case CNC_ROLLING_MILL -> MoreMachineRecipeViewerRecipeType.ROLLING_MILL;
         default -> throw new IllegalStateException("Unexpected more machine factory type: " + this.type);
      };
   }

   @Nullable
   public ItemStackToItemStackRecipe getRecipe(int cacheIndex) {
      return (ItemStackToItemStackRecipe)this.findFirstRecipe(this.inputHandlers[cacheIndex]);
   }

   @NotNull
   public CachedRecipe<ItemStackToItemStackRecipe> createNewCachedRecipe(@NotNull ItemStackToItemStackRecipe recipe, int cacheIndex) {
      return OneInputCachedRecipe.itemToItem(recipe, this.recheckAllRecipeErrors[cacheIndex], this.inputHandlers[cacheIndex], this.outputHandlers[cacheIndex])
         .setErrorsChanged(errors -> this.errorTracker.onErrorsChanged(errors, cacheIndex))
         .setCanHolderFunction(this::canFunction)
         .setActive(active -> this.setActiveState(active, cacheIndex))
         .setEnergyRequirements(this.energyContainer::getEnergyPerTick, this.energyContainer)
         .setRequiredTicks(this::getTicksRequired)
         .setOnFinish(this::markForSave)
         .setOperatingTicksChanged(operatingTicks -> this.progress[cacheIndex] = operatingTicks)
         .setBaselineMaxOperations(this::getOperationsPerTick);
   }

   @NotNull
   public MachineUpgradeData getUpgradeData(Provider provider) {
      return new MachineUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.inputSlots,
         this.outputSlots,
         this.isSorting(),
         this.getComponents()
      );
   }
}
