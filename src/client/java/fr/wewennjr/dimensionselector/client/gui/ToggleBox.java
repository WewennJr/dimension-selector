package fr.wewennjr.dimensionselector.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public class ToggleBox extends AbstractWidget {
	private final Consumer<Boolean> onChange;
	private boolean selected;

	public ToggleBox(int x, int y, int width, int height, Component message, boolean selected, Consumer<Boolean> onChange) {
		super(x, y, width, height, message);
		this.selected = selected;
		this.onChange = onChange;
	}

	public boolean selected() {
		return this.selected;
	}

	public void setSelected(boolean selected) {
		this.selected = selected;
	}

	@Override
	public void onClick(double mouseX, double mouseY) {
		this.selected = !this.selected;
		this.onChange.accept(this.selected);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int height = getHeight();
		boolean hovered = this.isHoveredOrFocused();

		int boxSize = 11;
		int boxY = y + (height - boxSize) / 2;
		int border = this.selected ? 0xFFFF6B6B : (hovered ? 0xFF9FB6D9 : 0xFF667799);
		int fill = this.selected ? 0xFF3A1518 : 0xFF10151F;

		graphics.fill(x, boxY, x + boxSize, boxY + boxSize, fill);
		graphics.fill(x, boxY, x + boxSize, boxY + 1, border);
		graphics.fill(x, boxY + boxSize - 1, x + boxSize, boxY + boxSize, border);
		graphics.fill(x, boxY, x + 1, boxY + boxSize, border);
		graphics.fill(x + boxSize - 1, boxY, x + boxSize, boxY + boxSize, border);

		if (this.selected) {
			graphics.fill(x + 2, boxY + 5, x + 4, boxY + 7, 0xFFFFD3D3);
			graphics.fill(x + 4, boxY + 6, x + 6, boxY + 8, 0xFFFFD3D3);
			graphics.fill(x + 6, boxY + 4, x + 8, boxY + 6, 0xFFFFD3D3);
			graphics.fill(x + 7, boxY + 2, x + 9, boxY + 4, 0xFFFFD3D3);
		}

		Minecraft minecraft = Minecraft.getInstance();
		int textColor = this.selected ? 0xFFFFB3B3 : (hovered ? 0xFFFFFFFF : 0xFFC3CEE0);
		String label = minecraft.font.plainSubstrByWidth(getMessage().getString(), Math.max(0, getWidth() - boxSize - 6));
		graphics.drawString(minecraft.font, label, x + boxSize + 6, y + (height - minecraft.font.lineHeight) / 2 + 1, textColor, false);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
