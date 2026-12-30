package com.jerry.mekextras.mixin;

import com.jerry.mekextras.common.registries.ExtraItems;
import mekanism.api.Upgrade;
import mekanism.common.util.UpgradeUtils;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {UpgradeUtils.class},
   remap = false
)
public abstract class MixinUpgradeUtils {
   @Inject(
      method = {"getItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void mekextras$getItem(Upgrade upgrade, CallbackInfoReturnable<Holder<Item>> cir) {
      String var2 = upgrade.toString();
      switch (var2) {
         case "STACK":
            cir.setReturnValue(ExtraItems.STACK);
            break;
         case "IONIC_MEMBRANE":
            cir.setReturnValue(ExtraItems.IONIC_MEMBRANE);
            break;
         case "CREATIVE":
            cir.setReturnValue(ExtraItems.CREATIVE);
      }
   }
}
