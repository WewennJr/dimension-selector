package fr.wewennjr.dimensionselector.util;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.Locale;

public final class DimensionUtil {
	private DimensionUtil() {
	}

	public static String displayNameString(ResourceLocation id) {
		if (Level.OVERWORLD.location().equals(id)) {
			return "Overworld";
		}
		if (Level.NETHER.location().equals(id)) {
			return "The Nether";
		}
		if (Level.END.location().equals(id)) {
			return "The End";
		}

		String[] parts = id.getPath().split("[_\\-]+");
		StringBuilder builder = new StringBuilder();
		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}
			if (builder.length() > 0) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(part.charAt(0)));
			if (part.length() > 1) {
				builder.append(part.substring(1));
			}
		}
		return builder.length() == 0 ? id.getPath() : builder.toString();
	}

	public static String displayNameString(ResourceKey<Level> key) {
		return displayNameString(key.location());
	}

	public static Component displayName(ResourceKey<Level> key) {
		return Component.literal(displayNameString(key));
	}

	public static int dimensionPriority(ResourceLocation id) {
		if (Level.OVERWORLD.location().equals(id)) {
			return 0;
		}
		if (Level.NETHER.location().equals(id)) {
			return 1;
		}
		if (Level.END.location().equals(id)) {
			return 2;
		}
		return 3;
	}

	public static String hashString(ResourceLocation id) {
		return id.toString().toLowerCase(Locale.ROOT);
	}
}
