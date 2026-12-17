package fr.wewennjr.dimensionselector.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public class FlatButton extends AbstractWidget {
	private final Runnable action;
	private int baseColor = 0xFF24344D;
	private int hoverColor = 0xFF2F4A6E;
	private int borderColor = 0xFF3B5A83;
	private int disabledColor = 0xFF232A36;
	private int disabledTextColor = 0xFF7A8394;
	private int textColor = 0xFFFFFFFF;
	private float progress;

	public FlatButton(int x, int y, int width, int height, Component message, Runnable action) {
		super(x, y, width, height, message);
		this.action = action;
	}

	public FlatButton colors(int base, int hover, int border) {
		this.baseColor = base;
		this.hoverColor = hover;
		this.borderColor = border;
		return this;
	}

	public FlatButton disabledColors(int base, int text) {
		this.disabledColor = base;
		this.disabledTextColor = text;
		return this;
	}

	public FlatButton textColor(int color) {
		this.textColor = color;
		return this;
	}

	public FlatButton progress(float progress) {
		this.progress = Math.max(0.0f, Math.min(1.0f, progress));
		return this;
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		if (this.active) {
			this.action.run();
		}
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int width = getWidth();
		int height = getHeight();
		boolean hovered = this.active && this.isHoveredOrFocused();

		int background = this.active ? (hovered ? this.hoverColor : this.baseColor) : this.disabledColor;
		int border = this.active ? (hovered ? lighten(this.borderColor) : this.borderColor) : 0xFF313A4A;

		graphics.fill(x, y, x + width, y + height, background);
		graphics.fill(x, y, x + width, y + 1, border);
		graphics.fill(x, y + height - 1, x + width, y + height, border);
		graphics.fill(x, y, x + 1, y + height, border);
		graphics.fill(x + width - 1, y, x + width, y + height, border);

		if (hovered) {
			graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height / 2, 0x22FFFFFF, 0x00FFFFFF);
		}

		if (this.active && this.progress > 0.0f) {
			int fillRight = x + 1 + Math.round((width - 2) * this.progress);
			int fillColor = darken(background, 0.58f);
			graphics.fill(x + 1, y + 1, fillRight, y + height - 1, fillColor);
			graphics.fill(x + 1, y + 1, fillRight, y + 2, 0x22FFFFFF);
		}

		int color = this.active ? this.textColor : this.disabledTextColor;
		Minecraft minecraft = Minecraft.getInstance();
		int textY = y + (height - minecraft.font.lineHeight) / 2 + 1;
		String label = minecraft.font.plainSubstrByWidth(getMessage().getString(), Math.max(0, width - 8));
		graphics.drawCenteredString(minecraft.font, label, x + width / 2, textY, color);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}

	private static int lighten(int color) {
		int r = Math.min(255, ((color >> 16) & 0xFF) + 30);
		int g = Math.min(255, ((color >> 8) & 0xFF) + 30);
		int b = Math.min(255, (color & 0xFF) + 30);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int darken(int color, float factor) {
		int r = Math.max(0, Math.round(((color >> 16) & 0xFF) * factor));
		int g = Math.max(0, Math.round(((color >> 8) & 0xFF) * factor));
		int b = Math.max(0, Math.round((color & 0xFF) * factor));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}
}
