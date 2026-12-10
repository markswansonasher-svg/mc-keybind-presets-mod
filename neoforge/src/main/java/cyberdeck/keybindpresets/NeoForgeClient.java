package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.client.ClientEvents;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge, player's game only (never loaded on a dedicated server). */
public final class NeoForgeClient {
    private NeoForgeClient() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> ClientEvents.onScreenInit(e.getScreen(), e::addListener));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> ClientEvents.onClientTick(Minecraft.getInstance()));
    }

    static void onServerPreset(byte[] data) {
        ClientEvents.onServerPreset(data);
    }
}
