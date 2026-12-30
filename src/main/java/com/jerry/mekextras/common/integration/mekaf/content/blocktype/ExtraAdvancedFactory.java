package com.jerry.mekextras.common.integration.mekaf.content.blocktype;

import com.jerry.mekaf.common.block.attribute.AttributeAdvancedFactoryType;
import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryBlockShapes;
import com.jerry.mekaf.common.content.blocktype.AdvancedFactoryType;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeTier;
import com.jerry.mekextras.common.block.attribute.ExtraAttributeUpgradeable;
import com.jerry.mekextras.common.content.blocktype.ExtraMachine;
import com.jerry.mekextras.common.integration.mekaf.registries.ExtraAdvancedFactoryBlockTypes;
import com.jerry.mekextras.common.integration.mekaf.registries.ExtraAdvancedFactoryBlocks;
import com.jerry.mekextras.common.integration.mekaf.registries.ExtraAdvancedFactoryContainerTypes;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.tier.ExtraFactoryTier;
import com.jerry.mekextras.common.util.ExtraEnumUtils;
import java.util.function.Supplier;
import mekanism.api.math.MathUtils;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.attribute.AttributeEnergy;
import mekanism.common.block.attribute.AttributeGui;
import mekanism.common.block.attribute.AttributeHasBounding;
import mekanism.common.block.attribute.AttributeParticleFX;
import mekanism.common.block.attribute.AttributeSideConfig;
import mekanism.common.block.attribute.AttributeSound;
import mekanism.common.block.attribute.AttributeUpgradeSupport;
import mekanism.common.content.blocktype.BlockTypeTile.BlockTileBuilder;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.lib.math.Pos3D;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.registration.impl.ContainerTypeRegistryObject;
import mekanism.common.registration.impl.TileEntityTypeRegistryObject;
import net.minecraft.core.particles.ParticleTypes;
import org.jetbrains.annotations.NotNull;

public class ExtraAdvancedFactory<TILE extends TileEntityExtraAdvancedFactoryBase<?, ?>> extends ExtraMachine.ExtraFactoryMachine<TILE> {
   private final ExtraMachine.ExtraFactoryMachine<?> origMachine;

   public ExtraAdvancedFactory(
      Supplier<TileEntityTypeRegistryObject<TILE>> tileEntityRegistrar,
      Supplier<ContainerTypeRegistryObject<? extends MekanismContainer>> containerRegistrar,
      ExtraMachine.ExtraFactoryMachine<?> origMachine,
      ExtraFactoryTier tier
   ) {
      super(tileEntityRegistrar, MekanismLang.DESCRIPTION_FACTORY, origMachine.getAdvancedFactoryType());
      this.origMachine = origMachine;
      this.setMachineData(tier);
      this.add(new Attribute[]{new AttributeGui(containerRegistrar, null), new ExtraAttributeTier<>(tier)});
      if (tier.ordinal() < ExtraEnumUtils.EXTRA_FACTORY_TIERS.length - 1) {
         this.add(
            new Attribute[]{
               new ExtraAttributeUpgradeable(
                  () -> ExtraAdvancedFactoryBlocks.getExtraAdvancedFactory(
                        ExtraEnumUtils.EXTRA_FACTORY_TIERS[tier.ordinal() + 1], origMachine.getAdvancedFactoryType()
                     )
               )
            }
         );
      }
   }

   private void setMachineData(ExtraFactoryTier tier) {
      this.setFrom(this.origMachine, new Class[]{AttributeSound.class, AttributeAdvancedFactoryType.class, AttributeUpgradeSupport.class});
      AttributeEnergy origEnergy = (AttributeEnergy)this.origMachine.get(AttributeEnergy.class);
      if (origEnergy != null) {
         this.add(
            new Attribute[]{
               new AttributeEnergy(
                  origEnergy::getUsage,
                  () -> MathUtils.clampToLong(
                        (double)(Math.max(origEnergy.getConfigStorage(), origEnergy.getUsage()) * (long)tier.processes * (long)tier.processes)
                     )
               )
            }
         );
      }
   }

   @NotNull
   private static <TILE extends TileEntityExtraAdvancedFactoryBase<?, ?>> ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder<ExtraAdvancedFactory<TILE>, TILE, ?> getExtraAdvancedFactoryTILEAdvancedFactoryBuilder(
      Supplier<TileEntityTypeRegistryObject<TILE>> tileEntityRegistrar, AdvancedFactoryType type, ExtraFactoryTier tier
   ) {
      ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder<ExtraAdvancedFactory<TILE>, TILE, ?> builder = new ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder<>(
         new ExtraAdvancedFactory<>(tileEntityRegistrar, () -> ExtraAdvancedFactoryContainerTypes.ADVANCED_FACTORY, getBaseMachine(type), tier)
      );
      builder.withComputerSupport(tier.getAdvanceTier().getLowerName() + type.getRegistryNameComponentCapitalized() + "Factory");
      return builder;
   }

   private static ExtraMachine.ExtraFactoryMachine<?> getBaseMachine(AdvancedFactoryType type) {
      return switch (type) {
         case OXIDIZING -> ExtraAdvancedFactoryBlockTypes.CHEMICAL_OXIDIZER;
         case DISSOLVING -> ExtraAdvancedFactoryBlockTypes.CHEMICAL_DISSOLUTION_CHAMBER;
         case CRYSTALLIZING -> ExtraAdvancedFactoryBlockTypes.CHEMICAL_CRYSTALLIZER;
         case PIGMENT_EXTRACTING -> ExtraAdvancedFactoryBlockTypes.PIGMENT_EXTRACTOR;
         case PAINTING -> ExtraAdvancedFactoryBlockTypes.PAINTING_MACHINE;
         case CENTRIFUGING -> ExtraAdvancedFactoryBlockTypes.ISOTOPIC_CENTRIFUGE;
         case WASHING -> ExtraAdvancedFactoryBlockTypes.CHEMICAL_WASHER;
         case PRESSURISED_REACTING -> ExtraAdvancedFactoryBlockTypes.PRESSURIZED_REACTION_CHAMBER;
         case LIQUIFYING -> ExtraAdvancedFactoryBlockTypes.NUTRITIONAL_LIQUIFIER;
         default -> throw new MatchException(null, null);
      };
   }

   public static class ExtraAdvancedFactoryBuilder<FACTORY extends ExtraAdvancedFactory<TILE>, TILE extends TileEntityExtraAdvancedFactoryBase<?, ?>, T extends ExtraMachine.ExtraMachineBuilder<FACTORY, TILE, T>>
      extends BlockTileBuilder<FACTORY, TILE, T> {
      protected ExtraAdvancedFactoryBuilder(FACTORY holder) {
         super(holder);
      }

      public static <TILE extends TileEntityExtraAdvancedFactoryBase<?, ?>> ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder<ExtraAdvancedFactory<TILE>, TILE, ?> createAdvancedFactory(
         Supplier<?> tileEntityRegistrar, AdvancedFactoryType type, ExtraFactoryTier tier
      ) {
         ExtraAdvancedFactory.ExtraAdvancedFactoryBuilder<ExtraAdvancedFactory<TILE>, TILE, ?> builder = ExtraAdvancedFactory.getExtraAdvancedFactoryTILEAdvancedFactoryBuilder(
            (Supplier<TileEntityTypeRegistryObject<TILE>>)tileEntityRegistrar, type, tier
         );
         builder.withCustomShape(AdvancedFactoryBlockShapes.getShape(type));

         builder.with(
            new Attribute[]{
               switch (type) {
                  case OXIDIZING, DISSOLVING, CRYSTALLIZING, PIGMENT_EXTRACTING, PAINTING -> AttributeSideConfig.ADVANCED_ELECTRIC_MACHINE;
                  case CENTRIFUGING -> AttributeSideConfig.create(
                  new TransmissionType[]{TransmissionType.CHEMICAL, TransmissionType.ITEM, TransmissionType.ENERGY}
               );
                  case WASHING -> AttributeSideConfig.create(
                  new TransmissionType[]{TransmissionType.CHEMICAL, TransmissionType.FLUID, TransmissionType.ITEM, TransmissionType.ENERGY}
               );
                  case PRESSURISED_REACTING -> AttributeSideConfig.create(
                  new TransmissionType[]{TransmissionType.ITEM, TransmissionType.CHEMICAL, TransmissionType.FLUID, TransmissionType.ENERGY}
               );
                  case LIQUIFYING -> AttributeSideConfig.create(new TransmissionType[]{TransmissionType.FLUID, TransmissionType.ITEM, TransmissionType.ENERGY});
                  default -> throw new MatchException(null, null);
               }
            }
         );
         if (ExtraAdvancedFactory.getBaseMachine(type).has(AttributeHasBounding.class)) {
            builder.with(new Attribute[]{AttributeHasBounding.ABOVE_ONLY});
         }

         builder.replace(
            new Attribute[]{
               new AttributeParticleFX()
                  .addDense(
                     ParticleTypes.SMOKE,
                     5,
                     rand -> new Pos3D(
                           (double)(rand.nextFloat() * 0.7F - 0.3F), (double)(rand.nextFloat() * 0.1F + 0.7F), (double)(rand.nextFloat() * 0.7F - 0.3F)
                        )
                  )
            }
         );
         return builder;
      }
   }
}
