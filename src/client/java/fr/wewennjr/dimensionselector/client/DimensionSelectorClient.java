package fr.wewennjr.dimensionselector.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.wewennjr.dimensionselector.client.gui.ConfirmWorldResetScreen;
import fr.wewennjr.dimensionselector.client.gui.DimensionSelectorScreen;
import fr.wewennjr.dimensionselector.network.OpenSelectorPayload;
import fr.wewennjr.dimensionselector.network.RequestOpenPayload;
import fr.wewennjr.dimensionselector.network.SelectorStatePayload;
import fr.wewennjr.dimensionselector.network.ServerNoticePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class DimensionSelectorClient implements ClientModInitializer {
	private static final KeyMapping OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.dimension-selector.open",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_K,
			"key.categories.dimension-selector"
	));

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_KEY.consumeClick()) {
				if (client.player != null && client.getConnection() != null) {
					ClientPlayNetworking.send(RequestOpenPayload.INSTANCE);
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(OpenSelectorPayload.TYPE, (payload, context) -> {
			Minecraft client = context.client();
			client.execute(() -> {
				if (client.player == null) {
					return;
				}
				client.setScreen(new DimensionSelectorScreen(payload.state()));
			});
		});

		ClientPlayNetworking.registerGlobalReceiver(SelectorStatePayload.TYPE, (payload, context) -> {
			Minecraft client = context.client();
			client.execute(() -> {
				if (client.screen instanceof DimensionSelectorScreen screen) {
					screen.updateState(payload.state());
				}
			});
		});

		ClientPlayNetworking.registerGlobalReceiver(ServerNoticePayload.TYPE, (payload, context) -> {
			Minecraft client = context.client();
			client.execute(() -> {
				if ("error.reset_failed".equals(payload.messageKey()) && client.screen instanceof ConfirmWorldResetScreen confirm) {
					confirm.onResetFailed();
				}
				if (client.player != null) {
					client.player.displayClientMessage(
							Component.translatable("message.dimension-selector." + payload.messageKey()).withStyle(ChatFormatting.YELLOW),
							false
					);
				}
			});
		});
	}
}
