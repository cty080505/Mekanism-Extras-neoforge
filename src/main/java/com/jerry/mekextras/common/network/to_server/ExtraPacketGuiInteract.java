package com.jerry.mekextras.common.network.to_server;

import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.common.integration.mekaf.tile.factory.base.TileEntityExtraAdvancedFactoryBase;
import com.jerry.mekextras.common.integration.mekmm.tile.factory.TileEntityExtraMoreMachineFactory;
import com.jerry.mekextras.common.tile.factory.TileEntityExtraFactory;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import mekanism.api.functions.TriConsumer;
import mekanism.common.network.IMekanismPacket;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.util.WorldUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.ByIdMap.OutOfBoundsStrategy;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public class ExtraPacketGuiInteract implements IMekanismPacket {
   public static final Type<ExtraPacketGuiInteract> TYPE = new Type(MekanismExtras.rl("gui_interact"));
   public static final StreamCodec<RegistryFriendlyByteBuf, ExtraPacketGuiInteract> STREAM_CODEC = ExtraPacketGuiInteract.ExtraInteractionType.STREAM_CODEC
      .<RegistryFriendlyByteBuf>cast()
      .dispatch(
         packet -> packet.interactionType,
         type -> {
            return switch (type) {
               case ENTITY, ITEM -> null;
               case INT -> StreamCodec.composite(
               ExtraPacketGuiInteract.ExtraGuiInteraction.STREAM_CODEC,
               packet -> packet.interaction,
               BlockPos.STREAM_CODEC,
               packet -> packet.tilePosition,
               ByteBufCodecs.VAR_INT,
               packet -> packet.extra,
               ExtraPacketGuiInteract::new
            );
            };
         }
      );
   private final ExtraPacketGuiInteract.ExtraInteractionType interactionType = ExtraPacketGuiInteract.ExtraInteractionType.INT;
   private ExtraPacketGuiInteract.ExtraGuiInteraction interaction;
   private BlockPos tilePosition;
   private ItemStack extraItem;
   private int entityID;
   private int extra;

   public ExtraPacketGuiInteract(ExtraPacketGuiInteract.ExtraGuiInteraction interaction, BlockEntity tile) {
      this(interaction, tile.getBlockPos());
   }

   public ExtraPacketGuiInteract(ExtraPacketGuiInteract.ExtraGuiInteraction interaction, BlockEntity tile, int extra) {
      this(interaction, tile.getBlockPos(), extra);
   }

   public ExtraPacketGuiInteract(ExtraPacketGuiInteract.ExtraGuiInteraction interaction, BlockPos tilePosition) {
      this(interaction, tilePosition, 0);
   }

   public ExtraPacketGuiInteract(ExtraPacketGuiInteract.ExtraGuiInteraction interaction, BlockPos tilePosition, int extra) {
      this.interaction = interaction;
      this.tilePosition = tilePosition;
      this.extra = extra;
   }

   public void handle(IPayloadContext context) {
      Player player = context.player();
      if (this.interactionType == ExtraPacketGuiInteract.ExtraInteractionType.ENTITY) {
         Entity tile = player.level().getEntity(this.entityID);
      } else {
         TileEntityMekanism tile = (TileEntityMekanism)WorldUtils.getTileEntity(TileEntityMekanism.class, player.level(), this.tilePosition);
         if (tile != null && this.interactionType == ExtraPacketGuiInteract.ExtraInteractionType.INT) {
            this.interaction.consume(tile, player, this.extra);
         }
      }
   }

   @NotNull
   public Type<ExtraPacketGuiInteract> type() {
      return TYPE;
   }

   public static enum ExtraGuiInteraction {
      AUTO_SORT_BUTTON((tile, player, extra) -> {
         if (tile instanceof TileEntityExtraFactory<?> factory) {
            factory.toggleSorting();
         } else if (MekanismExtras.hooks.mekmm.isLoaded()) {
            if (tile instanceof TileEntityExtraAdvancedFactoryBase<?, ?> factory) {
               factory.toggleSorting();
            }

            if (tile instanceof TileEntityExtraMoreMachineFactory<?> factory) {
               factory.toggleSorting();
            }
         }
      });

      public static final IntFunction<ExtraPacketGuiInteract.ExtraGuiInteraction> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), OutOfBoundsStrategy.WRAP);
      public static final StreamCodec<ByteBuf, ExtraPacketGuiInteract.ExtraGuiInteraction> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
      private final TriConsumer<TileEntityMekanism, Player, Integer> consumerForTile;

      private ExtraGuiInteraction(TriConsumer<TileEntityMekanism, Player, Integer> consumerForTile) {
         this.consumerForTile = consumerForTile;
      }

      public void consume(TileEntityMekanism tile, Player player, int extra) {
         this.consumerForTile.accept(tile, player, extra);
      }
   }

   private static enum ExtraInteractionType {
      ENTITY,
      ITEM,
      INT;

      public static final IntFunction<ExtraPacketGuiInteract.ExtraInteractionType> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), OutOfBoundsStrategy.WRAP);
      public static final StreamCodec<ByteBuf, ExtraPacketGuiInteract.ExtraInteractionType> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
   }
}
