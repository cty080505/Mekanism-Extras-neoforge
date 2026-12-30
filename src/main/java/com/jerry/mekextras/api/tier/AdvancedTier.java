package com.jerry.mekextras.api.tier;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import java.util.function.IntFunction;
import lombok.Generated;
import mekanism.api.SupportsColorMap;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.ByIdMap.OutOfBoundsStrategy;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

public enum AdvancedTier implements IAdvancedTier, StringRepresentable, SupportsColorMap {
   ABSOLUTE("Absolute", new int[]{237, 238, 70}, MapColor.COLOR_LIGHT_GREEN),
   SUPREME("Supreme", new int[]{166, 0, 2}, MapColor.TERRACOTTA_PINK),
   COSMIC("Cosmic", new int[]{231, 212, 255}, MapColor.SNOW),
   INFINITE("Infinite", new int[]{0, 217, 58}, MapColor.EMERALD);

   public static final IntFunction<AdvancedTier> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), OutOfBoundsStrategy.WRAP);
   public static final StreamCodec<ByteBuf, AdvancedTier> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
   private final String name;
   private final MapColor mapColor;
   private TextColor textColor;
   private int[] rgbCode;
   private int argb;

   private AdvancedTier(String name, int[] rgbCode, MapColor mapColor) {
      this.name = name;
      this.mapColor = mapColor;
      this.setColorFromAtlas(rgbCode);
   }

   public String getSimpleName() {
      return this.name;
   }

   public String getLowerName() {
      return this.getSimpleName().toLowerCase(Locale.ROOT);
   }

   @Override
   public AdvancedTier getAdvanceTier() {
      return this;
   }

   public int getPackedColor() {
      return this.argb;
   }

   public int[] getRgbCode() {
      return this.rgbCode;
   }

   public void setColorFromAtlas(int[] color) {
      this.rgbCode = color;
      this.argb = ARGB32.color(this.rgbCode[0], this.rgbCode[1], this.rgbCode[2]);
      this.textColor = TextColor.fromRgb(this.argb);
   }

   public TextColor getColor() {
      return this.textColor;
   }

   @NotNull
   public String getSerializedName() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   @Generated
   public MapColor getMapColor() {
      return this.mapColor;
   }
}
