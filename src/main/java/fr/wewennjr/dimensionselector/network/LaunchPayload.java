package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record LaunchPayload(boolean regenerateWorld) implements CustomPacketPayload {
	public static final Type<LaunchPayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "launch"));
	public static final StreamCodec<RegistryFriendlyByteBuf, LaunchPayload> CODEC = StreamCodec.of(
			(buf, payload) -> buf.writeBoolean(payload.regenerateWorld()),
			buf -> new LaunchPayload(buf.readBoolean())
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
