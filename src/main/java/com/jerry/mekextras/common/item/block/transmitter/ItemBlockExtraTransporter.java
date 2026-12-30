package com.jerry.mekextras.common.item.block.transmitter;

import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraLogisticalTransporterBase;
import java.util.List;
import mekanism.api.text.EnumColor;
import mekanism.api.text.ILangEntry;
import mekanism.common.MekanismLang;
import mekanism.common.block.transmitter.BlockLargeTransmitter;
import mekanism.common.item.block.ItemBlockTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ItemBlockExtraTransporter<TILE extends TileEntityExtraLogisticalTransporterBase> extends ItemBlockTooltip<BlockLargeTransmitter<TILE>> {
   @Nullable
   private final ILangEntry extraDetails;

   public ItemBlockExtraTransporter(BlockLargeTransmitter<TILE> block, Properties properties) {
      this(block, properties, null);
   }

   public ItemBlockExtraTransporter(BlockLargeTransmitter<TILE> block, Properties properties, @Nullable ILangEntry extraDetails) {
      super(block, true, properties);
      this.extraDetails = extraDetails;
   }

   protected void addDetails(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addDetails(stack, context, tooltip, flag);
      tooltip.add(MekanismLang.CAPABLE_OF_TRANSFERRING.translateColored(EnumColor.DARK_GRAY));
      tooltip.add(MekanismLang.ITEMS.translateColored(EnumColor.PURPLE, new Object[]{MekanismLang.UNIVERSAL}));
      tooltip.add(MekanismLang.BLOCKS.translateColored(EnumColor.PURPLE, new Object[]{MekanismLang.UNIVERSAL}));
      if (this.extraDetails != null) {
         tooltip.add(this.extraDetails.translateColored(EnumColor.DARK_RED));
      }
   }
}
