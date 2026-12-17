package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SelectRolePayload(ResourceLocation dimension, DimensionRole role) implements CustomPacketPayload {
	public static final Type<SelectRolePayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "select_role"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SelectRolePayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeResourceLocation(payload.dimension());
				buf.writeEnum(payload.role());
			},
			buf -> new SelectRolePayload(buf.readResourceLocation(), buf.readEnum(DimensionRole.class))
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
