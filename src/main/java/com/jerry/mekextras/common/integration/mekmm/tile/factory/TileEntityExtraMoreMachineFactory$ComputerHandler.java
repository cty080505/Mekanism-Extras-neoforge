package com.jerry.mekextras.common.integration.mekmm.tile.factory;

import mekanism.common.integration.computer.BaseComputerHelper;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.ComputerMethodFactory;
import mekanism.common.integration.computer.MethodData;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper;
import mekanism.common.integration.computer.annotation.MethodFactory;
import net.minecraft.world.item.ItemStack;

@MethodFactory(
   target = TileEntityExtraMoreMachineFactory.class
)
public class TileEntityExtraMoreMachineFactory$ComputerHandler extends ComputerMethodFactory<TileEntityExtraMoreMachineFactory> {
   private final String[] NAMES_process = new String[]{"process"};
   private final String[] NAMES_enabled = new String[]{"enabled"};
   private final Class[] TYPES_boolean = new Class[]{boolean.class};
   private final Class[] TYPES_int = new Class[]{int.class};

   public TileEntityExtraMoreMachineFactory$ComputerHandler() {
      this.register(
         MethodData.builder("getEnergyItem", TileEntityExtraMoreMachineFactory$ComputerHandler::energySlot$getEnergyItem)
            .returnType(ItemStack.class)
            .methodDescription("Get the contents of the energy slot.")
      );
      this.register(MethodData.builder("isAutoSortEnabled", TileEntityExtraMoreMachineFactory$ComputerHandler::isAutoSortEnabled_0).returnType(boolean.class));
      this.register(
         MethodData.builder("getEnergyUsage", TileEntityExtraMoreMachineFactory$ComputerHandler::getEnergyUsage_0)
            .returnType(long.class)
            .methodDescription("Get the energy used in the last tick by the machine")
      );
      this.register(
         MethodData.builder("getTicksRequired", TileEntityExtraMoreMachineFactory$ComputerHandler::getTicksRequired_0)
            .returnType(int.class)
            .methodDescription("Total number of ticks it takes currently for the recipe to complete")
      );
      this.register(
         MethodData.builder("setAutoSort", TileEntityExtraMoreMachineFactory$ComputerHandler::setAutoSort_1)
            .requiresPublicSecurity()
            .arguments(this.NAMES_enabled, this.TYPES_boolean)
      );
      this.register(
         MethodData.builder("getRecipeProgress", TileEntityExtraMoreMachineFactory$ComputerHandler::getRecipeProgress_1)
            .returnType(int.class)
            .arguments(this.NAMES_process, this.TYPES_int)
      );
      this.register(
         MethodData.builder("getInput", TileEntityExtraMoreMachineFactory$ComputerHandler::getInput_1)
            .returnType(ItemStack.class)
            .arguments(this.NAMES_process, this.TYPES_int)
      );
      this.register(
         MethodData.builder("getOutput", TileEntityExtraMoreMachineFactory$ComputerHandler::getOutput_1)
            .returnType(ItemStack.class)
            .arguments(this.NAMES_process, this.TYPES_int)
      );
   }

   public static Object energySlot$getEnergyItem(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(ComputerIInventorySlotWrapper.getStack(subject.energySlot));
   }

   public static Object isAutoSortEnabled_0(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.isSorting());
   }

   public static Object getEnergyUsage_0(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getLastUsage());
   }

   public static Object getTicksRequired_0(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getTicksRequired());
   }

   public static Object setAutoSort_1(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      subject.setAutoSort(helper.getBoolean(0));
      return helper.voidResult();
   }

   public static Object getRecipeProgress_1(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getRecipeProgress(helper.getInt(0)));
   }

   public static Object getInput_1(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getInput(helper.getInt(0)));
   }

   public static Object getOutput_1(TileEntityExtraMoreMachineFactory subject, BaseComputerHelper helper) throws ComputerException {
      return helper.convert(subject.getOutput(helper.getInt(0)));
   }
}
