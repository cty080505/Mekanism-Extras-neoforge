package com.jerry.mekextras.common.tile.machine;

import com.jerry.mekextras.api.ExtraUpgrade;
import com.jerry.mekextras.api.ExtraFluidConversions;
import com.jerry.mekextras.common.config.ExtraConfig;
import com.jerry.mekextras.common.registries.ExtraBlocks;
import com.jerry.mekextras.common.registries.ExtraFluids;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Generated;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IConfigurable;
import mekanism.api.IContentsListener;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.common.Mekanism;
import mekanism.common.MekanismLang;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.holder.energy.EnergyContainerHelper;
import mekanism.common.capabilities.holder.energy.IEnergyContainerHolder;
import mekanism.common.capabilities.holder.fluid.FluidTankHelper;
import mekanism.common.capabilities.holder.fluid.IFluidTankHolder;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.config.MekanismConfig;
import mekanism.common.integration.computer.ComputerException;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerFluidTankWrapper;
import mekanism.common.integration.computer.SpecialComputerMethodWrapper.ComputerIInventorySlotWrapper;
import mekanism.common.integration.computer.annotation.ComputerMethod;
import mekanism.common.integration.computer.annotation.WrappingComputerMethod;
import mekanism.common.inventory.container.MekanismContainer;
import mekanism.common.inventory.container.sync.SyncableBoolean;
import mekanism.common.inventory.container.sync.SyncableFluidStack;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.inventory.slot.FluidInventorySlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.registries.MekanismFluids;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.interfaces.IRedstoneControl.RedstoneControl;
import mekanism.common.util.EnumUtils;
import mekanism.common.util.FluidUtils;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.NBTUtils;
import mekanism.common.util.UpgradeUtils;
import mekanism.common.util.WorldUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;

public class TileEntityAdvancedElectricPump extends TileEntityMekanism implements IConfigurable {
   private static final int BASE_TICKS_REQUIRED = 19;
   public static final int MAX_FLUID = 1000;
   private static final int BASE_OUTPUT_RATE = 1024;
   @WrappingComputerMethod(
      wrapper = ComputerFluidTankWrapper.class,
      methodNames = {"getFluid", "getFluidCapacity", "getFluidNeeded", "getFluidFilledPercentage"},
      docPlaceholder = "buffer tank"
   )
   public BasicFluidTank fluidTank;
   @NotNull
   private FluidStack activeType = FluidStack.EMPTY;
   public int ticksRequired = 19;
   public int operatingTicks;
   private boolean usedEnergy = false;
   private int outputRate = 1024;
   private final Set<BlockPos> recurringNodes = new ObjectOpenHashSet();
   private List<BlockCapabilityCache<IFluidHandler, Direction>> fluidHandlerAbove = Collections.emptyList();
   private MachineEnergyContainer<TileEntityAdvancedElectricPump> energyContainer;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getInputItem"},
      docPlaceholder = "input slot"
   )
   FluidInventorySlot inputSlot;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getOutputItem"},
      docPlaceholder = "output slot"
   )
   OutputInventorySlot outputSlot;
   @WrappingComputerMethod(
      wrapper = ComputerIInventorySlotWrapper.class,
      methodNames = {"getEnergyItem"},
      docPlaceholder = "energy slot"
   )
   EnergyInventorySlot energySlot;

   public TileEntityAdvancedElectricPump(BlockPos pos, BlockState state) {
      super(ExtraBlocks.ADVANCED_ELECTRIC_PUMP, pos, state);
   }

   @NotNull
   protected IFluidTankHolder getInitialFluidTanks(IContentsListener listener) {
      FluidTankHelper builder = FluidTankHelper.forSide(this::getDirection);
      builder.addTank(this.fluidTank = BasicFluidTank.output(10000000, listener), new RelativeSide[]{RelativeSide.TOP});
      return builder.build();
   }

   @NotNull
   protected IEnergyContainerHolder getInitialEnergyContainers(IContentsListener listener) {
      EnergyContainerHelper builder = EnergyContainerHelper.forSide(this::getDirection);
      builder.addContainer(this.energyContainer = MachineEnergyContainer.input(this, listener), new RelativeSide[]{RelativeSide.BACK});
      return builder.build();
   }

   @NotNull
   protected IInventorySlotHolder getInitialInventory(IContentsListener listener) {
      InventorySlotHelper builder = InventorySlotHelper.forSide(this::getDirection);
      builder.addSlot(this.inputSlot = FluidInventorySlot.drain(this.fluidTank, listener, 28, 20), new RelativeSide[]{RelativeSide.TOP});
      builder.addSlot(this.outputSlot = OutputInventorySlot.at(listener, 28, 51), new RelativeSide[]{RelativeSide.BOTTOM});
      builder.addSlot(
         this.energySlot = EnergyInventorySlot.fillOrConvert(this.energyContainer, this::getLevel, listener, 143, 35), new RelativeSide[]{RelativeSide.BACK}
      );
      return builder.build();
   }

   protected boolean onUpdateServer() {
      boolean sendUpdatePacket = super.onUpdateServer();
      this.energySlot.fillContainerOrConvert();
      this.inputSlot.drainTank(this.outputSlot);
      long clientEnergyUsed = 0L;
      if (this.canFunction() && (this.fluidTank.isEmpty() || this.estimateIncrementAmount() <= this.fluidTank.getNeeded())) {
         long energyPerTick = this.energyContainer.getEnergyPerTick();
         if (this.energyContainer.extract(energyPerTick, Action.SIMULATE, AutomationType.INTERNAL) == energyPerTick) {
            if (!this.activeType.isEmpty()) {
               clientEnergyUsed = this.energyContainer.extract(energyPerTick, Action.EXECUTE, AutomationType.INTERNAL);
            }

            this.operatingTicks++;
            if (this.operatingTicks >= this.ticksRequired) {
               this.operatingTicks = 0;
               if (this.suck()) {
                  if (clientEnergyUsed == 0L) {
                     clientEnergyUsed = this.energyContainer.extract(energyPerTick, Action.EXECUTE, AutomationType.INTERNAL);
                  }
               } else {
                  this.reset();
               }
            }
         }
      }

      this.usedEnergy = clientEnergyUsed > 0L;
      if (!this.fluidTank.isEmpty()) {
         if (this.fluidHandlerAbove.isEmpty()) {
            this.fluidHandlerAbove = List.of(Capabilities.FLUID.createCache((ServerLevel)this.level, this.worldPosition.above(), Direction.DOWN));
         }

         FluidUtils.emit(this.fluidHandlerAbove, this.fluidTank, this.outputRate);
      }

      return sendUpdatePacket;
   }

   public int estimateIncrementAmount() {
      return this.fluidTank.getFluid().is(MekanismFluids.HEAVY_WATER) ? ExtraConfig.extraGeneralConfig.pumpHeavyWaterAmount.get() : 1000;
   }

   private boolean suck() {
      boolean hasFilter = this.upgradeComponent.isUpgradeInstalled(Upgrade.FILTER);
      if (this.suck(this.worldPosition.relative(Direction.DOWN), hasFilter, true)) {
         return true;
      } else {
         List<BlockPos> tempPumpList = new ArrayList<>(this.recurringNodes);
         Collections.shuffle(tempPumpList);
         MutableBlockPos mutable = new MutableBlockPos();

         for (BlockPos tempPumpPos : tempPumpList) {
            if (this.suck(tempPumpPos, hasFilter, false)) {
               return true;
            }

            for (Direction orientation : EnumUtils.DIRECTIONS) {
               mutable.setWithOffset(tempPumpPos, orientation);
               if (WorldUtils.distanceBetween(this.worldPosition, mutable) <= (double)MekanismConfig.general.maxPumpRange.get()
                  && this.suck(mutable, hasFilter, true)) {
                  return true;
               }
            }

            this.recurringNodes.remove(tempPumpPos);
         }

         return false;
      }
   }

   private boolean suck(BlockPos pos, boolean hasFilter, boolean addRecurring) {
      Optional<BlockState> state = WorldUtils.getBlockState(this.level, pos);
      if (state.isPresent()) {
         BlockState blockState = state.get();
         FluidState fluidState = blockState.getFluidState();
         if (!fluidState.isEmpty() && fluidState.isSource() && blockState.getBlock() instanceof BucketPickup bucketPickup) {
            Fluid sourceFluid = fluidState.getType();
            FluidStack fluidStack = this.getOutput(sourceFluid, hasFilter);
            if (this.validFluid(fluidStack)) {
               if (this.shouldPump(this.level, sourceFluid)) {
                  ItemStack pickedUpStack = bucketPickup.pickupBlock(null, this.level, pos, blockState);
                  if (pickedUpStack.isEmpty()) {
                     return false;
                  }

                  if (pickedUpStack.getItem() instanceof BucketItem bucket) {
                     sourceFluid = bucket.content;
                     fluidStack = this.getOutput(sourceFluid, hasFilter);
                     if (!this.validFluid(fluidStack)) {
                        Mekanism.logger
                           .warn(
                              "Fluid removed without successfully picking up. Fluid {} at {} in {} was valid, but after picking up was {}.",
                              new Object[]{fluidState.getType(), pos, this.level, sourceFluid}
                           );
                        return false;
                     }
                  }
               }

               this.suck(fluidStack, pos, addRecurring);
               return true;
            }
         }
      }

      return false;
   }

   private boolean shouldPump(Level level, Fluid sourceFluid) {
      if (!MekanismConfig.general.pumpInfiniteFluidSources.get()) {
         if (sourceFluid == Fluids.WATER) {
            return !level.getGameRules().getBoolean(GameRules.RULE_WATER_SOURCE_CONVERSION);
         }

         if (sourceFluid == Fluids.LAVA) {
            return !level.getGameRules().getBoolean(GameRules.RULE_LAVA_SOURCE_CONVERSION);
         }
      }

      return true;
   }

   private FluidStack getOutput(Fluid sourceFluid, boolean hasFilter) {
      boolean hasMembrane = this.upgradeComponent.isUpgradeInstalled(ExtraUpgrade.IONIC_MEMBRANE);
      if (hasMembrane) {
         //Scriptable conversion table, may be reconfigured at runtime through scripts
         if (ExtraFluidConversions.isDisabledFluid(sourceFluid)) {
            return new FluidStack(sourceFluid, 1000);
         }
         FluidStack converted = ExtraFluidConversions.convertFluid(sourceFluid);
         if (converted != null) {
            return converted;
         }
      }
      if (sourceFluid == Fluids.WATER) {
         if (hasFilter) {
            return MekanismFluids.HEAVY_WATER.asStack(ExtraConfig.extraGeneralConfig.pumpHeavyWaterAmount.get());
         } else {
            return MekanismConfig.general.pumpInfiniteFluidSources.get() ? new FluidStack(sourceFluid, 1000) : new FluidStack(sourceFluid, 100000);
         }
      } else {
         return new FluidStack(sourceFluid, 1000);
      }
   }

   private void suck(@NotNull FluidStack fluidStack, BlockPos pos, boolean addRecurring) {
      this.activeType = fluidStack.copyWithAmount(1);
      if (addRecurring) {
         pos = pos.immutable();
         this.recurringNodes.add(pos);
      }

      int amountOffered = fluidStack.getAmount();
      if (this.fluidTank.insert(fluidStack, Action.EXECUTE, AutomationType.INTERNAL).getAmount() != amountOffered) {
         this.level.gameEvent(null, GameEvent.FLUID_PICKUP, pos);
      }
   }

   private boolean validFluid(@NotNull FluidStack fluidStack) {
      if (!fluidStack.isEmpty() && (this.activeType.isEmpty() || FluidStack.isSameFluidSameComponents(this.activeType, fluidStack))) {
         if (this.fluidTank.isEmpty()) {
            return true;
         }

         if (this.fluidTank.isFluidEqual(fluidStack)) {
            return fluidStack.getAmount() <= this.fluidTank.getNeeded();
         }
      }

      return false;
   }

   public void reset() {
      this.activeType = FluidStack.EMPTY;
      this.recurringNodes.clear();
   }

   public void saveAdditional(@NotNull CompoundTag nbtTags, @NotNull Provider provider) {
      super.saveAdditional(nbtTags, provider);
      nbtTags.putInt("progress", this.operatingTicks);
      if (!this.activeType.isEmpty()) {
         nbtTags.put("fluid", this.activeType.save(provider));
      }

      if (!this.recurringNodes.isEmpty()) {
         nbtTags.put("recurring_nodes", NBTUtils.writeBlockPositions(this.recurringNodes));
      }
   }

   public void loadAdditional(@NotNull CompoundTag nbt, @NotNull Provider provider) {
      super.loadAdditional(nbt, provider);
      this.operatingTicks = nbt.getInt("progress");
      NBTUtils.setFluidStackIfPresent(provider, nbt, "fluid", fluid -> this.activeType = fluid);
      NBTUtils.readBlockPositions(nbt, "recurring_nodes", this.recurringNodes);
   }

   @Deprecated
   public void removeComponentsFromTag(@NotNull CompoundTag tag) {
      super.removeComponentsFromTag(tag);
      tag.remove("recurring_nodes");
   }

   public InteractionResult onSneakRightClick(Player player) {
      this.reset();
      player.displayClientMessage(MekanismLang.PUMP_RESET.translate(), true);
      return InteractionResult.SUCCESS;
   }

   public InteractionResult onRightClick(Player player) {
      return InteractionResult.PASS;
   }

   public boolean supportsMode(RedstoneControl mode) {
      return true;
   }

   public void recalculateUpgrades(Upgrade upgrade) {
      super.recalculateUpgrades(upgrade);
      if (upgrade == Upgrade.SPEED) {
         this.ticksRequired = MekanismUtils.getTicks(this, 19);
         this.outputRate = 1024 * (1 + this.upgradeComponent.getUpgrades(Upgrade.SPEED));
      }
   }

   public int getRedstoneLevel() {
      return MekanismUtils.redstoneLevelFromContents((long)this.fluidTank.getFluidAmount(), (long)this.fluidTank.getCapacity());
   }

   protected boolean makesComparatorDirty(ContainerType<?, ?, ?> type) {
      return type == ContainerType.FLUID;
   }

   @NotNull
   public List<Component> getInfo(@NotNull Upgrade upgrade) {
      return UpgradeUtils.getMultScaledInfo(this, upgrade);
   }

   public boolean usedEnergy() {
      return this.usedEnergy;
   }

   @NotNull
   public FluidStack getActiveType() {
      return this.activeType;
   }

   public void addContainerTrackers(MekanismContainer container) {
      super.addContainerTrackers(container);
      container.track(SyncableBoolean.create(this::usedEnergy, value -> this.usedEnergy = value));
      container.track(SyncableFluidStack.create(this::getActiveType, value -> this.activeType = value));
   }

   @ComputerMethod(
      nameOverride = "reset",
      requiresPublicSecurity = true
   )
   void resetPump() throws ComputerException {
      this.validateSecurityIsPublic();
      this.reset();
   }

   @Generated
   public MachineEnergyContainer<TileEntityAdvancedElectricPump> getEnergyContainer() {
      return this.energyContainer;
   }
}
