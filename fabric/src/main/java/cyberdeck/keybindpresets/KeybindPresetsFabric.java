package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.network.PresetPayload;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Fabric, both sides: when a player who has this mod joins, send them the server's preset (if there is one). */
public class KeybindPresetsFabric implements ModInitializer {
    private static final ServerPreset PRESET = ServerPreset.standard();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(PresetPayload.TYPE, PresetPayload.CODEC);
        // fires when the joining client says which channels it listens on - so only players with the mod get it
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (!channels.contains(PresetPayload.TYPE.id())) return;
            byte[] b = PRESET.payload();
            if (b != null) ServerPlayNetworking.send(handler.player, new PresetPayload(b));
        });
    }
}
