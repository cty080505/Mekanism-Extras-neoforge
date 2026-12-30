package com.jerry.mekextras.mixin;

import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.api.text.APIExtraLang;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.Function;
import java.util.function.IntFunction;
import mekanism.api.Upgrade;
import mekanism.api.text.EnumColor;
import mekanism.api.text.ILangEntry;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.ByIdMap.OutOfBoundsStrategy;
import net.minecraft.util.StringRepresentable.EnumCodec;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {Upgrade.class},
   remap = false
)
public class MixinUpgrade {
   @Shadow
   @Final
   @Mutable
   private static Upgrade[] $VALUES;
   @Mutable
   @Shadow
   @Final
   public static Codec<Upgrade> CODEC;
   @Mutable
   @Shadow
   @Final
   public static StreamCodec<ByteBuf, Upgrade> STREAM_CODEC;
   @Mutable
   @Shadow
   @Final
   public static IntFunction<Upgrade> BY_ID;

   @Invoker("<init>")
   public static Upgrade upgrade$initInvoker(
      String internalName, int internalId, String name, ILangEntry langKey, ILangEntry descLangKey, int maxStack, EnumColor color
   ) {
      throw new AssertionError();
   }

   @Inject(
      method = {"<clinit>"},
      at = {@At("TAIL")}
   )
   private static void upgradeClinit(CallbackInfo ci) {
      ExtraUpgrade.STACK = mekextras$addVariant("STACK", APIExtraLang.UPGRADE_STACK, APIExtraLang.UPGRADE_STACK_DESCRIPTION, 8, EnumColor.BRIGHT_PINK);
      ExtraUpgrade.IONIC_MEMBRANE = mekextras$addVariant(
         "IONIC_MEMBRANE", APIExtraLang.UPGRADE_IONIC_MEMBRANE, APIExtraLang.UPGRADE_IONIC_MEMBRANE_DESCRIPTION, 1, EnumColor.WHITE
      );
      ExtraUpgrade.CREATIVE = mekextras$addVariant("CREATIVE", APIExtraLang.UPGRADE_CREATIVE, APIExtraLang.UPGRADE_CREATIVE_DESCRIPTION, 1, EnumColor.PURPLE);
      mekextras$reinitializeByIdMap();
   }

   @Unique
   private static Upgrade mekextras$addVariant(String internalName, ILangEntry langKey, ILangEntry descLangKey, int maxStack, EnumColor color) {
      ArrayList<Upgrade> variants = new ArrayList<>(Arrays.asList($VALUES));
      Upgrade upgrade = upgrade$initInvoker(internalName, variants.getLast().ordinal() + 1, internalName.toLowerCase(), langKey, descLangKey, maxStack, color);
      variants.add(upgrade);
      $VALUES = variants.toArray(new Upgrade[0]);
      return upgrade;
   }

   @Unique
   private static void mekextras$reinitializeByIdMap() {
      Upgrade[] values = $VALUES;
      Function<String, Upgrade> nameLookup = StringRepresentable.createNameLookup(values, Function.identity());
      Function<String, Upgrade> remapper = it -> "gas".equals(it) ? Upgrade.CHEMICAL : nameLookup.apply(it);
      CODEC = new EnumCodec(values, remapper);
      BY_ID = ByIdMap.continuous(Enum::ordinal, values, OutOfBoundsStrategy.WRAP);
      STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
   }
}
