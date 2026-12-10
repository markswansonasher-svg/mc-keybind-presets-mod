package cyberdeck.keybindpresets.network;

import cyberdeck.keybindpresets.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to an operator's game (/keystash offer): send me your keys. */
public record RequestKeysPayload() implements CustomPacketPayload {
    public static final Type<RequestKeysPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "request_keys"));
    public static final StreamCodec<FriendlyByteBuf, RequestKeysPayload> CODEC = StreamCodec.unit(new RequestKeysPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
