package com.jerry.mekextras.common.integration.mekaf.registries;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekextras.common.block.prefab.BlockExtraAdvancedFactoryMachine;
import com.jerry.mekextras.common.integration.mekaf.item.block.machine.ItemBlockExtraAdvancedFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraCentrifugingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraCrystallizingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraDissolvingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraItemStackToChemicalStackFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraLiquifyingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPRCFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPaintingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraWashingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.registration.impl.BlockRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeDeferredRegister;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ExtraAdvancedFactoryTileEntityTypes {
   public static final TileEntityTypeDeferredRegister AF_TILE_ENTITY_TYPES = new TileEntityTypeDeferredRegister("mekanism_extras");
   private static final Table<ExtraFactoryTier, AdvancedFactoryType, TileEntityTypeRegistryObject<? extends TileEntityExtraAdvancedFactoryBase<?, ?>>> AF_FACTORIES = HashBasedTable.create();

   private ExtraAdvancedFactoryTileEntityTypes() {
   }

   private static void registerFactory(
      ExtraFactoryTier tier,
      AdvancedFactoryType type,
      ExtraAdvancedFactoryTileEntityTypes.ExtraAdvancedBlockEntityFactory<? extends TileEntityExtraAdvancedFactoryBase<?, ?>> factoryConstructor
   ) {
      BlockRegistryObject<BlockExtraAdvancedFactoryMachine.BlockExtraAdvancedFactory<?>, ItemBlockExtraAdvancedFactory> block = ExtraAdvancedFactoryBlocks.getExtraAdvancedFactory(
         tier, type
      );
      TileEntityTypeRegistryObject<? extends TileEntityExtraAdvancedFactoryBase<?, ?>> tileRO = AF_TILE_ENTITY_TYPES.mekBuilder(
            block, (pos, state) -> factoryConstructor.create(block, pos, state, type)
         )
         .clientTicker(TileEntityMekanism::tickClient)
         .serverTicker(TileEntityMekanism::tickServer)
         .withSimple(Capabilities.CONFIG_CARD)
         .build();
      AF_FACTORIES.put(tier, type, tileRO);
   }

   public static TileEntityTypeRegistryObject<? extends TileEntityExtraAdvancedFactoryBase<?, ?>> getExtraAdvancedFactoryTile(
      ExtraFactoryTier tier, AdvancedFactoryType type
   ) {
      return (TileEntityTypeRegistryObject<? extends TileEntityExtraAdvancedFactoryBase<?, ?>>)AF_FACTORIES.get(tier, type);
   }

   public static TileEntityTypeRegistryObject<? extends TileEntityExtraAdvancedFactoryBase<?, ?>>[] getExtraAdvancedFactoryTiles() {
      return AF_FACTORIES.values().toArray(new TileEntityTypeRegistryObject[0]);
   }

   static {
      for (ExtraFactoryTier tier : ExtraEnumUtils.EXTRA_FACTORY_TIERS) {
         registerFactory(tier, AdvancedFactoryType.OXIDIZING, TileEntityExtraItemStackToChemicalStackFactory::new);
         registerFactory(tier, AdvancedFactoryType.DISSOLVING, TileEntityExtraDissolvingFactory::new);
         registerFactory(tier, AdvancedFactoryType.WASHING, TileEntityExtraWashingFactory::new);
         registerFactory(tier, AdvancedFactoryType.PRESSURISED_REACTING, TileEntityExtraPRCFactory::new);
         registerFactory(tier, AdvancedFactoryType.CRYSTALLIZING, TileEntityExtraCrystallizingFactory::new);
         registerFactory(tier, AdvancedFactoryType.CENTRIFUGING, TileEntityExtraCentrifugingFactory::new);
         registerFactory(tier, AdvancedFactoryType.LIQUIFYING, TileEntityExtraLiquifyingFactory::new);
         registerFactory(tier, AdvancedFactoryType.PIGMENT_EXTRACTING, TileEntityExtraItemStackToChemicalStackFactory::new);
         registerFactory(tier, AdvancedFactoryType.PAINTING, TileEntityExtraPaintingFactory::new);
      }
   }

   @FunctionalInterface
   private interface ExtraAdvancedBlockEntityFactory<BE extends BlockEntity> {
      BE create(Holder<Block> var1, BlockPos var2, BlockState var3, AdvancedFactoryType var4);
   }
}
