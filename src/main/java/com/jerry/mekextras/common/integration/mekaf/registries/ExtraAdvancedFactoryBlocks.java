package com.jerry.mekextras.common.integration.mekaf.registries;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.jerry.mekaf.common.attachments.containers.chemical.AFChemicalTanksBuilder;
import com.jerry.mekaf.common.attachments.containers.item.AFItemSlotsBuilder;
import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekaf.common.tile.factory.TileEntityLiquifyingFactory;
import com.jerry.mekextras.api.tier.IAdvancedTier;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeTier;
import com.jerry.mekextras.common.block.prefab.BlockExtraAdvancedFactoryMachine;
import com.jerry.mekextras.common.integration.mekaf.content.blocktype.ExtraAdvancedFactory;
import com.jerry.mekextras.common.integration.mekaf.item.block.machine.ItemBlockExtraAdvancedFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import com.jerry.mekmm.common.util.MoreMachineEnumUtils;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import mekanism.api.chemical.ChemicalStack;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.attachments.containers.fluid.FluidTanksBuilder;
import mekanism.common.attachments.containers.item.ItemSlotsBuilder;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache;
import mekanism.common.recipe.lookup.cache.TripleInputRecipeCache;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.FluidChemical;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemChemical;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemFluidChemical;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleChemical;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleItem;
import mekanism.common.registration.impl.BlockDeferredRegister;
import mekanism.common.registration.impl.BlockRegistryObject;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

public class ExtraAdvancedFactoryBlocks {
   public static final BlockDeferredRegister AF_BLOCKS = new BlockDeferredRegister("mekanism_extras");
   private static final Table<ExtraFactoryTier, AdvancedFactoryType, BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory>> AF_FACTORIES = HashBasedTable.create();

   private ExtraAdvancedFactoryBlocks() {
   }

   private static <TILE extends TileEntityExtraAdvancedFactoryBase<?, ?>> BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory> registerAdvancedFactory(
      ExtraAdvancedFactory<TILE> type
   ) {
      ExtraFactoryTier tier = (ExtraFactoryTier)((ExtraAttributeTier)Objects.requireNonNull((ExtraAttributeTier)type.get(ExtraAttributeTier.class))).tier();
      BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory> factory = registerTieredBlock(
         tier,
         "_" + type.getAdvancedFactoryType().getRegistryNameComponent() + "_factory",
         () -> new BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<>(type),
         ItemBlockExtraAdvancedFactory::new
      );
      factory.forItemHolder(
         holder -> {
            int processes = tier.processes;

            Predicate<ItemStack> recipeItemInputPredicate = switch (type.getAdvancedFactoryType()) {
               case OXIDIZING -> s -> ((SingleItem)MekanismRecipeType.OXIDIZING.getInputCache()).containsInput(null, s);
               case DISSOLVING -> s -> ((ItemChemical)MekanismRecipeType.DISSOLUTION.getInputCache()).containsInputA(null, s);
               case PRESSURISED_REACTING -> s -> ((ItemFluidChemical)MekanismRecipeType.REACTION.getInputCache()).containsInputA(null, s);
               case LIQUIFYING -> TileEntityLiquifyingFactory::isValidInputStatic;
               case PIGMENT_EXTRACTING -> s -> ((SingleItem)MekanismRecipeType.PIGMENT_EXTRACTING.getInputCache()).containsInput(null, s);
               case PAINTING -> s -> ((ItemChemical)MekanismRecipeType.PAINTING.getInputCache()).containsInputA(null, s);
               default -> null;
            };

            Predicate<ChemicalStack> recipeChemicalInputPredicate;
            Predicate var6 = recipeChemicalInputPredicate = switch (type.getAdvancedFactoryType()) {
               case DISSOLVING -> s -> ((ItemChemical)MekanismRecipeType.DISSOLUTION.getInputCache()).containsInputB(null, s);
               case PRESSURISED_REACTING -> s -> ((ItemFluidChemical)MekanismRecipeType.REACTION.getInputCache()).containsInputC(null, s);
               default -> null;
               case PAINTING -> s -> ((ItemChemical)MekanismRecipeType.PAINTING.getInputCache()).containsInputB(null, s);
               case WASHING -> s -> ((FluidChemical)MekanismRecipeType.WASHING.getInputCache()).containsInputB(null, s);
               case CRYSTALLIZING -> s -> ((SingleChemical)MekanismRecipeType.CRYSTALLIZING.getInputCache()).containsInput(null, s);
               case CENTRIFUGING -> s -> ((SingleChemical)MekanismRecipeType.CENTRIFUGING.getInputCache()).containsInput(null, s);
            };
            switch (type.getAdvancedFactoryType()) {
               case OXIDIZING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder().addOutputFactoryTank(processes, 10000L * (long)processes * (long)processes).build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM, () -> AFItemSlotsBuilder.builder().addInputFactorySlots(processes, recipeItemInputPredicate).addEnergy().build()
                     );
                  break;
               case DISSOLVING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder()
                              .addBasic(2560000L * (long)processes, recipeChemicalInputPredicate)
                              .addOutputFactoryTank(processes, 10000L * (long)processes * (long)processes)
                              .build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM,
                        () -> AFItemSlotsBuilder.builder()
                              .addInputFactorySlots(processes, recipeItemInputPredicate)
                              .addChemicalFillOrConvertSlot(0)
                              .addEnergy()
                              .build()
                     );
                  break;
               case PRESSURISED_REACTING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.FLUID,
                        () -> FluidTanksBuilder.builder()
                              .addBasic(2560000 * processes, MekanismRecipeType.REACTION, TripleInputRecipeCache::containsInputB)
                              .build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder()
                              .addBasic(2560000L * (long)processes, recipeChemicalInputPredicate)
                              .addBasic(10000L * (long)processes * (long)processes)
                              .build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM, () -> ItemSlotsBuilder.builder().addBasicFactorySlots(processes, recipeItemInputPredicate).addEnergy().build()
                     );
                  break;
               case LIQUIFYING:
                  holder.addAttachmentOnlyContainers(ContainerType.FLUID, () -> FluidTanksBuilder.builder().addBasic(10000 * processes * processes).build())
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM,
                        () -> ItemSlotsBuilder.builder()
                              .addFluidDrainSlot(0)
                              .addOutput()
                              .addBasicFactorySlots(processes, recipeItemInputPredicate)
                              .addEnergy()
                              .build()
                     );
                  break;
               case PIGMENT_EXTRACTING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL, () -> AFChemicalTanksBuilder.builder().addOutputFactoryTank(processes, 10000L * (long)tier.processes).build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM, () -> AFItemSlotsBuilder.builder().addInputFactorySlots(processes, recipeItemInputPredicate).addEnergy().build()
                     );
                  break;
               case PAINTING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder()
                              .addInputFactoryTank(tier.processes, 2560000L * (long)processes, recipeChemicalInputPredicate)
                              .build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM, () -> ItemSlotsBuilder.builder().addBasicFactorySlots(processes, recipeItemInputPredicate).addEnergy().build()
                     );
                  break;
               case WASHING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.FLUID,
                        () -> FluidTanksBuilder.builder()
                              .addBasic(2560000 * processes, MekanismRecipeType.WASHING, DoubleInputRecipeCache::containsInputA)
                              .build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder()
                              .addInputFactoryTank(processes, 10000L * (long)processes, recipeChemicalInputPredicate)
                              .addOutputFactoryTank(processes, 10000L * (long)processes)
                              .build()
                     )
                     .addAttachmentOnlyContainers(ContainerType.ITEM, () -> ItemSlotsBuilder.builder().addFluidFillSlot(0).addOutput().addEnergy().build());
                  break;
               case CRYSTALLIZING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder().addInputFactoryTank(processes, 10000L * (long)processes, recipeChemicalInputPredicate).build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM, () -> AFItemSlotsBuilder.builder().addOutputFactorySlots(tier.processes).addEnergy().build()
                     );
                  break;
               case CENTRIFUGING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> AFChemicalTanksBuilder.builder()
                              .addInputFactoryTank(processes, 10000L * (long)processes, recipeChemicalInputPredicate)
                              .addOutputFactoryTank(processes, 10000L * (long)processes)
                              .build()
                     )
                     .addAttachmentOnlyContainers(ContainerType.ITEM, () -> ItemSlotsBuilder.builder().addEnergy().build());
            }
         }
      );
      return factory;
   }

   private static <BLOCK extends Block, ITEM extends BlockItem> BlockRegistryObject<BLOCK, ITEM> registerTieredBlock(
      IAdvancedTier tier, String suffix, Supplier<? extends BLOCK> blockSupplier, BiFunction<BLOCK, Properties, ITEM> itemCreator
   ) {
      return AF_BLOCKS.register(tier.getAdvanceTier().getLowerName() + suffix, blockSupplier, itemCreator);
   }

   public static BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory> getExtraAdvancedFactory(
      @NotNull ExtraFactoryTier tier, @NotNull AdvancedFactoryType type
   ) {
      return (BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory>)AF_FACTORIES.get(tier, type);
   }

   public static BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory>[] getExtraAdvancedFactoryBlocks() {
      return AF_FACTORIES.values().toArray(new BlockRegistryObject[0]);
   }

   static {
      for (ExtraFactoryTier tier : ExtraEnumUtils.EXTRA_FACTORY_TIERS) {
         for (AdvancedFactoryType type : MoreMachineEnumUtils.ADVANCED_FACTORY_TYPES) {
            AF_FACTORIES.put(tier, type, registerAdvancedFactory(ExtraAdvancedFactoryBlockTypes.getExtraAdvancedFactory(tier, type)));
         }
      }
   }
}
