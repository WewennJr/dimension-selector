package fr.wewennjr.dimensionselector.network;

import fr.wewennjr.dimensionselector.adventure.AdventureManager;
import fr.wewennjr.dimensionselector.adventure.WorldResetManager;
import fr.wewennjr.dimensionselector.util.DimensionUtil;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void registerPayloads() {
		PayloadTypeRegistry.playC2S().register(RequestOpenPayload.TYPE, RequestOpenPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SelectRolePayload.TYPE, SelectRolePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LaunchPayload.TYPE, LaunchPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(StopRunPayload.TYPE, StopRunPayload.CODEC);

		PayloadTypeRegistry.playS2C().register(OpenSelectorPayload.TYPE, OpenSelectorPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SelectorStatePayload.TYPE, SelectorStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ServerNoticePayload.TYPE, ServerNoticePayload.CODEC);
	}

	public static void registerServerReceivers() {
		ServerPlayNetworking.registerGlobalReceiver(RequestOpenPayload.TYPE, (payload, context) -> handleOpen(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(SelectRolePayload.TYPE, (payload, context) ->
				AdventureManager.selectRole(context.player(), payload.dimension(), payload.role()));
		ServerPlayNetworking.registerGlobalReceiver(LaunchPayload.TYPE, (payload, context) ->
				handleLaunch(context.player(), payload.regenerateWorld()));
		ServerPlayNetworking.registerGlobalReceiver(StopRunPayload.TYPE, (payload, context) ->
				AdventureManager.stopRun(context.player()));
	}

	public static boolean isOperator(ServerPlayer player) {
		return player.hasPermissions(2);
	}

	public static void sendNotice(ServerPlayer player, String messageKey) {
		if (player != null && ServerPlayNetworking.canSend(player, ServerNoticePayload.TYPE)) {
			ServerPlayNetworking.send(player, new ServerNoticePayload(messageKey));
		}
	}

	public static SelectorState buildState(MinecraftServer server) {
		List<ResourceLocation> dimensions = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			dimensions.add(level.dimension().location());
		}
		dimensions.sort(Comparator.comparingInt(DimensionUtil::dimensionPriority).thenComparing(ResourceLocation::toString));

		return new SelectorState(
				dimensions,
				AdventureManager.selectedStartId(),
				AdventureManager.selectedGoalId(),
				AdventureManager.isActive(),
				AdventureManager.runId(),
				AdventureManager.winnerNames()
		);
	}

	public static void broadcastState(MinecraftServer server) {
		SelectorState state = buildState(server);
		for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
			if (isOperator(player) && ServerPlayNetworking.canSend(player, SelectorStatePayload.TYPE)) {
				ServerPlayNetworking.send(player, new SelectorStatePayload(state));
			}
		}
	}

	private static void handleOpen(ServerPlayer player) {
		if (!isOperator(player)) {
			sendNotice(player, "error.not_operator");
			return;
		}
		if (ServerPlayNetworking.canSend(player, OpenSelectorPayload.TYPE)) {
			ServerPlayNetworking.send(player, new OpenSelectorPayload(buildState(player.server)));
		}
	}

	private static void handleLaunch(ServerPlayer player, boolean regenerateWorld) {
		if (!isOperator(player)) {
			sendNotice(player, "error.not_operator");
			return;
		}
		if (AdventureManager.isActive()) {
			sendNotice(player, "error.run_active");
			return;
		}

		MinecraftServer server = player.server;
		SelectorState state = buildState(server);
		if (state.start() == null || state.goal() == null) {
			sendNotice(player, "error.missing_dimensions");
			return;
		}
		if (state.start().equals(state.goal())) {
			sendNotice(player, "error.same_dimension");
			return;
		}
		if (server.getLevel(AdventureManager.key(state.start())) == null
				|| server.getLevel(AdventureManager.key(state.goal())) == null) {
			sendNotice(player, "error.unknown_dimension");
			return;
		}

		if (regenerateWorld) {
			long seed = ThreadLocalRandom.current().nextLong();
			if (!WorldResetManager.scheduleReset(server, seed, state.start(), state.goal())) {
				sendNotice(player, "error.reset_failed");
				return;
			}

			Component broadcast = Component.literal("[Dimension Selector] ").withStyle(ChatFormatting.GOLD)
					.append(Component.literal("World regeneration scheduled with new seed " + seed + ". ").withStyle(ChatFormatting.YELLOW))
					.append(Component.literal("The server is stopping — start it again to continue the adventure from ")
							.withStyle(ChatFormatting.GOLD))
					.append(Component.literal(DimensionUtil.displayNameString(state.start())).withStyle(ChatFormatting.GREEN))
					.append(Component.literal(" to ").withStyle(ChatFormatting.GOLD))
					.append(Component.literal(DimensionUtil.displayNameString(state.goal())).withStyle(ChatFormatting.GREEN))
					.append(Component.literal(".").withStyle(ChatFormatting.GOLD));
			server.getPlayerList().broadcastSystemMessage(broadcast, false);

			for (ServerPlayer online : new ArrayList<>(server.getPlayerList().getPlayers())) {
				if (ServerPlayNetworking.canSend(online, ServerNoticePayload.TYPE)) {
					ServerPlayNetworking.send(online, new ServerNoticePayload("notice.world_reset_scheduled"));
				}
			}

			server.execute(() -> server.halt(false));
			return;
		}

		if (!AdventureManager.launch(server)) {
			sendNotice(player, "error.unknown_dimension");
		}
	}
}
