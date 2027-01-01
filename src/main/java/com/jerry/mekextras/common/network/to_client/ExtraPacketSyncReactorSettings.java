package com.jerry.mekextras.common.network.to_client;

import com.jerry.mekextras.MekanismExtras;
import com.jerry.mekextras.api.ExtraReactorSettings;
import io.netty.buffer.Unpooled;
import mekanism.common.network.IMekanismPacket;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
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
            Map<String, ExtraReactorSettings.CoolantSpec> coolants = new LinkedHashMap<>();
            int coolantCount = buffer.readVarInt();
            for (int i = 0; i < coolantCount; i++) {
                String coolantId = buffer.readUtf();
                String outputId = buffer.readUtf();
                double consumption = buffer.readDouble();
                double outputMultiplier = buffer.readDouble();
                coolants.put(coolantId, new ExtraReactorSettings.CoolantSpec(coolantId, outputId, consumption, outputMultiplier));
            }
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
                    coolants, fuelEnergy, registeredFuels, disabledFuels));
        }

        public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull ExtraPacketSyncReactorSettings packet) {
            ExtraReactorSettings.Settings settings = packet.settings();
            buffer.writeDouble(settings.energyMultiplier());
            buffer.writeBoolean(settings.airCoolingEnabled());
            buffer.writeVarInt(settings.coolants().size());
            for (Map.Entry<String, ExtraReactorSettings.CoolantSpec> entry : settings.coolants().entrySet()) {
                buffer.writeUtf(entry.getKey());
                buffer.writeUtf(entry.getValue().output());
                buffer.writeDouble(entry.getValue().consumptionMultiplier());
                buffer.writeDouble(entry.getValue().outputMultiplier());
            }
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

    /**
     * 把设置编码后再解码一遍，返回解码出来的结果。
     * <p>
     * 这是同步包的自检：编解码的两半必须能无损往返，否则客户端拿到的设置就会与服务器不一致。
     * 脚本没法自己造 ByteBuf（KubeJS 的 class filter 不放行 netty），所以这个检查放在这里。
     *
     * @param settings   要检查的设置
     * @param registries 注册表访问，用于构造缓冲区
     * @return 解码后的设置
     */
    public static ExtraReactorSettings.Settings roundTrip(ExtraReactorSettings.Settings settings, RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        STREAM_CODEC.encode(buffer, new ExtraPacketSyncReactorSettings(settings));
        return STREAM_CODEC.decode(buffer).settings();
    }

    public static void sendTo(ServerPlayer player, ExtraReactorSettings.Settings settings) {
        PacketDistributor.sendToPlayer(player, new ExtraPacketSyncReactorSettings(settings));
    }

    /**
     * 把设置发给所有<b>不在同一个进程里</b>的玩家。
     * <p>
     * 单人游戏与局域网里的主机客户端都和服务端在同一个 JVM，共享同一份静态设置，
     * 发包没有意义；局域网里的其他玩家和专用服务器上的玩家则必须收到。
     */
    public static void sendToRemotePlayers(MinecraftServer server) {
        ExtraReactorSettings.Settings settings = ExtraReactorSettings.currentSettings();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!isLocalConnection(player)) {
                sendTo(player, settings);
            }
        }
    }

    /**
     * 玩家加入或执行 /reload 时把当前设置发过去。
     * <p>
     * 这个事件在 tag 与配方包<b>之前</b>触发，所以客户端在开始构建配方查看器之前
     * 就已经拿到了设置，页面显示的才是脚本配置而不是默认值。
     */
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        ExtraReactorSettings.Settings settings = ExtraReactorSettings.currentSettings();
        lastSynced = settings;
        event.getRelevantPlayers().filter(player -> !isLocalConnection(player)).forEach(player -> sendTo(player, settings));
    }

    /**
     * 每秒检查一次设置有没有变。变了就重新广播，这样脚本改完设置之后客户端不用重进游戏。
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        ExtraReactorSettings.Settings current = ExtraReactorSettings.currentSettings();
        if (!current.equals(lastSynced)) {
            lastSynced = current;
            sendToRemotePlayers(event.getServer());
        }
    }

    /**
     * 判断这个连接是不是进程内的内存连接。
     * <p>
     * 单人游戏与局域网里的主机客户端都是内存连接，它们和服务端在同一个 JVM 里，
     * 共享同一份静态设置，发包没有意义。
     * <p>
     * 注意不能用 {@code MinecraftServer.isSingleplayer()}：集成服务端即使开了局域网
     * 也会返回 true，但局域网里的其他玩家在另一个 JVM 里，必须收到设置。
     */
    private static boolean isLocalConnection(ServerPlayer player) {
        return player.connection != null && player.connection.getConnection().isMemoryConnection();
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
