package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekextras.common.inventory.slot.StackableInputInventorySlot;
import com.jerry.mekextras.common.upgrade.ExtraPressingUpgradeData;
import com.jerry.mekmm.api.recipes.TripleItemToItemRecipe;
import com.jerry.mekmm.api.recipes.cache.ThreeInputCachedRecipe;
import com.jerry.mekmm.client.recipe_viewer.MoreMachineRecipeViewerRecipeType;
import com.jerry.mekmm.common.recipe.MoreMachineRecipeType;
import com.jerry.mekmm.common.recipe.lookup.TripleItemRecipeLookupHandler;
import com.jerry.mekmm.common.recipe.lookup.cache.MoreMachineInputRecipeCache.TripleItem;
import com.jerry.mekmm.common.tile.machine.TileEntityPresser;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.math.MathUtils;
import mekanism.api.recipes.cache.CachedRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.client.recipe_viewer.type.IRecipeViewerRecipeType;
import mekanism.common.Mekanism;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper;
import mekanism.common.integration.computer.annotation.WrappingComputerMethod;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.slot.InputInventorySlot;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.recipe.IMekanismRecipeTypeProvider;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.component.config.slot.InventorySlotInfo;
import mekanism.common.upgrade.IUpgradeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TileEntityExtraPressingFactory
   extends TileEntityExtraMoreMachineItemToItemFactory<TripleItemToItemRecipe>
   implements TripleItemRecipeLookupHandler<TripleItemToItemRecipe> {
   private static final List<RecipeError> TRACKED_ERROR_TYPES = List.of(
      RecipeError.NOT_ENOUGH_ENERGY,
      TileEntityPresser.NOT_ENOUGH_PRIMARY_INPUT_ERROR,
      RecipeError.NOT_ENOUGH_SECONDARY_INPUT,
      TileEntityPresser.NOT_ENOUGH_TERTIARY_INPUT_ERROR,
      RecipeError.NOT_ENOUGH_OUTPUT_SPACE,
      RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT
   );
   private static final Set<RecipeError> GLOBAL_ERROR_TYPES = Set.of(
      RecipeError.NOT_ENOUGH_ENERGY, RecipeError.NOT_ENOUGH_SECONDARY_INPUT, TileEntityPresser.NOT_ENOUGH_TERTIARY_INPUT_ERROR
   );
   private final IInputHandler<ItemStack> secondaryInputHandler;
   private final IInputHandler<ItemStack> tertiaryInputHandler;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getSecondaryInput"},
      docPlaceholder = "secondary input slot"
   )
   StackableInputInventorySlot secondarySlot;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getTertiaryInput"},
      docPlaceholder = "tertiary input slot"
   )
   StackableInputInventorySlot tertiarySlot;

   public TileEntityExtraPressingFactory(Holder<Block> blockProvider, BlockPos pos, BlockState state) {
      super(blockProvider, pos, state, TRACKED_ERROR_TYPES, GLOBAL_ERROR_TYPES);
      ConfigInfo itemConfig = this.configComponent.getConfig(TransmissionType.ITEM);
      if (itemConfig != null) {
         itemConfig.addSlotInfo(DataType.INPUT_1, new InventorySlotInfo(true, false, this.inputSlots));
         itemConfig.addSlotInfo(DataType.INPUT_2, new InventorySlotInfo(true, false, new IInventorySlot[]{this.secondarySlot}));
         itemConfig.addSlotInfo(DataType.OUTPUT, new InventorySlotInfo(false, true, this.outputSlots));
         List<IInventorySlot> ioSlots = new ArrayList<>(this.inputSlots);
         ioSlots.addAll(this.outputSlots);
         ioSlots.add(this.secondarySlot);
         itemConfig.addSlotInfo(DataType.INPUT_OUTPUT, new InventorySlotInfo(true, true, ioSlots));
         itemConfig.addSlotInfo(DataType.EXTRA, new InventorySlotInfo(true, true, new IInventorySlot[]{this.tertiarySlot}));
         itemConfig.addSlotInfo(DataType.ENERGY, new InventorySlotInfo(true, true, new IInventorySlot[]{this.energySlot}));
      }

      this.secondaryInputHandler = InputHelper.getInputHandler(this.secondarySlot, RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
      this.tertiaryInputHandler = InputHelper.getInputHandler(this.tertiarySlot, TileEntityPresser.NOT_ENOUGH_TERTIARY_INPUT_ERROR);
   }

   @Override
   protected RecipeError getPrimaryInputError() {
      return TileEntityPresser.NOT_ENOUGH_PRIMARY_INPUT_ERROR;
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      super.addSlots(builder, listener, updateSortingListener);
      ((StackableInputInventorySlot)builder.addSlot(
            this.secondarySlot = StackableInputInventorySlot.at(this.tier, this::containsRecipeB, this.markAllMonitorsChanged(listener), 7, 57)
         ))
         .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT, 0)));
      ((StackableInputInventorySlot)builder.addSlot(
            this.tertiarySlot = StackableInputInventorySlot.at(this.tier, this::containsRecipeC, this.markAllMonitorsChanged(listener), 7, 37)
         ))
         .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(TileEntityPresser.NOT_ENOUGH_TERTIARY_INPUT_ERROR, 0)));
      this.tertiarySlot.setSlotType(ContainerSlotType.EXTRA);
   }

   @Nullable
   protected InputInventorySlot getExtraSlot() {
      return this.tertiarySlot;
   }

   @Override
   protected boolean defaultsIOConfig() {
      return false;
   }

   @Override
   protected boolean isCachedRecipeValid(@Nullable CachedRecipe<TripleItemToItemRecipe> cached, @NotNull ItemStack stack) {
      if (cached == null) {
         return false;
      } else {
         TripleItemToItemRecipe cachedRecipe = (TripleItemToItemRecipe)cached.getRecipe();
         return cachedRecipe.getFirstInput().testType(stack)
            && (this.secondarySlot.isEmpty() || cachedRecipe.getSecondInput().testType(this.secondarySlot.getStack()))
            && (this.tertiarySlot.isEmpty() || cachedRecipe.getThirdInput().testType(this.tertiarySlot.getStack()));
      }
   }

   @Nullable
   protected TripleItemToItemRecipe findRecipe(
      int process, @NotNull ItemStack fallbackInput, @NotNull IInventorySlot outputSlot, @Nullable IInventorySlot secondaryOutputSlot
   ) {
      return (TripleItemToItemRecipe)((TripleItem)this.getRecipeType().getInputCache())
         .findFirstRecipe(this.level, fallbackInput, this.secondarySlot.getStack(), this.tertiarySlot.getStack());
   }

   protected int getNeededInput(TripleItemToItemRecipe recipe, ItemStack inputStack) {
      return MathUtils.clampToInt(recipe.getFirstInput().getNeededAmount(inputStack));
   }

   @Override
   public boolean isItemValidForSlot(@NotNull ItemStack stack) {
      return this.containsRecipeABC(stack, this.secondarySlot.getStack(), this.tertiarySlot.getStack());
   }

   @Override
   public boolean isValidInputItem(@NotNull ItemStack stack) {
      return this.containsRecipeA(stack);
   }

   @NotNull
   public IMekanismRecipeTypeProvider<RecipeInput, TripleItemToItemRecipe, TripleItem<TripleItemToItemRecipe>> getRecipeType() {
      return MoreMachineRecipeType.PRESSING;
   }

   @Nullable
   public IRecipeViewerRecipeType<TripleItemToItemRecipe> recipeViewerType() {
      return MoreMachineRecipeViewerRecipeType.PRESSING;
   }

   @Nullable
   public TripleItemToItemRecipe getRecipe(int cacheIndex) {
      return (TripleItemToItemRecipe)this.findFirstRecipe(this.inputHandlers[cacheIndex], this.secondaryInputHandler, this.tertiaryInputHandler);
   }

   @NotNull
   public CachedRecipe<TripleItemToItemRecipe> createNewCachedRecipe(@NotNull TripleItemToItemRecipe recipe, int cacheIndex) {
      return ThreeInputCachedRecipe.TripleItemToItem(
            recipe,
            this.recheckAllRecipeErrors[cacheIndex],
            this.inputHandlers[cacheIndex],
            this.secondaryInputHandler,
            this.tertiaryInputHandler,
            this.outputHandlers[cacheIndex]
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

   @Override
   public void parseUpgradeData(Provider provider, @NotNull IUpgradeData upgradeData) {
      if (upgradeData instanceof ExtraPressingUpgradeData data) {
         super.parseUpgradeData(provider, upgradeData);
         this.secondarySlot.deserializeNBT(provider, data.secondarySlot.serializeNBT(provider));
         this.tertiarySlot.deserializeNBT(provider, data.tertiarySlot.serializeNBT(provider));
      } else {
         Mekanism.logger.warn("Unhandled upgrade data.", new Throwable());
      }
   }

   @NotNull
   public ExtraPressingUpgradeData getUpgradeData(Provider provider) {
      return new ExtraPressingUpgradeData(
         provider,
         this.redstone,
         this.getControlType(),
         this.getEnergyContainer(),
         this.progress,
         this.energySlot,
         this.secondarySlot,
         this.tertiarySlot,
         this.inputSlots,
         this.outputSlots,
         this.isSorting(),
         this.getComponents()
      );
   }
}
