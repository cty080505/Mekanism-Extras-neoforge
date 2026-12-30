package com.jerry.mekextras.mixin;

import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.api.mixin.IMixinMachineEnergyContainer;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.function.Predicate;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.Upgrade;
import mekanism.common.capabilities.energy.BasicEnergyContainer;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.util.MekanismUtils;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(
   value = {MachineEnergyContainer.class},
   remap = false
)
public abstract class MixinMachineEnergyContainer<TILE extends TileEntityMekanism> extends BasicEnergyContainer implements IMixinMachineEnergyContainer {
   @Shadow
   @Final
   protected TILE tile;

   @Shadow
   public abstract void setMaxEnergy(long var1);

   @Shadow
   public abstract long getBaseMaxEnergy();

   @Shadow
   public abstract void updateMaxEnergy();

   @Shadow
   public abstract void updateEnergyPerTick();

   protected MixinMachineEnergyContainer(
      long maxEnergy, Predicate<AutomationType> canExtract, Predicate<AutomationType> canInsert, @Nullable IContentsListener listener
   ) {
      super(maxEnergy, canExtract, canInsert, listener);
   }

   @ModifyReturnValue(
      method = {"getEnergyPerTick"},
      at = {@At("RETURN")}
   )
   public long mekextras$getEnergyPerTick(long currentEnergyPerTick) {
      return this.tile.supportsUpgrade(ExtraUpgrade.CREATIVE) && this.tile.getComponent().isUpgradeInstalled(ExtraUpgrade.CREATIVE) ? 0L : currentEnergyPerTick;
   }

   @Override
   public void mekextras$extraUpdateMaxEnergy() {
      if (this.tile.supportsUpgrade(Upgrade.ENERGY) || this.tile.supportsUpgrade(ExtraUpgrade.CREATIVE)) {
         if (this.tile.getComponent().isUpgradeInstalled(ExtraUpgrade.CREATIVE)) {
            this.setMaxEnergy(Long.MAX_VALUE);
         } else {
            this.setMaxEnergy(MekanismUtils.getMaxEnergy(this.tile, this.getBaseMaxEnergy()));
         }
      }
   }

   @Override
   public void mekextras$extraRecalculateUpgrades(Upgrade upgrade) {
      if (upgrade == ExtraUpgrade.CREATIVE) {
         this.mekextras$extraUpdateMaxEnergy();
         if (this.getMaxEnergy() == Long.MAX_VALUE) {
            this.setEnergy(Long.MAX_VALUE);
         }
      } else if (upgrade == Upgrade.ENERGY && this.getMaxEnergy() != Long.MAX_VALUE) {
         this.updateMaxEnergy();
         this.updateEnergyPerTick();
      }
   }
}
