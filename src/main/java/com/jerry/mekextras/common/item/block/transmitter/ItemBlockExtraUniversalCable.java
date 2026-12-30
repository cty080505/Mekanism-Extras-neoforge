package com.jerry.mekextras.common.item.block.transmitter;

import com.jerry.mekextras.common.tier.transmitter.CTier;
import com.jerry.mekextras.common.tier.transmitter.ExtraTransmitterTier;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraUniversalCable;
import java.util.List;
import java.util.Objects;
import mekanism.api.text.EnumColor;
import mekanism.api.text.TextComponentUtil;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.transmitter.BlockSmallTransmitter;
import mekanism.common.item.block.ItemBlockTooltip;
import mekanism.common.tier.CableTier;
import mekanism.common.util.text.EnergyDisplay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import org.jetbrains.annotations.NotNull;

public class ItemBlockExtraUniversalCable extends ItemBlockTooltip<BlockSmallTransmitter<TileEntityExtraUniversalCable>> {
   public ItemBlockExtraUniversalCable(BlockSmallTransmitter<TileEntityExtraUniversalCable> block, Properties properties) {
      super(block, true, properties);
   }

   @NotNull
   public CableTier getTier() {
      return Objects.requireNonNull((CableTier)Attribute.getTier(this.getBlock(), CableTier.class));
   }

   @NotNull
   public Component getName(@NotNull ItemStack stack) {
      return TextComponentUtil.build(new Object[]{ExtraTransmitterTier.getAdvancedTier(this.getTier()).getColor(), super.getName(stack)});
   }

   protected void addDetails(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addDetails(stack, context, tooltip, flag);
      tooltip.add(MekanismLang.CAPABLE_OF_TRANSFERRING.translateColored(EnumColor.DARK_GRAY));
      tooltip.add(MekanismLang.GENERIC_TRANSFER.translateColored(EnumColor.PURPLE, new Object[]{MekanismLang.ENERGY_FORGE_SHORT, MekanismLang.FORGE}));
      tooltip.add(MekanismLang.GENERIC_TRANSFER.translateColored(EnumColor.PURPLE, new Object[]{MekanismLang.ENERGY_JOULES_PLURAL, MekanismLang.MEKANISM}));
   }

   protected void addStats(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addStats(stack, context, tooltip, flag);
      CableTier tier = this.getTier();
      tooltip.add(
         MekanismLang.CAPACITY_PER_TICK.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, EnergyDisplay.of(CTier.getCapacityAsLong(tier))})
      );
   }
}
