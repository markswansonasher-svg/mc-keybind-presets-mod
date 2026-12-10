package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.network.PresetPayload;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** NeoForge, both sides. The mod is optional: players without it can join, and it works on a server without it. */
@Mod(Constants.MOD_ID)
public class KeybindPresetsNeoForge {
    private static final ServerPreset PRESET = ServerPreset.standard();

    public KeybindPresetsNeoForge(IEventBus modBus) {
        modBus.addListener(this::registerPayloads);
        NeoForge.EVENT_BUS.addListener(this::onLogin);
        if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.init();
    }

    private void registerPayloads(RegisterPayloadHandlersEvent e) {
        // optional(): players and servers without the mod can still connect
        e.registrar("1").optional().playToClient(PresetPayload.TYPE, PresetPayload.CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (FMLEnvironment.dist == Dist.CLIENT) NeoForgeClient.onServerPreset(payload.data());
                }));
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!sp.connection.hasChannel(PresetPayload.TYPE)) return;      // player doesn't have the mod
        byte[] b = PRESET.payload();
        if (b != null) PacketDistributor.sendToPlayer(sp, new PresetPayload(b));
    }
}
