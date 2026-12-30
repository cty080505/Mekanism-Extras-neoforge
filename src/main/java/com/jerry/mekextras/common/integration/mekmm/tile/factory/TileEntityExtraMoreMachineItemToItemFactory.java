package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import com.jerry.mekextras.api.recipes.outputs.ExtraOutputHelper;
import com.jerry.mekextras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryInputInventorySlot;
import com.jerry.mekextras.common.integration.mekmm.inventory.slot.ExtraMoreMachineFactoryOutputInventorySlot;
import java.util.List;
import java.util.Set;
import mekanism.api.IContentsListener;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.api.recipes.inputs.IInputHandler;
import mekanism.api.recipes.inputs.InputHelper;
import mekanism.api.recipes.outputs.IOutputHandler;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.recipe.lookup.monitor.FactoryRecipeCacheLookupMonitor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public abstract class TileEntityExtraMoreMachineItemToItemFactory<RECIPE extends MekanismRecipe<?>> extends TileEntityExtraMoreMachineFactory<RECIPE> {
   protected IInputHandler<ItemStack>[] inputHandlers;
   protected IOutputHandler<ItemStack>[] outputHandlers;

   protected TileEntityExtraMoreMachineItemToItemFactory(
      Holder<Block> blockProvider, BlockPos pos, BlockState state, List<RecipeError> errorTypes, Set<RecipeError> globalErrorTypes
   ) {
      super(blockProvider, pos, state, errorTypes, globalErrorTypes);
   }

   @Override
   protected void addSlots(InventorySlotHelper builder, IContentsListener listener, IContentsListener updateSortingListener) {
      this.inputHandlers = new IInputHandler[this.tier.processes];
      this.outputHandlers = new IOutputHandler[this.tier.processes];
      this.processInfoSlots = new TileEntityExtraMoreMachineFactory.ProcessInfo[this.tier.processes];
      RecipeError primaryInputError = this.getPrimaryInputError();

      for (int i = 0; i < this.tier.processes; i++) {
         FactoryRecipeCacheLookupMonitor<RECIPE> lookupMonitor = this.recipeCacheLookupMonitors[i];
         IContentsListener updateSortingAndUnpause = () -> {
            updateSortingListener.onContentsChanged();
            lookupMonitor.unpause();
         };
         ExtraMoreMachineFactoryOutputInventorySlot outputSlot = ExtraMoreMachineFactoryOutputInventorySlot.at(
            this, updateSortingAndUnpause, this.getXPos(i), 57
         );
         ExtraMoreMachineFactoryInputInventorySlot inputSlot = ExtraMoreMachineFactoryInputInventorySlot.create(
            this, i, outputSlot, this.recipeCacheLookupMonitors[i], this.getXPos(i), 13
         );
         int index = i;
         ((ExtraMoreMachineFactoryInputInventorySlot)builder.addSlot(inputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_MATCHING_RECIPE, this.getWarningCheck(primaryInputError, index)));
         ((ExtraMoreMachineFactoryOutputInventorySlot)builder.addSlot(outputSlot))
            .tracksWarnings(slot -> slot.warning(WarningType.NO_SPACE_IN_OUTPUT, this.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, index)));
         this.inputHandlers[i] = InputHelper.getInputHandler(inputSlot, primaryInputError);
         this.outputHandlers[i] = ExtraOutputHelper.getOutputHandler(outputSlot, RecipeError.NOT_ENOUGH_OUTPUT_SPACE, this::getOperationsPerTick);
         this.processInfoSlots[i] = new TileEntityExtraMoreMachineFactory.ProcessInfo(i, inputSlot, outputSlot, null);
      }
   }

   protected RecipeError getPrimaryInputError() {
      return RecipeError.NOT_ENOUGH_INPUT;
   }
}
