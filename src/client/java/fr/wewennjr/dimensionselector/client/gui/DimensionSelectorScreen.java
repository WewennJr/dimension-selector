package fr.wewennjr.dimensionselector.client.gui;

import fr.wewennjr.dimensionselector.network.DimensionRole;
import fr.wewennjr.dimensionselector.network.LaunchPayload;
import fr.wewennjr.dimensionselector.network.SelectRolePayload;
import fr.wewennjr.dimensionselector.network.SelectorState;
import fr.wewennjr.dimensionselector.network.StopRunPayload;
import fr.wewennjr.dimensionselector.util.DimensionUtil;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class DimensionSelectorScreen extends Screen {
	private static final long LAUNCH_ANIMATION_MS = 700L;
	private static final long STOP_HOLD_MS = 3000L;

	private static final int START_BG = 0xFF173A2A;
	private static final int START_BORDER = 0xFF2F7A55;
	private static final int START_TEXT = 0xFF9CF0BA;
	private static final int GOAL_BG = 0xFF3B2E15;
	private static final int GOAL_BORDER = 0xFF8A6B2F;
	private static final int GOAL_TEXT = 0xFFFFD88A;

	private SelectorState state;
	private final int displayedRunId;
	private final List<ResourceLocation> filteredDimensions = new ArrayList<>();
	private ResourceLocation selected;
	private String searchQuery = "";
	private int scrollOffset;
	private boolean regenerateWorld;
	private boolean launchAnimating;
	private long launchAnimationStart;
	private boolean launchFinishScheduled;
	private boolean stopHolding;
	private long stopHoldStart;
	private boolean stopRequested;

	private EditBox searchBox;
	private FlatButton setStartButton;
	private FlatButton setGoalButton;
	private FlatButton startButton;
	private ToggleBox toggleBox;

	private boolean compact;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int padding;
	private int headerHeight;
	private int contentTop;
	private int contentBottom;
	private int listX;
	private int searchY;
	private int searchHeight;
	private int listY;
	private int listWidth;
	private int listHeight;
	private int rowHeight;
	private int rightX;
	private int rightY;
	private int rightWidth;
	private int previewY;
	private int previewHeight;
	private int assignY;
	private int assignHeight;
	private int summaryY;
	private int summaryHeight;
	private int warningTop;
	private int warningBottom;
	private int footerY;
	private int footerHeight;
	private int startWidth;
	private int checkboxX;
	private int checkboxY;
	private int checkboxWidth;

	public DimensionSelectorScreen(SelectorState state) {
		super(Component.literal("Dimension Selector"));
		this.state = state;
		this.displayedRunId = state.runId();
		this.selected = state.start();
	}

	@Override
	protected void init() {
		clearWidgets();

		int marginX = Math.max(8, Math.min(22, this.width / 24));
		int marginY = Math.max(8, Math.min(18, this.height / 24));
		panelWidth = Math.max(180, Math.min(720, this.width - marginX * 2));
		panelHeight = Math.max(150, Math.min(420, this.height - marginY * 2));
		panelX = (this.width - panelWidth) / 2;
		panelY = (this.height - panelHeight) / 2;

		compact = panelWidth < 560 || panelHeight < 300;
		padding = compact ? 10 : 14;
		headerHeight = compact ? 32 : 40;
		contentTop = panelY + headerHeight + 8;
		contentBottom = panelY + panelHeight - padding;
		int gap = compact ? 6 : 10;

		int innerWidth = panelWidth - padding * 2;
		int available = innerWidth - gap;
		listWidth = Math.round(available * (compact ? 0.55f : 0.54f));
		int maxListWidth = available - (compact ? 150 : 220);
		if (maxListWidth > 100) {
			listWidth = Math.min(listWidth, maxListWidth);
		}
		int maxListForRight = Math.max(60, available - 70);
		listWidth = Math.max(90, Math.min(listWidth, maxListForRight));
		if (listWidth > available - 40) {
			listWidth = Math.max(40, available - 40);
		}
		listX = panelX + padding;
		rightX = listX + listWidth + gap;
		rightWidth = panelX + panelWidth - padding - rightX;
		rightY = contentTop;

		rowHeight = compact ? 22 : 28;
		searchHeight = compact ? 18 : 20;
		searchY = contentTop;
		listY = searchY + searchHeight + (compact ? 6 : 8);
		listHeight = Math.max(rowHeight, contentBottom - listY);

		int verticalGap = compact ? 4 : 8;
		footerHeight = compact ? 22 : 30;
		footerY = contentBottom - footerHeight;
		assignHeight = compact ? 18 : 22;
		int desiredPreview = compact ? 42 : 64;
		int desiredSummary = compact ? 34 : 46;
		int minPreview = compact ? 14 : 18;
		int minSummary = compact ? 32 : 40;
		int spaceAboveFooter = Math.max(0, footerY - verticalGap - contentTop);

		if (spaceAboveFooter >= minPreview + assignHeight + minSummary + verticalGap * 2) {
			previewHeight = Math.min(desiredPreview, spaceAboveFooter - assignHeight - minSummary - verticalGap * 2);
			previewHeight = Math.max(minPreview, previewHeight);
			summaryHeight = Math.min(desiredSummary, spaceAboveFooter - previewHeight - assignHeight - verticalGap * 2);
			summaryHeight = Math.max(minSummary, summaryHeight);
		} else if (spaceAboveFooter >= minPreview + assignHeight + verticalGap) {
			previewHeight = Math.min(desiredPreview, spaceAboveFooter - assignHeight - verticalGap);
			previewHeight = Math.max(minPreview, previewHeight);
			summaryHeight = 0;
		} else if (spaceAboveFooter >= assignHeight) {
			previewHeight = 0;
			summaryHeight = 0;
		} else {
			previewHeight = 0;
			summaryHeight = 0;
		}

		previewY = contentTop;
		assignY = previewY + previewHeight + (previewHeight > 0 ? verticalGap : 0);
		summaryY = assignY + assignHeight + (summaryHeight > 0 ? verticalGap : 0);
		warningTop = (summaryHeight > 0 ? summaryY + summaryHeight : assignY + assignHeight) + verticalGap;
		warningBottom = footerY - verticalGap;

		startWidth = Math.max(compact ? 68 : 92, Math.min(compact ? 96 : 132, rightWidth / 2));
		if (rightWidth - startWidth - gap < 42) {
			startWidth = Math.max(54, rightWidth - gap - 42);
		}
		if (startWidth > rightWidth - 30) {
			startWidth = Math.max(30, rightWidth - 30);
		}
		checkboxX = rightX;
		checkboxY = footerY + Math.max(0, (footerHeight - 16) / 2);
		checkboxWidth = Math.max(24, rightWidth - startWidth - gap);

		refreshFiltered();

		int searchTextBoxY = searchY + Math.max(1, (searchHeight - this.font.lineHeight) / 2);
		searchBox = new EditBox(this.font, listX + 8, searchTextBoxY, Math.max(20, listWidth - 16), this.font.lineHeight, Component.literal("Search dimensions..."));
		searchBox.setBordered(false);
		searchBox.setMaxLength(64);
		searchBox.setHint(Component.literal("Search dimensions...").withStyle(ChatFormatting.GRAY));
		searchBox.setTextColor(0xFFE6EDF7);
		searchBox.setValue(searchQuery);
		searchBox.setResponder(text -> {
			searchQuery = text == null ? "" : text;
			scrollOffset = 0;
			refreshFiltered();
		});
		addRenderableWidget(searchBox);

		int buttonWidth = (rightWidth - gap) / 2;
		setStartButton = new FlatButton(rightX, assignY, buttonWidth, assignHeight, Component.literal("Set as Start"), () -> {
			if (selected != null) {
				ClientPlayNetworking.send(new SelectRolePayload(selected, DimensionRole.START));
			}
		}).colors(0xFF1D4D3A, 0xFF26664C, 0xFF3D8A68).disabledColors(0xFF202733, 0xFF6F7A8C);
		setGoalButton = new FlatButton(rightX + buttonWidth + gap, assignY, rightWidth - buttonWidth - gap, assignHeight, Component.literal("Set as Goal"), () -> {
			if (selected != null) {
				ClientPlayNetworking.send(new SelectRolePayload(selected, DimensionRole.GOAL));
			}
		}).colors(0xFF4D3A1D, 0xFF665026, 0xFF8A703D).disabledColors(0xFF202733, 0xFF6F7A8C);
		addRenderableWidget(setStartButton);
		addRenderableWidget(setGoalButton);

		startButton = new FlatButton(rightX + rightWidth - startWidth, footerY, startWidth, footerHeight, Component.literal("Start"), this::onStartClicked)
				.colors(0xFF1F6B4F, 0xFF2A8A66, 0xFF46B98A)
				.disabledColors(0xFF202733, 0xFF6F7A8C);
		addRenderableWidget(startButton);

		String seedLabel;
		if (checkboxWidth < 70) {
			seedLabel = "Seed";
		} else if (compact) {
			seedLabel = "New seed";
		} else {
			seedLabel = "New seed — regenerate world";
		}
		toggleBox = new ToggleBox(checkboxX, checkboxY, checkboxWidth, 16, Component.literal(seedLabel), regenerateWorld, value -> regenerateWorld = value);
		addRenderableWidget(toggleBox);

		updateWidgetStates();
	}

	public void updateState(SelectorState newState) {
		if (newState.runId() != this.displayedRunId) {
			this.minecraft.setScreen(null);
			return;
		}
		this.state = newState;
		this.launchAnimating = false;
		this.launchFinishScheduled = false;
		this.stopHolding = false;
		this.stopRequested = false;
		if (startButton != null) {
			startButton.progress(0.0f);
		}
		if (selected != null && newState.dimensions().stream().noneMatch(id -> id.equals(selected))) {
			selected = null;
		}
		refreshFiltered();
		updateWidgetStates();
	}

	private void refreshFiltered() {
		filteredDimensions.clear();
		String query = searchQuery.trim().toLowerCase(Locale.ROOT);
		List<ResourceLocation> sorted = new ArrayList<>(state.dimensions());
		sorted.sort(Comparator.comparingInt(DimensionUtil::dimensionPriority)
				.thenComparing((ResourceLocation id) -> DimensionUtil.displayNameString(id), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(ResourceLocation::toString));
		for (ResourceLocation id : sorted) {
			if (query.isEmpty()
					|| DimensionUtil.displayNameString(id).toLowerCase(Locale.ROOT).contains(query)
					|| id.toString().toLowerCase(Locale.ROOT).contains(query)) {
				filteredDimensions.add(id);
			}
		}
		clampScroll();
	}

	private void clampScroll() {
		int max = Math.max(0, filteredDimensions.size() - visibleRowCount());
		if (scrollOffset > max) {
			scrollOffset = max;
		}
		if (scrollOffset < 0) {
			scrollOffset = 0;
		}
	}

	private void updateWidgetStates() {
		if (setStartButton == null || setGoalButton == null || startButton == null) {
			return;
		}
		boolean hasSelection = selected != null;
		boolean isStart = hasSelection && selected.equals(state.start());
		boolean isGoal = hasSelection && selected.equals(state.goal());
		boolean locked = state.active();
		setStartButton.active = !locked && hasSelection && !isStart && !isGoal;
		setStartButton.setMessage(Component.literal(isStart ? "✓ Start" : "Set as Start"));
		setGoalButton.active = !locked && hasSelection && !isStart && !isGoal;
		setGoalButton.setMessage(Component.literal(isGoal ? "✓ Goal" : "Set as Goal"));
		if (locked) {
			startButton.colors(0xFF6E1F24, 0xFF8A2A2F, 0xFFB34A4A);
			startButton.setMessage(Component.literal(stopRequested ? "Stopping..." : "Stop run"));
			startButton.active = !stopRequested;
		} else {
			startButton.colors(0xFF1F6B4F, 0xFF2A8A66, 0xFF46B98A);
			startButton.setMessage(Component.literal("Start"));
			startButton.active = isReadyToLaunch();
		}
	}

	private int visibleRowCount() {
		return rowHeight <= 0 ? 1 : Math.max(1, listHeight / rowHeight);
	}

	private boolean isReadyToLaunch() {
		return state.start() != null && state.goal() != null && !state.start().equals(state.goal());
	}

	private void onStartClicked() {
		if (state.active() || !isReadyToLaunch() || launchAnimating) {
			return;
		}
		launchAnimating = true;
		launchFinishScheduled = false;
		launchAnimationStart = Util.getMillis();
		if (startButton != null) {
			startButton.progress(0.0f);
		}
	}

	private void updateStopHold(double mouseX, double mouseY) {
		if (!stopHolding) {
			return;
		}
		if (!state.active()) {
			cancelStopHold();
			return;
		}
		if (stopRequested) {
			stopHolding = false;
			return;
		}
		if (!this.minecraft.isWindowActive() || !isOverBottomButton(mouseX, mouseY)) {
			cancelStopHold();
			return;
		}
		float progress = (Util.getMillis() - stopHoldStart) / (float) STOP_HOLD_MS;
		if (progress >= 1.0f) {
			if (startButton != null) {
				startButton.progress(1.0f);
			}
			stopHolding = false;
			stopRequested = true;
			updateWidgetStates();
			ClientPlayNetworking.send(StopRunPayload.INSTANCE);
		} else if (startButton != null) {
			startButton.progress(progress);
		}
	}

	private void cancelStopHold() {
		stopHolding = false;
		stopRequested = false;
		if (startButton != null) {
			startButton.progress(0.0f);
		}
		updateWidgetStates();
	}

	private boolean isOverBottomButton(double mouseX, double mouseY) {
		if (startButton == null) {
			return false;
		}
		return mouseX >= startButton.getX() && mouseX < startButton.getX() + startButton.getWidth()
				&& mouseY >= startButton.getY() && mouseY < startButton.getY() + startButton.getHeight();
	}

	private void updateLaunchAnimation(double mouseX, double mouseY) {
		if (!launchAnimating) {
			return;
		}
		if (!this.minecraft.isWindowActive() || !isOverBottomButton(mouseX, mouseY)) {
			cancelLaunchAnimation();
			return;
		}
		float progress = (Util.getMillis() - launchAnimationStart) / (float) LAUNCH_ANIMATION_MS;
		if (progress >= 1.0f) {
			launchAnimating = false;
			if (startButton != null) {
				startButton.progress(0.0f);
			}
			if (!launchFinishScheduled) {
				launchFinishScheduled = true;
				this.minecraft.execute(this::finishStart);
			}
		} else if (startButton != null) {
			startButton.progress(progress);
		}
	}

	private void cancelLaunchAnimation() {
		launchAnimating = false;
		launchFinishScheduled = false;
		if (startButton != null) {
			startButton.progress(0.0f);
		}
	}

	private void finishStart() {
		launchFinishScheduled = false;
		if (this.minecraft.screen != this || state == null) {
			return;
		}
		if (regenerateWorld) {
			this.minecraft.setScreen(new ConfirmWorldResetScreen(this, state));
		} else {
			ClientPlayNetworking.send(new LaunchPayload(false));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		updateStopHold(mouseX, mouseY);
		updateLaunchAnimation(mouseX, mouseY);
		super.render(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fillGradient(0, 0, this.width, this.height, 0xF00A0E18, 0xFC05070D);
		graphics.fillGradient(0, 0, this.width, this.height / 3, 0x222B5C9E, 0x00000000);

		if (panelWidth <= 0 || panelHeight <= 0) {
			return;
		}

		drawPanel(graphics, panelX, panelY, panelWidth, panelHeight);
		drawHeader(graphics);
		drawSearchAndList(graphics, mouseX, mouseY);
		drawRightPanel(graphics);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && isOverBottomButton(mouseX, mouseY)) {
			if (state.active()) {
				if (!stopHolding && !stopRequested) {
					stopHolding = true;
					stopHoldStart = Util.getMillis();
					if (startButton != null) {
						startButton.progress(0.0f);
					}
				}
				return true;
			}
			if (isReadyToLaunch()) {
				onStartClicked();
				return true;
			}
		}
		if (button == 0 && isOverSearch(mouseX, mouseY) && searchBox != null) {
			double clickX = Math.max(searchBox.getX() + 0.5, Math.min(mouseX, searchBox.getX() + searchBox.getWidth() - 0.5));
			return super.mouseClicked(clickX, searchBox.getY() + 1.0, button);
		}
		if (button == 0 && isOverList(mouseX, mouseY)) {
			int row = (int) ((mouseY - listY) / rowHeight);
			int index = scrollOffset + row;
			if (row >= 0 && row < visibleRowCount() && index >= 0 && index < filteredDimensions.size()) {
				selected = filteredDimensions.get(index);
				updateWidgetStates();
				return true;
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == 0) {
			if (stopHolding && !stopRequested) {
				cancelStopHold();
			}
			stopHolding = false;
			if (launchAnimating && !launchFinishScheduled) {
				cancelLaunchAnimation();
				return true;
			}
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (isOverList(mouseX, mouseY)) {
			if (scrollY != 0.0) {
				scrollOffset -= (int) Math.signum(scrollY) * 2;
				clampScroll();
			}
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public void removed() {
		launchAnimating = false;
		launchFinishScheduled = false;
		stopHolding = false;
		stopRequested = false;
		super.removed();
	}

	private boolean isOverList(double mouseX, double mouseY) {
		return mouseX >= listX && mouseX < listX + listWidth && mouseY >= listY && mouseY < listY + listHeight;
	}

	private boolean isOverSearch(double mouseX, double mouseY) {
		return mouseX >= listX && mouseX < listX + listWidth && mouseY >= searchY && mouseY < searchY + searchHeight;
	}

	private void drawPanel(GuiGraphics graphics, int x, int y, int width, int height) {
		graphics.fill(x + 4, y + 6, x + width + 4, y + height + 6, 0x70000000);
		graphics.fillGradient(x, y, x + width, y + height, 0xF21B2231, 0xF510131E);
		graphics.fill(x, y, x + width, y + 1, 0xFF3B4C6B);
		graphics.fill(x, y + height - 1, x + width, y + height, 0xFF141B29);
		graphics.fill(x, y, x + 1, y + height, 0xFF2A3852);
		graphics.fill(x + width - 1, y, x + width, y + height, 0xFF2A3852);
		graphics.fillGradient(x + 1, y + 1, x + width - 1, y + headerHeight, 0x14FFFFFF, 0x00FFFFFF);
		graphics.fill(x + padding, y + headerHeight - 2, x + width - padding, y + headerHeight - 1, 0xFF26324A);
	}

	private void drawHeader(GuiGraphics graphics) {
		graphics.drawString(this.font, "Dimension Selector", panelX + padding, panelY + (compact ? 8 : 9), 0xFFFFFFFF, true);
		if (!compact) {
			graphics.drawString(this.font, "Shape the next adventure", panelX + padding, panelY + 21, 0xFF7D8DA8, false);
		}

		String status = state.active() ? "RUN ACTIVE" : "IDLE";
		int statusColor = state.active() ? 0xFF9CF0BA : 0xFF8796AD;
		if (state.active() && !state.winners().isEmpty()) {
			status = "RUN ACTIVE · " + state.winners().size() + " W";
		}
		int titleWidth = this.font.width("Dimension Selector");
		int statusWidth = this.font.width(status);
		if (titleWidth + 18 + statusWidth > panelWidth - padding * 2) {
			status = state.active() ? "RUN" : "IDLE";
			statusWidth = this.font.width(status);
		}
		int statusX = panelX + panelWidth - padding - statusWidth;
		graphics.drawString(this.font, status, statusX, panelY + (compact ? 8 : 9), statusColor, true);

		if (!compact) {
			int cursorX = statusX - 8;
			String winnersText = "WINNERS " + state.winners().size();
			int winnersWidth = this.font.width(winnersText) + 12;
			if (cursorX - winnersWidth > panelX + padding + titleWidth + 12) {
				cursorX -= winnersWidth;
				drawPill(graphics, cursorX, panelY + 11, winnersText, 0x333D2F10, 0xFF9A7B36, 0xFFFFD88A);
			}
		}
	}

	private void drawSearchAndList(GuiGraphics graphics, int mouseX, int mouseY) {
		boolean searchFocused = searchBox != null && searchBox.isFocused();
		graphics.fill(listX, searchY, listX + listWidth, searchY + searchHeight, 0xFF0A0F18);
		drawOutline(graphics, listX, searchY, listWidth, searchHeight, searchFocused ? 0xFF4B8DD6 : 0xFF28344A);

		graphics.fill(listX, listY, listX + listWidth, listY + listHeight, 0xFF0B1019);

		int visibleRows = visibleRowCount();
		graphics.enableScissor(listX + 1, listY + 1, listX + listWidth - 1, listY + listHeight - 1);
		if (filteredDimensions.isEmpty()) {
			graphics.drawCenteredString(this.font, "No dimensions match your search.", listX + listWidth / 2, listY + Math.max(16, listHeight / 2 - 4), 0xFF7E8DA6);
		} else {
			int swatchWidth = compact ? 16 : 22;
			int swatchHeight = compact ? 12 : 18;
			for (int row = 0; row < visibleRows; row++) {
				int index = scrollOffset + row;
				if (index >= filteredDimensions.size()) {
					break;
				}
				ResourceLocation id = filteredDimensions.get(index);
				int rowY = listY + row * rowHeight;
				boolean hovered = mouseX >= listX && mouseX < listX + listWidth && mouseY >= listY && mouseY < listY + listHeight
						&& mouseY >= rowY && mouseY < rowY + rowHeight;
				boolean isSelected = id.equals(selected);
				boolean isStart = id.equals(state.start());
				boolean isGoal = id.equals(state.goal());

				if (isSelected) {
					graphics.fillGradient(listX + 1, rowY, listX + listWidth - 1, rowY + rowHeight, 0xFF1D3D60, 0xFF142C47);
				} else if (hovered) {
					graphics.fill(listX + 1, rowY, listX + listWidth - 1, rowY + rowHeight, 0xFF172235);
				} else {
					graphics.fill(listX + 1, rowY, listX + listWidth - 1, rowY + rowHeight, (row % 2 == 0) ? 0xFF101724 : 0xFF0E141F);
				}

				if (isSelected) {
					graphics.fill(listX + 1, rowY, listX + 4, rowY + rowHeight, DimensionPreviewRenderer.accent(id));
				}
				graphics.fill(listX + 1, rowY + rowHeight - 1, listX + listWidth - 1, rowY + rowHeight, 0x33FFFFFF);

				int swatchX = listX + 9;
				int swatchY = rowY + (rowHeight - swatchHeight) / 2;
				DimensionPreviewRenderer.draw(graphics, swatchX, swatchY, swatchWidth, swatchHeight, id, false);
				drawOutline(graphics, swatchX - 1, swatchY - 1, swatchWidth + 2, swatchHeight + 2, 0xFF2A3448);

				boolean showBadge = isStart || isGoal;
				boolean shortBadge = listWidth < 140;
				String badgeLabel = isStart ? (shortBadge ? "S" : "START") : (isGoal ? (shortBadge ? "G" : "GOAL") : "");
				int badgeWidth = showBadge ? this.font.width(badgeLabel) + 10 : 0;
				int textX = swatchX + swatchWidth + 8;
				int textWidth = Math.max(12, listX + listWidth - 8 - (showBadge ? badgeWidth + 6 : 0) - textX);
				String name = this.font.plainSubstrByWidth(DimensionUtil.displayNameString(id), textWidth);
				String idText = this.font.plainSubstrByWidth(id.toString(), textWidth);
				int nameY = rowY + (compact ? 2 : 4);
				int idY = rowY + (compact ? 11 : 15);
				graphics.drawString(this.font, name, textX, nameY, isSelected ? 0xFFFFFFFF : 0xFFDCE6F5, false);
				graphics.drawString(this.font, idText, textX, idY, 0xFF7E8DA6, false);

				if (showBadge) {
					int badgeX = listX + listWidth - 8 - badgeWidth;
					int badgeY = rowY + (rowHeight - 13) / 2;
					drawBadge(graphics, badgeX, badgeY, badgeLabel,
							isStart ? START_BG : GOAL_BG,
							isStart ? START_BORDER : GOAL_BORDER,
							isStart ? START_TEXT : GOAL_TEXT);
				}
			}
		}
		graphics.disableScissor();

		drawOutline(graphics, listX, listY, listWidth, listHeight, 0xFF28344A);

		int total = filteredDimensions.size();
		if (total > visibleRows) {
			int trackX = listX + listWidth - 5;
			int trackY = listY + 3;
			int trackHeight = listHeight - 6;
			graphics.fill(trackX, trackY, trackX + 3, trackY + trackHeight, 0xFF080C13);
			int thumbHeight = Math.max(12, trackHeight * visibleRows / total);
			int maxScroll = Math.max(1, total - visibleRows);
			int thumbY = trackY + (trackHeight - thumbHeight) * scrollOffset / maxScroll;
			graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFF42587A);
		}
	}

	private void drawRightPanel(GuiGraphics graphics) {
		if (selected != null) {
			if (previewHeight > 0) {
				DimensionPreviewRenderer.draw(graphics, rightX, previewY, rightWidth, previewHeight, selected, true);
				drawOutline(graphics, rightX, previewY, rightWidth, previewHeight, 0xFF3A4B68);
				if (previewHeight >= (compact ? 34 : 44)) {
					int overlayTop = previewY + previewHeight - (compact ? 20 : 28);
					graphics.fillGradient(rightX, overlayTop, rightX + rightWidth, previewY + previewHeight, 0x00000000, 0xD805070C);

					boolean isStart = selected.equals(state.start());
					boolean isGoal = selected.equals(state.goal());
					int nameY = previewY + previewHeight - (compact ? 13 : 22);
					String name = this.font.plainSubstrByWidth(DimensionUtil.displayNameString(selected), Math.max(12, rightWidth - 16));
					graphics.drawString(this.font, name, rightX + 8, nameY, 0xFFFFFFFF, true);
					if (isStart || isGoal) {
						String label = isStart ? (rightWidth < 120 ? "S" : "START") : (rightWidth < 120 ? "G" : "GOAL");
						int badgeWidth = this.font.width(label) + 10;
						drawBadge(graphics, rightX + rightWidth - 8 - badgeWidth, previewY + 7, label,
								isStart ? START_BG : GOAL_BG,
								isStart ? START_BORDER : GOAL_BORDER,
								isStart ? START_TEXT : GOAL_TEXT);
					}
					if (!compact && previewHeight >= 56) {
						String idText = this.font.plainSubstrByWidth(selected.toString(), Math.max(12, rightWidth - 16));
						graphics.drawString(this.font, idText, rightX + 8, nameY + 11, 0xFFD5DFEE, false);
					}
				} else {
					graphics.fillGradient(rightX + 1, previewY + previewHeight / 2, rightX + rightWidth - 1, previewY + previewHeight - 1, 0x00000000, 0xAA05070C);
					String name = this.font.plainSubstrByWidth(DimensionUtil.displayNameString(selected), Math.max(12, rightWidth - 12));
					graphics.drawString(this.font, name, rightX + 6, previewY + Math.max(2, (previewHeight - this.font.lineHeight) / 2), 0xFFFFFFFF, false);
				}
			}
		} else if (previewHeight > 0) {
			graphics.fill(rightX, previewY, rightX + rightWidth, previewY + previewHeight, 0xFF0B1019);
			drawOutline(graphics, rightX, previewY, rightWidth, previewHeight, 0xFF2A3448);
			if (previewHeight >= 26) {
				graphics.drawCenteredString(this.font, "Select a dimension", rightX + rightWidth / 2, previewY + Math.max(6, previewHeight / 2 - 9), 0xFF8C9BB3);
				if (previewHeight >= 40) {
					graphics.drawCenteredString(this.font, "from the list to preview it", rightX + rightWidth / 2, previewY + Math.max(18, previewHeight / 2 + 2), 0xFF5F6D84);
				}
			} else {
				graphics.drawCenteredString(this.font, "Select a dimension", rightX + rightWidth / 2, previewY + Math.max(1, (previewHeight - this.font.lineHeight) / 2), 0xFF8C9BB3);
			}
		}

		if (summaryHeight > 0) {
			graphics.fill(rightX, summaryY, rightX + rightWidth, summaryY + summaryHeight, 0xFF0B1019);
			drawOutline(graphics, rightX, summaryY, rightWidth, summaryHeight, 0xFF223047);
			int rowsStartY = summaryY + Math.max(1, (summaryHeight - 28) / 2);
			drawSummaryRow(graphics, rowsStartY, "START", state.start(), START_BG, START_BORDER, START_TEXT);
			drawSummaryRow(graphics, rowsStartY + 15, "GOAL", state.goal(), GOAL_BG, GOAL_BORDER, GOAL_TEXT);
		}

		if (warningBottom > warningTop) {
			int availableLines = Math.max(1, (warningBottom - warningTop) / this.font.lineHeight);
			boolean shortText = compact || availableLines < 5;
			String warning;
			int warningColor;
			if (state.active()) {
				warning = shortText
						? "Run active — hold Stop run for 3s to unlock Start/Goal and relaunch."
						: "Adventure active. Hold Stop run for 3 seconds to stop the run and unlock Start/Goal editing and relaunching.";
				warningColor = 0xFFFFD88A;
			} else if (regenerateWorld) {
				warning = shortText
						? "DANGER: permanently deletes the entire world and generates a new seed. Restart the server afterwards."
						: "DANGER: a new random seed permanently deletes and regenerates the ENTIRE world — all builds, items and progress will be lost. The server will stop; start it again to continue.";
				warningColor = 0xFFFFA3A3;
			} else {
				warning = shortText
						? "Resets players and teleports everyone to Start. Reach Goal to win."
						: "Launching clears inventories, armor, effects and XP, teleports everyone to Start, and forces respawns to Start. Each player reaching Goal wins. You can relaunch anytime.";
				warningColor = 0xFFA9B7CB;
			}
			graphics.enableScissor(rightX, warningTop, rightX + rightWidth, warningBottom);
			graphics.drawWordWrap(this.font, Component.literal(warning), rightX, warningTop, rightWidth, warningColor);
			graphics.disableScissor();
		}
	}

	private void drawSummaryRow(GuiGraphics graphics, int y, String label, ResourceLocation id, int bg, int border, int textColor) {
		String shownLabel = rightWidth < 96 ? (label.startsWith("S") ? "S" : "G") : label;
		int badgeWidth = drawBadge(graphics, rightX + 8, y, shownLabel, bg, border, textColor);
		int textX = rightX + 8 + badgeWidth + 6;
		int available = rightX + rightWidth - 8 - textX;
		if (available >= 12) {
			String value = id == null ? "Not set" : this.font.plainSubstrByWidth(DimensionUtil.displayNameString(id), available);
			graphics.drawString(this.font, value, textX, y + 2, id == null ? 0xFF6F7A8C : 0xFFE6EDF7, false);
		}
	}

	private int drawPill(GuiGraphics graphics, int x, int y, String text, int background, int border, int textColor) {
		int width = this.font.width(text) + 12;
		graphics.fill(x, y, x + width, y + 14, background);
		drawOutline(graphics, x, y, width, 14, border);
		graphics.drawString(this.font, text, x + 6, y + 3, textColor, false);
		return width;
	}

	private int drawBadge(GuiGraphics graphics, int x, int y, String label, int background, int border, int textColor) {
		int width = this.font.width(label) + 10;
		graphics.fill(x, y, x + width, y + 13, background);
		drawOutline(graphics, x, y, width, 13, border);
		graphics.drawString(this.font, label, x + 5, y + 2, textColor, false);
		return width;
	}

	private static void drawOutline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
		graphics.fill(x, y, x + width, y + 1, color);
		graphics.fill(x, y + height - 1, x + width, y + height, color);
		graphics.fill(x, y, x + 1, y + height, color);
		graphics.fill(x + width - 1, y, x + width, y + height, color);
	}
}
