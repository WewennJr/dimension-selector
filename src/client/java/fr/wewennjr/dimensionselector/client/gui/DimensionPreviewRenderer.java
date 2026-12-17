package fr.wewennjr.dimensionselector.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class DimensionPreviewRenderer {
	private DimensionPreviewRenderer() {
	}

	public record Palette(int top, int bottom, int accent, int highlight) {
	}

	public static Palette palette(ResourceLocation id) {
		if (Level.OVERWORLD.location().equals(id)) {
			return new Palette(0xFF2F7FD1, 0xFF6FB35B, 0xFFBFE986, 0xFFFFF2A8);
		}
		if (Level.NETHER.location().equals(id)) {
			return new Palette(0xFF24080B, 0xFF8C2A15, 0xFFFF9A3D, 0xFFFFD166);
		}
		if (Level.END.location().equals(id)) {
			return new Palette(0xFF080511, 0xFF2A1645, 0xFFCDB8FF, 0xFFF1E8FF);
		}

		int hash = fnv1a(id.toString());
		float hue = (hash & 0xFFFF) / 65535.0f;
		int top = hsv(hue, 0.72f, 0.38f);
		int bottom = hsv((hue + 0.08f) % 1.0f, 0.62f, 0.68f);
		int accent = hsv((hue + 0.46f) % 1.0f, 0.55f, 1.0f);
		int highlight = hsv((hue + 0.18f) % 1.0f, 0.35f, 0.98f);
		return new Palette(top, bottom, accent, highlight);
	}

	public static int accent(ResourceLocation id) {
		return palette(id).accent();
	}

	public static void draw(GuiGraphics graphics, int x, int y, int width, int height, ResourceLocation id, boolean detailed) {
		Palette palette = palette(id);
		graphics.fillGradient(x, y, x + width, y + height, palette.top(), palette.bottom());

		if (!detailed) {
			graphics.fillGradient(x, y + (height * 2) / 3, x + width, y + height,
					(palette.bottom() & 0x00FFFFFF) | 0x55000000,
					(palette.accent() & 0x00FFFFFF) | 0x99000000);
			graphics.fill(x, y, x + width, y + 1, 0x66FFFFFF);
			graphics.fill(x, y + height - 1, x + width, y + height, 0x55000000);
			return;
		}

		int seed = fnv1a(id.toString());
		if (Level.OVERWORLD.location().equals(id)) {
			int horizon = y + (height * 11) / 20;
			graphics.fillGradient(x, horizon, x + width, y + height, 0xCC5C9C49, 0xE6336B2D);
			drawHill(graphics, x, y + height, width, height, seed, 0xAA2D5C29, 0.42f);
			drawHill(graphics, x, y + height, width, height, seed >> 4, 0xCC204820, 0.28f);

			int sunSize = Math.max(4, height / 7);
			int sunX = x + width - sunSize - Math.max(4, width / 9);
			int sunY = y + Math.max(4, height / 8);
			graphics.fill(sunX - 1, sunY - 1, sunX + sunSize + 1, sunY + sunSize + 1, 0x33FFF2A8);
			graphics.fill(sunX, sunY, sunX + sunSize, sunY + sunSize, 0xCCFFF2A8);

			int cloudY = y + Math.max(5, height / 4);
			graphics.fill(x + width / 6, cloudY, x + width / 6 + width / 4, cloudY + 3, 0x44FFFFFF);
			graphics.fill(x + width / 2, cloudY + 8, x + width / 2 + width / 3, cloudY + 10, 0x33FFFFFF);
		} else if (Level.NETHER.location().equals(id)) {
			graphics.fillGradient(x, y, x + width, y + height / 3, 0xCC170406, 0x00170406);
			graphics.fill(x, y + height / 3, x + width, y + height / 3 + 1, 0x662A0C0E);

			for (int i = 0; i < 4; i++) {
				int pillarX = x + 5 + Math.floorMod(seed >> (i * 5), Math.max(1, width - 16));
				int pillarTop = y + height / 4 + Math.floorMod(seed >> (i * 3), Math.max(1, height / 5));
				int pillarBottom = y + (height * 3) / 4;
				graphics.fill(pillarX, pillarTop, pillarX + Math.max(2, width / 14), pillarBottom, 0x5520080A);
				graphics.fill(pillarX, pillarTop, pillarX + 1, pillarBottom, 0x332A0C0E);
			}

			int lavaY = y + (height * 13) / 20;
			graphics.fillGradient(x, lavaY, x + width, y + height, 0xAAFF7A2E, 0xEEFFC15E);
			graphics.fill(x, lavaY, x + width, lavaY + 1, 0xCCFFE0A3);
			for (int i = 0; i < 6; i++) {
				int emberX = x + 3 + Math.floorMod(seed >> (i * 3), Math.max(1, width - 4));
				int emberY = y + 4 + Math.floorMod(seed >> (i * 5), Math.max(1, height / 2));
				graphics.fill(emberX, emberY, emberX + 1, emberY + 1, 0xAAFFD166);
			}
		} else if (Level.END.location().equals(id)) {
			for (int i = 0; i < 18; i++) {
				int starX = x + 2 + Math.floorMod(seed >> (i % 9), Math.max(1, width - 4));
				int starY = y + 2 + Math.floorMod(seed >> (i % 7 + 2), Math.max(1, height - 8));
				int size = (i % 5 == 0) ? 2 : 1;
				graphics.fill(starX, starY, starX + size, starY + size, (i % 4 == 0) ? 0xCCF1E8FF : 0x88D8C8F5);
			}

			int islandY = y + (height * 3) / 4;
			graphics.fillGradient(x, islandY, x + width, y + height, 0x882A1645, 0xFF080511);
			graphics.fill(x, islandY, x + width, islandY + 1, 0x99E1D2FF);
			for (int i = 0; i < 3; i++) {
				int pillarX = x + width / 5 + i * Math.max(8, width / 4);
				int pillarTop = y + height / 4 + (i % 2) * 4;
				graphics.fill(pillarX, pillarTop, pillarX + 2, islandY, 0x772A1645);
			}
		} else {
			int accentStripe = (palette.accent() & 0x00FFFFFF) | 0x44000000;
			for (int i = 0; i < 4; i++) {
				int bandY = y + 5 + i * Math.max(6, height / 6);
				graphics.fill(x, bandY, x + width, bandY + Math.max(1, height / 24), accentStripe);
			}
			for (int i = 0; i < 5; i++) {
				int blockX = x + 4 + Math.floorMod(seed >> (i * 4), Math.max(1, width - 14));
				int blockY = y + 4 + Math.floorMod(seed >> (i * 6), Math.max(1, height - 14));
				int blockSize = 3 + (i % 3) * 2;
				graphics.fill(blockX, blockY, blockX + blockSize, blockY + blockSize,
						(i % 2 == 0 ? 0x55FFFFFF : ((palette.accent() & 0x00FFFFFF) | 0x66000000)));
			}
		}

		graphics.fillGradient(x, y, x + width, y + height / 2, 0x26FFFFFF, 0x00FFFFFF);
		graphics.fillGradient(x, y + height / 2, x + width, y + height, 0x00000000, 0x44000000);
		graphics.fill(x, y, x + width, y + 1, 0x66FFFFFF);
		graphics.fill(x, y + height - 1, x + width, y + height, 0x66000000);
	}

	private static void drawHill(GuiGraphics graphics, int x, int bottom, int width, int height, int seed, int color, float factor) {
		int segments = 6;
		int segmentWidth = Math.max(2, width / segments + 1);
		for (int i = 0; i < segments; i++) {
			int segmentX = x + i * segmentWidth;
			int variation = (seed >> (i * 3)) & 7;
			int hillHeight = Math.max(2, Math.round(height * factor * (0.5f + variation / 10.0f)));
			int top = bottom - hillHeight;
			graphics.fill(segmentX, top, Math.min(x + width, segmentX + segmentWidth + 1), bottom, color);
		}
	}

	private static int fnv1a(String value) {
		int hash = 0x811C9DC5;
		for (int i = 0; i < value.length(); i++) {
			hash ^= value.charAt(i);
			hash *= 0x01000193;
		}
		return hash;
	}

	private static int hsv(float hue, float saturation, float value) {
		float h = (hue - (float) Math.floor(hue)) * 6.0f;
		int sector = (int) Math.floor(h);
		float fraction = h - sector;
		float p = value * (1.0f - saturation);
		float q = value * (1.0f - fraction * saturation);
		float t = value * (1.0f - (1.0f - fraction) * saturation);
		float r;
		float g;
		float b;
		switch (sector % 6) {
			case 0 -> {
				r = value;
				g = t;
				b = p;
			}
			case 1 -> {
				r = q;
				g = value;
				b = p;
			}
			case 2 -> {
				r = p;
				g = value;
				b = t;
			}
			case 3 -> {
				r = p;
				g = q;
				b = value;
			}
			case 4 -> {
				r = t;
				g = p;
				b = value;
			}
			default -> {
				r = value;
				g = p;
				b = q;
			}
		}
		return 0xFF000000 | (Math.round(r * 255.0f) << 16) | (Math.round(g * 255.0f) << 8) | Math.round(b * 255.0f);
	}
}
