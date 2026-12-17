package fr.wewennjr.dimensionselector.adventure;

import fr.wewennjr.dimensionselector.DimensionSelector;
import fr.wewennjr.dimensionselector.network.DimensionRole;
import fr.wewennjr.dimensionselector.network.ModNetworking;
import fr.wewennjr.dimensionselector.util.DimensionUtil;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AdventureManager {
	private static ResourceKey<Level> selectedStart;
	private static ResourceKey<Level> selectedGoal;
	private static boolean active;
	private static int runId;
	private static final LinkedHashMap<UUID, String> winners = new LinkedHashMap<>();
	private static final Map<UUID, Long> pendingTeleports = new LinkedHashMap<>();
	private static final Map<UUID, Boolean> pendingNotify = new LinkedHashMap<>();
	private static BlockPos runSpawnPos;
	private static float runSpawnAngle;
	private static ResourceKey<Level> runSpawnLevel;
	private static int tickCounter;

	private AdventureManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(AdventureManager::onServerTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onPlayerJoin(handler.player));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> onPlayerRespawn(newPlayer));
	}

	public static ResourceKey<Level> key(ResourceLocation id) {
		return ResourceKey.create(Registries.DIMENSION, id);
	}

	public static void clearState() {
		selectedStart = null;
		selectedGoal = null;
		active = false;
		runId = 0;
		winners.clear();
		pendingTeleports.clear();
		pendingNotify.clear();
		runSpawnPos = null;
		runSpawnAngle = 0.0f;
		runSpawnLevel = null;
		tickCounter = 0;
	}

	public static ResourceLocation selectedStartId() {
		return selectedStart != null ? selectedStart.location() : null;
	}

	public static ResourceLocation selectedGoalId() {
		return selectedGoal != null ? selectedGoal.location() : null;
	}

	public static boolean isActive() {
		return active;
	}

	public static int runId() {
		return runId;
	}

	public static List<String> winnerNames() {
		return List.copyOf(winners.values());
	}

	public static void selectRole(ServerPlayer actor, ResourceLocation dimensionId, DimensionRole role) {
		if (!ModNetworking.isOperator(actor)) {
			ModNetworking.sendNotice(actor, "error.not_operator");
			return;
		}
		if (active) {
			ModNetworking.sendNotice(actor, "error.run_active");
			return;
		}
		MinecraftServer server = actor.server;
		ResourceKey<Level> key = key(dimensionId);
		if (server.getLevel(key) == null) {
			ModNetworking.sendNotice(actor, "error.unknown_dimension");
			return;
		}

		ResourceKey<Level> other = role == DimensionRole.START ? selectedGoal : selectedStart;
		if (key.equals(other)) {
			ModNetworking.sendNotice(actor, "error.same_dimension");
			return;
		}

		if (role == DimensionRole.START) {
			selectedStart = key;
		} else {
			selectedGoal = key;
		}

		if (active && role == DimensionRole.START) {
			ServerLevel startLevel = server.getLevel(key);
			if (startLevel != null) {
				BlockPos spawn = computeSpawn(startLevel).immutable();
				runSpawnPos = spawn;
				runSpawnAngle = 0.0f;
				runSpawnLevel = key;
				applyWorldSpawn(server, key, spawn);
				for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
					applyRespawnPoint(player, key, spawn);
				}
			}
		}

		ModNetworking.broadcastState(server);
	}

	public static boolean launch(MinecraftServer server) {
		ResourceKey<Level> start = selectedStart;
		ResourceKey<Level> goal = selectedGoal;
		if (start == null || goal == null || start.equals(goal)) {
			return false;
		}

		ServerLevel startLevel = server.getLevel(start);
		ServerLevel goalLevel = server.getLevel(goal);
		if (startLevel == null || goalLevel == null) {
			return false;
		}

		BlockPos spawn = computeSpawn(startLevel).immutable();
		active = true;
		runId++;
		runSpawnPos = spawn;
		runSpawnAngle = 0.0f;
		runSpawnLevel = start;
		winners.clear();
		pendingTeleports.clear();
		pendingNotify.clear();

		applyWorldSpawn(server, start, spawn);
		for (ServerPlayer player : new ArrayList<>(server.getPlayerList().getPlayers())) {
			resetPlayer(player);
			teleport(player, startLevel, spawn);
			applyRespawnPoint(player, start, spawn);
			sendTitle(player, "Adventure Started", "Reach " + DimensionUtil.displayNameString(goal) + "!", ChatFormatting.GOLD, ChatFormatting.YELLOW);
			player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.0f, 1.0f);
		}

		Component broadcast = Component.literal("[Dimension Selector] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal("Adventure launched! Start: ").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(DimensionUtil.displayNameString(start)).withStyle(ChatFormatting.GREEN))
				.append(Component.literal(" → Goal: ").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(DimensionUtil.displayNameString(goal)).withStyle(ChatFormatting.GREEN));
		server.getPlayerList().broadcastSystemMessage(broadcast, false);
		ModNetworking.broadcastState(server);
		return true;
	}

	public static void stopRun(ServerPlayer actor) {
		if (!ModNetworking.isOperator(actor)) {
			ModNetworking.sendNotice(actor, "error.not_operator");
			return;
		}
		MinecraftServer server = actor.server;
		if (!active) {
			ModNetworking.broadcastState(server);
			return;
		}

		active = false;
		winners.clear();
		pendingTeleports.clear();
		pendingNotify.clear();
		runSpawnPos = null;
		runSpawnAngle = 0.0f;
		runSpawnLevel = null;
		tickCounter = 0;

		Component broadcast = Component.literal("[Dimension Selector] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal("Adventure stopped. You can now edit Start/Goal and launch a new run.").withStyle(ChatFormatting.YELLOW));
		server.getPlayerList().broadcastSystemMessage(broadcast, false);
		ModNetworking.broadcastState(server);
	}

	public static void resume(MinecraftServer server, long seed, ResourceLocation startId, ResourceLocation goalId) {
		ResourceKey<Level> start = key(startId);
		ResourceKey<Level> goal = key(goalId);
		ServerLevel startLevel = server.getLevel(start);
		ServerLevel goalLevel = server.getLevel(goal);
		if (startLevel == null || goalLevel == null || start.equals(goal)) {
			DimensionSelector.LOGGER.error("Cannot resume adventure after world reset: invalid dimensions {} -> {}", startId, goalId);
			return;
		}

		selectedStart = start;
		selectedGoal = goal;
		active = true;
		runId++;
		winners.clear();
		pendingTeleports.clear();
		pendingNotify.clear();

		BlockPos spawn = computeSpawn(startLevel).immutable();
		runSpawnPos = spawn;
		runSpawnAngle = 0.0f;
		runSpawnLevel = start;
		applyWorldSpawn(server, start, spawn);

		DimensionSelector.LOGGER.info("Adventure resumed in regenerated world (seed {}): {} -> {}", seed, startId, goalId);
		ModNetworking.broadcastState(server);
	}

	private static void onServerTick(MinecraftServer server) {
		processPendingTeleports(server);
		if (!active) {
			return;
		}
		if ((tickCounter++ % 5) != 0) {
			return;
		}

		ResourceKey<Level> goal = selectedGoal;
		if (goal == null) {
			return;
		}

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.level().dimension().equals(goal) && !winners.containsKey(player.getUUID())) {
				win(server, player);
			}
		}
	}

	private static void win(MinecraftServer server, ServerPlayer player) {
		String name = player.getGameProfile().getName();
		winners.put(player.getUUID(), name);

		Component broadcast = Component.literal("[Dimension Selector] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(name).withStyle(ChatFormatting.AQUA))
				.append(Component.literal(" reached the Goal dimension ").withStyle(ChatFormatting.GOLD))
				.append(Component.literal(DimensionUtil.displayNameString(selectedGoal)).withStyle(ChatFormatting.GREEN))
				.append(Component.literal("! Winners: " + winners.size()).withStyle(ChatFormatting.GOLD));
		server.getPlayerList().broadcastSystemMessage(broadcast, false);

		sendTitle(player, "Goal Reached!", "You reached " + DimensionUtil.displayNameString(selectedGoal) + "!", ChatFormatting.GREEN, ChatFormatting.YELLOW);
		player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.0f, 1.0f);
		ModNetworking.broadcastState(server);
	}

	private static void onPlayerJoin(ServerPlayer player) {
		if (!active) {
			return;
		}
		scheduleStartTeleport(player, 2L, true);
	}

	private static void onPlayerRespawn(ServerPlayer newPlayer) {
		if (!active) {
			return;
		}
		scheduleStartTeleport(newPlayer, 1L, false);
	}

	private static void scheduleStartTeleport(ServerPlayer player, long delayTicks, boolean notify) {
		MinecraftServer server = player.server;
		if (server == null) {
			return;
		}
		pendingTeleports.put(player.getUUID(), server.getTickCount() + delayTicks);
		if (notify) {
			pendingNotify.put(player.getUUID(), Boolean.TRUE);
		} else {
			pendingNotify.remove(player.getUUID());
		}
	}

	private static void processPendingTeleports(MinecraftServer server) {
		if (pendingTeleports.isEmpty()) {
			return;
		}
		long now = server.getTickCount();
		Iterator<Map.Entry<UUID, Long>> iterator = pendingTeleports.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Long> entry = iterator.next();
			if (now < entry.getValue()) {
				continue;
			}
			iterator.remove();
			boolean notify = pendingNotify.remove(entry.getKey()) != null;
			if (!active) {
				continue;
			}
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null) {
				continue;
			}
			try {
				teleportPlayerToStart(player, notify);
			} catch (RuntimeException exception) {
				DimensionSelector.LOGGER.error("Could not teleport {} to the active adventure's Start dimension", player.getGameProfile().getName(), exception);
			}
		}
	}

	private static void teleportPlayerToStart(ServerPlayer player, boolean notify) {
		MinecraftServer server = player.server;
		ResourceKey<Level> start = selectedStart;
		if (server == null || start == null) {
			return;
		}
		ServerLevel startLevel = server.getLevel(start);
		if (startLevel == null) {
			return;
		}

		BlockPos spawn = resolveRunSpawn(start, startLevel);
		resetPlayer(player);
		teleport(player, startLevel, spawn);
		applyRespawnPoint(player, start, spawn);
		if (notify) {
			player.displayClientMessage(
					Component.literal("Adventure in progress — you were moved to " + DimensionUtil.displayNameString(start) + ".")
							.withStyle(ChatFormatting.YELLOW),
					false
			);
		}
	}

	private static BlockPos resolveRunSpawn(ResourceKey<Level> start, ServerLevel startLevel) {
		if (active && runSpawnPos != null && start.equals(runSpawnLevel)) {
			return runSpawnPos;
		}
		BlockPos spawn = computeSpawn(startLevel).immutable();
		runSpawnPos = spawn;
		runSpawnAngle = 0.0f;
		runSpawnLevel = start;
		return spawn;
	}

	public static void resetPlayer(ServerPlayer player) {
		player.stopRiding();
		player.removeAllEffects();
		player.getInventory().clearContent();
		player.setHealth(player.getMaxHealth());
		player.setAbsorptionAmount(0.0f);
		player.setRemainingFireTicks(0);
		player.setAirSupply(player.getMaxAirSupply());

		FoodData food = player.getFoodData();
		food.setFoodLevel(20);
		food.setSaturation(5.0f);
		food.setExhaustion(0.0f);

		player.experienceLevel = 0;
		player.experienceProgress = 0.0f;
		player.totalExperience = 0;
		player.setExperienceLevels(0);
		player.setExperiencePoints(0);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
	}

	private static void teleport(ServerPlayer player, ServerLevel level, BlockPos pos) {
		level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
		double x = pos.getX() + 0.5;
		double y = pos.getY();
		double z = pos.getZ() + 0.5;
		player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
	}

	private static void applyRespawnPoint(ServerPlayer player, ResourceKey<Level> dimension, BlockPos pos) {
		player.setRespawnPosition(dimension, pos, runSpawnAngle, true, false);
	}

	private static void applyWorldSpawn(MinecraftServer server, ResourceKey<Level> start, BlockPos spawn) {
		if (Level.OVERWORLD.equals(start)) {
			ServerLevel overworld = server.overworld();
			if (overworld != null) {
				overworld.setDefaultSpawnPos(spawn, 0.0f);
			}
		}
	}

	private static void sendTitle(ServerPlayer player, String title, String subtitle, ChatFormatting titleColor, ChatFormatting subtitleColor) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
		player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withStyle(titleColor)));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle).withStyle(subtitleColor)));
	}

	private static BlockPos computeSpawn(ServerLevel level) {
		if (level.dimension() == Level.END) {
			BlockPos endSpawn = ServerLevel.END_SPAWN_POINT;
			level.getChunk(endSpawn.getX() >> 4, endSpawn.getZ() >> 4);
			EndPlatformFeature.createEndPlatform(level, endSpawn.below(), true);
			return endSpawn;
		}

		BlockPos origin = Level.OVERWORLD.equals(level.dimension()) ? level.getSharedSpawnPos() : BlockPos.ZERO;
		int x = origin.getX();
		int z = origin.getZ();

		if (level.dimension() == Level.NETHER) {
			BlockPos found = searchColumn(level, x, z, 120, 88);
			for (int attempt = 0; attempt < 20 && found == null; attempt++) {
				int dx = ThreadLocalRandom.current().nextInt(-16, 17);
				int dz = ThreadLocalRandom.current().nextInt(-16, 17);
				found = searchColumn(level, x + dx, z + dz, 120, 88);
			}
			if (found != null) {
				return found;
			}
			return buildPlatform(level, x, 72, z);
		}

		BlockPos found = findSurface(level, x, z);
		for (int attempt = 0; attempt < 20 && found == null; attempt++) {
			int dx = ThreadLocalRandom.current().nextInt(-16, 17);
			int dz = ThreadLocalRandom.current().nextInt(-16, 17);
			found = findSurface(level, x + dx, z + dz);
		}
		if (found != null) {
			return found;
		}

		int minY = level.getMinBuildHeight() + 2;
		int maxY = level.getMaxBuildHeight() - 3;
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return buildPlatform(level, x, Mth.clamp(top, minY, maxY), z);
	}

	private static BlockPos findSurface(ServerLevel level, int x, int z) {
		level.getChunk(x >> 4, z >> 4);
		int minY = level.getMinBuildHeight() + 1;
		int maxY = level.getMaxBuildHeight() - 2;
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		int startY = Mth.clamp(top, minY, maxY);
		int lowestY = Math.max(minY, startY - 24);
		for (int y = startY; y >= lowestY; y--) {
			BlockPos feet = new BlockPos(x, y, z);
			if (isSafeStanding(level, feet)) {
				return feet;
			}
		}
		return null;
	}

	private static BlockPos searchColumn(ServerLevel level, int x, int z, int startY, int range) {
		level.getChunk(x >> 4, z >> 4);
		int minY = Math.max(level.getMinBuildHeight() + 1, startY - range);
		int maxY = Math.min(startY, level.getMaxBuildHeight() - 2);
		for (int y = maxY; y >= minY; y--) {
			BlockPos feet = new BlockPos(x, y, z);
			if (isSafeStanding(level, feet)) {
				return feet;
			}
		}
		return null;
	}

	private static boolean isSafeStanding(ServerLevel level, BlockPos feet) {
		BlockState footState = level.getBlockState(feet);
		BlockState headState = level.getBlockState(feet.above());
		BlockState groundState = level.getBlockState(feet.below());
		if (!footState.isAir() || !headState.isAir()) {
			return false;
		}
		if (!groundState.blocksMotion() || !groundState.getFluidState().isEmpty()) {
			return false;
		}
		return groundState.getBlock() != Blocks.MAGMA_BLOCK && groundState.getBlock() != Blocks.CACTUS;
	}

	private static BlockPos buildPlatform(ServerLevel level, int x, int y, int z) {
		int minY = level.getMinBuildHeight() + 2;
		int maxY = level.getMaxBuildHeight() - 3;
		int safeY = Mth.clamp(y, minY, maxY);
		BlockPos feet = new BlockPos(x, safeY, z);

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.getChunk((x + dx) >> 4, (z + dz) >> 4);
				BlockPos base = feet.offset(dx, -1, dz);
				level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
				BlockPos foot = feet.offset(dx, 0, dz);
				if (!level.getBlockState(foot).isAir()) {
					level.setBlockAndUpdate(foot, Blocks.AIR.defaultBlockState());
				}
				BlockPos head = feet.offset(dx, 1, dz);
				if (!level.getBlockState(head).isAir()) {
					level.setBlockAndUpdate(head, Blocks.AIR.defaultBlockState());
				}
			}
		}
		return feet;
	}
}
