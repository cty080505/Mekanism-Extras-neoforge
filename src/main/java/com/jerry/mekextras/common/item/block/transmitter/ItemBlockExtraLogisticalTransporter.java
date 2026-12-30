package com.jerry.mekextras.common.item.block.transmitter;

import com.jerry.mekextras.common.tier.transmitter.ExtraTransmitterTier;
import com.jerry.mekextras.common.tier.transmitter.TPTier;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraLogisticalTransporter;
import java.util.List;
import java.util.Objects;
import mekanism.api.text.EnumColor;
import mekanism.api.text.TextComponentUtil;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.transmitter.BlockLargeTransmitter;
import mekanism.common.tier.TransporterTier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import org.jetbrains.annotations.NotNull;

public class ItemBlockExtraLogisticalTransporter extends ItemBlockExtraTransporter<TileEntityExtraLogisticalTransporter> {
   public ItemBlockExtraLogisticalTransporter(BlockLargeTransmitter<TileEntityExtraLogisticalTransporter> block, Properties properties) {
      super(block, properties);
   }

   @NotNull
   public TransporterTier getTier() {
      return Objects.requireNonNull((TransporterTier)Attribute.getTier(this.getBlock(), TransporterTier.class));
   }

   @NotNull
   public Component getName(@NotNull ItemStack stack) {
      return TextComponentUtil.build(new Object[]{ExtraTransmitterTier.getAdvancedTier(this.getTier()).getColor(), super.getName(stack)});
   }

   protected void addStats(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addStats(stack, context, tooltip, flag);
      TransporterTier tier = this.getTier();
      float tickRate = Math.max(context.tickRate(), 1.0F);
      float speed = (float)TPTier.getSpeed(tier) / (100.0F / tickRate);
      float pull = (float)TPTier.getPullAmount(tier) * tickRate / 10.0F;
      tooltip.add(MekanismLang.SPEED.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, speed}));
      tooltip.add(MekanismLang.PUMP_RATE.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, pull}));
   }
}
