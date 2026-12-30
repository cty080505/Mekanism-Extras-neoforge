package com.jerry.mekextras.common.integration.mekaf.tile.factory.base;

import mekanism.common.integration.computer.BaseComputerHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.ComputerMethodFactory;
import mekanism.common.integration.computer.MethodData;
import mekanism.common.integration.computer.annotation.MethodFactory;
import net.minecraft.world.item.ItemStack;

@MethodFactory(
   target = TileEntityExtraItemToItemAdvancedFactory.class
)
public class TileEntityExtraItemToItemAdvancedFactory$ComputerHandler extends ComputerMethodFactory<TileEntityExtraItemToItemAdvancedFactory> {
   private final String[] NAMES_process = new String[]{"process"};
   private final Class[] TYPES_1980e = new Class[]{int.class};

   public TileEntityExtraItemToItemAdvancedFactory$ComputerHandler() {
      this.register(
         MethodData.builder("getInput", TileEntityExtraItemToItemAdvancedFactory$ComputerHandler::getInput_1)
            .returnType(ItemStack.class)
            .arguments(this.NAMES_process, this.TYPES_1980e)
      );
      this.register(
         MethodData.builder("getOutput", TileEntityExtraItemToItemAdvancedFactory$ComputerHandler::getOutput_1)
            .returnType(ItemStack.class)
            .arguments(this.NAMES_process, this.TYPES_1980e)
      );
   }

   public static Object getInput_1(TileEntityExtraItemToItemAdvancedFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getInput(helper.getInt(0)));
   }

   public static Object getOutput_1(TileEntityExtraItemToItemAdvancedFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getOutput(helper.getInt(0)));
   }
}
