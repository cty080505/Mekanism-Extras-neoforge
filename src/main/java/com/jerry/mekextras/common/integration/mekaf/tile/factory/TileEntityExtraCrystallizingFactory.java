package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.ChemicalToItemUpgradeData;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToItemFactory;
import java.util.List;
import java.util.Set;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.ISingleRecipeLookupHandler.ChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleChemical;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.InventoryUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriPredicate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraCrystallizingFactory
   extends TileEntityExtraChemicalToItemFactory<ChemicalCrystallizerRecipe, AdvancedFactoryType>
   implements ChemicalRecipeLookupHandler<ChemicalCrystallizerRecipe> {
   protected static final TriPredicate<ChemicalCrystallizerRecipe, ChemicalStack, ItemStack> OUTPUT_CHECK = (recipe, input, output) -> InventoryUtils.areItemsStackable(
         recipe.getOutput(input), output
      );
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_INPUT, RecipeError.NOT_ENOUGH_OUTPUT_SPACE, RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY);

   public TileEntityExtraCrystallizingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent.setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM});
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<ChemicalCrystallizerRecipe> cached, @NotNull ChemicalStack stack) {
      return cached != null && ((ChemicalCrystallizerRecipe)cached.getRecipe()).getInput().testType(stack);
   }

   @Nullable
   protected ChemicalCrystallizerRecipe findRecipe(int process, @NotNull ChemicalStack fallbackInput, @NotNull IInventorySlot outputSlot) {
      return (ChemicalCrystallizerRecipe)((SingleChemical)this.getRecipeType().getInputCache())
         .findTypeBasedRecipe(this.level, fallbackInput, outputSlot.getStack(), OUTPUT_CHECK);
   }

   @Override
   public boolean isChemicalValidForTank(@NotNull ChemicalStack stack) {
      return this.containsRecipe(stack);
   }

   @Override
   public boolean isValidInputChemical(@NotNull ChemicalStack stack) {
      return this.containsRecipe(stack);
   }

   protected int getNeededInput(ChemicalCrystallizerRecipe recipe, ChemicalStack inputStack) {
      return MathUtils.clampToInt(recipe.getInput().getNeededAmount(inputStack));
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, ChemicalCrystallizerRecipe, SingleChemical<ChemicalCrystallizerRecipe>> getRecipeType() {
      return MekanismRecipeType.CRYSTALLIZING;
   }

   @Nullable
   public IRecipeViewerRecipeType<ChemicalCrystallizerRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.CRYSTALLIZING;
   }

   @Nullable
   public ChemicalCrystallizerRecipe getRecipe(int cacheIndex) {
      return (ChemicalCrystallizerRecipe)this.findFirstRecipe(this.chemicalInputHandlers[cacheIndex]);
   }

   @NotNull
   public CachedRecipe<ChemicalCrystallizerRecipe> createNewCachedRecipe(@NotNull ChemicalCrystallizerRecipe recipe, int cacheIndex) {
      return OneInputCachedRecipe.crystallizing(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.chemicalInputHandlers[cacheIndex], this.itemOutputHandlers[cacheIndex]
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
   public IUpgradeData getUpgradeData(Provider provider) {
      return new ChemicalToItemUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.inputChemicalTanks,
         this.outputItemSlots,
         this.isSorting(),
         this.getComponents()
      );
   }
}
