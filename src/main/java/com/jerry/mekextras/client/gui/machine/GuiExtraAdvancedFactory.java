package com.jerry.mekextras.client.gui.machine;

import com.jerry.mekaf.common.tile.factory.TileEntityPressurizedReactingFactory;
import com.jerry.mekextras.client.gui.element.tab.ExtraAdvancedFactoryGuiSortingTab;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraLiquifyingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraPRCFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.TileEntityExtraWashingFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToChemicalFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraChemicalToItemFactory;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraItemToChemicalFactory;
import mekanism.api.recipes.cache.CachedRecipe.OperationTracker.RecipeError;
import mekanism.client.SpecialColors;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiDownArrow;
import mekanism.client.gui.element.GuiDumpButton;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.bar.GuiChemicalBar;
import mekanism.client.gui.element.bar.GuiFluidBar;
import mekanism.client.gui.element.bar.GuiVerticalPowerBar;
import mekanism.client.gui.element.gauge.GaugeType;
import mekanism.client.gui.element.gauge.GuiChemicalGauge;
import mekanism.client.gui.element.gauge.GuiFluidGauge;
import mekanism.client.gui.element.progress.GuiProgress;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.WarningTracker.WarningType;
import mekanism.common.recipe.lookup.IRecipeLookupHandler;
import mekanism.common.tile.interfaces.IHasDumpButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GuiExtraAdvancedFactory
   extends GuiConfigurableTile<TileEntityExtraAdvancedFactoryBase<?, ?>, MekanismTileContainer<TileEntityExtraAdvancedFactoryBase<?, ?>>> {
   @Nullable
   private GuiDumpButton<?> dumpButton;
   private final int tankCount = ((TileEntityExtraAdvancedFactoryBase)this.tile).getTankCount();

   public GuiExtraAdvancedFactory(MekanismTileContainer<TileEntityExtraAdvancedFactoryBase<?, ?>> container, Inventory inv, Component title) {
      super(container, inv, title);
      this.imageHeight = this.imageHeight + 13 * this.tankCount;
      this.inventoryLabelY = 75 + 13 * this.tankCount;
      if (((TileEntityExtraAdvancedFactoryBase)this.tile).hasExtraResourceBar()) {
         int num = ((TileEntityExtraAdvancedFactoryBase)this.tile).getBarCount() - 1;
         this.imageHeight += 11 + 8 * num;
         this.inventoryLabelY += 10 + 8 * num;
      }

      int index = ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.ordinal();
      this.imageWidth += 36 * (index + 2) + 2 * index;
      this.inventoryLabelX = 22 * (index + 2) - 3 * index;
      this.titleLabelY = 4;
      this.dynamicSlots = true;
   }

   protected void addGuiElements() {
      if (this.tile instanceof TileEntityExtraWashingFactory || this.tile instanceof TileEntityExtraLiquifyingFactory) {
         this.addRenderableWidget(GuiSideHolder.create(this, this.imageWidth, 66, 57, false, true, SpecialColors.TAB_CHEMICAL_WASHER));
      }

      super.addGuiElements();
      if (this.tile instanceof TileEntityExtraWashingFactory || this.tile instanceof TileEntityExtraLiquifyingFactory) {
         this.addRenderableWidget(new GuiDownArrow(this, this.imageWidth + 8, 90));
      }

      this.addRenderableWidget(new ExtraAdvancedFactoryGuiSortingTab(this, (TileEntityExtraAdvancedFactoryBase<?, ?>)this.tile));
      ((GuiVerticalPowerBar)this.addRenderableWidget(
            new GuiVerticalPowerBar(
               this, ((TileEntityExtraAdvancedFactoryBase)this.tile).getEnergyContainer(), this.imageWidth - 12, 16, 13 * this.tankCount + 52
            )
         ))
         .warning(WarningType.NOT_ENOUGH_ENERGY, ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.NOT_ENOUGH_ENERGY, 0));
      this.addRenderableWidget(
         new GuiEnergyTab(
            this, ((TileEntityExtraAdvancedFactoryBase)this.tile).getEnergyContainer(), ((TileEntityExtraAdvancedFactoryBase)this.tile)::getLastUsage
         )
      );
      if (((TileEntityExtraAdvancedFactoryBase)this.tile).hasExtraResourceBar()) {
         if (this.tile instanceof TileEntityExtraWashingFactory factory) {
            ((GuiFluidBar)this.addRenderableWidget(
                  new GuiFluidBar(
                     this,
                     GuiFluidBar.getProvider(factory.getFluidTankBar(), ((TileEntityExtraAdvancedFactoryBase)this.tile).getFluidTanks(null)),
                     7,
                     102,
                     this.getBarWidth(),
                     4,
                     true
                  )
               ))
               .warning(
                  WarningType.NO_MATCHING_RECIPE, ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT, 0)
               );
            this.dumpButton = (GuiDumpButton<?>)this.addRenderableWidget(
               new GuiDumpButton(this, (TileEntityExtraAdvancedFactoryBase)((IHasDumpButton)this.tile), this.getButtonX(), 102)
            );
         } else if (this.tile instanceof TileEntityExtraPRCFactory factory) {
            ((GuiChemicalGauge)this.addRenderableWidget(
                  new GuiChemicalGauge(
                     () -> factory.outputChemicalTank,
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null),
                     GaugeType.SMALL,
                     this,
                     6,
                     44
                  )
               ))
               .warning(WarningType.NO_SPACE_IN_OUTPUT, factory.getWarningCheck(TileEntityPressurizedReactingFactory.NOT_ENOUGH_SPACE_GAS_OUTPUT_ERROR, 0));
            ((GuiChemicalBar)this.addRenderableWidget(
                  new GuiChemicalBar(
                     this,
                     GuiChemicalBar.getProvider(factory.getChemicalTankBar(), ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null)),
                     7,
                     76,
                     this.getBarWidth(),
                     4,
                     true
                  )
               ))
               .warning(
                  WarningType.NO_MATCHING_RECIPE, ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT, 0)
               );
            ((GuiFluidBar)this.addRenderableWidget(
                  new GuiFluidBar(
                     this,
                     GuiFluidBar.getProvider(factory.getFluidTankBar(), ((TileEntityExtraAdvancedFactoryBase)this.tile).getFluidTanks(null)),
                     7,
                     84,
                     this.getBarWidth(),
                     4,
                     true
                  )
               ))
               .warning(
                  WarningType.NO_MATCHING_RECIPE, ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT, 0)
               );
            this.dumpButton = (GuiDumpButton<?>)this.addRenderableWidget(
               new GuiDumpButton(this, (TileEntityExtraAdvancedFactoryBase)((IHasDumpButton)this.tile), this.getButtonX(), 76)
            );
         } else {
            ((GuiChemicalBar)this.addRenderableWidget(
                  new GuiChemicalBar(
                     this,
                     GuiChemicalBar.getProvider(
                        ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTankBar(),
                        ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null)
                     ),
                     7,
                     13 * this.tankCount + 76,
                     this.getBarWidth(),
                     4,
                     true
                  )
               ))
               .warning(
                  WarningType.NO_MATCHING_RECIPE, ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.NOT_ENOUGH_SECONDARY_INPUT, 0)
               );
            this.dumpButton = (GuiDumpButton<?>)this.addRenderableWidget(
               new GuiDumpButton(this, (TileEntityExtraAdvancedFactoryBase)((IHasDumpButton)this.tile), this.getButtonX(), 13 * this.tankCount + 76)
            );
         }
      }

      if (this.tile instanceof TileEntityExtraLiquifyingFactory factory) {
         ((GuiFluidGauge)this.addRenderableWidget(new GuiFluidGauge(() -> factory.fluidTank, () -> factory.getFluidTanks(null), GaugeType.SMALL, this, 6, 44)))
            .warning(WarningType.NO_MATCHING_RECIPE, factory.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, 0));
      }

      if (this.tile instanceof TileEntityExtraItemToChemicalFactory<?, ?> factory) {
         for (int i = 0; i < ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.processes; i++) {
            final int process = i;
            ((GuiChemicalGauge)this.addRenderableWidget(
                  new GuiChemicalGauge(
                     () -> factory.outputChemicalTanks.get(process),
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null),
                     GaugeType.SMALL,
                     this,
                     factory.getXPos(process) - 1,
                     57
                  )
               ))
               .warning(WarningType.NO_SPACE_IN_OUTPUT, factory.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, i));
         }
      }

      if (this.tile instanceof TileEntityExtraChemicalToItemFactory<?, ?> factory) {
         for (int i = 0; i < ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.processes; i++) {
            int index = i;
            ((GuiChemicalGauge)this.addRenderableWidget(
                  new GuiChemicalGauge(
                     () -> factory.inputChemicalTanks.get(index),
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null),
                     GaugeType.SMALL,
                     this,
                     factory.getXPos(index) - 1,
                     13
                  )
               ))
               .warning(WarningType.NO_MATCHING_RECIPE, factory.getWarningCheck(RecipeError.NOT_ENOUGH_INPUT, index));
         }
      }

      if (this.tile instanceof TileEntityExtraChemicalToChemicalFactory<?, ?> factory) {
         for (int i = 0; i < ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.processes; i++) {
            int index = i;
            ((GuiChemicalGauge)this.addRenderableWidget(
                  new GuiChemicalGauge(
                     () -> factory.inputChemicalTanks.get(index),
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null),
                     GaugeType.SMALL,
                     this,
                     factory.getXPos(index) - 1,
                     13
                  )
               ))
               .warning(WarningType.NO_MATCHING_RECIPE, factory.getWarningCheck(RecipeError.NOT_ENOUGH_LEFT_INPUT, index));
            ((GuiChemicalGauge)this.addRenderableWidget(
                  new GuiChemicalGauge(
                     () -> factory.outputChemicalTanks.get(index),
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getChemicalTanks(null),
                     GaugeType.SMALL,
                     this,
                     factory.getXPos(index) - 1,
                     70
                  )
               ))
               .warning(WarningType.NO_SPACE_IN_OUTPUT, factory.getWarningCheck(RecipeError.NOT_ENOUGH_OUTPUT_SPACE, index));
         }
      }

      for (int i = 0; i < ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.processes; i++) {
         int cacheIndex = i;
         ((GuiProgress)((GuiProgress)this.addRenderableWidget(
                  new GuiProgress(
                     () -> ((TileEntityExtraAdvancedFactoryBase)this.tile).getScaledProgress(1, cacheIndex),
                     ProgressType.DOWN,
                     this,
                     4 + ((TileEntityExtraAdvancedFactoryBase)this.tile).getXPos(i),
                     13 * ((TileEntityExtraAdvancedFactoryBase)this.tile).UpperTankCount() + 33
                  )
               ))
               .recipeViewerCategory((IRecipeLookupHandler)this.tile))
            .warning(
               WarningType.INPUT_DOESNT_PRODUCE_OUTPUT,
               ((TileEntityExtraAdvancedFactoryBase)this.tile).getWarningCheck(RecipeError.INPUT_DOESNT_PRODUCE_OUTPUT, cacheIndex)
            );
      }
   }

   private int getBarWidth() {
      int index = ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.ordinal();
      return 210 + 38 * index;
   }

   private int getButtonX() {
      int index = ((TileEntityExtraAdvancedFactoryBase)this.tile).tier.ordinal();
      return 220 + 38 * index;
   }

   protected void drawForegroundText(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
      this.renderTitleText(guiGraphics);
      this.renderInventoryText(guiGraphics, this.dumpButton == null ? this.getXSize() : this.dumpButton.getRelativeX());
      super.drawForegroundText(guiGraphics, mouseX, mouseY);
   }
}
