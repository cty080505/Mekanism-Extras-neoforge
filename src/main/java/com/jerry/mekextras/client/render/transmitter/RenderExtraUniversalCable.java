package com.jerry.mekextras.client.render.transmitter;

import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraUniversalCable;
import com.mojang.blaze3d.vertex.PoseStack;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.transmitter.RenderTransmitterBase;
import mekanism.common.content.network.EnergyNetwork;
import mekanism.common.content.network.transmitter.UniversalCable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

@NothingNullByDefault
public class RenderExtraUniversalCable extends RenderTransmitterBase<TileEntityExtraUniversalCable> {
   public RenderExtraUniversalCable(Context context) {
      super(context);
   }

   protected void render(
      TileEntityExtraUniversalCable tile, float partialTick, PoseStack matrix, MultiBufferSource renderer, int light, int overlayLight, ProfilerFiller profiler
   ) {
      EnergyNetwork network = (EnergyNetwork)tile.getTransmitter().getTransmitterNetwork();
      if (network != null) {
         matrix.pushPose();
         matrix.translate(0.5, 0.5, 0.5);
         this.renderModel(
            tile,
            matrix,
            renderer.getBuffer(Sheets.translucentCullBlockSheet()),
            16777215,
            network.currentScale,
            15728880,
            overlayLight,
            MekanismRenderer.energyIcon
         );
         matrix.popPose();
      }
   }

   protected String getProfilerSection() {
      return "universalCable";
   }

   protected boolean shouldRenderTransmitter(TileEntityExtraUniversalCable tile, Vec3 camera) {
      if (super.shouldRenderTransmitter(tile, camera)) {
         UniversalCable cable = tile.getTransmitter();
         if (cable.hasTransmitterNetwork()) {
            EnergyNetwork network = (EnergyNetwork)cable.getTransmitterNetwork();
            return network.currentScale > 0.0F;
         }
      }

      return false;
   }
}
