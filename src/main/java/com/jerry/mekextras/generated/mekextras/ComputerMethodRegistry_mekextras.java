package com.jerry.mekextras.generated.mekextras;

import com.jerry.genextras.common.content.naquadah.NaquadahReactorMultiblockData;
import com.jerry.genextras.common.content.naquadah.NaquadahReactorMultiblockData$ComputerHandler;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorCasing;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorLogicAdapter;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorLogicAdapter$ComputerHandler;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorPort;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorPort$ComputerHandler;
import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.common.content.matrix.ReinforcedMatrixMultiblockData;
import com.jerry.mekextras.common.content.matrix.ReinforcedMatrixMultiblockData$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraDissolvingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraDissolvingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraLiquifyingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraLiquifyingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPRCFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPRCFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPaintingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPaintingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraWashingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraWashingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToChemicalFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToChemicalFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToItemFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToItemFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToChemicalFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToChemicalFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToItemAdvancedFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToItemAdvancedFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraMoreMachineFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraMoreMachineFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraMoreMachineItemToItemFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraPlantingFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraPlantingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraPressingFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraPressingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraReplicatingFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraReplicatingFactory$ComputerHandler;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraStampingFactory;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraStampingFactory$ComputerHandler;
import com.jerry.mekextras.common.tile.TileEntityExtraBin;
import com.jerry.mekextras.common.tile.TileEntityExtraBin$ComputerHandler;
import com.jerry.mekextras.common.tile.TileEntityExtraChemicalTank;
import com.jerry.mekextras.common.tile.TileEntityExtraChemicalTank$ComputerHandler;
import com.jerry.mekextras.common.tile.TileEntityExtraEnergyCube;
import com.jerry.mekextras.common.tile.TileEntityExtraEnergyCube$ComputerHandler;
import com.jerry.mekextras.common.tile.TileEntityExtraFluidTank;
import com.jerry.mekextras.common.tile.TileEntityExtraFluidTank$ComputerHandler;
import com.jerry.mekextras.common.tile.TileEntityLargeCapRadioactiveWasteBarrel;
import com.jerry.mekextras.common.tile.TileEntityLargeCapRadioactiveWasteBarrel$ComputerHandler;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraCombiningFactory;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraCombiningFactory$ComputerHandler;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory$ComputerHandler;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraItemStackChemicalToItemStackFactory;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraItemStackChemicalToItemStackFactory$ComputerHandler;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraSawingFactory;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraSawingFactory$ComputerHandler;
import com.jerry.mekextras.common.tile.machine.TileEntityAdvancedElectricPump;
import com.jerry.mekextras.common.tile.machine.TileEntityAdvancedElectricPump$ComputerHandler;
import com.jerry.mekextras.common.tile.multiblock.TileEntityReinforcedInductionCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityReinforcedInductionPort;
import com.jerry.mekextras.common.tile.multiblock.TileEntityReinforcedInductionPort$ComputerHandler;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraMechanicalPipe;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraMechanicalPipe$ComputerHandler;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraPressurizedTube;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraPressurizedTube$ComputerHandler;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraUniversalCable;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraUniversalCable$ComputerHandler;
import mekanism.common.integration.computer.FactoryRegistry;
import mekanism.common.integration.computer.IComputerMethodRegistry;
import mekanism.common.lib.multiblock.MultiblockData;
import mekanism.common.tile.base.CapabilityTileEntity;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.base.TileEntityUpdateable;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.factory.TileEntityItemToItemFactory;
import mekanism.common.tile.prefab.TileEntityConfigurableMachine;
import mekanism.common.tile.prefab.TileEntityMultiblock;
import mekanism.common.tile.transmitter.TileEntityTransmitter;

public class ComputerMethodRegistry_mekextras implements IComputerMethodRegistry {
   public void register() {
      FactoryRegistry.register(
         TileEntityExtraFactory.class,
         TileEntityExtraFactory$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
      );
      FactoryRegistry.register(
         TileEntityExtraItemStackChemicalToItemStackFactory.class,
         TileEntityExtraItemStackChemicalToItemStackFactory$ComputerHandler::new,
         new Class[]{
            TileEntityUpdateable.class,
            CapabilityTileEntity.class,
            TileEntityMekanism.class,
            TileEntityConfigurableMachine.class,
            TileEntityFactory.class,
            TileEntityItemToItemFactory.class
         }
      );
      FactoryRegistry.register(
         TileEntityExtraCombiningFactory.class,
         TileEntityExtraCombiningFactory$ComputerHandler::new,
         new Class[]{
            TileEntityUpdateable.class,
            CapabilityTileEntity.class,
            TileEntityMekanism.class,
            TileEntityConfigurableMachine.class,
            TileEntityFactory.class,
            TileEntityItemToItemFactory.class
         }
      );
      FactoryRegistry.register(
         TileEntityExtraSawingFactory.class,
         TileEntityExtraSawingFactory$ComputerHandler::new,
         new Class[]{
            TileEntityUpdateable.class,
            CapabilityTileEntity.class,
            TileEntityMekanism.class,
            TileEntityConfigurableMachine.class,
            TileEntityFactory.class,
            TileEntityItemToItemFactory.class
         }
      );
      FactoryRegistry.register(
         TileEntityExtraBin.class,
         TileEntityExtraBin$ComputerHandler::new,
         new Class[]{
            TileEntityUpdateable.class,
            CapabilityTileEntity.class,
            TileEntityMekanism.class,
            TileEntityConfigurableMachine.class,
            TileEntityFactory.class,
            TileEntityItemToItemFactory.class
         }
      );
      FactoryRegistry.register(
         TileEntityExtraChemicalTank.class,
         TileEntityExtraChemicalTank$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
      );
      FactoryRegistry.register(
         TileEntityExtraEnergyCube.class,
         TileEntityExtraEnergyCube$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
      );
      FactoryRegistry.register(
         TileEntityExtraFluidTank.class,
         TileEntityExtraFluidTank$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
      );
      FactoryRegistry.register(
         TileEntityLargeCapRadioactiveWasteBarrel.class,
         TileEntityLargeCapRadioactiveWasteBarrel$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class}
      );
      FactoryRegistry.register(
         TileEntityAdvancedElectricPump.class,
         TileEntityAdvancedElectricPump$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class}
      );
      FactoryRegistry.register(
         TileEntityReinforcedInductionPort.class,
         TileEntityReinforcedInductionPort$ComputerHandler::new,
         new Class[]{
            TileEntityUpdateable.class,
            CapabilityTileEntity.class,
            TileEntityMekanism.class,
            TileEntityMultiblock.class,
            TileEntityReinforcedInductionCasing.class
         }
      );
      FactoryRegistry.register(ReinforcedMatrixMultiblockData.class, ReinforcedMatrixMultiblockData$ComputerHandler::new, new Class[]{MultiblockData.class});
      FactoryRegistry.register(
         TileEntityExtraMechanicalPipe.class,
         TileEntityExtraMechanicalPipe$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityTransmitter.class}
      );
      FactoryRegistry.register(
         TileEntityExtraPressurizedTube.class,
         TileEntityExtraPressurizedTube$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityTransmitter.class}
      );
      FactoryRegistry.register(
         TileEntityExtraUniversalCable.class,
         TileEntityExtraUniversalCable$ComputerHandler::new,
         new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityTransmitter.class}
      );
      if (MekanismExtras.hooks.mekanismGenerators.isLoaded()) {
         FactoryRegistry.register(NaquadahReactorMultiblockData.class, NaquadahReactorMultiblockData$ComputerHandler::new, new Class[]{MultiblockData.class});
         FactoryRegistry.register(
            TileEntityNaquadahReactorPort.class,
            TileEntityNaquadahReactorPort$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityMultiblock.class,
               TileEntityNaquadahReactorCasing.class
            }
         );
         FactoryRegistry.register(
            TileEntityNaquadahReactorLogicAdapter.class,
            TileEntityNaquadahReactorLogicAdapter$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityMultiblock.class,
               TileEntityNaquadahReactorCasing.class
            }
         );
      }

      if (MekanismExtras.hooks.mekmm.isLoaded()) {
         FactoryRegistry.register(
            TileEntityExtraAdvancedFactoryBase.class,
            TileEntityExtraAdvancedFactoryBase$ComputerHandler::new,
            new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
         );
         FactoryRegistry.register(
            TileEntityExtraItemToItemAdvancedFactory.class,
            TileEntityExtraItemToItemAdvancedFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraPaintingFactory.class,
            TileEntityExtraPaintingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class,
               TileEntityExtraItemToItemAdvancedFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraChemicalToChemicalFactory.class,
            TileEntityExtraChemicalToChemicalFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraWashingFactory.class,
            TileEntityExtraWashingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class,
               TileEntityExtraChemicalToChemicalFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraChemicalToItemFactory.class,
            TileEntityExtraChemicalToItemFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraItemToChemicalFactory.class,
            TileEntityExtraItemToChemicalFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraDissolvingFactory.class,
            TileEntityExtraDissolvingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class,
               TileEntityExtraItemToChemicalFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraLiquifyingFactory.class,
            TileEntityExtraLiquifyingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraPRCFactory.class,
            TileEntityExtraPRCFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraAdvancedFactoryBase.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraMoreMachineFactory.class,
            TileEntityExtraMoreMachineFactory$ComputerHandler::new,
            new Class[]{TileEntityUpdateable.class, CapabilityTileEntity.class, TileEntityMekanism.class, TileEntityConfigurableMachine.class}
         );
         FactoryRegistry.register(
            TileEntityExtraPlantingFactory.class,
            TileEntityExtraPlantingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraMoreMachineFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraPressingFactory.class,
            TileEntityExtraPressingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraMoreMachineFactory.class,
               TileEntityExtraMoreMachineItemToItemFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraReplicatingFactory.class,
            TileEntityExtraReplicatingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraMoreMachineFactory.class,
               TileEntityExtraMoreMachineItemToItemFactory.class
            }
         );
         FactoryRegistry.register(
            TileEntityExtraStampingFactory.class,
            TileEntityExtraStampingFactory$ComputerHandler::new,
            new Class[]{
               TileEntityUpdateable.class,
               CapabilityTileEntity.class,
               TileEntityMekanism.class,
               TileEntityConfigurableMachine.class,
               TileEntityExtraMoreMachineFactory.class,
               TileEntityExtraMoreMachineItemToItemFactory.class
            }
         );
      }
   }
}
