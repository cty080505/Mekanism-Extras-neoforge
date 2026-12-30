package com.jerry.mekextras.client.render.transmitter;

import com.jerry.mekextras.common.content.network.transmitter.ExtraPressurizedTube;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraPressurizedTube;
import com.mojang.blaze3d.vertex.PoseStack;
import mekanism.api.MekanismAPI;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.transmitter.RenderTransmitterBase;
import mekanism.common.content.network.ChemicalNetwork;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

@NothingNullByDefault
public class RenderExtraPressurizedTube extends RenderTransmitterBase<TileEntityExtraPressurizedTube> {
   public RenderExtraPressurizedTube(Context context) {
      super(context);
   }

   protected void render(
      TileEntityExtraPressurizedTube tile,
      float partialTick,
      PoseStack matrix,
      MultiBufferSource renderer,
      int light,
      int overlayLight,
      ProfilerFiller profiler
   ) {
      ChemicalNetwork network = (ChemicalNetwork)tile.getTransmitter().getTransmitterNetwork();
      if (network != null) {
         matrix.pushPose();
         matrix.translate(0.5, 0.5, 0.5);
         this.renderModel(
            tile,
            matrix,
            renderer.getBuffer(Sheets.translucentCullBlockSheet()),
            MekanismRenderer.getTint(network.lastChemical),
            Math.max(0.2F, network.currentScale),
            15728880,
            overlayLight,
            MekanismRenderer.getChemicalTexture(network.lastChemical)
         );
         matrix.popPose();
      }
   }

   protected String getProfilerSection() {
      return "pressurizedTube";
   }

   protected boolean shouldRenderTransmitter(TileEntityExtraPressurizedTube tile, Vec3 camera) {
      if (super.shouldRenderTransmitter(tile, camera)) {
         ExtraPressurizedTube tube = tile.getTransmitter();
         if (tube.hasTransmitterNetwork()) {
            ChemicalNetwork network = (ChemicalNetwork)tube.getTransmitterNetwork();
            return !network.lastChemical.is(MekanismAPI.EMPTY_CHEMICAL_KEY) && !network.getChemicalTank().isEmpty() && network.currentScale > 0.0F;
         }
      }

      return false;
   }
}
