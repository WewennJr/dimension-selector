package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RequestOpenPayload() implements CustomPacketPayload {
	public static final RequestOpenPayload INSTANCE = new RequestOpenPayload();
	public static final Type<RequestOpenPayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "request_open"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RequestOpenPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
