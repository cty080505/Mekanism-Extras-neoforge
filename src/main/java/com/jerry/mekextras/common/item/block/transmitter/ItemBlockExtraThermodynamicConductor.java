package com.jerry.mekextras.common.item.block.transmitter;

import com.jerry.mekextras.common.tier.transmitter.ExtraTransmitterTier;
import com.jerry.mekextras.common.tier.transmitter.TCTier;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraThermodynamicConductor;
import java.util.List;
import java.util.Objects;
import mekanism.api.text.EnumColor;
import mekanism.api.text.TextComponentUtil;
import mekanism.common.MekanismLang;
import mekanism.common.block.attribute.Attribute;
import mekanism.common.block.transmitter.BlockSmallTransmitter;
import mekanism.common.item.block.ItemBlockTooltip;
import mekanism.common.tier.ConductorTier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import org.jetbrains.annotations.NotNull;

public class ItemBlockExtraThermodynamicConductor extends ItemBlockTooltip<BlockSmallTransmitter<TileEntityExtraThermodynamicConductor>> {
   public ItemBlockExtraThermodynamicConductor(BlockSmallTransmitter<TileEntityExtraThermodynamicConductor> block, Properties properties) {
      super(block, true, properties);
   }

   @NotNull
   public ConductorTier getTier() {
      return Objects.requireNonNull((ConductorTier)Attribute.getTier(this.getBlock(), ConductorTier.class));
   }

   @NotNull
   public Component getName(@NotNull ItemStack stack) {
      return TextComponentUtil.build(new Object[]{ExtraTransmitterTier.getAdvancedTier(this.getTier()).getColor(), super.getName(stack)});
   }

   protected void addDetails(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addDetails(stack, context, tooltip, flag);
      tooltip.add(MekanismLang.CAPABLE_OF_TRANSFERRING.translateColored(EnumColor.DARK_GRAY));
      tooltip.add(MekanismLang.HEAT.translateColored(EnumColor.PURPLE, new Object[]{MekanismLang.MEKANISM}));
   }

   protected void addStats(@NotNull ItemStack stack, @NotNull TooltipContext context, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
      super.addStats(stack, context, tooltip, flag);
      ConductorTier tier = this.getTier();
      tooltip.add(MekanismLang.CONDUCTION.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, TCTier.getConduction(tier)}));
      tooltip.add(MekanismLang.INSULATION.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, TCTier.getConductionInsulation(tier)}));
      tooltip.add(MekanismLang.HEAT_CAPACITY.translateColored(EnumColor.INDIGO, new Object[]{EnumColor.GRAY, TCTier.getHeatCapacity(tier)}));
   }
}
