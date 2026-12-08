package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.BotBrain;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.Vi6Bots;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.status.flag.InvisibilityStatusFlag;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 6.2: a guard bot with a {@link ChaseBrain} engages an inside thief it
 * sees, hits it, and roams again once the fight is over. Epic 6 retro: it
 * ignores a thief hidden from it, and searches a lost thief where it last saw
 * it. Story 7.5: the hit is tested on a thief standing still, and a sprinting
 * guard catches a thief walking away; a walking guard against a walking thief
 * only caught up when the thief zigzagged.
 */
class Vi6ChaseIT {

	/** How far from the guard a thief is placed in sight, in blocks. */
	static final double NEAR = 8;

	/** Ticks the guard may take to engage a thief in sight. */
	private static final int ENGAGE_TICKS = 20;

	/** Ticks the guard is watched not engaging. */
	private static final int IGNORE_TICKS = 60;

	/** Ticks the guard fights in the hit tests. */
	private static final int FIGHT_TICKS = 600;

	/** Ticks a disengage may take once its cause happened. */
	private static final int DISENGAGE_TICKS = 3;

	/** A slot other than the weapon's, selected before the chase. */
	private static final int OTHER_SLOT = 4;

	/**
	 * The roaming seed of the hit tests: the walking thief's areas and the guard's
	 * pick.
	 */
	private static final long ROUTE_SEED = 1;

	/**
	 * How far apart, from the guard, a lost thief's spot and its last seen point
	 * are, in degrees.
	 */
	private static final double HIDDEN_GAP = 45;

	/**
	 * How far a searching guard's yaw may be from its last seen point, in degrees.
	 */
	private static final double LOOK_SLACK = 15;

	/** Where a thief out of reach must be, from the guard, in blocks. */
	private static final double FAR = ChaseBrain.ENGAGE_RANGE + 13;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	static Vi6Bots vi6Bots() {
		return Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
	}

	/** A guard and thieves in infiltration, the thieves at their spawn. */
	record Round(Bot guard, List<Bot> thieves, String spawn) {
	}

	static Round round(int thieves) throws Exception {
		var bots = Vi6TestHooks.spawnBots(1 + thieves);
		var guard = bots.getFirst();
		var thiefBots = bots.subList(1, bots.size());
		Vi6TestHooks.putOnTeams(List.of(guard.player()), thiefBots.stream().map(Bot::player).toList());
		Vi6TestHooks.forceKoths();
		PaperServer.onMain(() -> {
			// Read by the in-map wrappers as they are built: set before the round
			var config = Ioc.resolve(ConfigManager.class).getConfig().game().infiltration();
			config.lostDuration(Duration.ofSeconds(300));
			config.endSpectatorTime(Duration.ofMillis(500));
			return null;
		});
		var spawn = PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit);
		Vi6TestHooks.goToInfiltration(spawn);
		PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
		return new Round(guard, List.copyOf(thiefBots), spawn);
	}

	/**
	 * @return standable feet spots, at block centres, {@code min} to {@code max}
	 *         blocks horizontally from {@code anchor}, out of every exit and
	 *         entrance box (by a block), nearest {@link #NEAR} first; main thread
	 *         only
	 */
	static List<Location> spots(Location anchor, double min, double max) {
		var map = map();
		var avoid = new ArrayList<BoundingBox>();
		map.getExits().values().stream().filter(Objects::nonNull).forEach(b -> avoid.add(b.clone().expand(1)));
		map.getEntrances().values().stream().filter(Objects::nonNull).forEach(e -> {
			avoid.add(e.getEntranceTriggerBox().clone().expand(1));
			avoid.add(e.getBlockingBox().clone().expand(1));
		});
		var origin = anchor.getBlock();
		int radius = (int) Math.ceil(max);
		var found = new ArrayList<Location>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -3; dy <= 3; dy++) {
					var feet = origin.getRelative(dx, dy, dz);
					var spot = feet.getLocation().add(0.5, 0, 0.5);
					double d = Math.hypot(spot.getX() - anchor.getX(), spot.getZ() - anchor.getZ());
					if (d < min || d > max || !Vi6MapSpots.passable(feet)
							|| !Vi6MapSpots.passable(feet.getRelative(BlockFace.UP))
							|| !feet.getRelative(BlockFace.DOWN).getType().isSolid()) {
						continue;
					}
					var head = spot.clone().add(0, 1, 0).toVector();
					if (avoid.stream().anyMatch(b -> b.contains(spot.toVector()) || b.contains(head))) {
						continue;
					}
					found.add(spot);
				}
			}
		}
		found.sort(Comparator
				.comparingDouble(
						(Location l) -> Math.abs(Math.hypot(l.getX() - anchor.getX(), l.getZ() - anchor.getZ()) - NEAR))
				.thenComparingDouble(Location::getX).thenComparingDouble(Location::getY)
				.thenComparingDouble(Location::getZ));
		return found;
	}

	/**
	 * @return whether blocks hide a player's eye at {@code spot} from {@code eye}
	 */
	static boolean blocked(Location eye, Location spot) {
		var to = spot.clone().add(0, 1.62, 0).toVector();
		var direction = to.clone().subtract(eye.toVector());
		double distance = direction.length();
		var hit = eye.getWorld().rayTraceBlocks(eye, direction.normalize(), distance, FluidCollisionMode.NEVER, true);
		return hit != null;
	}

	/**
	 * Places {@code thief} on the first of {@code candidates}, at least 1.5 blocks
	 * from {@code others}, from where the guard sees it, or does not.
	 *
	 * @return where it was placed
	 */
	static Location placeThief(Bot guard, Bot thief, List<Location> candidates, boolean sight, List<Location> others)
			throws Exception {
		var eye = PaperServer.onMain(() -> guard.player().getEyeLocation());
		var misses = new ArrayList<String>();
		int tries = 0;
		for (var candidate : candidates) {
			if (others.stream().anyMatch(o -> o.distance(candidate) < 1.5)) {
				continue;
			}
			if (PaperServer.onMain(() -> blocked(eye, candidate)) == sight) {
				continue;
			}
			if (++tries > 40) {
				break;
			}
			Vi6TestHooks.place(thief.player(), candidate);
			var seen = PaperServer.onMain(() -> guard.player().hasLineOfSight(thief.player()));
			var at = PaperServer.onMain(() -> thief.player().getLocation());
			if (seen == sight && at.distance(candidate) < 0.5) {
				return candidate;
			}
			misses.add(candidate.toVector() + " seen " + seen + " at " + at.toVector());
		}
		throw new IllegalStateException("no spot for " + thief.name() + (sight ? " in" : " out of")
				+ " the guard's sight among " + candidates.size() + ", guard eye " + eye.toVector() + ", tried "
				+ misses.subList(0, Math.min(5, misses.size())));
	}

	static Location guardAnchor(Round round) throws Exception {
		return PaperServer.onMain(() -> round.guard().player().getLocation());
	}

	/** Selects another slot than the weapon's. */
	private static void selectOtherSlot(Bot guard) throws Exception {
		PaperServer.onMain(() -> {
			guard.setSlot(OTHER_SLOT);
			return null;
		});
		PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
		PaperServer.onMain(() -> {
			assertEquals(OTHER_SLOT, guard.player().getInventory().getHeldItemSlot(), "slot before the chase");
			return null;
		});
	}

	/** Gives the bot a new chase brain; main thread only. */
	static ChaseBrain install(Bot bot) {
		var chase = vi6Bots().chaseBrain();
		vi6Bots().setBrain(bot, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, chase));
		return chase;
	}

	/**
	 * Gives the guard a chase brain, after selecting another slot than its weapon.
	 */
	private static ChaseBrain chaseWith(Bot guard) throws Exception {
		selectOtherSlot(guard);
		return PaperServer.onMain(() -> install(guard));
	}

	/** A guard engaged on one inside, idle thief, placed in its sight. */
	private record Fight(Round round, Bot thief, ChaseBrain chase) {
	}

	/**
	 * @param entering
	 *            how many more thieves stay entering, at their spawn
	 */
	private static Fight fight(int entering) throws Exception {
		var round = round(1 + entering);
		var thief = round.thieves().getFirst();
		enterMap(thief, round.spawn());
		placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)), true,
				List.of());
		var chase = chaseWith(round.guard());
		PaperServer.awaitUntil(() -> chase.target() != null, ENGAGE_TICKS);
		PaperServer.onMain(() -> {
			assertSame(thief.player(), chase.target(), "target");
			return null;
		});
		return new Fight(round, thief, chase);
	}

	/** Records every entity damage: damager and victim names. */
	static final class Hits implements Listener {

		final ConcurrentLinkedQueue<String> hits = new ConcurrentLinkedQueue<>();

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onDamage(EntityDamageByEntityEvent event) {
			hits.add(Bukkit.getCurrentTick() + ":" + event.getDamager().getName() + ">" + event.getEntity().getName());
		}

		long count(Player from, Player to) {
			return hits.stream().filter(h -> h.endsWith(":" + from.getName() + ">" + to.getName())).count();
		}
	}

	@Test
	void aGuardEngagesAnInsideThiefInSightAndHitsIt() throws Exception {
		// The thief stands still: the guard must reach and hit it
		fight(() -> new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, PhaseBrain.IDLE), Pace.WALK);
	}

	@Test
	void aSprintingGuardCatchesAWalkingThief() throws Exception {
		// The thief keeps walking and never flees, as a human might: a roaming brain,
		// not a chase brain. Sprinting, the guard is faster and must catch it
		fight(() -> new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, vi6Bots().roamingBrain()), Pace.SPRINT);
	}

	/**
	 * Places a thief with the brain {@code thiefBrain} makes (on the main thread,
	 * after the roaming seed) in the guard's sight, near; the guard, its walker at
	 * {@code guardPace}, engages it, retreats toward an exit, takes its weapon and
	 * hits the thief within {@link #FIGHT_TICKS}, and the thief never hits back.
	 */
	private static void fight(Supplier<BotBrain> thiefBrain, Pace guardPace) throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			selectOtherSlot(round.guard());
			var hits = new Hits();
			var chase = PaperServer.onMain(() -> {
				Bukkit.getPluginManager().registerEvents(hits, JavaPlugin.getPlugin(Vi6Main.class));
				// Roaming draws depend on walk timing: the seed fixes where the route starts
				vi6Bots().seedRandom(ROUTE_SEED);
				vi6Bots().setBrain(thief, thiefBrain.get());
				var installed = install(round.guard());
				installed.roaming().walker(round.guard()).setPace(guardPace);
				return installed;
			});
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			var trace = new ArrayList<String>();
			int[] lost = {0};
			var tracer = watch(() -> {
				if (chase.targetLost()) {
					lost[0]++;
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": d "
							+ String.format("%.1f", guardPlayer.getLocation().distance(thiefPlayer.getLocation()))
							+ " target " + (chase.target() != null) + " walker "
							+ chase.roaming().walker(round.guard()).getStatus() + " sight "
							+ guardPlayer.hasLineOfSight(thiefPlayer) + " lost so far " + lost[0]);
				}
			});
			try {
				int start = PaperServer.onMain(Bukkit::getCurrentTick);
				PaperServer.awaitUntil(() -> chase.target() != null, ENGAGE_TICKS);
				PaperServer.onMain(() -> {
					assertSame(thiefPlayer, chase.target(), "target");
					var retreat = chase.retreat();
					assertNotNull(retreat, "no retreat point");
					assertTrue(
							map().getExits().values().stream()
									.anyMatch(b -> b.clone().expand(0.01).contains(retreat.toVector())),
							"the retreat point " + retreat.toVector() + " is in no exit");
					return null;
				});
				PaperServer.awaitUntil(() -> guardPlayer.getInventory().getHeldItemSlot() == ChaseBrain.WEAPON_SLOT,
						ENGAGE_TICKS);
				int elapsed = PaperServer.onMain(Bukkit::getCurrentTick) - start;
				PaperServer.awaitTicks(Math.max(1, FIGHT_TICKS - elapsed));
			} finally {
				PaperServer.onMain(() -> {
					HandlerList.unregisterAll(hits);
					return null;
				});
				cancel(tracer);
			}
			assertTrue(hits.count(guardPlayer, thiefPlayer) >= 1,
					"the guard never hit the thief: " + hits.hits + String.join(" | ", trace));
			assertEquals(0, hits.count(thiefPlayer, guardPlayer), "the thief hit the guard: " + hits.hits);
			assertCleanLog(capture);
		}
	}

	@Test
	void theSameSeedPicksTheSameOfTwoThieves() throws Exception {
		var first = pickOfTwo(42);
		Vi6TestHooks.reset();
		var second = pickOfTwo(42);
		assertEquals(first, second, "the guard picked another thief with the same seed");
	}

	/** @return the name of the thief the guard engaged among two in its sight */
	private static String pickOfTwo(long seed) throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(2);
			var placed = new ArrayList<Location>();
			for (var thief : round.thieves()) {
				enterMap(thief, round.spawn());
				placed.add(placeThief(round.guard(), thief,
						PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 2, NEAR + 2)), true, placed));
			}
			var guard = round.guard();
			PaperServer.onMain(() -> {
				for (var thief : round.thieves()) {
					assertTrue(guard.player().hasLineOfSight(thief.player()), thief.name() + " out of sight");
					assertEquals(InMapState.INSIDE, inMapWrapper(thief.player()).getState(), thief.name());
				}
				return null;
			});
			var chase = PaperServer.onMain(() -> {
				vi6Bots().seedRandom(seed);
				return install(guard);
			});
			PaperServer.awaitUntil(() -> chase.target() != null, ENGAGE_TICKS);
			var name = PaperServer.onMain(() -> Objects.requireNonNull(chase.target()).getName());
			assertCleanLog(capture);
			return name;
		}
	}

	@Test
	void aGuardIgnoresAThiefStillEntering() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			PaperServer.onMain(() -> {
				assertEquals(InMapState.ENTERING, inMapWrapper(thief.player()).getState(), "thief state");
				return null;
			});
			var chase = chaseWith(round.guard());
			var engaged = new String[1];
			var watcher = watch(() -> {
				if (chase.target() != null && engaged[0] == null) {
					engaged[0] = "engaged " + chase.target().getName() + " at tick " + Bukkit.getCurrentTick();
				}
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(engaged[0], "the guard engaged an entering thief");
			assertCleanLog(capture);
		}
	}

	/**
	 * @return the standable spot of {@code box}, as {@code RoamAreas.standableSpot}
	 *         finds it, or {@code null} without one; main thread only
	 */
	static @Nullable Location exitSpot(World world, BoundingBox box) {
		var centre = box.getCenter();
		var columns = new ArrayList<int[]>();
		for (int x = (int) Math.floor(box.getMinX()); x < box.getMaxX(); x++) {
			for (int z = (int) Math.floor(box.getMinZ()); z < box.getMaxZ(); z++) {
				double cx = x + 0.5;
				double cz = z + 0.5;
				if (cx >= box.getMinX() && cx < box.getMaxX() && cz >= box.getMinZ() && cz < box.getMaxZ()) {
					columns.add(new int[]{x, z});
				}
			}
		}
		columns.sort(Comparator
				.comparingDouble(
						(int[] c) -> Math.pow(c[0] + 0.5 - centre.getX(), 2) + Math.pow(c[1] + 0.5 - centre.getZ(), 2))
				.thenComparingInt(c -> c[0]).thenComparingInt(c -> c[1]));
		for (var column : columns) {
			for (int y = (int) Math.ceil(box.getMinY()); y < box.getMaxY(); y++) {
				var feet = world.getBlockAt(column[0], y, column[1]);
				if (feet.getRelative(BlockFace.DOWN).getType().isSolid() && Vi6MapSpots.passable(feet)
						&& Vi6MapSpots.passable(feet.getRelative(BlockFace.UP))) {
					return new Location(world, column[0] + 0.5, y, column[1] + 0.5);
				}
			}
		}
		return null;
	}

	/**
	 * @return the name of the exit whose spot is nearest {@code from}, ties by
	 *         name, among the exits with a spot; main thread only
	 */
	static String nearestExit(Location from) {
		var world = game().getWorld();
		String nearest = null;
		double best = Double.POSITIVE_INFINITY;
		var names = new ArrayList<>(map().getExits().keySet());
		names.sort(Comparator.naturalOrder());
		for (var name : names) {
			var spot = exitSpot(world, map().getExits().get(name));
			if (spot == null) {
				continue;
			}
			double d = spot.distanceSquared(from);
			if (d < best) {
				best = d;
				nearest = name;
			}
		}
		return Objects.requireNonNull(nearest, "the map has no exit");
	}

	static Location spotOf(String exit) {
		return Objects.requireNonNull(exitSpot(game().getWorld(), map().getExits().get(exit)), "no spot in " + exit);
	}

	@Test
	void theRetreatIsTheExitNearestTheThiefRePickedAsItMoves() throws Exception {
		try (var capture = new LogCapture()) {
			var fight = fight(0);
			var chase = fight.chase();
			var thief = fight.thief().player();
			var first = PaperServer.onMain(() -> {
				var exit = nearestExit(thief.getLocation());
				assertEquals(spotOf(exit), chase.retreat(), "retreat point, nearest exit " + exit);
				return exit;
			});
			// Near another exit, out of every exit box: the thief stays inside
			var moveTo = PaperServer.onMain(() -> {
				var names = new ArrayList<>(map().getExits().keySet());
				names.sort(Comparator.naturalOrder());
				for (var name : names) {
					if (name.equals(first)) {
						continue;
					}
					for (var spot : spots(spotOf(name), 1.5, 6)) {
						if (name.equals(nearestExit(spot))) {
							return spot;
						}
					}
				}
				throw new IllegalStateException("no spot near an exit other than " + first);
			});
			Vi6TestHooks.place(thief, moveTo);
			// The retreat follows the thief only in sight: a guard that lost it searches
			var guardAt = PaperServer.onMain(() -> spots(moveTo, 2, 5).stream()
					.filter(s -> !blocked(s.clone().add(0, 1.62, 0), moveTo)).findFirst()
					.orElseThrow(() -> new IllegalStateException("no spot in sight of " + moveTo.toVector())));
			Vi6TestHooks.place(fight.round().guard().player(), guardAt);
			var second = PaperServer.onMain(() -> {
				assertEquals(InMapState.INSIDE, inMapWrapper(thief).getState(), "thief state");
				assertFalse(inMapWrapper(thief).hasLeft(), "the thief left");
				return nearestExit(thief.getLocation());
			});
			assertFalse(first.equals(second), "the thief is still nearest " + first);
			PaperServer.awaitUntil(() -> spotOf(second).equals(chase.retreat()), DISENGAGE_TICKS);
			assertCleanLog(capture);
		}
	}

	/**
	 * Places the guard, then the thief in its sight beyond range: from the guard's
	 * spawn, else from another guard spawn or an artefact spot, the first with a
	 * long enough view.
	 */
	static void placeBeyondRange(Bot guard, Bot thief) throws Exception {
		var anchors = PaperServer.onMain(() -> {
			var list = new ArrayList<Location>();
			list.add(guard.player().getLocation());
			list.addAll(Vi6TestHooks.guardSpawns());
			map().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey())
					.forEach(e -> list.add(Vi6MapSpots.standableSpot(e.getValue().getBoundingBox(), null)));
			return list;
		});
		var failures = new ArrayList<String>();
		for (var anchor : anchors) {
			Vi6TestHooks.place(guard.player(), anchor);
			try {
				placeThief(guard, thief,
						PaperServer
								.onMain(() -> spots(anchor, ChaseBrain.ENGAGE_RANGE + 2, ChaseBrain.ENGAGE_RANGE + 6)),
						true, List.of());
				return;
			} catch (IllegalStateException e) {
				failures.add(e.getMessage());
			}
		}
		throw new IllegalStateException("no view beyond range: " + failures);
	}

	@Test
	void aGuardIgnoresAThiefInSightBeyondRange() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeBeyondRange(round.guard(), thief);
			var chase = chaseWith(round.guard());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			// The guard roams meanwhile: it may come within range, and engage only then
			// (half a block of slack: the brain ticks at another point of the tick)
			int[] farTicks = {0};
			var wasEngaged = new boolean[1];
			var engaged = new String[1];
			var watcher = watch(() -> {
				boolean now = chase.target() != null;
				boolean starts = now && !wasEngaged[0];
				wasEngaged[0] = now;
				if (guardPlayer.getLocation().distance(thiefPlayer.getLocation()) <= ChaseBrain.ENGAGE_RANGE + 0.5) {
					return;
				}
				farTicks[0]++;
				if (starts && engaged[0] == null) {
					engaged[0] = "engaged at tick " + Bukkit.getCurrentTick() + " beyond range";
				}
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(engaged[0], "the guard engaged a thief beyond range");
			assertTrue(farTicks[0] >= 10, "only " + farTicks[0] + " ticks with the thief beyond range");
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardIgnoresAThiefBehindAWall() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief,
					PaperServer.onMain(() -> spots(guardAnchor(round), 3, ChaseBrain.ENGAGE_RANGE - 2)), false,
					List.of());
			var chase = chaseWith(round.guard());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			// The guard roams meanwhile: it may come into sight, and engage only then
			var sightSeen = new boolean[1];
			int[] blindTicks = {0};
			var engaged = new String[1];
			var watcher = watch(() -> {
				sightSeen[0] |= guardPlayer.hasLineOfSight(thiefPlayer);
				if (chase.target() != null) {
					if (!sightSeen[0] && engaged[0] == null) {
						engaged[0] = "engaged at tick " + Bukkit.getCurrentTick() + " with the thief never in sight";
					}
				} else if (!sightSeen[0]) {
					blindTicks[0]++;
				}
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(engaged[0], "the guard engaged a thief behind a wall");
			assertTrue(blindTicks[0] >= 10, "only " + blindTicks[0] + " ticks with the thief out of sight");
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardIgnoresAnInvisibleThiefInSightAndRange() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			try {
				PaperServer.onMain(() -> {
					// As an invisibility tool does: Vi6 hides the thief from the guards
					InvisibilityStatusFlag.get().addFlag(thiefPlayer);
					assertFalse(guardPlayer.canSee(thiefPlayer), "the invisible thief is shown to the guard");
					return null;
				});
				var chase = chaseWith(round.guard());
				// The guard roams meanwhile: the thief may leave its sight or range
				int[] hiddenTicks = {0};
				var engaged = new String[1];
				var watcher = watch(() -> {
					if (guardPlayer.hasLineOfSight(thiefPlayer) && guardPlayer.getLocation()
							.distance(thiefPlayer.getLocation()) <= ChaseBrain.ENGAGE_RANGE) {
						hiddenTicks[0]++;
					}
					if (chase.target() != null && engaged[0] == null) {
						engaged[0] = "engaged " + chase.target().getName() + " at tick " + Bukkit.getCurrentTick();
					}
				});
				try {
					PaperServer.awaitTicks(IGNORE_TICKS);
				} finally {
					cancel(watcher);
				}
				assertNull(engaged[0], "the guard engaged an invisible thief");
				assertTrue(hiddenTicks[0] >= 10,
						"only " + hiddenTicks[0] + " ticks with the invisible thief in sight and range");
			} finally {
				PaperServer.onMain(() -> {
					InvisibilityStatusFlag.get().removeFlag(thiefPlayer);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	/**
	 * @return the yaw, in degrees, of a look from {@code from} toward {@code to}
	 */
	private static double yaw(Location from, Location to) {
		return Math.toDegrees(Math.atan2(-(to.getX() - from.getX()), to.getZ() - from.getZ()));
	}

	/** @return the angle between two yaws, in degrees, 0 to 180 */
	private static double yawGap(double a, double b) {
		double gap = Math.abs(a - b) % 360;
		return gap > 180 ? 360 - gap : gap;
	}

	@Test
	void aGuardSearchesALostThiefWhereItLastSawIt() throws Exception {
		try (var capture = new LogCapture()) {
			var fight = fight(0);
			var chase = fight.chase();
			var guard = fight.round().guard();
			var guardPlayer = guard.player();
			var thief = fight.thief();
			var thiefPlayer = thief.player();
			// Behind a wall, from the guard and from where it saw the thief, in range,
			// and in another direction than that point: following the live thief shows
			var candidates = PaperServer.onMain(() -> {
				var from = guardPlayer.getLocation();
				var seenAt = thiefPlayer.getLocation();
				var seenEye = seenAt.clone().add(0, guardPlayer.getEyeHeight(), 0);
				return spots(from, 3, ChaseBrain.ENGAGE_RANGE - 2).stream()
						.filter(s -> yawGap(yaw(from, s), yaw(from, seenAt)) >= HIDDEN_GAP && blocked(seenEye, s))
						.toList();
			});
			var watched = new ArrayList<String>();
			int[] samples = {0};
			int[] apart = {0};
			double[] closest = {Double.POSITIVE_INFINITY};
			var watcher = watch(() -> {
				var seen = chase.lastSeen();
				if (!chase.targetLost() || seen == null) {
					return;
				}
				var at = guardPlayer.getLocation();
				closest[0] = Math.min(closest[0], Math.hypot(seen.getX() - at.getX(), seen.getZ() - at.getZ()));
				if (Math.hypot(seen.getX() - at.getX(), seen.getZ() - at.getZ()) < 2) {
					// Too close for a yaw to mean anything
					return;
				}
				double toSeen = yawGap(at.getYaw(), yaw(at, seen));
				double toLive = yawGap(at.getYaw(), yaw(at, thiefPlayer.getLocation()));
				samples[0]++;
				if (toSeen <= LOOK_SLACK && toLive > 2 * LOOK_SLACK) {
					apart[0]++;
				}
				if (toSeen > LOOK_SLACK && watched.size() < 10) {
					watched.add(Bukkit.getCurrentTick() + ": g " + at.toVector() + " yaw " + at.getYaw() + " seen "
							+ seen.toVector() + " (" + toSeen + "°) live " + thiefPlayer.getLocation().toVector() + " ("
							+ toLive + "°)");
				}
			});
			try {
				placeThief(guard, thief, candidates, false, List.of());
				PaperServer.awaitUntil(chase::targetLost, DISENGAGE_TICKS);
				// Long enough to walk there, short of giving the thief up
				PaperServer.awaitTicks(ChaseBrain.LOSE_TICKS - 10);
			} finally {
				cancel(watcher);
			}
			// The first lost ticks may still show the controller's look
			assertTrue(watched.size() <= 2, "the guard looks elsewhere than where it saw the thief: " + watched);
			assertTrue(samples[0] >= 5, "only " + samples[0] + " lost ticks away from the last seen point");
			assertTrue(apart[0] >= 3,
					"only " + apart[0] + " ticks looking at the last seen point, away from the thief");
			// The controller's last goal is a block from the thief, toward its exit
			assertTrue(closest[0] <= 2.5, "the guard never reached where it saw the thief, closest " + closest[0]);
			PaperServer.onMain(() -> {
				var seen = chase.lastSeen();
				assertNotNull(seen, "the guard gave its target up");
				assertTrue(seen.distance(thiefPlayer.getLocation()) >= 2,
						"the last seen point follows the thief: " + seen.toVector());
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardRoamsAgainOnceItsTargetDies() throws Exception {
		try (var capture = new LogCapture()) {
			// A second thief, still entering, keeps the round going
			var fight = fight(1);
			var chase = fight.chase();
			var thief = fight.thief().player();
			int picksBefore = PaperServer.onMain(() -> {
				int picks = chase.roaming().goalsPicked();
				thief.setHealth(0);
				return picks;
			});
			PaperServer.awaitUntil(() -> chase.target() == null, DISENGAGE_TICKS);
			PaperServer.awaitUntil(() -> chase.roaming().goalsPicked() > picksBefore, DISENGAGE_TICKS);
			PaperServer.onMain(() -> {
				assertTrue(thief.getGameMode() == GameMode.SPECTATOR || inMapWrapper(thief).hasLeft(),
						"the thief is still in play");
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseInMap.class), "the round ended");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardGivesUpAThiefLostForLoseTicks() throws Exception {
		try (var capture = new LogCapture()) {
			var fight = fight(0);
			var chase = fight.chase();
			var thief = fight.thief();
			var far = PaperServer.onMain(() -> {
				var from = fight.round().guard().player().getLocation();
				var candidates = new ArrayList<Location>();
				candidates.addAll(Vi6TestHooks.guardSpawns());
				map().getArtefacts().values()
						.forEach(a -> candidates.add(Vi6MapSpots.standableSpot(a.getBoundingBox(), null)));
				var farthest = candidates.stream().max(Comparator.comparingDouble(l -> l.distance(from))).orElseThrow();
				assertTrue(farthest.distance(from) >= FAR,
						"no spot " + FAR + " blocks from the guard, farthest " + farthest.distance(from));
				return farthest;
			});
			int[] lostAt = {-1};
			int[] droppedAt = {-1};
			var watcher = watch(() -> {
				if (droppedAt[0] < 0 && lostAt[0] >= 0 && chase.target() == null) {
					droppedAt[0] = Bukkit.getCurrentTick();
				}
			});
			try {
				PaperServer.onMain(() -> {
					assertTrue(thief.player().teleport(far), "teleport refused");
					lostAt[0] = Bukkit.getCurrentTick();
					return null;
				});
				PaperServer.awaitUntil(() -> droppedAt[0] >= 0, ChaseBrain.LOSE_TICKS + 20);
			} finally {
				cancel(watcher);
			}
			int lostFor = droppedAt[0] - lostAt[0];
			assertTrue(lostFor >= ChaseBrain.LOSE_TICKS - 2 && lostFor <= ChaseBrain.LOSE_TICKS + 5,
					"dropped after " + lostFor + " ticks, expected about " + ChaseBrain.LOSE_TICKS);
			PaperServer.onMain(() -> {
				assertEquals(InMapState.INSIDE, inMapWrapper(thief.player()).getState(), "thief state");
				assertNotNull(chase.roaming().goal(), "the guard does not roam again");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardStopsWhenThePhaseEnds() throws Exception {
		try (var capture = new LogCapture()) {
			var fight = fight(0);
			var chase = fight.chase();
			var guard = fight.round().guard();
			PaperServer.onMain(() -> {
				game().getPhaseMachine().goTo(Vi6PhaseLobby.class, null);
				return null;
			});
			PaperServer.awaitUntil(() -> chase.target() == null, DISENGAGE_TICKS);
			PaperServer.onMain(() -> {
				assertEquals(WalkStatus.IDLE, chase.roaming().walker(guard).getStatus(), "walker status");
				assertNull(chase.roaming().goal(), "roaming goal");
				assertFalse(guard.isForward(), "forward still held");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	static BukkitTask watch(Runnable sample) throws Exception {
		return PaperServer
				.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), sample, 0, 1));
	}

	static void cancel(BukkitTask task) throws Exception {
		PaperServer.onMain(() -> {
			task.cancel();
			return null;
		});
	}
}
