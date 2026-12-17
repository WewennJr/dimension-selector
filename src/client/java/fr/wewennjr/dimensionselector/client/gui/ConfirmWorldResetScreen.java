package fr.wewennjr.dimensionselector.client.gui;

import fr.wewennjr.dimensionselector.network.LaunchPayload;
import fr.wewennjr.dimensionselector.network.SelectorState;
import fr.wewennjr.dimensionselector.util.DimensionUtil;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfirmWorldResetScreen extends Screen {
	private final Screen parent;
	private final SelectorState state;
	private boolean stopping;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int padding;
	private int textX;
	private int textWidth;
	private int bodyTop;
	private int bodyBottom;
	private boolean compact;
	private String confirmLabel = "Regenerate & stop server";
	private FlatButton cancelButton;
	private FlatButton confirmButton;

	public ConfirmWorldResetScreen(Screen parent, SelectorState state) {
		super(Component.literal("Regenerate the world?"));
		this.parent = parent;
		this.state = state;
	}

	@Override
	protected void init() {
		clearWidgets();

		int marginX = Math.max(8, Math.min(24, this.width / 20));
		int marginY = Math.max(8, Math.min(20, this.height / 20));
		panelWidth = Math.max(80, Math.min(460, this.width - marginX * 2));
		panelHeight = Math.max(100, Math.min(260, this.height - marginY * 2));
		panelX = (this.width - panelWidth) / 2;
		panelY = (this.height - panelHeight) / 2;

		compact = panelWidth < 380 || panelHeight < 220;
		padding = compact ? 12 : 16;
		int innerWidth = panelWidth - padding * 2;
		textX = panelX + padding;
		textWidth = Math.max(20, innerWidth);
		bodyTop = panelY + padding + 30;

		boolean stacked = innerWidth < 260;
		int buttonHeight = compact ? 20 : 22;
		int buttonGap = 6;
		int buttonsHeight = stacked ? buttonHeight * 2 + buttonGap : buttonHeight;
		int buttonTop = panelY + panelHeight - padding - buttonsHeight;
		bodyBottom = buttonTop - 6;

		String cancelLabel = innerWidth < 220 ? "Cancel" : "Cancel";
		confirmLabel = innerWidth < 250 ? "Regenerate & stop" : "Regenerate & stop server";
		if (stacked) {
			cancelButton = new FlatButton(panelX + padding, buttonTop, innerWidth, buttonHeight, Component.literal(cancelLabel), () -> this.minecraft.setScreen(this.parent))
					.colors(0xFF24344D, 0xFF2F4A6E, 0xFF3B5A83)
					.disabledColors(0xFF202733, 0xFF6F7A8C);
			confirmButton = new FlatButton(panelX + padding, buttonTop + buttonHeight + buttonGap, innerWidth, buttonHeight, Component.literal(confirmLabel), this::confirm)
					.colors(0xFF6E1F24, 0xFF8A2A2F, 0xFFB34A4A)
					.disabledColors(0xFF2A1D20, 0xFF7A6266);
		} else {
			int cancelWidth = Math.max(72, innerWidth / 3);
			cancelWidth = Math.min(cancelWidth, Math.max(52, innerWidth - 112));
			int confirmWidth = Math.max(20, innerWidth - cancelWidth - buttonGap);
			cancelButton = new FlatButton(panelX + padding, buttonTop, cancelWidth, buttonHeight, Component.literal(cancelLabel), () -> this.minecraft.setScreen(this.parent))
					.colors(0xFF24344D, 0xFF2F4A6E, 0xFF3B5A83)
					.disabledColors(0xFF202733, 0xFF6F7A8C);
			confirmButton = new FlatButton(panelX + padding + cancelWidth + buttonGap, buttonTop, confirmWidth, buttonHeight, Component.literal(confirmLabel), this::confirm)
					.colors(0xFF6E1F24, 0xFF8A2A2F, 0xFFB34A4A)
					.disabledColors(0xFF2A1D20, 0xFF7A6266);
		}
		addRenderableWidget(cancelButton);
		addRenderableWidget(confirmButton);
	}

	private void confirm() {
		if (stopping) {
			return;
		}
		stopping = true;
		if (cancelButton != null) {
			cancelButton.active = false;
		}
		if (confirmButton != null) {
			confirmButton.active = false;
			confirmButton.setMessage(Component.literal("Stopping server..."));
		}
		ClientPlayNetworking.send(new LaunchPayload(true));
	}

	public void onResetFailed() {
		stopping = false;
		if (cancelButton != null) {
			cancelButton.active = true;
		}
		if (confirmButton != null) {
			confirmButton.active = true;
			confirmButton.setMessage(Component.literal(confirmLabel));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xE805060B, 0xF805060B);

		if (panelWidth <= 0 || panelHeight <= 0) {
			return;
		}

		graphics.fill(panelX + 4, panelY + 6, panelX + panelWidth + 4, panelY + panelHeight + 6, 0x80000000);
		graphics.fillGradient(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFA202633, 0xFA151923);
		drawOutline(graphics, panelX, panelY, panelWidth, panelHeight, 0xFF8A3A3A);

		int pillY = panelY + padding;
		String pillLabel = "PERMANENT WORLD RESET";
		if (this.font.width(pillLabel) + 12 > textWidth) {
			pillLabel = "WORLD RESET";
		}
		if (this.font.width(pillLabel) + 12 > textWidth) {
			pillLabel = "WARNING";
		}
		drawPill(graphics, panelX + padding, pillY, pillLabel, 0x44FF6B6B, 0xFFB34A4A, 0xFFFFC2C2);

		int titleY = pillY + 18;
		String title = "Regenerate the world?";
		if (this.font.width(title) > textWidth) {
			title = "Regenerate world?";
		}
		title = this.font.plainSubstrByWidth(title, textWidth);
		graphics.drawString(this.font, title, panelX + padding, titleY, 0xFFFFFFFF, true);

		int bodyHeight = bodyBottom - bodyTop;
		if (bodyHeight <= 0) {
			return;
		}

		String startName = state.start() != null ? DimensionUtil.displayNameString(state.start()) : "Start";
		String goalName = state.goal() != null ? DimensionUtil.displayNameString(state.goal()) : "Goal";
		boolean tinyText = bodyHeight < 54;
		boolean shortText = compact || bodyHeight < 96 || textWidth < 340;

		String warningText;
		String detailText;
		if (tinyText) {
			warningText = "New seed: the ENTIRE world is permanently deleted.";
			detailText = "Server stops; start it to play. Start → " + startName + " · Goal → " + goalName + ".";
		} else if (shortText) {
			warningText = "New random seed: the ENTIRE world is deleted permanently. All builds, items, inventories and progress are lost. This cannot be undone.";
			detailText = "The server stops. Start it again to play. Your adventure resumes: Start → " + startName + " · Goal → " + goalName + ".";
		} else {
			warningText = "A new random seed will be generated and the ENTIRE world will be permanently deleted. All builds, items, inventories and progress in every dimension will be lost. This cannot be undone.";
			detailText = "The server will stop. Start it again (or reopen the world) to play the regenerated world. Your adventure will resume automatically: Start → " + startName + " · Goal → " + goalName + ".";
		}

		int warningLines = this.font.split(Component.literal(warningText), textWidth).size();
		int detailY = bodyTop + warningLines * this.font.lineHeight + 4;

		graphics.enableScissor(panelX + 1, bodyTop, panelX + panelWidth - 1, bodyBottom);
		graphics.drawWordWrap(this.font, Component.literal(warningText), textX, bodyTop, textWidth, 0xFFFFC2C2);
		if (detailY < bodyBottom) {
			graphics.drawWordWrap(this.font, Component.literal(detailText), textX, detailY, textWidth, 0xFFC8D3E3);
		}
		graphics.disableScissor();
	}

	private void drawPill(GuiGraphics graphics, int x, int y, String text, int background, int border, int textColor) {
		int width = this.font.width(text) + 12;
		graphics.fill(x, y, x + width, y + 14, background);
		drawOutline(graphics, x, y, width, 14, border);
		graphics.drawString(this.font, text, x + 6, y + 3, textColor, false);
	}

	private static void drawOutline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		graphics.fill(x, y, x + width, y + 1, color);
		graphics.fill(x, y + height - 1, x + width, y + height, color);
		graphics.fill(x, y, x + 1, y + height, color);
		graphics.fill(x + width - 1, y, x + width, y + height, color);
	}
}
