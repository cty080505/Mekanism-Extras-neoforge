package com.jerry.mekextras.common.integration.mekmm.registries;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.jerry.mekextras.api.tier.IAdvancedTier;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeTier;
import com.jerry.mekextras.common.integration.mekmm.block.prefab.ExtraMoreMachineBlockFactoryMachine;
import com.jerry.mekextras.common.integration.mekmm.content.blocktype.ExtraMoreMachineFactory;
import com.jerry.mekextras.common.integration.mekmm.item.block.machine.ItemBlockExtraMoreMachineFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraMoreMachineFactory;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import com.jerry.mekmm.common.content.blocktype.MoreMachineFactoryType;
import com.jerry.mekmm.common.recipe.MoreMachineRecipeType;
import com.jerry.mekmm.common.recipe.lookup.cache.MoreMachineInputRecipeCache.TripleItem;
import com.jerry.mekmm.common.tile.factory.TileEntityReplicatingFactory;
import com.jerry.mekmm.common.tile.machine.TileEntityReplicator;
import com.jerry.mekmm.common.util.MoreMachineEnumUtils;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.attachments.containers.chemical.ChemicalTanksBuilder;
import mekanism.common.attachments.containers.item.ItemSlotsBuilder;
import mekanism.common.recipe.MekanismRecipeType;
import mekanism.common.recipe.lookup.cache.DoubleInputRecipeCache;
import mekanism.common.recipe.lookup.cache.TripleInputRecipeCache;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.DoubleItem;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.ItemChemical;
import mekanism.common.recipe.lookup.cache.InputRecipeCache.SingleItem;
import mekanism.common.registration.impl.BlockDeferredRegister;
import mekanism.common.registration.impl.BlockRegistryObject;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

public class ExtraMoreMachineBlocks {
   public static final BlockDeferredRegister MM_BLOCKS = new BlockDeferredRegister("mekanism_extras");
   private static final Table<ExtraFactoryTier, MoreMachineFactoryType, BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory>> MM_FACTORIES = HashBasedTable.create();

   private ExtraMoreMachineBlocks() {
   }

   private static <TILE extends TileEntityExtraMoreMachineFactory<?>> BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory> registerMoreMachineFactory(
      ExtraMoreMachineFactory<TILE> type
   ) {
      ExtraFactoryTier tier = (ExtraFactoryTier)((ExtraAttributeTier)Objects.requireNonNull((ExtraAttributeTier)type.get(ExtraAttributeTier.class))).tier();
      BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory> factory = registerTieredBlock(
         tier,
         "_" + type.getMoreMachineFactoryType().getRegistryNameComponent() + "_factory",
         () -> new ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<>(type),
         ItemBlockExtraMoreMachineFactory::new
      );
      factory.forItemHolder(
         holder -> {
            int processes = tier.processes;

            Predicate<ItemStack> recipeInputPredicate = switch (type.getMoreMachineFactoryType()) {
               case RECYCLING -> s -> ((SingleItem)MoreMachineRecipeType.RECYCLING.getInputCache()).containsInput(null, s);
               case PLANTING_STATION -> s -> ((ItemChemical)MoreMachineRecipeType.PLANTING_STATION.getInputCache()).containsInputA(null, s);
               case CNC_STAMPING -> s -> ((DoubleItem)MoreMachineRecipeType.STAMPING.getInputCache()).containsInputA(null, s);
               case CNC_LATHING -> s -> ((SingleItem)MoreMachineRecipeType.LATHING.getInputCache()).containsInput(null, s);
               case CNC_ROLLING_MILL -> s -> ((SingleItem)MoreMachineRecipeType.ROLLING_MILL.getInputCache()).containsInput(null, s);
               case PRESSING -> s -> ((TripleItem)MoreMachineRecipeType.PRESSING.getInputCache()).containsInputA(null, s);
               case REPLICATING -> TileEntityReplicator::isValidItemInput;
               default -> throw new MatchException(null, null);
            };
            switch (type.getMoreMachineFactoryType()) {
               case RECYCLING:
               case CNC_LATHING:
               case CNC_ROLLING_MILL:
                  holder.addAttachmentOnlyContainers(
                     ContainerType.ITEM, () -> ItemSlotsBuilder.builder().addBasicFactorySlots(processes, recipeInputPredicate).addEnergy().build()
                  );
                  break;
               case PLANTING_STATION:
                  holder.addAttachmentOnlyContainers(ContainerType.CHEMICAL, () -> {
                        ChemicalTanksBuilder var10000 = ChemicalTanksBuilder.builder();
                        long var10001 = 53760L * (long)processes;
                        switch (type.getMoreMachineFactoryType()) {
                           case PLANTING_STATION:
                              return var10000.addBasic(var10001, MoreMachineRecipeType.PLANTING_STATION, DoubleInputRecipeCache::containsInputB).build();
                           default:
                              throw new IllegalStateException("Factory type doesn't have a known gas recipe.");
                        }
                     })
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM,
                        () -> ItemSlotsBuilder.builder()
                              .addBasicFactorySlots(processes, recipeInputPredicate, true)
                              .addChemicalFillOrConvertSlot(1)
                              .addEnergy()
                              .build()
                     );
                  break;
               case CNC_STAMPING:
                  holder.addAttachmentOnlyContainers(
                     ContainerType.ITEM,
                     () -> ItemSlotsBuilder.builder()
                           .addBasicFactorySlots(processes, recipeInputPredicate)
                           .addInput(MekanismRecipeType.COMBINING, DoubleInputRecipeCache::containsInputB)
                           .addEnergy()
                           .build()
                  );
                  break;
               case PRESSING:
                  holder.addAttachmentOnlyContainers(
                     ContainerType.ITEM,
                     () -> ItemSlotsBuilder.builder()
                           .addBasicFactorySlots(processes, recipeInputPredicate)
                           .addInput(MoreMachineRecipeType.PRESSING, TripleInputRecipeCache::containsInputB)
                           .addInput(MoreMachineRecipeType.PRESSING, TripleInputRecipeCache::containsInputC)
                           .addEnergy()
                           .build()
                  );
                  break;
               case REPLICATING:
                  holder.addAttachmentOnlyContainers(
                        ContainerType.CHEMICAL,
                        () -> ChemicalTanksBuilder.builder().addBasic(2560000L * (long)processes, TileEntityReplicatingFactory::isValidChemicalInput).build()
                     )
                     .addAttachmentOnlyContainers(
                        ContainerType.ITEM,
                        () -> ItemSlotsBuilder.builder()
                              .addBasicFactorySlots(processes, recipeInputPredicate)
                              .addChemicalFillOrConvertSlot(0)
                              .addEnergy()
                              .build()
                     );
            }
         }
      );
      return factory;
   }

   private static <BLOCK extends Block, ITEM extends BlockItem> BlockRegistryObject<BLOCK, ITEM> registerTieredBlock(
      IAdvancedTier tier, String suffix, Supplier<? extends BLOCK> blockSupplier, BiFunction<BLOCK, Properties, ITEM> itemCreator
   ) {
      return MM_BLOCKS.register(tier.getAdvanceTier().getLowerName() + suffix, blockSupplier, itemCreator);
   }

   public static BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory> getExtraMoreMachineFactory(
      @NotNull ExtraFactoryTier tier, @NotNull MoreMachineFactoryType type
   ) {
      return (BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory>)MM_FACTORIES.get(
         tier, type
      );
   }

   public static BlockRegistryObject<ExtraMoreMachineBlockFactoryMachine.BlockExtraMoreMachineFactory<?>, ItemBlockExtraMoreMachineFactory>[] getExtraMoreMachineFactoryBlocks() {
      return MM_FACTORIES.values().toArray(new BlockRegistryObject[0]);
   }

   static {
      for (ExtraFactoryTier tier : ExtraEnumUtils.EXTRA_FACTORY_TIERS) {
         for (MoreMachineFactoryType type : MoreMachineEnumUtils.MM_FACTORY_TYPES) {
            MM_FACTORIES.put(tier, type, registerMoreMachineFactory(ExtraMoreMachineBlockTypes.getExtraMoreMachineFactory(tier, type)));
         }
      }
   }
}
