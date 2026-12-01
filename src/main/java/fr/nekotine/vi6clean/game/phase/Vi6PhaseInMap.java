package fr.nekotine.vi6clean.game.phase;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.block.Container;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.RenderType;
import org.bukkit.scoreboard.Team;
import org.jetbrains.annotations.Nullable;

import com.destroystokyo.paper.event.entity.EntityTeleportEndGatewayEvent;

import fr.nekotine.core.constant.DayTime;
import fr.nekotine.core.game.phase.CollectionPhase;
import fr.nekotine.core.game.phase.IPhaseMachine;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.logging.NekotineLogger;
import fr.nekotine.core.map.IMapModule;
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.state.ItemState;
import fr.nekotine.core.state.ItemWrappingState;
import fr.nekotine.core.state.PotionEffectState;
import fr.nekotine.core.state.RegisteredEventListenerState;
import fr.nekotine.core.state.State;
import fr.nekotine.core.ticking.TickTimeStamp;
import fr.nekotine.core.ticking.TickingModule;
import fr.nekotine.core.ticking.event.TickElapsedEvent;
import fr.nekotine.core.util.DebugUtil;
import fr.nekotine.core.util.collection.ObservableCollection;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.constant.Vi6Team;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.majordom.Majordom;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.map.artefact.Artefact;
import fr.nekotine.vi6clean.map.koth.AbstractKothEffect;
import fr.nekotine.vi6clean.map.koth.Koth;
import fr.nekotine.vi6clean.map.koth.KothCode;
import fr.nekotine.vi6clean.map.koth.effect.EmpKothEffect;
import fr.nekotine.vi6clean.map.koth.effect.LightKothEffect;
import fr.nekotine.vi6clean.map.koth.effect.RegenKothEffect;
import fr.nekotine.vi6clean.tool.ToolHandlerContainer;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper.LeaveState;
import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;

public class Vi6PhaseInMap extends CollectionPhase<Vi6PhaseGlobal, Player> implements Listener {

	private final ComponentLogger logger = NekotineLogger.make();

	private Vi6Map map;

	private final NamespacedKey receptionAttributeKey = NamespacedKey.fromString("reception_range",
			Ioc.resolve(JavaPlugin.class));

	private Objective guardScoreboard;
	// private final Team guardCountTeam =
	// Ioc.resolve(Vi6Game.class).getScoreboard().registerNewTeam("guardCount");
	private final Team guardEscapedTeam = Ioc.resolve(Vi6Game.class).getScoreboard().registerNewTeam("guardEscaped");
	private final Team guardStolenTeam = Ioc.resolve(Vi6Game.class).getScoreboard().registerNewTeam("guardStolen");
	private final Team guardUnknownTeam = Ioc.resolve(Vi6Game.class).getScoreboard().registerNewTeam("guardUnknown");
	private final Team guardSafeTeam = Ioc.resolve(Vi6Game.class).getScoreboard().registerNewTeam("guardSafe");
	// private final String countString = "A trouver: ";
	private final String guardObjectiveName = "guardArtefactListing";
	private int unfoundStolenArtefacts = 0;

	private Objective thiefScoreboard;
	private final String thiefObjectiveName = "thiefArtefactListing";

	private int phaseDurationTicks = 0;

	public Vi6PhaseInMap(IPhaseMachine machine) {
		// Before the field initializers register scoreboard teams, and before the
		// machine tears the current phase down: a bad override leaves the game as it
		// was
		super(checkForcedKoths(machine));
		Ioc.resolve(ModuleManager.class).tryLoad(TickingModule.class);

		var scoreboard = Ioc.resolve(Vi6Game.class).getScoreboard();
		guardScoreboard = scoreboard.getObjective(guardObjectiveName);
		if (guardScoreboard == null) {
			guardScoreboard = scoreboard.registerNewObjective(guardObjectiveName, Criteria.DUMMY,
					Component.text("Check-list", NamedTextColor.GOLD).decorate(TextDecoration.UNDERLINED),
					RenderType.INTEGER);
		}
		guardScoreboard.setDisplaySlot(DisplaySlot.SIDEBAR_TEAM_BLUE);
		// guardCountTeam.color(NamedTextColor.AQUA);
		guardEscapedTeam.color(NamedTextColor.DARK_RED);
		guardStolenTeam.color(NamedTextColor.RED);
		guardUnknownTeam.color(NamedTextColor.YELLOW);
		guardSafeTeam.color(NamedTextColor.GREEN);
		// guardCountTeam.addEntry(countString);
		// guardUpdateCount();

		thiefScoreboard = scoreboard.getObjective(thiefObjectiveName);
		if (thiefScoreboard == null) {
			thiefScoreboard = scoreboard.registerNewObjective(thiefObjectiveName, Criteria.DUMMY,
					Component.text("Check-list", NamedTextColor.GOLD).decorate(TextDecoration.UNDERLINED),
					RenderType.INTEGER);
		}
		thiefScoreboard.setDisplaySlot(DisplaySlot.SIDEBAR_TEAM_RED);
	}

	@Override
	public Class<Vi6PhaseGlobal> getParentType() {
		return Vi6PhaseGlobal.class;
	}

	@Override
	public ObservableCollection<Player> getItemCollection() {
		return Ioc.resolve(Vi6Game.class).getPlayerList();
	}

	@Override
	public void globalSetup(Object inputData) {
		var game = Ioc.resolve(Vi6Game.class);
		// LOAD MAP
		var mapModule = Ioc.resolve(IMapModule.class);
		var mapName = game.getMapName();
		var metadata = mapModule.getMapMetadata(mapName);
		map = mapModule.getContent(metadata, Vi6Map.class);
		Objects.requireNonNull(map, "La map n'a pas pus etre chargee");
		var forcedKoths = resolveForcedKoths(map, game.getForcedKoths());
		warnIfOverridden(game);
		var world = game.getWorld();
		world.setTime(DayTime.MIDNIGHT);
		world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
		world.setGameRule(GameRules.ADVANCE_TIME, false);
		world.setGameRule(GameRules.ADVANCE_WEATHER, false);
		world.setGameRule(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS, false);
		world.setGameRule(GameRules.BLOCK_DROPS, false);
		world.setGameRule(GameRules.DROWNING_DAMAGE, true);
		world.setGameRule(GameRules.ENTITY_DROPS, false);
		world.setGameRule(GameRules.MOB_DROPS, false);
		world.setGameRule(GameRules.FALL_DAMAGE, false);
		world.setGameRule(GameRules.FIRE_DAMAGE, true);
		world.setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0);
		world.setGameRule(GameRules.FORGIVE_DEAD_PLAYERS, true);
		world.setGameRule(GameRules.FREEZE_DAMAGE, true);
		world.setGameRule(GameRules.IMMEDIATE_RESPAWN, true);
		world.setGameRule(GameRules.KEEP_INVENTORY, true);
		world.setGameRule(GameRules.PROJECTILES_CAN_BREAK_BLOCKS, false);
		world.setGameRule(GameRules.REDUCED_DEBUG_INFO, true);
		world.setGameRule(GameRules.TNT_EXPLODES, false);
		world.setGameRule(GameRules.MOB_GRIEFING, false);
		world.setGameRule(GameRules.RAIDS, false);
		world.setGameRule(GameRules.LOCATOR_BAR, true);
		world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
		world.setGameRule(GameRules.PVP, true);
		world.setGameRule(GameRules.SPECTATORS_GENERATE_CHUNKS, false);
		world.setGameRule(GameRules.SPAWN_MOBS, false);
		world.setGameRule(GameRules.SPAWN_MONSTERS, false);
		world.setGameRule(GameRules.SPAWN_PATROLS, false);
		world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
		world.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
		world.setGameRule(GameRules.SPAWN_WARDENS, false);
		world.setGameRule(GameRules.SPAWNER_BLOCKS_WORK, false);
		world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
		world.setGameRule(GameRules.SPREAD_VINES, false);
		Ioc.getProvider().registerSingleton(map);
		// LOAD MAP END
		var artefacts = map.getArtefacts();
		for (var artefact : artefacts.values()) {
			artefact.setup(world);
			guardObjectiveSafe(artefact);
			thiefObjectiveSafe(artefact);
		}
		var entrances = map.getEntrances();
		for (var entranceName : entrances.keySet()) {
			var entrance = entrances.get(entranceName);
			entrance.setName(entranceName);
			if (game.isDebug()) {
				DebugUtil.debugBoundingBox(world, entrance.getBlockingBox(),
						Bukkit.createBlockData(Material.ORANGE_STAINED_GLASS));
				DebugUtil.debugBoundingBox(world, entrance.getEntranceTriggerBox(),
						Bukkit.createBlockData(Material.GREEN_STAINED_GLASS));
			}
		}
		if (game.isDebug()) {
			for (var exit : map.getExits().values()) {
				DebugUtil.debugBoundingBox(world, exit, Bukkit.createBlockData(Material.RED_STAINED_GLASS));
			}
			for (var roomCaptor : map.getRoomCaptors().values()) {
				DebugUtil.debugBoundingBox(world, roomCaptor.getTriggerBox(),
						Bukkit.createBlockData(Material.YELLOW_STAINED_GLASS));
			}
		}
		for (var tool : Ioc.resolve(ToolHandlerContainer.class).getHandlers()) {
			tool.startHandling();
		}
		// KOTH
		var nbKothSpawned = 0;
		var random = new Random();
		var lightKothInMap = false;
		if (forcedKoths != null) {
			for (var forced : forcedKoths) {
				var koth = forced.koth();
				var effect = forced.effect().get();
				nbKothSpawned++;
				koth.setup(effect, world);
				logger.info(Component.text(String.format("Spawning forced koth at %s (%s) typed %s", koth.getName(),
						koth.getDisplayLocation(), effect.getCode())), NamedTextColor.GOLD);
				if ("light".equals(effect.getCode())) {
					lightKothInMap = true;
				}
			}
		} else {
			List<AbstractKothEffect> kothEffects = new LinkedList<>(
					Arrays.asList(new EmpKothEffect(), new LightKothEffect(), new RegenKothEffect()));
			List<Koth> koths = new LinkedList<>(map.getKoths().values());
			var limit = Ioc.resolve(ConfigManager.class).getConfig().game().map().koth().limit();
			Collections.shuffle(kothEffects);
			Collections.shuffle(koths);
			var count = 0;
			while (count < limit && kothEffects.size() > 0 && koths.size() > 0) {
				count++;
				var effect = kothEffects.remove(0);
				var probability = effect.getProbability();
				if (random.nextDouble() > probability) {
					continue;
				}
				nbKothSpawned++;
				var koth = koths.remove(0);
				koth.setup(effect, world);
				logger.info(Component.text(String.format("Spawning koth at %s (%s) typed %s", koth.getName(),
						koth.getDisplayLocation(), effect.getCode())), NamedTextColor.GOLD);
				if ("light".equals(effect.getCode())) {
					lightKothInMap = true;
				}
			}
		}

		game.getGuards()
				.sendMessage(Component.text("Koth", NamedTextColor.DARK_PURPLE)
						.append(Component.text(" >> ", NamedTextColor.WHITE))
						.append(Component.text(nbKothSpawned, NamedTextColor.AQUA))
						.append(Component.text(" zones à capturer sont apparues !", NamedTextColor.GOLD)));
		// WEATHER
		if (!lightKothInMap) {// Workaround bug visuel avec la lumière et le weather
			var weatherRand = random.nextFloat();
			if (weatherRand < 0.2) {
				world.setStorm(true);
				world.setWeatherDuration(Integer.MAX_VALUE);
				if (weatherRand < 0.1) {
					world.setThundering(true);
					world.setThunderDuration(Integer.MAX_VALUE);
				} else {

				}
			}
		}
		Ioc.resolve(Majordom.class).enable();

		game.getPlayerList().forEach(p -> p.setLevel(0));
	}

	/**
	 * Logs one warning when the test overrides are active (forced KoTHs, or phase
	 * durations changed since {@code config.yml} was loaded), so a round played
	 * with them by mistake shows in the log.
	 */
	private void warnIfOverridden(Vi6Game game) {
		var overrides = new LinkedList<String>();
		var forced = game.getForcedKoths();
		if (forced != null) {
			overrides.add("forced KoTHs " + forced);
		}
		var durations = Ioc.resolve(ConfigManager.class).describeDurationChanges();
		if (!durations.isEmpty()) {
			overrides.add("durations changed since load: " + durations);
		}
		if (!overrides.isEmpty()) {
			logger.warn("Map phase started with test overrides active: " + String.join("; ", overrides));
		}
	}

	/**
	 * @throws IllegalArgumentException
	 *             if the KoTH override does not fit the game's map, see
	 *             {@link #resolveForcedKoths}
	 */
	private static IPhaseMachine checkForcedKoths(IPhaseMachine machine) {
		var game = Ioc.resolve(Vi6Game.class);
		var forced = game.getForcedKoths();
		if (forced != null) {
			var mapModule = Ioc.resolve(IMapModule.class);
			var map = mapModule.getContent(mapModule.getMapMetadata(game.getMapName()), Vi6Map.class);
			Objects.requireNonNull(map, "La map n'a pas pus etre chargee");
			resolveForcedKoths(map, forced);
		}
		return machine;
	}

	private record ResolvedKoth(Koth koth, Supplier<AbstractKothEffect> effect) {
	}

	private static final Map<String, Supplier<AbstractKothEffect>> KOTH_EFFECTS_BY_CODE = Map.of(
			EmpKothEffect.class.getAnnotation(KothCode.class).value(), EmpKothEffect::new,
			LightKothEffect.class.getAnnotation(KothCode.class).value(), LightKothEffect::new,
			RegenKothEffect.class.getAnnotation(KothCode.class).value(), RegenKothEffect::new);

	/**
	 * @return the forced KoTHs with their map KoTH and effect, or {@code null} when
	 *         nothing is forced
	 * @throws IllegalArgumentException
	 *             if a KoTH is not in the map, is forced twice, or an effect code
	 *             is unknown
	 */
	private static @Nullable List<ResolvedKoth> resolveForcedKoths(Vi6Map map,
			@Nullable List<Vi6Game.ForcedKoth> forced) {
		if (forced == null) {
			return null;
		}
		var resolved = new LinkedList<ResolvedKoth>();
		var seen = new HashSet<String>();
		for (var entry : forced) {
			var koth = map.getKoths().get(entry.koth());
			if (koth == null) {
				throw new IllegalArgumentException("KoTH forcé inconnu: " + entry.koth() + " (la map a: "
						+ String.join(", ", map.getKoths().keySet()) + ")");
			}
			if (!seen.add(entry.koth())) {
				throw new IllegalArgumentException("KoTH forcé deux fois: " + entry.koth());
			}
			var effect = KOTH_EFFECTS_BY_CODE.get(entry.effect());
			if (effect == null) {
				throw new IllegalArgumentException("Effet de KoTH forcé inconnu: " + entry.effect() + " (connus: "
						+ String.join(", ", KOTH_EFFECTS_BY_CODE.keySet()) + ")");
			}
			resolved.add(new ResolvedKoth(koth, effect));
		}
		return resolved;
	}

	@Override
	public void globalTearDown() {
		Ioc.resolve(Majordom.class).revertThenDisable();
		var game = Ioc.resolve(Vi6Game.class);
		var world = game.getWorld();
		world.setTime(DayTime.NOON);
		world.setStorm(false);
		world.setWeatherDuration(Integer.MAX_VALUE);
		world.setThundering(false);
		world.setThunderDuration(Integer.MAX_VALUE);

		DebugUtil.clearDebugEntities();
		for (var artefact : map.getArtefacts().values()) {
			artefact.clean();
		}
		for (var tool : Ioc.resolve(ToolHandlerContainer.class).getHandlers()) {
			tool.stopHandling();
			tool.removeAll();
		}
		for (var koth : map.getKoths().values()) {
			koth.clean();
		}
		map = null;

		// guardCountTeam.unregister();
		guardEscapedTeam.unregister();
		guardStolenTeam.unregister();
		guardUnknownTeam.unregister();
		guardSafeTeam.unregister();
		guardScoreboard.unregister();

		thiefScoreboard.unregister();
	}

	@Override
	public void itemSetup(Player item) {
		var wrappingModule = Ioc.resolve(WrappingModule.class);
		var wrap = wrappingModule.getWrapper(item, InMapPhasePlayerWrapper.class);
		item.setGameMode(GameMode.ADVENTURE);
		if (!wrap.getParentWrapper().isThief()) {
			wrap.setCanLeaveMap(false);
			wrap.updateMapLeaveBlocker();
		}
		var receiveRangeAttribute = item.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE);
		if (receiveRangeAttribute.getModifier(receptionAttributeKey) == null) {
			receiveRangeAttribute.addModifier(new AttributeModifier(receptionAttributeKey, 1000, Operation.ADD_NUMBER));
		}
	}

	@Override
	public void itemTearDown(Player item) {
		// A player who quits in a capture box must not stay there: its tick reads his
		// wrappers, which are gone
		if (map != null) { // null if globalSetup failed to load it
			for (var artefact : map.getArtefacts().values()) {
				artefact.getInsideCaptureZone().remove(item);
			}
			for (var koth : map.getKoths().values()) {
				koth.getInsideCaptureZone().remove(item);
			}
		}
		var wrappingModule = Ioc.resolve(WrappingModule.class);
		var wrap = wrappingModule.getWrapper(item, InMapPhasePlayerWrapper.class);
		wrap.tearDown();
		if (!wrap.getParentWrapper().isThief()) {
			wrap.setCanLeaveMap(true);
			wrap.updateMapLeaveBlocker();
		}
		item.resetPlayerTime();
		var attr = item.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE);
		attr.removeModifier(receptionAttributeKey);
	}

	@Override
	protected List<State> makeAppliedStates() {
		var list = new LinkedList<State>();
		list.add(new RegisteredEventListenerState(this));
		return list;
	}

	@Override
	protected List<ItemState<Player>> makeAppliedItemStates() {
		var list = new LinkedList<ItemState<Player>>();
		list.add(new ItemWrappingState<>(InMapPhasePlayerWrapper::new));
		list.add(new PotionEffectState<Player>(
				new PotionEffect(PotionEffectType.SATURATION, -1, 0, false, false, false)));
		return list;
	}

	public Vi6Map getMap() {
		return map;
	}

	// Event handlers

	@EventHandler
	private void onPlayerMove(PlayerMoveEvent evt) {
		var player = evt.getPlayer();
		var optWrapper = Ioc.resolve(WrappingModule.class).getWrapperOptional(player, InMapPhasePlayerWrapper.class);
		if (optWrapper.isEmpty()) {
			return;
		}
		var wrapper = optWrapper.get();
		var destVect = evt.getTo().toVector();
		if (wrapper.isInside()) {
			if (!wrapper.canLeaveMap()) {
				if (map.getEntrances().values().stream().map(e -> e.getBlockingBox())
						.anyMatch(bb -> bb.contains(destVect))) {
					evt.setCancelled(true);
					return;
				}
				if (map.getExits().values().stream().map(e -> e).anyMatch(bb -> bb.contains(destVect))) {
					evt.setCancelled(true);
					return;
				}
			} else {
				var exit = map.getExits().values().stream().filter(e -> e.contains(destVect)).findFirst();
				if (exit.isPresent()) {
					wrapper.thiefLeaveMap(LeaveState.ALIVE);
					return;
				}
			}
			map.getArtefacts().values().forEach(artefact -> {
				var zone = artefact.getInsideCaptureZone();
				if (artefact.getBoundingBox().contains(destVect)) {
					zone.add(player);
					wrapper.showArtefactBar();
				} else if (artefact.getInsideCaptureZone().contains(player)) {
					zone.remove(player);
					wrapper.showDefaultBar();
				}
			});
			map.getKoths().values().stream().forEach(koth -> {
				var zone = koth.getInsideCaptureZone();
				if (koth.getBoundingBox().contains(destVect)) {
					zone.add(player);
				} else {
					zone.remove(player);
				}
			});
			map.getRoomCaptors().values().stream().forEach(roomcaptor -> {
				if (roomcaptor.getTriggerBox().contains(destVect)) {
					var r = roomcaptor.getRoom();
					if (!r.contentEquals(wrapper.getRoom())) {
						wrapper.setRoom(r);
						player.sendActionBar(Component.text("Salle: " + r, NamedTextColor.WHITE));
					}
				}
			});
		} else if (wrapper.getState() == InMapState.ENTERING) {
			var entrance = map.getEntrances().values().stream()
					.filter(e -> e.getEntranceTriggerBox().contains(destVect)).findFirst();
			if (entrance.isPresent()) {
				wrapper.thiefEnterInside(entrance.get());
			}
		}
	}

	@EventHandler
	private void onTick(TickElapsedEvent evt) {
		map.getArtefacts().values().stream().forEach(Artefact::tick);
		map.getKoths().values().stream().forEach(Koth::tick);
		phaseDurationTicks++;
		if (evt.timeStampReached(TickTimeStamp.QuartSecond)) {
			int div = phaseDurationTicks / (20 * 60);
			Ioc.resolve(Vi6Game.class).getPlayerList().forEach(p -> {
				if (p.getLevel() != div) {
					p.setLevel(div);
				}
			});
		}
	}

	@EventHandler
	private void onPlayerDeath(PlayerDeathEvent evt) {
		if (evt.isCancelled()) {
			return;
		}
		var game = Ioc.resolve(Vi6Game.class);
		var player = evt.getPlayer();
		if (game.getThiefs().contains(evt.getPlayer())) {
			var optWrap = Ioc.resolve(WrappingModule.class).getWrapperOptional(player, InMapPhasePlayerWrapper.class);
			if (optWrap.isPresent()) {
				optWrap.get().thiefLeaveMap(LeaveState.DEAD);
			}
		}
	}

	@EventHandler
	public void handleInBushDamage(PlayerInteractEvent evt) {
		if (evt.getAction() != Action.LEFT_CLICK_BLOCK)
			return;
		var player = evt.getPlayer();
		var eyeLoc = player.getEyeLocation();
		var result = player.getWorld().rayTrace(eyeLoc, eyeLoc.getDirection(), 3, FluidCollisionMode.NEVER, true, 0,
				e -> player.canSee(e) && !player.equals(e));
		if (result == null) {
			return;
		}
		var hitE = result.getHitEntity();
		if (hitE != null) {
			player.attack(hitE);
		}
	}

	// Map protection
	@EventHandler
	public void itemFrameBreak(HangingBreakEvent e) {
		e.setCancelled(true);
	}

	@EventHandler
	public void itemFrameChange(PlayerItemFrameChangeEvent e) {
		e.setCancelled(true);
	}

	@EventHandler
	public void entityDamageEvent(EntityDamageEvent e) {
		if (e.getEntity() instanceof ArmorStand || e.getEntity() instanceof Minecart)
			e.setCancelled(true);
	}

	@EventHandler
	public void onLivingEntityDamage(EntityDamageEvent e) {
		if (e.getEntity() instanceof Player player) {
			var wrapper = Ioc.resolve(WrappingModule.class).getWrapper(player, InMapPhasePlayerWrapper.class);
			if (wrapper == null)
				return;
			if (wrapper.getParentWrapper().getTeam() == Vi6Team.GUARD) {
				// epsilon value
				e.setDamage(0.01);
			}
		}
	}

	@EventHandler
	public void interactEvent(PlayerInteractEvent e) {
		if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock().getType() == Material.RESPAWN_ANCHOR) {
			e.setCancelled(true);
		}
		if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock().getState() instanceof Container) {
			e.setCancelled(true);
		}
	}

	@EventHandler
	public void endGateway(EntityTeleportEndGatewayEvent e) {
		if (!(e.getEntity() instanceof Player))
			e.setCancelled(true);
	}

	@EventHandler
	public void vehicleDestroyEvent(VehicleDestroyEvent e) {
		e.setCancelled(true);
	}

	//

	public void guardObjectiveSafe(Artefact artefact) {
		var name = artefact.getName();
		if (guardSafeTeam.hasEntry(name))
			return;
		guardSafeTeam.addEntry(name);
		guardScoreboard.getScore(name).setScore(3);
		artefact.getGuardWaypoint().setWaypointColor(Color.GREEN);
	}

	public void guardObjectiveStolen(Artefact artefact) {
		var name = artefact.getName();
		if (guardStolenTeam.hasEntry(name))
			return;
		guardStolenTeam.addEntry(name);
		guardScoreboard.getScore(name).setScore(1);
		artefact.getGuardWaypoint().setWaypointColor(Color.RED);
		if (--unfoundStolenArtefacts == 0) {
			guardUnknownToSafe();
		}
		// guardUpdateCount();
	}

	public void guardObjectiveEscaped(Artefact artefact) {
		var name = artefact.getName();
		if (guardEscapedTeam.hasEntry(name))
			return;
		guardEscapedTeam.addEntry(name);
		guardScoreboard.getScore(name).setScore(0);
		artefact.getGuardWaypoint().setWaypointColor(Color.MAROON);
	}

	public void guardSafeToUnknown() {
		unfoundStolenArtefacts++;
		// guardUpdateCount();
		for (var artefact : map.getArtefacts().values()) {
			if (guardSafeTeam.hasEntry(artefact.getName())) {
				guardObjectiveUnknown(artefact);
			}
		}
	}

	private void guardUnknownToSafe() {
		for (var artefact : map.getArtefacts().values()) {
			if (guardUnknownTeam.hasEntry(artefact.getName())) {
				guardObjectiveSafe(artefact);
			}
		}
	}

	private void guardObjectiveUnknown(Artefact artefact) {
		var name = artefact.getName();
		if (guardUnknownTeam.hasEntry(name))
			return;
		guardUnknownTeam.addEntry(name);
		guardScoreboard.getScore(name).setScore(2);
		artefact.getGuardWaypoint().setWaypointColor(Color.YELLOW);
	}

	/*
	 * private void guardUpdateCount() {
	 * guardScoreboard.getScore(countString).setScore(unfoundStolenArtefacts); }
	 */

	//

	private void thiefObjectiveSafe(Artefact artefact) {
		var name = artefact.getName();
		thiefScoreboard.getScore(name).setScore(3);
		thiefScoreboard.getScore(name).customName(Component.text(name, NamedTextColor.GREEN));
	}

	public void thiefObjectiveStolen(Artefact artefact) {
		var name = artefact.getName();
		thiefScoreboard.getScore(name).setScore(2);
		thiefScoreboard.getScore(name).customName(Component.text(name, NamedTextColor.YELLOW));
		artefact.clearThiefWaypoint();
	}

	public void thiefObjectiveEscaped(Artefact artefact) {
		var name = artefact.getName();
		thiefScoreboard.getScore(name).setScore(1);
		thiefScoreboard.getScore(name).customName(Component.text(name, NamedTextColor.AQUA));
	}

	/**
	 * @return the artefact's score on the thieves' check-list: 3 safe, 2 stolen, 1
	 *         escaped, 0 lost
	 */
	public int getThiefArtefactScore(Artefact artefact) {
		return thiefScoreboard.getScore(artefact.getName()).getScore();
	}

	public void thiefObjectiveLost(Artefact artefact) {
		var name = artefact.getName();
		thiefScoreboard.getScore(name).setScore(0);
		thiefScoreboard.getScore(name).customName(Component.text(name, NamedTextColor.RED));
	}
}
