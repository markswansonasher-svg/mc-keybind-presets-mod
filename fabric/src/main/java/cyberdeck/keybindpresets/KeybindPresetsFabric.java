package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.server.KeystashCommand;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Fabric, both sides: offer the server's preset to joining players; /keystash for operators. */
public class KeybindPresetsFabric implements ModInitializer {
    public static final ResourceLocation CHANNEL = new ResourceLocation(ServerPreset.CHANNEL);
    /** Server to an operator's game: send me your keys (Keystash 1.2+). */
    public static final ResourceLocation REQUEST_KEYS = new ResourceLocation(Constants.MOD_ID, "request_keys");
    /** The operator's game to the server: its keys. */
    public static final ResourceLocation KEYS = new ResourceLocation(Constants.MOD_ID, "keys");

    static final KeystashCommand.Net NET = new KeystashCommand.Net() {
        @Override public boolean canSendKeys(ServerPlayer p) { return ServerPlayNetworking.canSend(p, REQUEST_KEYS); }
        @Override public boolean canTakePreset(ServerPlayer p) { return ServerPlayNetworking.canSend(p, CHANNEL); }
        @Override public void requestKeys(ServerPlayer p) { ServerPlayNetworking.send(p, REQUEST_KEYS, PacketByteBufs.empty()); }
        @Override public void sendPreset(ServerPlayer p, byte[] b) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeByteArray(b);
            ServerPlayNetworking.send(p, CHANNEL, buf);
        }
    };

    @Override
    public void onInitialize() {
        // fires when the joining client says which channels it listens on - so only players with the mod get it
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (!channels.contains(CHANNEL)) return;
            byte[] b = KeystashCommand.PRESET.payload();
            if (b != null) NET.sendPreset(handler.player, b);
        });
        ServerPlayNetworking.registerGlobalReceiver(KEYS, (server, player, handler, buf, sender) -> {
            byte[] b = buf.readByteArray(ServerPreset.MAX_PACKET);
            server.execute(() -> KeystashCommand.onKeys(player, b, NET));
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, env) -> KeystashCommand.register(dispatcher, NET));
    }
}
