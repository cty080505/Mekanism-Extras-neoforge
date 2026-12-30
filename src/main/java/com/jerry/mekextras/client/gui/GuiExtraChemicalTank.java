package com.jerry.mekextras.client.gui;

import com.jerry.mekextras.common.tile.TileEntityExtraChemicalTank;
import java.util.ArrayList;
import java.util.List;
import mekanism.api.chemical.IChemicalTank;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.GuiSideHolder;
import mekanism.client.gui.element.bar.GuiChemicalBar;
import mekanism.client.gui.element.button.GuiGasMode;
import mekanism.client.gui.element.tab.GuiWarningTab;
import mekanism.common.MekanismLang;
import mekanism.common.inventory.container.tile.MekanismTileContainer;
import mekanism.common.inventory.warning.IWarningTracker;
import mekanism.common.util.text.TextUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class GuiExtraChemicalTank extends GuiConfigurableTile<TileEntityExtraChemicalTank, MekanismTileContainer<TileEntityExtraChemicalTank>> {
   public GuiExtraChemicalTank(MekanismTileContainer<TileEntityExtraChemicalTank> container, Inventory inv, Component title) {
      super(container, inv, title);
      this.dynamicSlots = true;
   }

   protected void addGuiElements() {
      this.addRenderableWidget(GuiSideHolder.armorHolder(this));
      super.addGuiElements();
      this.addRenderableWidget(
         new GuiChemicalBar(
            this,
            GuiChemicalBar.getProvider(
               ((TileEntityExtraChemicalTank)this.tile).getChemicalTank(), ((TileEntityExtraChemicalTank)this.tile).getChemicalTanks(null)
            ),
            42,
            16,
            116,
            10,
            true
         )
      );
      this.addRenderableWidget(
         new GuiInnerScreen(
            this,
            42,
            37,
            118,
            28,
            () -> {
               List<Component> ret = new ArrayList<>();
               IChemicalTank tank = ((TileEntityExtraChemicalTank)this.tile).getChemicalTank();
               if (tank.isEmpty()) {
                  ret.add(MekanismLang.CHEMICAL.translate(new Object[]{MekanismLang.NONE}));
                  ret.add(
                     MekanismLang.GENERIC_FRACTION
                        .translate(new Object[]{0, TextUtils.format(((TileEntityExtraChemicalTank)this.tile).getTier().getStorage())})
                  );
               } else {
                  ret.add(MekanismLang.CHEMICAL.translate(new Object[]{tank.getStack()}));
                  ret.add(MekanismLang.GENERIC_FRACTION.translate(new Object[]{TextUtils.format(tank.getStored()), TextUtils.format(tank.getCapacity())}));
               }

               return ret;
            }
         )
      );
      this.addRenderableWidget(
         new GuiGasMode(this, 159, 72, true, () -> ((TileEntityExtraChemicalTank)this.tile).dumping, ((TileEntityExtraChemicalTank)this.tile).getBlockPos(), 0)
      );
   }

   protected void addWarningTab(IWarningTracker warningTracker) {
      this.addRenderableWidget(new GuiWarningTab(this, warningTracker, false));
   }

   protected void drawForegroundText(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
      this.renderTitleText(guiGraphics);
      this.renderInventoryText(guiGraphics, 85);
      super.drawForegroundText(guiGraphics, mouseX, mouseY);
   }
}
