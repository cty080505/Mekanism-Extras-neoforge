package com.jerry.mekextras.common.network.to_client;

import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.api.ExtraReactorSettings;
import mekanism.common.network.IMekanismPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 把脚本可改的反应堆设置从服务端同步到客户端。
 * <p>
 * 脚本只在服务端跑，而 JEI 的配方页面和反应堆 GUI 都在客户端渲染，
 * 所以客户端必须拿到一份与服务端一致的设置副本。
 */
public record ExtraPacketSyncReactorSettings(ExtraReactorSettings.Settings settings) implements IMekanismPacket {

    public static final Type<ExtraPacketSyncReactorSettings> TYPE = new Type(MekanismExtras.rl("sync_reactor_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ExtraPacketSyncReactorSettings> STREAM_CODEC = new StreamCodec<RegistryFriendlyByteBuf, ExtraPacketSyncReactorSettings>() {
        @NotNull
        public ExtraPacketSyncReactorSettings decode(@NotNull RegistryFriendlyByteBuf buffer) {
            double energyMultiplier = buffer.readDouble();
            boolean airCoolingEnabled = buffer.readBoolean();
            String coolantFluid = buffer.readUtf();
            String coolantOutput = buffer.readUtf();
            Map<String, Double> fuelEnergy = new LinkedHashMap<>();
            int fuelEnergySize = buffer.readVarInt();
            for (int i = 0; i < fuelEnergySize; i++) {
                fuelEnergy.put(buffer.readUtf(), buffer.readDouble());
            }
            Map<String, Double> registeredFuels = new LinkedHashMap<>();
            int registeredFuelsSize = buffer.readVarInt();
            for (int i = 0; i < registeredFuelsSize; i++) {
                registeredFuels.put(buffer.readUtf(), buffer.readDouble());
            }
            Set<String> disabledFuels = new LinkedHashSet<>();
            int disabledFuelsSize = buffer.readVarInt();
            for (int i = 0; i < disabledFuelsSize; i++) {
                disabledFuels.add(buffer.readUtf());
            }
            return new ExtraPacketSyncReactorSettings(new ExtraReactorSettings.Settings(energyMultiplier, airCoolingEnabled,
                    coolantFluid, coolantOutput, fuelEnergy, registeredFuels, disabledFuels));
        }

        public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull ExtraPacketSyncReactorSettings packet) {
            ExtraReactorSettings.Settings settings = packet.settings();
            buffer.writeDouble(settings.energyMultiplier());
            buffer.writeBoolean(settings.airCoolingEnabled());
            buffer.writeUtf(settings.coolantFluid());
            buffer.writeUtf(settings.coolantOutput());
            buffer.writeVarInt(settings.fuelEnergy().size());
            for (Map.Entry<String, Double> entry : settings.fuelEnergy().entrySet()) {
                buffer.writeUtf(entry.getKey());
                buffer.writeDouble(entry.getValue());
            }
            buffer.writeVarInt(settings.registeredFuels().size());
            for (Map.Entry<String, Double> entry : settings.registeredFuels().entrySet()) {
                buffer.writeUtf(entry.getKey());
                buffer.writeDouble(entry.getValue());
            }
            buffer.writeVarInt(settings.disabledFuels().size());
            for (String disabled : settings.disabledFuels()) {
                buffer.writeUtf(disabled);
            }
        }
    };

    /**
     * 上次发给客户端的设置，用来判断设置有没有变。
     */
    private static ExtraReactorSettings.Settings lastSynced;

    public static void sendTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ExtraPacketSyncReactorSettings(ExtraReactorSettings.currentSettings()));
    }

    public static void sendToAll() {
        PacketDistributor.sendToAllPlayers(new ExtraPacketSyncReactorSettings(ExtraReactorSettings.currentSettings()));
    }

    /**
     * 玩家加入或执行 /reload 时把当前设置发过去。
     * <p>
     * 这个事件在 tag 与配方包<b>之前</b>触发，所以客户端在开始构建配方查看器之前
     * 就已经拿到了设置，页面显示的才是脚本配置而不是默认值。
     */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MinecraftServer server = event.getPlayerList().getServer();
        if (isSingleplayer(server)) {
            //In singleplayer the client shares the server's static state, so there is nothing to send.
            return;
        }
        event.getRelevantPlayers().forEach(ExtraPacketSyncReactorSettings::sendTo);
    }

    /**
     * 每秒检查一次设置有没有变。变了就重新广播，这样脚本改完设置之后客户端不用重进游戏。
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (isSingleplayer(event.getServer())) {
            //In singleplayer the client shares the server's static state, so there is nothing to send.
            return;
        }
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        ExtraReactorSettings.Settings current = ExtraReactorSettings.currentSettings();
        if (!current.equals(lastSynced)) {
            lastSynced = current;
            sendToAll();
        }
    }

    /**
     * 单人游戏里客户端与服务端在同一个进程，共享同一份静态设置，发包没有意义。
     */
    private static boolean isSingleplayer(MinecraftServer server) {
        return server != null && server.isSingleplayer();
    }

    @NotNull
    @Override
    public Type<ExtraPacketSyncReactorSettings> type() {
        return TYPE;
    }

    @Override
    public void handle(IPayloadContext context) {
        ExtraReactorSettings.applyFromServer(settings);
    }
}
