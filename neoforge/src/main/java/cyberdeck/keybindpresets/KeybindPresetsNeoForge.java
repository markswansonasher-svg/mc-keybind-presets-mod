package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.network.KeysPayload;
import cyberdeck.keybindpresets.network.PresetPayload;
import cyberdeck.keybindpresets.network.RequestKeysPayload;
import cyberdeck.keybindpresets.server.KeystashCommand;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** NeoForge, both sides. The mod is optional: players without it can join, and it works on a server without it. */
@Mod(Constants.MOD_ID)
public class KeybindPresetsNeoForge {
    static final KeystashCommand.Net NET = new KeystashCommand.Net() {
        @Override public boolean canSendKeys(ServerPlayer p) { return p.connection.hasChannel(RequestKeysPayload.TYPE); }
        @Override public boolean canTakePreset(ServerPlayer p) { return p.connection.hasChannel(PresetPayload.TYPE); }
        @Override public void requestKeys(ServerPlayer p) { PacketDistributor.sendToPlayer(p, new RequestKeysPayload()); }
        @Override public void sendPreset(ServerPlayer p, byte[] b) { PacketDistributor.sendToPlayer(p, new PresetPayload(b)); }
    };

    public KeybindPresetsNeoForge(IEventBus modBus) {
        modBus.addListener(this::registerPayloads);
        NeoForge.EVENT_BUS.addListener(this::onLogin);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> KeystashCommand.register(e.getDispatcher(), NET));
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.init();
    }

    private void registerPayloads(RegisterPayloadHandlersEvent e) {
        // optional(): players and servers without the mod can still connect
        var r = e.registrar("1").optional();
        r.playToClient(PresetPayload.TYPE, PresetPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.onServerPreset(payload.data());
        }));
        r.playToClient(RequestKeysPayload.TYPE, RequestKeysPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.onKeysRequested();
        }));
        r.playToServer(KeysPayload.TYPE, KeysPayload.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) KeystashCommand.onKeys(sp, payload.data(), NET);
        }));
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!NET.canTakePreset(sp)) return;                                  // player doesn't have the mod
        byte[] b = KeystashCommand.PRESET.payload();
        if (b != null) NET.sendPreset(sp, b);
    }
}
