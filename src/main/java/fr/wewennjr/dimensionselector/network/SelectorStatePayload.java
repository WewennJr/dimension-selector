package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SelectorStatePayload(SelectorState state) implements CustomPacketPayload {
	public static final Type<SelectorStatePayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectorStatePayload> CODEC = StreamCodec.of(
			(buf, payload) -> OpenSelectorPayload.writeState(buf, payload.state()),
			buf -> new SelectorStatePayload(OpenSelectorPayload.readState(buf))
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
