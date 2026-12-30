package com.jerry.mekextras.common.network.to_client.transmitter;

import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraLogisticalTransporterBase;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import mekanism.common.content.network.transmitter.LogisticalTransporterBase;
import mekanism.common.content.transporter.TransporterStack;
import mekanism.common.network.IMekanismPacket;
import mekanism.common.network.PacketUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

public record ExtraPacketTransporterBatch(long pos, IntSet deletes, Int2ObjectMap<TransporterStack> updates) implements IMekanismPacket {
   public static final Type<ExtraPacketTransporterBatch> TYPE = new Type(MekanismExtras.rl("transporter_batch"));
   public static final StreamCodec<RegistryFriendlyByteBuf, ExtraPacketTransporterBatch> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, ExtraPacketTransporterBatch>() {
      @NotNull
      public ExtraPacketTransporterBatch decode(@NotNull RegistryFriendlyByteBuf buffer) {
         long pos = buffer.readVarLong();
         int deleteCount = buffer.readVarInt();
         IntSet deletes = new IntOpenHashSet(deleteCount);

         for (int i = 0; i < deleteCount; i++) {
            deletes.add(buffer.readVarInt());
         }

         int updateCount = buffer.readVarInt();
         Int2ObjectMap<TransporterStack> updates = new Int2ObjectOpenHashMap(updateCount);

         for (int i = 0; i < updateCount; i++) {
            updates.put(buffer.readVarInt(), (TransporterStack)TransporterStack.STREAM_CODEC.decode(buffer));
         }

         return new ExtraPacketTransporterBatch(pos, deletes, updates);
      }

      public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull ExtraPacketTransporterBatch packet) {
         buffer.writeVarLong(packet.pos);
         buffer.writeVarInt(packet.deletes.size());
         IntIterator iterator = packet.deletes.iterator();

         while (iterator.hasNext()) {
            int toDelete = (Integer)iterator.next();
            buffer.writeVarInt(toDelete);
         }

         buffer.writeVarInt(packet.updates.size());
         ObjectIterator<Entry<TransporterStack>> iteratorx = Int2ObjectMaps.fastIterator(packet.updates);

         while (iteratorx.hasNext()) {
            Entry<TransporterStack> entry = (Entry<TransporterStack>)iteratorx.next();
            buffer.writeVarInt(entry.getIntKey());
            ExtraPacketTransporterSync.encodeClientSafeStack(buffer, (TransporterStack)entry.getValue());
         }
      }
   };

   public static ExtraPacketTransporterBatch create(long pos, IntSet deletes, Int2ObjectMap<TransporterStack> updates) {
      ObjectIterator var4 = updates.values().iterator();

      while (var4.hasNext()) {
         TransporterStack stack = (TransporterStack)var4.next();
         stack.updateForPos(pos);
      }

      return new ExtraPacketTransporterBatch(pos, deletes, updates);
   }

   @NotNull
   public Type<ExtraPacketTransporterBatch> type() {
      return TYPE;
   }

   public void handle(IPayloadContext context) {
      if (PacketUtils.blockEntity(context, this.pos) instanceof TileEntityExtraLogisticalTransporterBase tile) {
         LogisticalTransporterBase transporter = tile.getTransmitter();
         ObjectIterator<Entry<TransporterStack>> iterator = Int2ObjectMaps.fastIterator(this.updates);

         while (iterator.hasNext()) {
            Entry<TransporterStack> entry = (Entry<TransporterStack>)iterator.next();
            transporter.addStack(entry.getIntKey(), (TransporterStack)entry.getValue());
         }

         IntIterator var7 = this.deletes.iterator();

         while (var7.hasNext()) {
            int toDelete = (Integer)var7.next();
            transporter.deleteStack(toDelete);
         }
      }
   }
}
