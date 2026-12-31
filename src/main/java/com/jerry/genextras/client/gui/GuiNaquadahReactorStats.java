package com.jerry.genextras.client.gui;

import com.jerry.genextras.client.gui.element.GuiNaquadahReactorTab;
import com.jerry.genextras.common.content.naquadah.NaquadahReactorMultiblockData;
import com.jerry.genextras.common.tile.naquadah.TileEntityNaquadahReactorController;
import com.jerry.mekextras.api.ExtraReactorSettings;
import mekanism.api.text.EnumColor;
import mekanism.common.inventory.container.tile.EmptyTileContainer;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.UnitDisplayUtils;
import mekanism.common.util.text.EnergyDisplay;
import mekanism.common.util.text.TextUtils;
import mekanism.generators.common.GeneratorsLang;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

public class GuiNaquadahReactorStats extends GuiNaquadahReactorInfo {

    public GuiNaquadahReactorStats(EmptyTileContainer<TileEntityNaquadahReactorController> container, Inventory inv, Component title) {
        super(container, inv, title);
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addRenderableWidget(new GuiNaquadahReactorTab(this, tile, GuiNaquadahReactorTab.NaquadahReactorTab.HEAT));
        addRenderableWidget(new GuiNaquadahReactorTab(this, tile, GuiNaquadahReactorTab.NaquadahReactorTab.FUEL));
    }

    @Override
    protected void drawForegroundText(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        NaquadahReactorMultiblockData multiblock = tile.getMultiblock();
        if (multiblock.isFormed()) {
            int indentation = 4;
            int textArea = getXSize() - indentation;
            int y = 26;
            //The air cooled numbers are only meaningful while air cooling is actually enabled. When it is not,
            //the water cooled block moves up so it does not leave a gap at the top of the screen.
            if (ExtraReactorSettings.getAirCoolingEnabled()) {
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_PASSIVE.translateColored(EnumColor.DARK_GREEN),
                        0, y, TextAlignment.LEFT, titleTextColor(), 6, false);
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MIN_INJECTION.translate(multiblock.getMinInjectionRate(false)),
                        indentation, y + 10, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_IGNITION.translate(MekanismUtils.getTemperatureDisplay(multiblock.getIgnitionTemperature(false), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                        indentation, y + 20, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MAX_PLASMA.translate(MekanismUtils.getTemperatureDisplay(multiblock.getMaxPlasmaTemperature(false), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                        indentation, y + 30, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MAX_CASING.translate(MekanismUtils.getTemperatureDisplay(multiblock.getMaxCasingTemperature(false), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                        indentation, y + 40, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
                drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_PASSIVE_RATE.translate(EnergyDisplay.of(multiblock.getPassiveGeneration(false, false))),
                        indentation, y + 50, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
                y += 66;
            }

            drawScrollingString(guiGraphics,GeneratorsLang.REACTOR_ACTIVE.translateColored(EnumColor.DARK_BLUE),
                    0, y, TextAlignment.LEFT, titleTextColor(), 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MIN_INJECTION.translate(multiblock.getMinInjectionRate(true)),
                    indentation, y + 10, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_IGNITION.translate(MekanismUtils.getTemperatureDisplay(multiblock.getIgnitionTemperature(true), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                    indentation, y + 20, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MAX_PLASMA.translate(MekanismUtils.getTemperatureDisplay(multiblock.getMaxPlasmaTemperature(true), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                    indentation, y + 30, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_MAX_CASING.translate(MekanismUtils.getTemperatureDisplay(multiblock.getMaxCasingTemperature(true), UnitDisplayUtils.TemperatureUnit.KELVIN, true)),
                    indentation, y + 40, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_PASSIVE_RATE.translate(EnergyDisplay.of(multiblock.getPassiveGeneration(true, false))),
                    indentation, y + 50, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
            drawScrollingString(guiGraphics, GeneratorsLang.REACTOR_STEAM_PRODUCTION.translate(TextUtils.format(multiblock.getSteamPerTick(false))),
                    indentation, y + 60, TextAlignment.LEFT, titleTextColor(), textArea, 6, false);
        }
        super.drawForegroundText(guiGraphics, mouseX, mouseY);
    }
}
