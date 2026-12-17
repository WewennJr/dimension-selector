package fr.wewennjr.dimensionselector;

import fr.wewennjr.dimensionselector.adventure.AdventureManager;
import fr.wewennjr.dimensionselector.adventure.WorldResetManager;
import fr.wewennjr.dimensionselector.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DimensionSelector implements ModInitializer {
	public static final String MOD_ID = "dimension-selector";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModNetworking.registerPayloads();
		ModNetworking.registerServerReceivers();
		AdventureManager.init();
		WorldResetManager.init();
		LOGGER.info("Dimension Selector initialized");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
