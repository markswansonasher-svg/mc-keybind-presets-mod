package cyberdeck.keybindpresets.network;

import cyberdeck.keybindpresets.Constants;
import cyberdeck.keybindpresets.server.ServerPreset;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The operator's game to the server: its keys (gzipped JSON), for /keystash offer. */
public record KeysPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<KeysPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "keys"));
    public static final StreamCodec<FriendlyByteBuf, KeysPayload> CODEC = StreamCodec.of(
            (buf, p) -> buf.writeByteArray(p.data()),
            buf -> new KeysPayload(buf.readByteArray(ServerPreset.MAX_PACKET)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
