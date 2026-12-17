package fr.wewennjr.dimensionselector.network;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record SelectorState(
		List<ResourceLocation> dimensions,
		ResourceLocation start,
		ResourceLocation goal,
		boolean active,
		int runId,
		List<String> winners
) {
	public SelectorState {
		dimensions = List.copyOf(dimensions);
		winners = List.copyOf(winners);
	}
}
