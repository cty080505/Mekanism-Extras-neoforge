package com.jerry.mekextras.common.integration.mekaf.tile.factory;

import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.upgrade.ChemicalToChemicalUpgradeData;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToChemicalFactory;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.ChemicalToChemicalRecipe;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.OneInputCachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.client.recipe_viewer.type.RecipeViewerRecipeType;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.ISingleRecipeLookupHandler.ChemicalRecipeLookupHandler;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleChemical;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.ChemicalSlotInfo;
import mekanism.common.tile.interfaces.IBoundingBlock;
import mekanism.common.upgrade.IUpgradeData;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriPredicate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraCentrifugingFactory
   extends TileEntityExtraChemicalToChemicalFactory<ChemicalToChemicalRecipe, AdvancedFactoryType>
   implements IBoundingBlock,
   ChemicalRecipeLookupHandler<ChemicalToChemicalRecipe> {
   protected static final TriPredicate<ChemicalToChemicalRecipe, ChemicalStack, ChemicalStack> OUTPUT_CHECK = (recipe, input, output) -> output.isEmpty()
         || ChemicalStack.isSameChemical(recipe.getOutput(input), output);
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      RecipeError.NOT_ENOUGH_ENERGY_REDUCED_RATE,
      RecipeError.NOT_ENOUGH_INPUT,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(RecipeError.NOT_ENOUGH_ENERGY);

   public TileEntityExtraCentrifugingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state, AdvancedFactoryType type) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES, type);
      ConfigInfo config = this.configComponent.getConfig(TransmissionType.CHEMICAL);
      if (config != null) {
         config.addSlotInfo(DataType.INPUT, new ChemicalSlotInfo(true, false, this.inputChemicalTanks));
         List<IChemicalTank> ioTank = this.outputChemicalTanks;
         ioTank.addAll(this.inputChemicalTanks);
         config.addSlotInfo(DataType.INPUT_OUTPUT, new ChemicalSlotInfo(true, true, ioTank));
      }

      this.configComponent.addDisabledSides(new RelativeSide[]{RelativeSide.TOP});
      this.ejectorComponent = new TileComponentEjector(this);
      this.ejectorComponent
         .setOutputData(this.configComponent, new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL})
         .setCanTankEject(tank -> !this.inputChemicalTanks.contains(tank));
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<ChemicalToChemicalRecipe> cached, @NotNull ChemicalStack stack) {
      return cached != null && ((ChemicalToChemicalRecipe)cached.getRecipe()).getInput().testType(stack);
   }

   @Nullable
   protected ChemicalToChemicalRecipe findRecipe(int process, @NotNull ChemicalStack fallbackInput, @NotNull IChemicalTank outputSlot) {
      return (ChemicalToChemicalRecipe)((SingleChemical)this.getRecipeType().getInputCache())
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

   protected int getNeededInput(ChemicalToChemicalRecipe recipe, ChemicalStack inputStack) {
      return MathUtils.clampToInt(recipe.getInput().getNeededAmount(inputStack));
   }

   @NotNull
   public IMekanismRecipeTypeProvider<?, ChemicalToChemicalRecipe, SingleChemical<ChemicalToChemicalRecipe>> getRecipeType() {
      return MekanismRecipeType.CENTRIFUGING;
   }

   @Nullable
   public IRecipeViewerRecipeType<ChemicalToChemicalRecipe> recipeViewerType() {
      return RecipeViewerRecipeType.CENTRIFUGING;
   }

   @Nullable
   public ChemicalToChemicalRecipe getRecipe(int cacheIndex) {
      return (ChemicalToChemicalRecipe)this.findFirstRecipe(this.chemicalInputHandlers[cacheIndex]);
   }

   @NotNull
   public CachedRecipe<ChemicalToChemicalRecipe> createNewCachedRecipe(@NotNull ChemicalToChemicalRecipe recipe, int cacheIndex) {
      return OneInputCachedRecipe.chemicalToChemical(
            recipe, this.recheckAllRecipeErrors[cacheIndex], this.chemicalInputHandlers[cacheIndex], this.chemicalOutputHandlers[cacheIndex]
         )
         .setErrorsChanged(errors -> this.errorTracker.onErrorsChanged(errors, cacheIndex))
         .setCanHolderFunction(this::canFunction)
         .setActive(active -> this.setActiveState(active, cacheIndex))
         .setOnFinish(this::markForSave)
         .setEnergyRequirements(this.energyContainer::getEnergyPerTick, this.energyContainer)
         .setBaselineMaxOperations(() -> this.baselineMaxOperations);
   }

   @Override
   public void recalculateUpgrades(Upgrade upgrade) {
      super.recalculateUpgrades(upgrade);
      if (upgrade == Upgrade.SPEED) {
         this.baselineMaxOperations = (int)Math.pow(2.0, (double)this.upgradeComponent.getUpgrades(Upgrade.SPEED));
      }
   }

   @NotNull
   @Override
   public List<Component> getInfo(@NotNull Upgrade upgrade) {
      return upgrade == Upgrade.SPEED ? UpgradeUtils.getExpScaledInfo(this, upgrade) : super.getInfo(upgrade);
   }

   @Nullable
   public IUpgradeData getUpgradeData(Provider provider) {
      return new ChemicalToChemicalUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.inputChemicalTanks,
         this.outputChemicalTanks,
         this.isSorting(),
         this.getComponents()
      );
   }
}
