package com.jerry.mekextras.client.render.transmitter;

import com.jerry.mekextras.common.content.network.transmitter.ExtraMechanicalPipe;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraMechanicalPipe;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectArrayMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.ModelRenderer;
import mekanism.client.render.MekanismRenderer.FluidTextureType;
import mekanism.client.render.MekanismRenderer.Model3D;
import mekanism.client.render.MekanismRenderer.Model3D.ModelBoundsSetter;
import mekanism.client.render.RenderResizableCuboid.FaceDisplay;
import mekanism.client.render.transmitter.RenderTransmitterBase;
import mekanism.common.content.network.FluidNetwork;
import mekanism.common.lib.transmitter.ConnectionType;
import mekanism.common.util.EnumUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

@NothingNullByDefault
public class RenderExtraMechanicalPipe extends RenderTransmitterBase<TileEntityExtraMechanicalPipe> {
   private static final int stages = 100;
   private static final float height = 0.45F;
   private static final float offset = 0.02F;
   private static final Int2ObjectMap<Map<FluidStack, Int2ObjectMap<Model3D>>> cachedLiquids = new Int2ObjectArrayMap<>(8);

   public RenderExtraMechanicalPipe(Context context) {
      super(context);
   }

   public static void onStitch() {
      cachedLiquids.clear();
   }

   protected void render(
      TileEntityExtraMechanicalPipe tile, float partialTick, PoseStack matrix, MultiBufferSource renderer, int light, int overlayLight, ProfilerFiller profiler
   ) {
      ExtraMechanicalPipe pipe = tile.getTransmitter();
      FluidNetwork network = (FluidNetwork)pipe.getTransmitterNetwork();
      if (network != null) {
         FluidStack fluidStack = network.lastFluid;
         if (!fluidStack.isEmpty()) {
            float fluidScale = network.currentScale;
            int stage = Math.max(3, ModelRenderer.getStage(fluidStack, 100, (double)fluidScale));
            int glow = MekanismRenderer.calculateGlowLight(light, fluidStack);
            int color = MekanismRenderer.getColorARGB(fluidStack, fluidScale);
            List<String> connectionContents = new ArrayList<>();
            boolean[] renderSides = new boolean[6];
            boolean hasHorizontalSide = false;
            int verticalSides = 0;
            VertexConsumer buffer = renderer.getBuffer(Sheets.translucentCullBlockSheet());
            Camera camera = this.getCamera();

            for (Direction side : EnumUtils.DIRECTIONS) {
               ConnectionType connectionType = pipe.getConnectionType(side);
               if (connectionType == ConnectionType.NORMAL) {
                  MekanismRenderer.renderObject(
                     this.getModel(side, fluidStack, stage), matrix, buffer, color, glow, overlayLight, FaceDisplay.FRONT, camera, tile.getBlockPos()
                  );
               } else if (connectionType != ConnectionType.NONE) {
                  connectionContents.add(side.getSerializedName() + connectionType.getSerializedName().toUpperCase(Locale.ROOT));
               }

               renderSides[side.ordinal()] = connectionType != ConnectionType.NORMAL;
               if (connectionType != ConnectionType.NONE) {
                  if (side.getAxis().isHorizontal()) {
                     hasHorizontalSide = true;
                  } else {
                     verticalSides++;
                  }
               }
            }

            boolean renderBase = hasHorizontalSide || verticalSides < 2;
            Model3D model = this.getModel(fluidStack, stage, renderBase);

            for (Direction side : EnumUtils.DIRECTIONS) {
               model.setSideRender(side, renderSides[side.ordinal()] || side.getAxis().isVertical() && renderBase && stage != 99);
            }

            MekanismRenderer.renderObject(model, matrix, buffer, color, glow, overlayLight, FaceDisplay.FRONT, camera, tile.getBlockPos());
            if (!connectionContents.isEmpty()) {
               matrix.pushPose();
               matrix.translate(0.5, 0.5, 0.5);
               this.renderModel(
                  tile,
                  matrix,
                  buffer,
                  MekanismRenderer.getRed(color),
                  MekanismRenderer.getGreen(color),
                  MekanismRenderer.getBlue(color),
                  MekanismRenderer.getAlpha(color),
                  glow,
                  overlayLight,
                  MekanismRenderer.getFluidTexture(fluidStack, FluidTextureType.STILL),
                  connectionContents
               );
               matrix.popPose();
            }
         }
      }
   }

   protected String getProfilerSection() {
      return "mechanicalPipe";
   }

   protected boolean shouldRenderTransmitter(TileEntityExtraMechanicalPipe tile, Vec3 camera) {
      if (super.shouldRenderTransmitter(tile, camera)) {
         ExtraMechanicalPipe pipe = tile.getTransmitter();
         if (pipe.hasTransmitterNetwork()) {
            FluidNetwork network = (FluidNetwork)pipe.getTransmitterNetwork();
            return !network.lastFluid.isEmpty() && !network.fluidTank.isEmpty() && network.currentScale > 0.0F;
         }
      }

      return false;
   }

   private Model3D getModel(FluidStack fluid, int stage, boolean hasSides) {
      return this.getModel(null, fluid, stage, hasSides);
   }

   private Model3D getModel(Direction side, FluidStack fluid, int stage) {
      return this.getModel(side, fluid, stage, false);
   }

   private Model3D getModel(@Nullable Direction side, FluidStack fluid, int stage, boolean renderBase) {
      int sideOrdinal;
      if (side == null) {
         sideOrdinal = renderBase ? 7 : 6;
      } else {
         sideOrdinal = side.ordinal();
      }

      Int2ObjectMap<Model3D> modelMap = cachedLiquids.computeIfAbsent(sideOrdinal, s -> new HashMap<>())
         .computeIfAbsent(fluid, f -> new Int2ObjectOpenHashMap<>());
      Model3D model = (Model3D)modelMap.get(stage);
      if (model == null) {
         model = new Model3D().setTexture(MekanismRenderer.getFluidTexture(fluid, FluidTextureType.STILL));
         float stageRatio = (float)stage / 100.0F * 0.45F;
         if (side == null) {
            float min;
            float max;
            if (renderBase) {
               min = 0.27F;
               max = 0.73F;
            } else {
               min = 0.5F - stageRatio / 2.0F;
               max = 0.5F + stageRatio / 2.0F;
            }

            return model.xBounds(min, max).yBounds(0.27F, 0.27F + stageRatio).zBounds(min, max);
         }

         model.setSideRender(side, false).setSideRender(side.getOpposite(), false);
         if (side.getAxis().isHorizontal()) {
            model.yBounds(0.27F, 0.27F + stageRatio);
            if (side.getAxis() == Axis.Z) {
               return setHorizontalBounds(side, model::xBounds, model::zBounds);
            }

            return setHorizontalBounds(side, model::zBounds, model::xBounds);
         }

         float min = 0.5F - stageRatio / 2.0F;
         float max = 0.5F + stageRatio / 2.0F;
         model.xBounds(min, max).zBounds(min, max);
         if (side == Direction.DOWN) {
            model.yBounds(0.0F, 0.27F);
         } else {
            model.yBounds(0.27F + stageRatio, 1.0F);
         }

         modelMap.put(stage, model);
      }

      return model;
   }

   private static Model3D setHorizontalBounds(Direction horizontal, ModelBoundsSetter axisBased, ModelBoundsSetter directionBased) {
      axisBased.set(0.27F, 0.73F);
      return horizontal.getAxisDirection() == AxisDirection.POSITIVE ? directionBased.set(0.73F, 1.0F) : directionBased.set(0.0F, 0.27F);
   }
}
