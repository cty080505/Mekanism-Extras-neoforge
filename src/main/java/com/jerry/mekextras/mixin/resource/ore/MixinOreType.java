package com.jerry.mekextras.mixin.resource.ore;

import com.jerry.mekextras.common.resource.ExtraResource;
import com.jerry.mekextras.common.resource.ore.ExtraOreType;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Arrays;
import mekanism.common.resource.IResource;
import mekanism.common.resource.ore.BaseOreConfig;
import mekanism.common.resource.ore.OreAnchor;
import mekanism.common.resource.ore.OreType;
import mekanism.common.world.height.HeightShape;
import net.minecraft.util.StringRepresentable;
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
   value = {OreType.class},
   remap = false
)
public class MixinOreType {
   @Shadow
   @Final
   @Mutable
   private static OreType[] $VALUES;
   @Mutable
   @Shadow
   public static Codec<OreType> CODEC;

   @Invoker("<init>")
   public static OreType oreType$initInvoker(String internalName, int internalId, IResource resource, BaseOreConfig... configs) {
      throw new AssertionError();
   }

   @Invoker("<init>")
   public static OreType oreType$initInvoker(String internalName, int internalId, IResource resource, int exp, BaseOreConfig... configs) {
      throw new AssertionError();
   }

   @Invoker("<init>")
   public static OreType oreType$initInvoker(String internalName, int internalId, IResource resource, int minExp, int maxExp, BaseOreConfig... configs) {
      throw new AssertionError();
   }

   @Inject(
      method = {"<clinit>"},
      at = {@At("TAIL")}
   )
   private static void oreTypeClinit(CallbackInfo ci) {
      ExtraOreType.NAQUADAH = mekextras$addVariant(
         "NAQUADAH",
         ExtraResource.NAQUADAH,
         new BaseOreConfig("small", 8, 0.0F, 4, HeightShape.TRAPEZOID, OreAnchor.absolute(-62), OreAnchor.absolute(-59)),
         new BaseOreConfig("middle", 24, 0.0F, 6, HeightShape.TRAPEZOID, OreAnchor.absolute(10), OreAnchor.absolute(30))
      );
      mekextras$reinitializeByIdMap();
   }

   @Unique
   private static OreType mekextras$addVariant(String internalName, IResource resource, BaseOreConfig... configs) {
      ArrayList<OreType> variants = new ArrayList<>(Arrays.asList($VALUES));
      OreType upgrade = oreType$initInvoker(internalName, variants.getLast().ordinal() + 1, resource, configs);
      variants.add(upgrade);
      $VALUES = variants.toArray(new OreType[0]);
      return upgrade;
   }

   @Unique
   private static void mekextras$reinitializeByIdMap() {
      CODEC = StringRepresentable.fromEnum(OreType::values);
   }
}
