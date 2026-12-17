package fr.wewennjr.dimensionselector.adventure;

import fr.wewennjr.dimensionselector.DimensionSelector;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

public final class WorldResetManager {
	private static final String FOLDER = "dimension-selector";
	private static final String RESET_FILE = "reset.properties";
	private static final String RESUME_FILE = "resume.properties";
	private static final String SERVER_PROPERTIES = "server.properties";

	private WorldResetManager() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(WorldResetManager::onServerStopped);
		ServerLifecycleEvents.SERVER_STARTED.register(WorldResetManager::onServerStarted);
	}

	public static boolean scheduleReset(MinecraftServer server, long seed, ResourceLocation start, ResourceLocation goal) {
		try {
			Path markerDir = markerDir(server);
			Files.createDirectories(markerDir);
			Properties properties = new Properties();
			properties.setProperty("seed", Long.toString(seed));
			properties.setProperty("start", start.toString());
			properties.setProperty("goal", goal.toString());
			writeProperties(markerDir.resolve(RESET_FILE), properties);
			return true;
		} catch (IOException exception) {
			DimensionSelector.LOGGER.error("Could not schedule world regeneration", exception);
			return false;
		}
	}

	private static void onServerStarted(MinecraftServer server) {
		AdventureManager.clearState();
		cleanupOldWorldBackups(server);
		Path markerDir = markerDir(server);
		Path resumeFile = markerDir.resolve(RESUME_FILE);
		Path resetFile = markerDir.resolve(RESET_FILE);

		if (Files.isRegularFile(resumeFile)) {
			ResumeData data = readResume(resumeFile);
			try {
				Files.deleteIfExists(resumeFile);
			} catch (IOException exception) {
				DimensionSelector.LOGGER.warn("Could not delete resume marker {}", resumeFile, exception);
			}

			if (data != null) {
				AdventureManager.resume(server, data.seed, data.start, data.goal);
			} else {
				DimensionSelector.LOGGER.error("Ignoring invalid resume marker {}", resumeFile);
			}
		}

		if (Files.exists(resetFile)) {
			try {
				Files.deleteIfExists(resetFile);
				DimensionSelector.LOGGER.warn("Removed stale reset marker {} (world regeneration was not completed)", resetFile);
			} catch (IOException exception) {
				DimensionSelector.LOGGER.warn("Could not delete stale reset marker {}", resetFile, exception);
			}
		}
	}

	private static void onServerStopped(MinecraftServer server) {
		Path worldDir = worldDirectory(server);
		Path markerDir = worldDir.resolve(FOLDER);
		Path resetFile = markerDir.resolve(RESET_FILE);
		if (!Files.isRegularFile(resetFile)) {
			return;
		}

		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(resetFile, StandardCharsets.UTF_8)) {
			properties.load(reader);
		} catch (IOException exception) {
			DimensionSelector.LOGGER.error("Could not read reset marker {}", resetFile, exception);
			deleteQuietly(resetFile);
			return;
		}

		Long seed = parseLong(properties.getProperty("seed"));
		ResourceLocation start = ResourceLocation.tryParse(properties.getProperty("start", ""));
		ResourceLocation goal = ResourceLocation.tryParse(properties.getProperty("goal", ""));
		if (seed == null || start == null || goal == null || start.equals(goal)) {
			DimensionSelector.LOGGER.error("Invalid reset marker {}: seed={}, start={}, goal={}", resetFile, seed, start, goal);
			deleteQuietly(resetFile);
			return;
		}

		Path preparedLevelDat = null;
		Path backupDir = null;
		Path serverPropertiesFile = null;
		List<String> originalServerProperties = null;
		try {
			if (server.isDedicatedServer()) {
				serverPropertiesFile = serverPropertiesFile(server);
				originalServerProperties = Files.exists(serverPropertiesFile)
						? new ArrayList<>(Files.readAllLines(serverPropertiesFile, StandardCharsets.UTF_8))
						: null;
				writeServerSeed(serverPropertiesFile, seed);
			} else {
				preparedLevelDat = prepareIntegratedLevelDat(worldDir, seed);
			}

			backupDir = swapInFreshWorld(worldDir, preparedLevelDat);
			Path newMarkerDir = worldDir.resolve(FOLDER);
			Files.createDirectories(newMarkerDir);

			Properties resume = new Properties();
			resume.setProperty("seed", Long.toString(seed));
			resume.setProperty("start", start.toString());
			resume.setProperty("goal", goal.toString());
			writeProperties(newMarkerDir.resolve(RESUME_FILE), resume);

			Path oldWorldDir = backupDir;
			if (oldWorldDir != null) {
				try {
					deleteRecursively(oldWorldDir);
				} catch (IOException cleanupException) {
					DimensionSelector.LOGGER.warn("Could not delete old world backup {}; it will be removed on next start", oldWorldDir, cleanupException);
				}
			}

			DimensionSelector.LOGGER.info("Fresh world prepared with seed {} in {}. Adventure will resume on next start: {} -> {}", seed, worldDir, start, goal);
		} catch (Exception exception) {
			DimensionSelector.LOGGER.error("Failed to regenerate world; restoring previous world state", exception);
			if (preparedLevelDat != null) {
				deleteQuietly(preparedLevelDat);
			}
			if (backupDir != null) {
				restoreBackup(worldDir, backupDir);
			}
			if (serverPropertiesFile != null) {
				restoreServerProperties(serverPropertiesFile, originalServerProperties);
			}
			deleteQuietly(resetFile);
		}
	}

	private static Path prepareIntegratedLevelDat(Path worldDir, long seed) throws IOException {
		Path levelDat = worldDir.resolve("level.dat");
		if (!Files.isRegularFile(levelDat)) {
			throw new IOException("level.dat not found in " + worldDir);
		}

		CompoundTag root = NbtIo.readCompressed(levelDat, NbtAccounter.unlimitedHeap());
		if (!root.contains("Data")) {
			throw new IOException("level.dat has no Data compound");
		}
		CompoundTag data = root.getCompound("Data");
		if (data.isEmpty()) {
			throw new IOException("level.dat Data compound is empty");
		}

		CompoundTag worldGenSettings = data.getCompound("WorldGenSettings");
		worldGenSettings.putLong("seed", seed);
		data.put("WorldGenSettings", worldGenSettings);

		data.remove("Player");
		data.remove("DragonFight");
		data.remove("CustomBossEvents");
		data.remove("ScheduledEvents");
		data.remove("WanderingTraderId");
		data.remove("WanderingTraderSpawnDelay");
		data.remove("WanderingTraderSpawnChance");
		root.put("Data", data);

		Path tempLevelDat = sibling(worldDir, ".level.dat.new-");
		NbtIo.writeCompressed(root, tempLevelDat);
		return tempLevelDat;
	}

	private static Path swapInFreshWorld(Path worldDir, Path preparedLevelDat) throws IOException {
		Path backupDir = null;
		if (Files.exists(worldDir)) {
			backupDir = sibling(worldDir, ".dimension-selector-old-");
			Files.move(worldDir, backupDir);
		}

		try {
			Files.createDirectories(worldDir);
			Files.createDirectories(worldDir.resolve(FOLDER));
			if (preparedLevelDat != null && Files.exists(preparedLevelDat)) {
				Files.move(preparedLevelDat, worldDir.resolve("level.dat"));
			}
			if (backupDir != null) {
				Path oldDatapacks = backupDir.resolve("datapacks");
				if (Files.exists(oldDatapacks)) {
					Files.move(oldDatapacks, worldDir.resolve("datapacks"));
				}
			}
		} catch (IOException exception) {
			try {
				if (Files.exists(worldDir)) {
					deleteRecursively(worldDir);
				}
				if (backupDir != null && Files.exists(backupDir)) {
					Files.move(backupDir, worldDir);
				}
			} catch (IOException rollbackException) {
				exception.addSuppressed(rollbackException);
			}
			throw exception;
		}
		return backupDir;
	}

	private static void restoreBackup(Path worldDir, Path backupDir) {
		try {
			if (Files.exists(worldDir)) {
				deleteRecursively(worldDir);
			}
			if (Files.exists(backupDir)) {
				Files.move(backupDir, worldDir);
			}
		} catch (IOException exception) {
			DimensionSelector.LOGGER.error("Could not restore previous world from {}", backupDir, exception);
		}
	}

	private static Path sibling(Path path, String suffix) {
		String name = path.getFileName() != null ? path.getFileName().toString() : "world";
		return path.resolveSibling("." + name + suffix + UUID.randomUUID());
	}

	private static void cleanupOldWorldBackups(MinecraftServer server) {
		Path worldDir = worldDirectory(server);
		Path parent = worldDir.getParent();
		if (parent == null) {
			parent = Path.of(".");
		}
		String worldName = worldDir.getFileName() != null ? worldDir.getFileName().toString() : "world";
		String prefix = "." + worldName + ".dimension-selector-old-";
		if (!Files.isDirectory(parent)) {
			return;
		}
		try (DirectoryStream<Path> children = Files.newDirectoryStream(parent)) {
			for (Path child : children) {
				Path name = child.getFileName();
				if (name == null || !name.toString().startsWith(prefix)) {
					continue;
				}
				try {
					deleteRecursively(child);
					DimensionSelector.LOGGER.info("Removed old world backup {}", child);
				} catch (IOException exception) {
					DimensionSelector.LOGGER.warn("Could not remove old world backup {}", child, exception);
				}
			}
		} catch (IOException exception) {
			DimensionSelector.LOGGER.warn("Could not scan for old world backups in {}", parent, exception);
		}
	}

	private static Path serverPropertiesFile(MinecraftServer server) {
		return server.getServerDirectory().resolve(SERVER_PROPERTIES).toAbsolutePath().normalize();
	}

	private static void writeServerSeed(Path propertiesFile, long seed) throws IOException {
		List<String> lines = Files.exists(propertiesFile)
				? new ArrayList<>(Files.readAllLines(propertiesFile, StandardCharsets.UTF_8))
				: new ArrayList<>();
		boolean replaced = false;
		for (int i = 0; i < lines.size(); i++) {
			String trimmed = lines.get(i).trim();
			if (trimmed.startsWith("level-seed=")) {
				lines.set(i, "level-seed=" + seed);
				replaced = true;
				break;
			}
		}
		if (!replaced) {
			lines.add("level-seed=" + seed);
		}
		Files.write(propertiesFile, lines, StandardCharsets.UTF_8);
	}

	private static void restoreServerProperties(Path propertiesFile, List<String> originalLines) {
		try {
			if (originalLines == null) {
				Files.deleteIfExists(propertiesFile);
			} else {
				Files.write(propertiesFile, originalLines, StandardCharsets.UTF_8);
			}
		} catch (IOException exception) {
			DimensionSelector.LOGGER.error("Could not restore server.properties at {}", propertiesFile, exception);
		}
	}

	private static void deleteRecursively(Path path) throws IOException {
		if (Files.isDirectory(path)) {
			try (DirectoryStream<Path> children = Files.newDirectoryStream(path)) {
				for (Path child : children) {
					deleteRecursively(child);
				}
			}
		}
		Files.deleteIfExists(path);
	}

	private static ResumeData readResume(Path file) {
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			properties.load(reader);
			Long seed = parseLong(properties.getProperty("seed"));
			ResourceLocation start = ResourceLocation.tryParse(properties.getProperty("start", ""));
			ResourceLocation goal = ResourceLocation.tryParse(properties.getProperty("goal", ""));
			if (seed == null || start == null || goal == null) {
				return null;
			}
			return new ResumeData(seed, start, goal);
		} catch (IOException exception) {
			DimensionSelector.LOGGER.error("Could not read resume marker {}", file, exception);
			return null;
		}
	}

	private static Path markerDir(MinecraftServer server) {
		return worldDirectory(server).resolve(FOLDER);
	}

	private static Path worldDirectory(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
	}

	private static void writeProperties(Path path, Properties properties) throws IOException {
		Files.createDirectories(path.getParent());
		try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
			properties.store(writer, "dimension-selector");
		}
	}

	private static Long parseLong(String value) {
		if (value == null) {
			return null;
		}
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException exception) {
			return null;
		}
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException exception) {
			DimensionSelector.LOGGER.warn("Could not delete {}", path, exception);
		}
	}

	private record ResumeData(long seed, ResourceLocation start, ResourceLocation goal) {
	}
}
