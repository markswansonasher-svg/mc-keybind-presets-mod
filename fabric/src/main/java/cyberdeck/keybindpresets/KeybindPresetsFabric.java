package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.network.KeysPayload;
import cyberdeck.keybindpresets.network.PresetPayload;
import cyberdeck.keybindpresets.network.RequestKeysPayload;
import cyberdeck.keybindpresets.server.KeystashCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Fabric, both sides: offer the server's preset to joining players; /keystash for operators. */
public class KeybindPresetsFabric implements ModInitializer {
    static final KeystashCommand.Net NET = new KeystashCommand.Net() {
        @Override public boolean canSendKeys(ServerPlayer p) { return ServerPlayNetworking.canSend(p, RequestKeysPayload.TYPE); }
        @Override public boolean canTakePreset(ServerPlayer p) { return ServerPlayNetworking.canSend(p, PresetPayload.TYPE); }
        @Override public void requestKeys(ServerPlayer p) { ServerPlayNetworking.send(p, new RequestKeysPayload()); }
        @Override public void sendPreset(ServerPlayer p, byte[] b) { ServerPlayNetworking.send(p, new PresetPayload(b)); }
    };

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(PresetPayload.TYPE, PresetPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RequestKeysPayload.TYPE, RequestKeysPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(KeysPayload.TYPE, KeysPayload.CODEC);
        // fires when the joining client says which channels it listens on - so only players with the mod get it
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (!channels.contains(PresetPayload.TYPE.id())) return;
            byte[] b = KeystashCommand.PRESET.payload();
            if (b != null) NET.sendPreset(handler.player, b);
        });
        ServerPlayNetworking.registerGlobalReceiver(KeysPayload.TYPE,
                (payload, ctx) -> ctx.server().execute(() -> KeystashCommand.onKeys(ctx.player(), payload.data(), NET)));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, env) -> KeystashCommand.register(dispatcher, NET));
    }
}
