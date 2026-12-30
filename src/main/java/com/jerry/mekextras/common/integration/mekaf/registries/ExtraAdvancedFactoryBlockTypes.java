package com.jerry.mekextras.common.integration.mekaf.registries;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeSupport;
import com.jerry.mekextras.common.content.blocktype.ExtraMachine;
import com.jerry.mekextras.common.integration.mekaf.content.blocktype.ExtraAdvancedFactory;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import com.jerry.mekmm.common.util.MoreMachineEnumUtils;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeHasBounding;
import mekanism.common.block.attribute.AttributeSideConfig;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.config.MekanismConfig;
import mekanism.common.registries.MekanismContainerTypes;
import mekanism.common.registries.MekanismSounds;
import mekanism.common.registries.MekanismTileEntityTypes;
import mekanism.common.tile.machine.TileEntityChemicalCrystallizer;
import mekanism.common.tile.machine.TileEntityChemicalDissolutionChamber;
import mekanism.common.tile.machine.TileEntityChemicalOxidizer;
import mekanism.common.tile.machine.TileEntityChemicalWasher;
import mekanism.common.tile.machine.TileEntityIsotopicCentrifuge;
import mekanism.common.tile.machine.TileEntityNutritionalLiquifier;
import mekanism.common.tile.machine.TileEntityPaintingMachine;
import mekanism.common.tile.machine.TileEntityPigmentExtractor;
import mekanism.common.tile.machine.TileEntityPressurizedReactionChamber;

public class ExtraAdvancedFactoryBlockTypes {
   private static final Table<ExtraFactoryTier, AdvancedFactoryType, ExtraAdvancedFactory<?>> AF_FACTORIES = HashBasedTable.create();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityChemicalOxidizer> CHEMICAL_OXIDIZER = (ExtraMachine.ExtraFactoryMachine<TileEntityChemicalOxidizer>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.CHEMICAL_OXIDIZER, MekanismLang.DESCRIPTION_CHEMICAL_OXIDIZER, AdvancedFactoryType.OXIDIZING
                  )
                  .withGui(() -> MekanismContainerTypes.CHEMICAL_OXIDIZER))
               .withSound(MekanismSounds.CHEMICAL_OXIDIZER))
            .withEnergyConfig(MekanismConfig.usage.chemicalOxidizer, MekanismConfig.storage.chemicalOxidizer))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityChemicalDissolutionChamber> CHEMICAL_DISSOLUTION_CHAMBER = (ExtraMachine.ExtraFactoryMachine<TileEntityChemicalDissolutionChamber>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.CHEMICAL_DISSOLUTION_CHAMBER,
                     MekanismLang.DESCRIPTION_CHEMICAL_DISSOLUTION_CHAMBER,
                     AdvancedFactoryType.DISSOLVING
                  )
                  .withGui(() -> MekanismContainerTypes.CHEMICAL_DISSOLUTION_CHAMBER))
               .withSound(MekanismSounds.CHEMICAL_DISSOLUTION_CHAMBER))
            .withEnergyConfig(MekanismConfig.usage.chemicalDissolutionChamber, MekanismConfig.storage.chemicalDissolutionChamber))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_ADVANCED_MACHINE_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityChemicalWasher> CHEMICAL_WASHER = (ExtraMachine.ExtraFactoryMachine<TileEntityChemicalWasher>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.CHEMICAL_WASHER, MekanismLang.DESCRIPTION_CHEMICAL_WASHER, AdvancedFactoryType.WASHING
                  )
                  .withGui(() -> MekanismContainerTypes.CHEMICAL_WASHER))
               .withSound(MekanismSounds.CHEMICAL_WASHER))
            .withEnergyConfig(MekanismConfig.usage.chemicalWasher, MekanismConfig.storage.chemicalWasher))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_NO_STACK_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityPressurizedReactionChamber> PRESSURIZED_REACTION_CHAMBER = (ExtraMachine.ExtraFactoryMachine<TileEntityPressurizedReactionChamber>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.PRESSURIZED_REACTION_CHAMBER,
                     MekanismLang.DESCRIPTION_PRESSURIZED_REACTION_CHAMBER,
                     AdvancedFactoryType.PRESSURISED_REACTING
                  )
                  .withGui(() -> MekanismContainerTypes.PRESSURIZED_REACTION_CHAMBER))
               .withSound(MekanismSounds.PRESSURIZED_REACTION_CHAMBER))
            .withEnergyConfig(MekanismConfig.usage.pressurizedReactionBase, MekanismConfig.storage.pressurizedReactionBase))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityChemicalCrystallizer> CHEMICAL_CRYSTALLIZER = (ExtraMachine.ExtraFactoryMachine<TileEntityChemicalCrystallizer>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.CHEMICAL_CRYSTALLIZER, MekanismLang.DESCRIPTION_CHEMICAL_CRYSTALLIZER, AdvancedFactoryType.CRYSTALLIZING
                  )
                  .withGui(() -> MekanismContainerTypes.CHEMICAL_CRYSTALLIZER))
               .withSound(MekanismSounds.CHEMICAL_CRYSTALLIZER))
            .withEnergyConfig(MekanismConfig.usage.chemicalCrystallizer, MekanismConfig.storage.chemicalCrystallizer))
         .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityIsotopicCentrifuge> ISOTOPIC_CENTRIFUGE = (ExtraMachine.ExtraFactoryMachine<TileEntityIsotopicCentrifuge>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                        () -> MekanismTileEntityTypes.ISOTOPIC_CENTRIFUGE, MekanismLang.DESCRIPTION_ISOTOPIC_CENTRIFUGE, AdvancedFactoryType.CENTRIFUGING
                     )
                     .withGui(() -> MekanismContainerTypes.ISOTOPIC_CENTRIFUGE))
                  .withEnergyConfig(MekanismConfig.usage.isotopicCentrifuge, MekanismConfig.storage.isotopicCentrifuge))
               .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_NO_STACK_UPGRADES}))
            .withSound(MekanismSounds.ISOTOPIC_CENTRIFUGE))
         .with(new Attribute[]{AttributeHasBounding.ABOVE_ONLY}))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityNutritionalLiquifier> NUTRITIONAL_LIQUIFIER = (ExtraMachine.ExtraFactoryMachine<TileEntityNutritionalLiquifier>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                     () -> MekanismTileEntityTypes.NUTRITIONAL_LIQUIFIER, MekanismLang.DESCRIPTION_NUTRITIONAL_LIQUIFIER, AdvancedFactoryType.LIQUIFYING
                  )
                  .withGui(() -> MekanismContainerTypes.NUTRITIONAL_LIQUIFIER))
               .withEnergyConfig(MekanismConfig.usage.nutritionalLiquifier, MekanismConfig.storage.nutritionalLiquifier))
            .with(new Attribute[]{ExtraAttributeUpgradeSupport.EXTRA_MACHINE_UPGRADES}))
         .withSound(MekanismSounds.NUTRITIONAL_LIQUIFIER))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityPigmentExtractor> PIGMENT_EXTRACTOR = (ExtraMachine.ExtraFactoryMachine<TileEntityPigmentExtractor>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                           () -> MekanismTileEntityTypes.PIGMENT_EXTRACTOR, MekanismLang.DESCRIPTION_PIGMENT_EXTRACTOR, AdvancedFactoryType.PIGMENT_EXTRACTING
                        )
                        .withGui(() -> MekanismContainerTypes.PIGMENT_EXTRACTOR))
                     .withSound(MekanismSounds.PIGMENT_EXTRACTOR))
                  .withEnergyConfig(MekanismConfig.usage.pigmentExtractor, MekanismConfig.storage.pigmentExtractor))
               .with(new Attribute[]{AttributeUpgradeSupport.DEFAULT_MACHINE_UPGRADES}))
            .with(new Attribute[]{AttributeSideConfig.ADVANCED_ELECTRIC_MACHINE}))
         .withComputerSupport("pigmentExtractor"))
      .build();
   public static final ExtraMachine.ExtraFactoryMachine<TileEntityPaintingMachine> PAINTING_MACHINE = (ExtraMachine.ExtraFactoryMachine<TileEntityPaintingMachine>)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)((ExtraMachine.ExtraMachineBuilder)ExtraMachine.ExtraMachineBuilder.createExtraAdvancedFactoryMachine(
                           () -> MekanismTileEntityTypes.PAINTING_MACHINE, MekanismLang.DESCRIPTION_PAINTING_MACHINE, AdvancedFactoryType.PAINTING
                        )
                        .withGui(() -> MekanismContainerTypes.PAINTING_MACHINE))
                     .withSound(MekanismSounds.PAINTING_MACHINE))
                  .withEnergyConfig(MekanismConfig.usage.paintingMachine, MekanismConfig.storage.paintingMachine))
               .with(new Attribute[]{AttributeUpgradeSupport.DEFAULT_MACHINE_UPGRADES}))
            .with(new Attribute[]{AttributeSideConfig.ADVANCED_ELECTRIC_MACHINE}))
         .withComputerSupport("paintingMachine"))
      .build();

   private ExtraAdvancedFactoryBlockTypes() {
   }

   public static ExtraAdvancedFactory<?> getExtraAdvancedFactory(ExtraFactoryTier tier, AdvancedFactoryType type) {
      return (ExtraAdvancedFactory<?>)AF_FACTORIES.get(tier, type);
   }

   static {
      for (ExtraFactoryTier tier : ExtraEnumUtils.EXTRA_FACTORY_TIERS) {
         for (AdvancedFactoryType type : MoreMachineEnumUtils.ADVANCED_FACTORY_TYPES) {
            AF_FACTORIES.put(
               tier,
               type,
               (ExtraAdvancedFactory)ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder.createAdvancedFactory(
                     () -> ExtraAdvancedFactoryTileEntityTypes.getExtraAdvancedFactoryTile(tier, type), type, tier
                  )
                  .build()
            );
         }
      }
   }
}
