package com.jerry.mekextras.common.integration.mekaf.inventory.slot;

import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import mekanism.api.IContentsListener;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.inventory.container.slot.ContainerSlotType;
import mekanism.common.inventory.slot.BasicInventorySlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

@NothingNullByDefault
public class ExtraAdvancedFactoryOutputInventorySlot extends BasicInventorySlot {
   private final TileEntityExtraAdvancedFactoryBase<?, ?> factory;

   public static ExtraAdvancedFactoryOutputInventorySlot at(
      TileEntityExtraAdvancedFactoryBase<?, ?> factory, @Nullable IContentsListener listener, int x, int y
   ) {
      return new ExtraAdvancedFactoryOutputInventorySlot(factory, listener, x, y);
   }

   private ExtraAdvancedFactoryOutputInventorySlot(TileEntityExtraAdvancedFactoryBase<?, ?> factory, @Nullable IContentsListener listener, int x, int y) {
      super(ConstantPredicates.alwaysTrueBi(), ConstantPredicates.internalOnly(), ConstantPredicates.alwaysTrue(), listener, x, y);
      this.setSlotType(ContainerSlotType.OUTPUT);
      this.factory = factory;
   }

   public int getLimit(ItemStack stack) {
      try {
         return Math.multiplyExact(super.getLimit(stack), 8 << this.factory.tier.ordinal());
      } catch (ArithmeticException var3) {
         return Integer.MAX_VALUE;
      }
   }
}
