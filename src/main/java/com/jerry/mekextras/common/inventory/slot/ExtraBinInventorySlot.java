package com.jerry.mekextras.common.inventory.slot;

import com.jerry.mekextras.common.attachments.containers.item.ExtraComponentBackedBinInventorySlot;
import com.jerry.mekextras.common.item.block.ItemBlockExtraBin;
import com.jerry.mekextras.common.tier.BTier;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import lombok.Generated;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.api.annotations.NothingNullByDefault;
import mekanism.api.functions.ConstantPredicates;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.inventory.IMekanismInventory;
import mekanism.common.attachments.containers.ContainerType;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.item.block.ItemBlockBin;
import mekanism.common.util.NBTUtils;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@NothingNullByDefault
public class ExtraBinInventorySlot extends BasicInventorySlot {
   public static final Predicate<ItemStack> validator = stack -> !(stack.getItem() instanceof ItemBlockExtraBin) && !(stack.getItem() instanceof ItemBlockBin);
   private final boolean isCreative;
   private ItemStack lockStack = ItemStack.EMPTY;

   @Nullable
   public static ExtraComponentBackedBinInventorySlot getForStack(@NotNull ItemStack stack) {
      if (!stack.isEmpty() && stack.getItem() instanceof ItemBlockExtraBin) {
         IMekanismInventory attachment = (IMekanismInventory)ContainerType.ITEM.createHandler(stack);
         if (attachment != null) {
            List<IInventorySlot> slots = attachment.getInventorySlots(null);
            if (slots.size() == 1) {
               IInventorySlot slot = slots.getFirst();
               if (slot instanceof ExtraComponentBackedBinInventorySlot) {
                  return (ExtraComponentBackedBinInventorySlot)slot;
               }
            }
         }
      }

      return null;
   }

   public static ExtraBinInventorySlot create(@Nullable IContentsListener listener, BTier tier) {
      Objects.requireNonNull(tier, "Bin tier cannot be null");
      return new ExtraBinInventorySlot(listener, tier);
   }

   private ExtraBinInventorySlot(@Nullable IContentsListener listener, BTier tier) {
      super(tier.getStorage(), ConstantPredicates.alwaysTrueBi(), ConstantPredicates.alwaysTrueBi(), validator, listener, 0, 0);
      this.isCreative = false;
      this.obeyStackLimit = false;
   }

   @NotNull
   public ItemStack insertItem(@NotNull ItemStack stack, @NotNull Action action, @NotNull AutomationType automationType) {
      if (this.isEmpty()) {
         if (this.isLocked() && !ItemStack.isSameItemSameComponents(this.lockStack, stack)) {
            return stack;
         }

         if (this.isCreative && action.execute() && automationType != AutomationType.EXTERNAL) {
            ItemStack simulatedRemainder = super.insertItem(stack, Action.SIMULATE, automationType);
            if (simulatedRemainder.isEmpty()) {
               this.setStackUnchecked(stack.copyWithCount(this.getLimit(stack)));
            }

            return simulatedRemainder;
         }
      }

      return super.insertItem(stack, action.combine(!this.isCreative), automationType);
   }

   public ItemStack extractItem(int amount, Action action, AutomationType automationType) {
      return super.extractItem(amount, action.combine(!this.isCreative), automationType);
   }

   public int setStackSize(int amount, Action action) {
      return super.setStackSize(amount, action.combine(!this.isCreative));
   }

   @Nullable
   public InventoryContainerSlot createContainerSlot() {
      return null;
   }

   public ItemStack getBottomStack() {
      return this.isEmpty() ? ItemStack.EMPTY : this.current.copyWithCount(Math.min(this.getCount(), this.current.getMaxStackSize()));
   }

   public boolean setLocked(boolean lock) {
      if (!this.isCreative && this.isLocked() != lock && (!lock || !this.isEmpty())) {
         this.lockStack = lock ? this.current.copyWithCount(1) : ItemStack.EMPTY;
         return true;
      } else {
         return false;
      }
   }

   public void setLockStack(@NotNull ItemStack stack) {
      this.lockStack = stack.copyWithCount(1);
   }

   public boolean isLocked() {
      return !this.lockStack.isEmpty();
   }

   public ItemStack getRenderStack() {
      return this.isLocked() ? this.getLockStack() : this.getStack();
   }

   public CompoundTag serializeNBT(Provider provider) {
      CompoundTag nbt = super.serializeNBT(provider);
      if (this.isLocked()) {
         nbt.put("lock_stack", this.lockStack.save(provider));
      }

      return nbt;
   }

   public void deserializeNBT(Provider provider, CompoundTag nbt) {
      NBTUtils.setItemStackOrEmpty(provider, nbt, "lock_stack", s -> this.lockStack = s);
      super.deserializeNBT(provider, nbt);
   }

   @Generated
   public ItemStack getLockStack() {
      return this.lockStack;
   }
}
