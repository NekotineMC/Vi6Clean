package fr.nekotine.vi6clean.configuration;

import java.nio.file.Path;

import org.bukkit.plugin.java.JavaPlugin;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.yaml.NodeStyle;
import org.spongepowered.configurate.yaml.YamlConfigurationLoader;

import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.logging.NekotineLogger;
import fr.nekotine.core.module.IPluginModule;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

public class ConfigManager implements IPluginModule {

	private final ComponentLogger logger = NekotineLogger.make();

	private final Path configPath;

	private final YamlConfigurationLoader loader;

	private volatile Vi6Config config = new Vi6Config();

	// The durations as last loaded or defaulted, to tell test overrides apart
	private volatile DurationSnapshot loadedDurations = DurationSnapshot.of(config);

	public ConfigManager() {
		var plugin = Ioc.resolve(JavaPlugin.class);
		configPath = plugin.getDataPath().resolve("config.yml");
		loader = YamlConfigurationLoader.builder().path(configPath).nodeStyle(NodeStyle.BLOCK).build();
	}

	public void tryLoad() {
		if (configPath.toFile().exists()) {
			try {
				var configNode = loader.load();
				// An empty file has no root node: defaults
				var loaded = configNode.get(Vi6Config.class, new Vi6Config());
				for (var warning : DurationRules.resetInvalidDurations(loaded)) {
					logger.warn(warning);
				}
				use(loaded);
			} catch (ConfigurateException e) {
				logger.warn(
						"Une erreur est survenue lors du chargement de la configuration, les valeurs par défaut vont être utilisées",
						e);
				use(new Vi6Config());
			}
			logger.info("Configuration rechargée");
		}
	}

	public void save() throws ConfigurateException {
		var node = loader.createNode();
		node.set(config);
		loader.save(node);
	}

	/**
	 * Override file with default values provided by the plugin
	 */
	public void saveDefaults() throws ConfigurateException {
		var node = loader.createNode();
		node.set(new Vi6Config());
		loader.save(node);
	}

	/**
	 * Loads config.yml and overwrites it with the plugin defaults when it says
	 * {@code override-config: true}; a missing file keeps the live config, which at
	 * boot is the defaults (override true), so the file is created then. Runs on
	 * the calling thread: anything that reads {@link #getConfig()} afterwards, such
	 * as the tool handlers deciding whether to override their own files, sees the
	 * loaded value.
	 */
	public void setup() {
		try {
			tryLoad();
			// Override configuration if specified
			if (config.override_config()) {
				saveDefaults();
				use(new Vi6Config());
				logger.info(
						"Configuration écrasée avec les valeurs par défaut du plugin (comme spécifié par \"override-config\")");
			}
		} catch (Exception e) {
			logger.warn(
					"Une erreur est survenue lors de la mise en route du gestionnaire de configuration. Les valeurs par défaut seront chargées",
					e);
		}
	}

	public Vi6Config getConfig() {
		return config;
	}

	/**
	 * @return the phase durations that differ from the ones last loaded or
	 *         defaulted (changed through the setters, as tests do), described for a
	 *         log line, or an empty string when none do
	 */
	public String describeDurationChanges() {
		return loadedDurations.describeChanges(DurationSnapshot.of(config));
	}

	private void use(Vi6Config loaded) {
		loadedDurations = DurationSnapshot.of(loaded);
		config = loaded;
	}

	@Override
	public void unload() {
	}

}
