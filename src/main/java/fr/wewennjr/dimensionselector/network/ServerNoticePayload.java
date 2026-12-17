package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ServerNoticePayload(String messageKey) implements CustomPacketPayload {
	public static final Type<ServerNoticePayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "notice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ServerNoticePayload> CODEC = StreamCodec.of(
			(buf, payload) -> buf.writeUtf(payload.messageKey(), 128),
			buf -> new ServerNoticePayload(buf.readUtf(128))
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
