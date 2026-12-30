package com.jerry.mekextras.common.integration.mekaf.capabilities.energy;

import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import java.util.function.Predicate;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.block.attribute.AttributeEnergy;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import org.jetbrains.annotations.Nullable;

public class ExtraAdvancedFactoryEnergyContainer extends MachineEnergyContainer<TileEntityExtraAdvancedFactoryBase<?, ?>> {
   public static ExtraAdvancedFactoryEnergyContainer input(TileEntityExtraAdvancedFactoryBase<?, ?> tile, @Nullable IContentsListener listener) {
      AttributeEnergy electricBlock = validateBlock(tile);
      return new ExtraAdvancedFactoryEnergyContainer(
         electricBlock.getStorage(), electricBlock.getUsage(), notExternal, ConstantPredicates.alwaysTrue(), tile, listener
      );
   }

   private ExtraAdvancedFactoryEnergyContainer(
      long maxEnergy,
      long energyPerTick,
      Predicate<AutomationType> canExtract,
      Predicate<AutomationType> canInsert,
      TileEntityExtraAdvancedFactoryBase<?, ?> tile,
      @Nullable IContentsListener listener
   ) {
      super(maxEnergy, energyPerTick, canExtract, canInsert, tile, listener);
   }

   public long getBaseEnergyPerTick() {
      return super.getBaseEnergyPerTick() + ((TileEntityExtraAdvancedFactoryBase)this.tile).getRecipeEnergyRequired();
   }
}
