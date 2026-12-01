package fr.nekotine.vi6clean.it;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.configuration.Vi6Config;
import fr.nekotine.vi6clean.map.koth.AbstractKothEffect;
import fr.nekotine.vi6clean.map.koth.effect.EmpKothEffect;
import fr.nekotine.vi6clean.map.koth.effect.LightKothEffect;
import fr.nekotine.vi6clean.map.koth.effect.RegenKothEffect;
import fr.nekotine.vi6clean.tool.ToolHandlerContainer;
import fr.nekotine.vi6clean.tool.personal.abyssal_relic.AbyssalRelicHandler;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Vi6 reads its three kinds of configuration: {@code config.yml} (Configurate),
 * {@code tools/<code>.yml} and {@code koths/<code>.yml} (Bukkit YAML). The
 * staged bundle has {@code override-config: true}, and the staging task writes
 * stale values into its {@code config.yml} (preparation duration 123) and
 * {@code tools/abyssal_relic.yml} (price 1), so the match-defaults and
 * match-jar tests observe the boot-time override. Other read and override
 * behaviour is checked by tests that write a non-default value into a server
 * file first.
 */
class Vi6ConfigIT {

	@Test
	void gameConfigMatchesDefaults() throws Exception {
		var live = PaperServer.onMain(() -> Ioc.resolve(ConfigManager.class).getConfig());
		assertTrue(live.override_config(), "override-config is false in the live config");
		assertEquals(raw(new Vi6Config()), raw(live), "live Vi6Config differs from new Vi6Config()");
	}

	@Test
	void tryLoadReadsConfigFile() throws Exception {
		PaperServer.onMain(() -> {
			var manager = Ioc.resolve(ConfigManager.class);
			var path = Ioc.resolve(JavaPlugin.class).getDataPath().resolve("config.yml");
			var original = Files.readAllBytes(path);
			try {
				var fileLoader = loader(path);
				var node = fileLoader.load();
				node.node("game", "preparation", "duration-seconds").set(123);
				fileLoader.save(node);
				manager.tryLoad();
				assertEquals(Duration.ofSeconds(123), manager.getConfig().game().preparation().duration(),
						"game.preparation.duration-seconds: 123 in config.yml was not read by tryLoad()");
			} finally {
				Files.write(path, original);
				manager.tryLoad();
			}
			return null;
		});
	}

	@Test
	void invalidDurationFallsBackToItsDefault() throws Exception {
		try (var capture = new LogCapture()) {
			PaperServer.onMain(() -> {
				var manager = Ioc.resolve(ConfigManager.class);
				var path = Ioc.resolve(JavaPlugin.class).getDataPath().resolve("config.yml");
				var original = Files.readAllBytes(path);
				try {
					var fileLoader = loader(path);
					var node = fileLoader.load();
					node.node("game", "preparation", "duration-seconds").set(123);
					node.node("game", "infiltration", "lost-duration-seconds").set(0);
					fileLoader.save(node);
					manager.tryLoad();
					assertEquals(new Vi6Config().game().infiltration().lostDuration(),
							manager.getConfig().game().infiltration().lostDuration(),
							"lost-duration-seconds: 0 did not fall back to its default");
					assertEquals(Duration.ofSeconds(123), manager.getConfig().game().preparation().duration(),
							"a valid key in the same file was not loaded as written");
				} finally {
					Files.write(path, original);
					manager.tryLoad();
				}
				return null;
			});
			var warnings = capture.messages().stream()
					.filter(m -> m.contains("game.infiltration.lost-duration-seconds: 0.0 (")).toList();
			assertEquals(1, warnings.size(), "warnings naming the key and the bad value: " + capture.messages());
		}
	}

	@Test
	void setupWithOverrideFalseKeepsServerValues() throws Exception {
		PaperServer.onMain(() -> {
			var manager = Ioc.resolve(ConfigManager.class);
			var plugin = Ioc.resolve(JavaPlugin.class);
			var path = plugin.getDataPath().resolve("config.yml");
			var toolPath = plugin.getDataPath().resolve("tools/abyssal_relic.yml");
			var original = Files.readAllBytes(path);
			var originalTool = Files.readAllBytes(toolPath);
			try {
				var fileLoader = loader(path);
				var node = fileLoader.load();
				node.node("override-config").set(false);
				node.node("game", "preparation", "duration-seconds").set(123);
				fileLoader.save(node);
				staleToolPrice(toolPath);
				manager.setup();
				assertFalse(manager.getConfig().override_config(),
						"override-config: false in config.yml is not live right after setup()");
				assertEquals(Duration.ofSeconds(123), manager.getConfig().game().preparation().duration(),
						"setup() with override-config: false did not keep the server value");
				assertEquals(Duration.ofSeconds(123),
						loader(path).load().get(Vi6Config.class).game().preparation().duration(),
						"setup() with override-config: false rewrote config.yml");
				assertEquals("", manager.describeDurationChanges(),
						"setup() with override-config: false left a snapshot other than the loaded file");
				// A tool handler built after setup(), as at boot, keeps its server value
				assertEquals(1, new AbyssalRelicHandler().getPrice(),
						"tool abyssal_relic: override-config: false, the stale server price was overridden");
				assertEquals(1, YamlConfiguration.loadConfiguration(toolPath.toFile()).getInt("price"),
						"tool abyssal_relic: override-config: false, the server copy was overridden");
			} finally {
				Files.write(path, original);
				Files.write(toolPath, originalTool);
				// tryLoad, not setup: setup would rewrite config.yml with the defaults and
				// hide a failed boot override from the match-defaults tests
				manager.tryLoad();
			}
			return null;
		});
	}

	@Test
	void setupWithOverrideTrueRestoresDefaultsAndDurationSnapshot() throws Exception {
		PaperServer.onMain(() -> {
			var manager = Ioc.resolve(ConfigManager.class);
			var plugin = Ioc.resolve(JavaPlugin.class);
			var path = plugin.getDataPath().resolve("config.yml");
			var toolPath = plugin.getDataPath().resolve("tools/abyssal_relic.yml");
			var original = Files.readAllBytes(path);
			var originalTool = Files.readAllBytes(toolPath);
			try {
				var fileLoader = loader(path);
				var node = fileLoader.load();
				node.node("override-config").set(true);
				node.node("game", "preparation", "duration-seconds").set(123);
				fileLoader.save(node);
				var jarPrice = staleToolPrice(toolPath);
				manager.setup();
				var defaults = new Vi6Config().game().preparation().duration();
				assertEquals(defaults, manager.getConfig().game().preparation().duration(),
						"setup() with override-config: true kept the server value");
				assertEquals(defaults, loader(path).load().get(Vi6Config.class).game().preparation().duration(),
						"setup() with override-config: true did not rewrite config.yml");
				// The snapshot must follow the defaults, or every map phase logs an override
				assertEquals("", manager.describeDurationChanges(),
						"setup() with override-config: true left the snapshot of the overwritten file");
				assertEquals(jarPrice, new AbyssalRelicHandler().getPrice(),
						"tool abyssal_relic: override-config: true kept the stale server price");
			} finally {
				Files.write(path, original);
				Files.write(toolPath, originalTool);
				// tryLoad, not setup: setup would rewrite config.yml with the defaults and
				// hide a failed boot override from the match-defaults tests
				manager.tryLoad();
			}
			return null;
		});
	}

	/** Writes price 1 into the server tool file; returns the jar price. */
	private static int staleToolPrice(Path toolPath) throws Exception {
		int jarPrice;
		try (var in = Ioc.resolve(JavaPlugin.class).getResource("tools/abyssal_relic.yml")) {
			assertNotNull(in, "tools/abyssal_relic.yml is not in the jar");
			jarPrice = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8))
					.getInt("price");
		}
		assertNotEquals(1, jarPrice, "tool abyssal_relic: jar price is the stale test value");
		var stale = YamlConfiguration.loadConfiguration(toolPath.toFile());
		stale.set("price", 1);
		stale.save(toolPath.toFile());
		return jarPrice;
	}

	@Test
	void configFileIsKebabCaseAndReloadsToLiveConfig() throws Exception {
		Path path = PaperServer.onMain(() -> Ioc.resolve(JavaPlugin.class).getDataPath().resolve("config.yml"));
		assertTrue(Files.isRegularFile(path), "config.yml missing: " + path);
		var node = loader(path).load();
		assertFalse(node.node("override-config").virtual(), "config.yml has no override-config key");
		assertFalse(node.node("game", "preparation", "duration-seconds").virtual(),
				"config.yml has no game.preparation.duration-seconds key");
		assertTrue(node.node("override_config").virtual(), "config.yml has a snake_case override_config key");
		var reloaded = node.get(Vi6Config.class);
		var live = PaperServer.onMain(() -> Ioc.resolve(ConfigManager.class).getConfig());
		assertEquals(raw(live), raw(reloaded), "config.yml reloads to different values than the live config");
	}

	@Test
	void toolConfigsMatchJar() throws Exception {
		var handlers = PaperServer.onMain(() -> List.copyOf(Ioc.resolve(ToolHandlerContainer.class).getHandlers()));
		assertFalse(handlers.isEmpty(), "ToolHandlerContainer has no handler");
		for (var handler : handlers) {
			var code = handler.getToolCode();
			assertMatchesJar("tool " + code, "tools/" + code + ".yml", handler::getConfiguration);
		}
	}

	@Test
	void kothConfigsMatchJar() throws Exception {
		List<AbstractKothEffect> effects = PaperServer
				.onMain(() -> List.of(new EmpKothEffect(), new LightKothEffect(), new RegenKothEffect()));
		for (var effect : effects) {
			var code = effect.getCode();
			assertMatchesJar("koth " + code, "koths/" + code + ".yml", effect::getConfiguration);
		}
	}

	@Test
	void kothOverrideReplacesStaleServerValue() throws Exception {
		var plugin = PaperServer.onMain(() -> Ioc.resolve(JavaPlugin.class));
		YamlConfiguration jar;
		try (var in = plugin.getResource("koths/emp.yml")) {
			assertNotNull(in, "koth emp: koths/emp.yml is not in the jar");
			jar = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		var expected = jar.getDouble("probability");
		assertNotEquals(0.123, expected, "koth emp: jar probability is the stale test value");
		var serverFile = new File(plugin.getDataFolder(), "koths/emp.yml");
		var stale = YamlConfiguration.loadConfiguration(serverFile);
		stale.set("probability", 0.123);
		stale.save(serverFile);
		var effect = PaperServer.onMain(EmpKothEffect::new);
		assertEquals(expected, effect.getConfiguration().getDouble("probability"),
				"koth emp, key probability: live value after a stale server copy");
		assertEquals(expected, YamlConfiguration.loadConfiguration(serverFile).getDouble("probability"),
				"koth emp, key probability: server copy was not overridden");
	}

	/**
	 * The jar holds {@code path}, the server copy exists, and both the live and the
	 * server copy have the jar value for every jar key.
	 */
	private static void assertMatchesJar(String what, String path, Supplier<Configuration> live) throws Exception {
		var plugin = PaperServer.onMain(() -> Ioc.resolve(JavaPlugin.class));
		YamlConfiguration jar;
		try (var in = plugin.getResource(path)) {
			assertNotNull(in, what + ": " + path + " is not in the jar");
			jar = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
		}
		var serverFile = new File(plugin.getDataFolder(), path);
		assertTrue(serverFile.isFile(), what + ": server copy missing: " + serverFile);
		var server = YamlConfiguration.loadConfiguration(serverFile);
		var liveConfig = PaperServer.onMain(live::get);
		assertNotNull(liveConfig, what + ": no live configuration");
		var keys = jar.getKeys(true).stream().filter(k -> !jar.isConfigurationSection(k)).toList();
		assertFalse(keys.isEmpty(), what + ": " + path + " in the jar has no key");
		for (var key : keys) {
			var expected = jar.get(key);
			assertEquals(expected, liveConfig.get(key), what + ", key " + key + ": live value");
			assertEquals(expected, server.get(key), what + ", key " + key + ": server copy value");
		}
	}

	private static YamlConfigurationLoader loader(Path path) {
		return YamlConfigurationLoader.builder().path(path).nodeStyle(NodeStyle.BLOCK).build();
	}

	/** Serializes a config into a Configurate node and returns its raw tree. */
	private static Object raw(Vi6Config config) throws Exception {
		var node = YamlConfigurationLoader.builder().nodeStyle(NodeStyle.BLOCK).build().createNode();
		node.set(Vi6Config.class, config);
		return node.raw();
	}
}
