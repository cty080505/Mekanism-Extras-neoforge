package com.jerry.mekextras.common.inventory.slot.chemical;

import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.functions.ConstantPredicates;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.inventory.slot.chemical.ChemicalInventorySlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

@NothingNullByDefault
public class ExtraFactoryChemicalInventorySlot extends ChemicalInventorySlot {
   private final TileEntityExtraFactory<?> factory;

   protected ExtraFactoryChemicalInventorySlot(
      TileEntityExtraFactory<?> factory,
      IChemicalTank chemicalTank,
      Supplier<Level> worldSupplier,
      Predicate<ItemStack> canExtract,
      Predicate<ItemStack> canInsert,
      @Nullable IContentsListener listener,
      int x,
      int y
   ) {
      super(chemicalTank, worldSupplier, canExtract, canInsert, ConstantPredicates.alwaysTrue(), listener, x, y);
      this.factory = factory;
   }

   public static ExtraFactoryChemicalInventorySlot fillOrConverts(
      TileEntityExtraFactory<?> factory, IChemicalTank gasTank, Supplier<Level> worldSupplier, @Nullable IContentsListener listener, int x, int y
   ) {
      Objects.requireNonNull(gasTank, "Gas tank cannot be null");
      Objects.requireNonNull(worldSupplier, "World supplier cannot be null");
      return new ExtraFactoryChemicalInventorySlot(
         factory,
         gasTank,
         worldSupplier,
         getFillOrConvertExtractPredicate(gasTank, worldSupplier),
         getFillOrConvertInsertPredicate(gasTank, worldSupplier),
         listener,
         x,
         y
      );
   }

   private static Predicate<ItemStack> getFillOrConvertExtractPredicate(IChemicalTank chemicalTank, Supplier<Level> levelSupplier) {
      return stack -> {
         IChemicalHandler handler = (IChemicalHandler)Capabilities.CHEMICAL.getCapability(stack);
         if (handler != null) {
            for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
               if (chemicalTank.isValid(handler.getChemicalInTank(tank))) {
                  return false;
               }
            }
         }

         ChemicalStack conversion = getPotentialConversion(levelSupplier.get(), stack);
         return conversion.isEmpty() || !chemicalTank.isValid(conversion);
      };
   }

   private static Predicate<ItemStack> getFillOrConvertInsertPredicate(IChemicalTank chemicalTank, Supplier<Level> levelSupplier) {
      return stack -> {
         if (fillInsertCheck(chemicalTank, stack)) {
            return true;
         } else {
            ChemicalStack conversion = getPotentialConversion(levelSupplier.get(), stack);
            if (conversion.isEmpty()) {
               return false;
            } else {
               return chemicalTank.insert(conversion, Action.SIMULATE, AutomationType.INTERNAL).getAmount() < conversion.getAmount()
                  ? true
                  : chemicalTank.getNeeded() == 0L && chemicalTank.isTypeEqual(conversion) && chemicalTank.isValid(conversion);
            }
         }
      };
   }

   public int getLimit(ItemStack stack) {
      if (!stack.isEmpty() && Capabilities.CHEMICAL.hasCapability(stack)) {
         return super.getLimit(stack);
      } else {
         try {
            return Math.multiplyExact(super.getLimit(stack) * this.factory.tier.processes, 8 << this.factory.tier.ordinal());
         } catch (ArithmeticException var3) {
            return Integer.MAX_VALUE;
         }
      }
   }
}
