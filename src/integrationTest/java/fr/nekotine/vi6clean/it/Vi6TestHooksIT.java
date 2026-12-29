package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertNearHorizontally;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.bukkit.Chunk;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotRoster;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.configuration.GameConfig;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInfiltration;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.game.phase.Vi6PhasePreparation;
import fr.nekotine.vi6clean.map.koth.effect.EmpKothEffect;
import fr.nekotine.vi6clean.tool.ToolHandler;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The test hooks set an infiltration up with bots, and the reset puts the game
 * back to a clean lobby, whatever ran before.
 */
class Vi6TestHooksIT {

	private static final String TOOL = "portable_teleporter";

	/** Chunks the test holds loaded, released after it. */
	private final List<Chunk> held = new ArrayList<>();

	// Each test starts with a reset; this one keeps the next test class clean
	@AfterEach
	void resetForOtherTests() throws Exception {
		PaperServer.onMain(() -> {
			var plugin = JavaPlugin.getPlugin(Vi6Main.class);
			held.forEach(chunk -> chunk.removePluginChunkTicket(plugin));
			return null;
		});
		Vi6TestHooks.reset();
	}

	@RepeatedTest(3)
	void hooksSetAnInfiltrationUp() throws Exception {
		Vi6TestHooks.reset();
		try (var capture = new LogCapture()) {
			assertCleanLobby();
			var bots = Vi6TestHooks.spawnBots(2);
			var guard = bots.get(0).player();
			var thief = bots.get(1).player();
			Vi6TestHooks.putOnTeams(List.of(guard), List.of(thief));
			Vi6TestHooks.noKoths();
			Vi6TestHooks.goToInfiltration(null);

			PaperServer.onMain(() -> {
				var machine = game().getPhaseMachine();
				assertNotNull(machine.getPhase(Vi6PhaseInfiltration.class), "not in infiltration");
				var map = machine.getPhase(Vi6PhaseInMap.class).getMap();
				assertNotNull(map, "map not loaded");
				var wrapping = Ioc.resolve(WrappingModule.class);
				assertEquals(InMapState.ENTERING, wrapping.getWrapper(thief, InMapPhasePlayerWrapper.class).getState(),
						"thief state");
				var spawn = Vi6TestHooks.thiefSpawn(null).getSpawnPoint().toLocation(game().getWorld());
				assertNearHorizontally(spawn, thief.getLocation(), 4, "thief not at the first thief spawn");
				assertTrue(wrapping.getWrapper(guard, InMapPhasePlayerWrapper.class).isInside(), "guard not inside");
				return null;
			});
			// Logged after the map phase set its KoTHs up, so their lines are in
			capture.phaseStart(Vi6PhaseInfiltration.class, 1000);
			var spawned = capture.messages().stream().filter(m -> m.contains("Spawning koth at ")).toList();
			assertEquals(List.of(), spawned, "KoTHs spawned with noKoths()");

			var tool = Vi6TestHooks.giveTool(thief, TOOL);
			PaperServer.onMain(() -> {
				assertEquals(thief, tool.getOwner(), "tool owner");
				var held = Arrays.stream(thief.getInventory().getContents()).filter(item -> {
					if (item == null) {
						return false;
					}
					var pdc = item.getPersistentDataContainer();
					return TOOL.equals(pdc.get(ToolHandler.TOOL_TYPE_KEY, PersistentDataType.STRING)) && Integer
							.valueOf(tool.getId()).equals(pdc.get(ToolHandler.TOOL_ID_KEY, PersistentDataType.INTEGER));
				}).count();
				assertEquals(1, held, "registered tool stacks in the thief's inventory");
				return null;
			});

			var target = PaperServer.onMain(() -> {
				var from = guard.getLocation();
				return Vi6TestHooks.guardSpawns().stream().filter(l -> l.distance(from) > 1).findFirst()
						.orElseThrow(() -> new IllegalStateException("the map has a single guard spawn"));
			});
			Vi6TestHooks.place(guard, target);
			// Read after the ack: a refused teleport would have been rolled back
			PaperServer.onMain(() -> {
				assertNearHorizontally(target, guard.getLocation(), 0.6, "guard not placed");
				return null;
			});
			assertEquals(List.of(), capture.failures(), "an exception was logged");
			assertEquals(List.of(), capture.errors(), "an error was logged");
		}
	}

	@RepeatedTest(3)
	void resetCleansAGameUp() throws Exception {
		Vi6TestHooks.reset();
		try (var capture = new LogCapture()) {
			assertCleanLobby();
			var original = PaperServer.onMain(() -> {
				var infiltration = config().infiltration();
				var durations = List.of(infiltration.lostDuration(), infiltration.endSpectatorTime());
				// The thief is lost after 10 ticks and the round would end 40 ticks later
				infiltration.lostDuration(Duration.ofMillis(500));
				infiltration.endSpectatorTime(Duration.ofSeconds(2));
				return durations;
			});
			var bots = Vi6TestHooks.spawnBots(2);
			var names = bots.stream().map(Bot::name).toList();
			var files = new ArrayList<Path>();
			for (var bot : bots) {
				files.addAll(savedFiles(bot));
			}
			Vi6TestHooks.putOnTeams(List.of(bots.get(0).player()), List.of(bots.get(1).player()));
			var kothLimit = PaperServer.onMain(() -> config().map().koth().limit());
			Vi6TestHooks.noKoths();
			Vi6TestHooks.goToInfiltration(null);
			var kothDisplays = PaperServer.onMain(() -> {
				var world = game().getWorld();
				var koth = game().getPhaseMachine().getPhase(Vi6PhaseInMap.class).getMap().getKoths().values()
						.iterator().next();
				// Its model and text stand within 3 blocks of its display location
				var area = koth.getBoundingBox().clone().union(koth.getDisplayLocation().toVector()).expand(4);
				// Held loaded, so only a removal takes a display away, never an unload
				var plugin = JavaPlugin.getPlugin(Vi6Main.class);
				for (int cx = (int) Math.floor(area.getMinX()) >> 4; cx <= (int) Math
						.floor(area.getMaxX()) >> 4; cx++) {
					for (int cz = (int) Math.floor(area.getMinZ()) >> 4; cz <= (int) Math
							.floor(area.getMaxZ()) >> 4; cz++) {
						var chunk = world.getChunkAt(cx, cz);
						chunk.addPluginChunkTicket(plugin);
						held.add(chunk);
					}
				}
				var before = world.getNearbyEntities(area, Display.class::isInstance);
				koth.setup(new EmpKothEffect(), world);
				var displays = new ArrayList<>(world.getNearbyEntities(area, Display.class::isInstance));
				displays.removeAll(before);
				return displays;
			});
			assertFalse(kothDisplays.isEmpty(), "the KoTH set up no display");
			PaperServer.awaitTicks(20);
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class), "not in infiltration");
				bots.forEach(b -> b.player().saveData());
				return null;
			});
			assertTrue(files.stream().anyMatch(Files::exists), "no bot file saved before the reset");
			// All thieves left, so checkForCompletion scheduled the round end: it is
			// pending
			PaperServer.onMain(() -> {
				assertTrue(
						Ioc.resolve(WrappingModule.class)
								.getWrapper(bots.get(1).player(), InMapPhasePlayerWrapper.class).hasLeft(),
						"thief has not left");
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseInfiltration.class),
						"the round already ended before the reset");
				return null;
			});

			// During the end-spectator time: the pending round end must not survive it
			Vi6TestHooks.reset();
			PaperServer.awaitTicks(60);

			PaperServer.onMain(() -> {
				var game = game();
				var machine = game.getPhaseMachine();
				assertNotNull(machine.getPhase(Vi6PhaseLobby.class), "not back in the lobby");
				assertNull(machine.getPhase(Vi6PhaseInMap.class), "the map phase survived the reset");
				assertNull(machine.getPhase(Vi6PhasePreparation.class), "the pending round end started a round");
				assertEquals(List.of(), Ioc.resolve(BotRoster.class).list(), "bots left");
				assertTrue(game.getPlayerList().isEmpty(), "players left in the game");
				assertTrue(game.getGuards().isEmpty(), "guards left");
				assertTrue(game.getThiefs().isEmpty(), "thieves left");
				var scoreboard = game.getScoreboard();
				for (var name : names) {
					var left = scoreboard.getScores(name).stream().filter(s -> s.isScoreSet())
							.map(s -> s.getObjective().getName() + "=" + s.getScore()).toList();
					assertEquals(List.of(), left, "scores left for " + name);
					assertNull(scoreboard.getEntryTeam(name), name + " still in a scoreboard team");
				}
				var infiltration = config().infiltration();
				assertEquals(original, List.of(infiltration.lostDuration(), infiltration.endSpectatorTime()),
						"config.yml durations not reloaded");
				assertEquals(kothLimit, config().map().koth().limit(), "config.yml KoTH limit not reloaded");
				assertEquals(List.of(), kothDisplays.stream().filter(Entity::isValid).toList(),
						"KoTH displays left after the reset");
				return null;
			});
			for (var file : files) {
				assertFalse(Files.exists(file), "bot file left: " + file);
				assertFalse(Files.exists(file.resolveSibling(file.getFileName() + "_old")),
						"bot backup file left: " + file);
			}
			assertEquals(List.of(), capture.failures(), "an exception was logged");
			assertEquals(List.of(), capture.errors(), "an error was logged");
		}
	}

	@RepeatedTest(3)
	void hooksGoToPreparationAndANamedThiefSpawn() throws Exception {
		Vi6TestHooks.reset();
		try (var capture = new LogCapture()) {
			assertCleanLobby();
			var bots = Vi6TestHooks.spawnBots(2);
			Vi6TestHooks.putOnTeams(List.of(bots.get(0).player()), List.of(bots.get(1).player()));
			Vi6TestHooks.goToPreparation();
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhasePreparation.class), "not in preparation");
				return null;
			});

			Vi6TestHooks.reset();
			assertCleanLobby();
			bots = Vi6TestHooks.spawnBots(2);
			var thief = bots.get(1).player();
			Vi6TestHooks.putOnTeams(List.of(bots.get(0).player()), List.of(thief));
			var spawnName = PaperServer.onMain(() -> {
				var names = Vi6TestHooks.currentMap().getThiefSpawns().keySet().stream().sorted().toList();
				assertTrue(names.size() >= 2, "the map needs two thief spawns");
				return names.get(1);
			});
			Vi6TestHooks.goToInfiltration(spawnName);
			PaperServer.onMain(() -> {
				var spawn = Vi6TestHooks.thiefSpawn(spawnName).getSpawnPoint().toLocation(game().getWorld());
				assertNearHorizontally(spawn, thief.getLocation(), 4, "thief not at thief spawn " + spawnName);
				return null;
			});

			var thrown = PaperServer.onMain(() -> {
				try {
					Vi6TestHooks.thiefSpawn("no_such_spawn");
					return null;
				} catch (RuntimeException e) {
					return e;
				}
			});
			assertInstanceOf(IllegalArgumentException.class, thrown, "thiefSpawn(\"no_such_spawn\")");
			assertEquals(List.of(), capture.failures(), "an exception was logged");
			assertEquals(List.of(), capture.errors(), "an error was logged");
		}
	}

	private static void assertCleanLobby() throws Exception {
		PaperServer.onMain(() -> {
			var game = game();
			assertNotNull(game.getPhaseMachine().getPhase(Vi6PhaseLobby.class), "game is not in the lobby");
			assertEquals(List.of(), Ioc.resolve(BotRoster.class).list(), "leftover bots");
			assertTrue(game.getGuards().isEmpty(), "leftover guards");
			assertTrue(game.getThiefs().isEmpty(), "leftover thieves");
			return null;
		});
	}

	/** @return the bot's data, stats and advancements files */
	private static List<Path> savedFiles(Bot bot) throws Exception {
		return PaperServer.onMain(() -> {
			var server = MinecraftServer.getServer();
			var uuid = bot.player().getUniqueId().toString();
			return List.of(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uuid + ".dat"),
					server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(uuid + ".json"),
					server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(uuid + ".json"));
		});
	}

	private static GameConfig config() {
		return Ioc.resolve(ConfigManager.class).getConfig().game();
	}
}
