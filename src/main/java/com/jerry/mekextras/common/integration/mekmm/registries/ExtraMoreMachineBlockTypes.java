package com.jerry.mekextras.common.integration.mekmm.registries;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeSupport;
import com.jerry.mekextras.common.content.blocktype.ExtraMachine;
import com.jerry.mekextras.common.integration.mekmm.content.blocktype.ExtraMoreMachineFactory;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import com.jerry.mekmm.common.MoreMachineLang;
import com.jerry.mekmm.common.config.MoreMachineConfig;
import com.jerry.mekmm.common.content.blocktype.MoreMachineFactoryType;
import com.jerry.mekmm.common.registries.MoreMachineContainerTypes;
import com.jerry.mekmm.common.registries.MoreMachineTileEntityTypes;
import com.jerry.mekmm.common.tile.machine.TileEntityLathe;
import com.jerry.mekmm.common.tile.machine.TileEntityPlantingStation;
import com.jerry.mekmm.common.tile.machine.TileEntityPresser;
import com.jerry.mekmm.common.tile.machine.TileEntityRecycler;
import com.jerry.mekmm.common.tile.machine.TileEntityReplicator;
import com.jerry.mekmm.common.tile.machine.TileEntityRollingMill;
import com.jerry.mekmm.common.tile.machine.TileEntityStamper;
import com.jerry.mekmm.common.util.MoreMachineEnumUtils;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeHasBounding;
import mekanism.common.registries.MekanismSounds;

public class ExtraMoreMachineBlockTypes {
   private static final Table<ExtraFactoryTier, MoreMachineFactoryType, ExtraMoreMachineFactory<?>> MM_FACTORIES = HashBasedTable.create();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityRecycler> RECYCLER = (ExtraMachine.ExtraFactoryMachine<TileEntityRecycler>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.RECYCLER, MoreMachineLang.DESCRIPTION_RECYCLER, MoreMachineFactoryType.RECYCLING
                  )
                  .withGui(() -> MoreMachineContainerTypes.RECYCLER))
               .withSound(MekanismSounds.PRECISION_SAWMILL))
            .withEnergyConfig(MoreMachineConfig.usage.recycler, MoreMachineConfig.storage.recycler))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_NO_STACK_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityPlantingStation> PLANTING_STATION = (ExtraMachine.ExtraFactoryMachine<TileEntityPlantingStation>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                        () -> MoreMachineTileEntityTypes.PLANTING_STATION,
                        MoreMachineLang.DESCRIPTION_PLANTING_STATION,
                        MoreMachineFactoryType.PLANTING_STATION
                     )
                     .withGui(() -> MoreMachineContainerTypes.PLANTING_STATION))
                  .withEnergyConfig(MoreMachineConfig.usage.plantingStation, MoreMachineConfig.storage.plantingStation))
               .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_ADVANCED_MACHINE_UPGRADES}))
            .withSound(MekanismSounds.ENRICHMENT_CHAMBER))
         .with(new Attribute[]{AttributeHasBounding.ABOVE_ONLY}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityStamper> CNC_STAMPER = (ExtraMachine.ExtraFactoryMachine<TileEntityStamper>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.CNC_STAMPER, MoreMachineLang.DESCRIPTION_CNC_STAMPER, MoreMachineFactoryType.CNC_STAMPING
                  )
                  .withGui(() -> MoreMachineContainerTypes.CNC_STAMPER))
               .withEnergyConfig(MoreMachineConfig.usage.cnc_stamper, MoreMachineConfig.storage.cnc_stamper))
            .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
         .withSound(MekanismSounds.CRUSHER))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityLathe> CNC_LATHE = (ExtraMachine.ExtraFactoryMachine<TileEntityLathe>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.CNC_LATHE, MoreMachineLang.DESCRIPTION_CNC_LATHE, MoreMachineFactoryType.CNC_LATHING
                  )
                  .withGui(() -> MoreMachineContainerTypes.CNC_LATHE))
               .withEnergyConfig(MoreMachineConfig.usage.cnc_lathe, MoreMachineConfig.storage.cnc_lathe))
            .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
         .withSound(MekanismSounds.OSMIUM_COMPRESSOR))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityRollingMill> CNC_ROLLING_MILL = (ExtraMachine.ExtraFactoryMachine<TileEntityRollingMill>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.CNC_ROLLING_MILL, MoreMachineLang.DESCRIPTION_CNC_ROLLING_MILL, MoreMachineFactoryType.CNC_ROLLING_MILL
                  )
                  .withGui(() -> MoreMachineContainerTypes.CNC_ROLLING_MILL))
               .withEnergyConfig(MoreMachineConfig.usage.cnc_rollingMill, MoreMachineConfig.storage.cnc_rollingMill))
            .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
         .withSound(MekanismSounds.COMBINER))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityPresser> PRESSER = (ExtraMachine.ExtraFactoryMachine<TileEntityPresser>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.PRESSER, MoreMachineLang.DESCRIPTION_PRESSER, MoreMachineFactoryType.PRESSING
                  )
                  .withGui(() -> MoreMachineContainerTypes.PRESSER))
               .withSound(MekanismSounds.COMBINER))
            .withEnergyConfig(MoreMachineConfig.usage.presser, MoreMachineConfig.storage.presser))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityReplicator> REPLICATOR = (ExtraMachine.ExtraFactoryMachine<TileEntityReplicator>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraMoreMachineFactoryMachine(
                     () -> MoreMachineTileEntityTypes.REPLICATOR, MoreMachineLang.DESCRIPTION_REPLICATOR, MoreMachineFactoryType.REPLICATING
                  )
                  .withGui(() -> MoreMachineContainerTypes.REPLICATOR))
               .withEnergyConfig(MoreMachineConfig.usage.itemReplicator, MoreMachineConfig.storage.itemReplicator))
            .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
         .withSound(MekanismSounds.PURIFICATION_CHAMBER))
      .build();

   private ExtraMoreMachineBlockTypes() {
   }

   public static ExtraMoreMachineFactory<?> getExtraMoreMachineFactory(ExtraFactoryTier tier, MoreMachineFactoryType type) {
      return (ExtraMoreMachineFactory<?>)MM_FACTORIES.get(tier, type);
   }

   static {
      for (ExtraFactoryTier tier : ExtraEnumUtils.EXTRA_FACTORY_TIERS) {
         for (MoreMachineFactoryType type : MoreMachineEnumUtils.MM_FACTORY_TYPES) {
            MM_FACTORIES.put(
               tier,
               type,
               (ExtraMoreMachineFactory)ExtraMoreMachineFactory.ExtraMoreMachineFactoryBuilder.createMoreMachineFactory(
                     () -> ExtraMoreMachineTileEntityTypes.getExtraMoreMachineFactoryTile(tier, type), type, tier
                  )
                  .build()
            );
         }
      }
   }
}
