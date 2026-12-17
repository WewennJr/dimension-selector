package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.DimensionSelector;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record OpenSelectorPayload(SelectorState state) implements CustomPacketPayload {
	public static final Type<OpenSelectorPayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionSelector.MOD_ID, "open_selector"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenSelectorPayload> CODEC = StreamCodec.of(
			(buf, payload) -> writeState(buf, payload.state()),
			buf -> new OpenSelectorPayload(readState(buf))
	);

	public static void writeState(RegistryFriendlyByteBuf buf, SelectorState state) {
		buf.writeVarInt(state.dimensions().size());
		for (ResourceLocation id : state.dimensions()) {
			buf.writeResourceLocation(id);
		}
		buf.writeBoolean(state.start() != null);
		if (state.start() != null) {
			buf.writeResourceLocation(state.start());
		}
		buf.writeBoolean(state.goal() != null);
		if (state.goal() != null) {
			buf.writeResourceLocation(state.goal());
		}
		buf.writeBoolean(state.active());
		buf.writeVarInt(state.runId());
		buf.writeVarInt(state.winners().size());
		for (String winner : state.winners()) {
			buf.writeUtf(winner, 64);
		}
	}

	public static SelectorState readState(RegistryFriendlyByteBuf buf) {
		int dimensionCount = buf.readVarInt();
		if (dimensionCount < 0 || dimensionCount > 65536) {
			throw new DecoderException("Invalid dimension count: " + dimensionCount);
		}
		List<ResourceLocation> dimensions = new ArrayList<>(dimensionCount);
		for (int i = 0; i < dimensionCount; i++) {
			dimensions.add(buf.readResourceLocation());
		}
		ResourceLocation start = buf.readBoolean() ? buf.readResourceLocation() : null;
		ResourceLocation goal = buf.readBoolean() ? buf.readResourceLocation() : null;
		boolean active = buf.readBoolean();
		int runId = buf.readVarInt();
		int winnerCount = buf.readVarInt();
		if (winnerCount < 0 || winnerCount > 65536) {
			throw new DecoderException("Invalid winner count: " + winnerCount);
		}
		List<String> winners = new ArrayList<>(winnerCount);
		for (int i = 0; i < winnerCount; i++) {
			winners.add(buf.readUtf(64));
		}
		return new SelectorState(dimensions, start, goal, active, runId, winners);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
