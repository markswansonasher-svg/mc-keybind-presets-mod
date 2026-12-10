package cyberdeck.keybindpresets.network;

import cyberdeck.keybindpresets.Constants;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The server's preset (gzipped JSON, see ServerPreset), sent to a joining player who has the mod. */
public record PresetPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<PresetPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "server_preset"));
    public static final StreamCodec<FriendlyByteBuf, PresetPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeByteArray(p.data()),
            buf -> new PresetPayload(buf.readByteArray(ServerPreset.MAX_PACKET)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
