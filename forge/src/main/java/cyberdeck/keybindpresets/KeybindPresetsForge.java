package cyberdeck.keybindpresets;

import cyberdeck.keybindpresets.server.KeystashCommand;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Forge, both sides. The mod is optional: players without it can join, and it works on a server without it. */
@Mod(Constants.MOD_ID)
public class KeybindPresetsForge {
    private static final String PROTOCOL = "1";
    /** The server's preset (every Keystash version). */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Constants.MOD_ID, "main"), () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));
    /** /keystash offer (Keystash 1.2+). A channel of its own, so older versions still connect. */
    public static final SimpleChannel OPS = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Constants.MOD_ID, "ops"), () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL), NetworkRegistry.acceptMissingOr(PROTOCOL));

    /** The server's preset, gzipped JSON (see ServerPreset). */
    public record PresetMessage(byte[] data) {}
    /** Server to an operator's game: send me your keys. */
    public record RequestKeysMessage() {}
    /** The operator's game to the server: its keys, gzipped JSON. */
    public record KeysMessage(byte[] data) {}

    static final KeystashCommand.Net NET = new KeystashCommand.Net() {
        @Override public boolean canSendKeys(ServerPlayer p) { return OPS.isRemotePresent(p.connection.connection); }
        @Override public boolean canTakePreset(ServerPlayer p) { return CHANNEL.isRemotePresent(p.connection.connection); }
        @Override public void requestKeys(ServerPlayer p) { OPS.send(PacketDistributor.PLAYER.with(() -> p), new RequestKeysMessage()); }
        @Override public void sendPreset(ServerPlayer p, byte[] b) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new PresetMessage(b)); }
    };

    public KeybindPresetsForge() {
        CHANNEL.messageBuilder(PresetMessage.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, buf) -> buf.writeByteArray(m.data()))
                .decoder(buf -> new PresetMessage(buf.readByteArray(ServerPreset.MAX_PACKET)))
                .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ForgeClient.onServerPreset(m.data())))
                .add();
        OPS.messageBuilder(RequestKeysMessage.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, buf) -> {})
                .decoder(buf -> new RequestKeysMessage())
                .consumerMainThread((m, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ForgeClient::onKeysRequested))
                .add();
        OPS.messageBuilder(KeysMessage.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, buf) -> buf.writeByteArray(m.data()))
                .decoder(buf -> new KeysMessage(buf.readByteArray(ServerPreset.MAX_PACKET)))
                .consumerMainThread((m, ctx) -> {
                    ServerPlayer sp = ctx.get().getSender();
                    if (sp != null) KeystashCommand.onKeys(sp, m.data(), NET);
                })
                .add();
        MinecraftForge.EVENT_BUS.addListener(this::onLogin);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> KeystashCommand.register(e.getDispatcher(), NET));
        if (FMLEnvironment.dist == Dist.CLIENT) ForgeClient.init();
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!NET.canTakePreset(sp)) return;                                  // player doesn't have the mod
        byte[] b = KeystashCommand.PRESET.payload();
        if (b != null) NET.sendPreset(sp, b);
    }
}
