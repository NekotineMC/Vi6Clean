package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6Fights.NEAR;
import static fr.nekotine.vi6clean.it.Vi6Fights.blocked;
import static fr.nekotine.vi6clean.it.Vi6Fights.cancel;
import static fr.nekotine.vi6clean.it.Vi6Fights.exitSpots;
import static fr.nekotine.vi6clean.it.Vi6Fights.guardAnchor;
import static fr.nekotine.vi6clean.it.Vi6Fights.install;
import static fr.nekotine.vi6clean.it.Vi6Fights.nearestExit;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeBeyondRange;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeThief;
import static fr.nekotine.vi6clean.it.Vi6Fights.round;
import static fr.nekotine.vi6clean.it.Vi6Fights.spots;
import static fr.nekotine.vi6clean.it.Vi6Fights.watch;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.BotBrain;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.GuardBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6Fights.Hits;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.status.flag.InvisibilityStatusFlag;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * A guard bot with a {@link ChaseBrain} engages an inside thief it sees, hits
 * it, and roams again once the fight is over. It ignores a thief hidden from
 * it, and searches a lost thief where it last saw it. The hit is tested on a
 * thief standing still, and a guard catches a thief walking away. The guard's
 * walker is at its fastest pace while it fights or searches. A searching guard
 * walks to the floor below a thief lost mid-air, and drops a thief it sees but
 * cannot reach. The guard keeps its fastest pace once it roams again.
 */
class Vi6ChaseIT {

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

	/**
	 * How far from the guard a lost thief must be, in blocks: out of range even if
	 * the guard ran straight at it, under 0.4 block a tick, until it gives up.
	 */
	private static final double FAR = GuardBrain.ENGAGE_RANGE + GuardBrain.LOSE_TICKS * 0.4;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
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

	/**
	 * Gives the guard a chase brain, after selecting another slot than its weapon.
	 */
	private static ChaseBrain chaseWith(Bot guard) throws Exception {
		selectOtherSlot(guard);
		return PaperServer.onMain(() -> install(guard));
	}

	/** A guard engaged on one inside, idle thief, placed in its sight. */
	private record Fight(Vi6Fights.Round round, Bot thief, ChaseBrain chase) {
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
		PaperServer.awaitUntil(() -> chase.guard().target() != null, ENGAGE_TICKS);
		PaperServer.onMain(() -> {
			assertSame(thief.player(), chase.guard().target(), "target");
			assertEquals(Pace.FASTEST, chase.roaming().walker(round.guard()).getPace(), "pace once engaged");
			return null;
		});
		return new Fight(round, thief, chase);
	}

	@Test
	void aGuardEngagesAnInsideThiefInSightAndHitsIt() throws Exception {
		// The thief stands still: the guard must reach and hit it
		fight(() -> new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, PhaseBrain.IDLE));
	}

	@Test
	void aGuardCatchesAWalkingThief() throws Exception {
		// The thief keeps walking and never flees, as a human might: a roaming brain,
		// not a chase brain. At its fastest pace, the guard is faster and must catch it
		fight(() -> new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, vi6Bots().roamingBrain()));
	}

	/**
	 * Places a thief with the brain {@code thiefBrain} makes (on the main thread,
	 * after the roaming seed) in the guard's sight, near; the guard engages it, its
	 * walker at {@link Pace#FASTEST} on every tick it has a target, retreats toward
	 * an exit, takes its weapon and hits the thief within {@link #FIGHT_TICKS}, and
	 * the thief never hits back.
	 */
	private static void fight(Supplier<BotBrain> thiefBrain) throws Exception {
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
				return install(round.guard());
			});
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			var trace = new ArrayList<String>();
			int[] lost = {0};
			var offPace = new String[1];
			var sprinted = new boolean[1];
			var tracer = watch(() -> {
				sprinted[0] |= chase.guard().target() != null && guardPlayer.isSprinting();
				if (chase.guard().targetLost()) {
					lost[0]++;
				}
				var pace = chase.roaming().walker(round.guard()).getPace();
				if (chase.guard().target() != null && pace != Pace.FASTEST && offPace[0] == null) {
					offPace[0] = pace + " at tick " + Bukkit.getCurrentTick()
							+ (chase.guard().targetLost() ? ", searching" : "");
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": d "
							+ String.format("%.1f", guardPlayer.getLocation().distance(thiefPlayer.getLocation()))
							+ " target " + (chase.guard().target() != null) + " walker "
							+ chase.roaming().walker(round.guard()).getStatus() + " sight "
							+ guardPlayer.hasLineOfSight(thiefPlayer) + " lost so far " + lost[0]);
				}
			});
			try {
				int start = PaperServer.onMain(Bukkit::getCurrentTick);
				PaperServer.awaitUntil(() -> chase.guard().target() != null, ENGAGE_TICKS);
				PaperServer.onMain(() -> {
					assertSame(thiefPlayer, chase.guard().target(), "target");
					var retreat = chase.guard().retreat();
					assertNotNull(retreat, "no retreat point");
					assertTrue(
							map().getExits().values().stream()
									.anyMatch(b -> b.clone().expand(0.01).contains(retreat.toVector())),
							"the retreat point " + retreat.toVector() + " is in no exit");
					return null;
				});
				PaperServer.awaitUntil(() -> guardPlayer.getInventory().getHeldItemSlot() == GuardBrain.WEAPON_SLOT,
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
			assertNull(offPace[0], "the engaged guard's walker is not at its fastest pace");
			assertTrue(sprinted[0], "the guard never sprinted while it had a target: " + String.join(" | ", trace));
			assertCleanLog(capture);
		}
	}

	@Test
	void theSeedPicksOneOfTwoThieves() throws Exception {
		assertEquals("Hook_3", pickOfTwo(42), "seed 42");
		Vi6TestHooks.reset();
		assertEquals("Hook_3", pickOfTwo(42), "seed 42 again");
		Vi6TestHooks.reset();
		assertEquals("Hook_2", pickOfTwo(-1), "seed -1");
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
			PaperServer.awaitUntil(() -> chase.guard().target() != null, ENGAGE_TICKS);
			var name = PaperServer.onMain(() -> Objects.requireNonNull(chase.guard().target()).getName());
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
				if (chase.guard().target() != null && engaged[0] == null) {
					engaged[0] = "engaged " + chase.guard().target().getName() + " at tick " + Bukkit.getCurrentTick();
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

	@Test
	void theRetreatIsTheExitNearestTheThiefRePickedAsItMoves() throws Exception {
		try (var capture = new LogCapture()) {
			var fight = fight(0);
			var chase = fight.chase();
			var thief = fight.thief().player();
			var first = PaperServer.onMain(() -> {
				var exit = nearestExit(thief.getLocation());
				assertEquals(exit.location(), chase.guard().retreat(), "retreat point, nearest exit " + exit.exit());
				return exit;
			});
			// Near another exit, out of every exit box: the thief stays inside
			var moveTo = PaperServer.onMain(() -> {
				for (var exit : exitSpots()) {
					if (exit.equals(first)) {
						continue;
					}
					for (var spot : spots(exit.location(), 1.5, 6)) {
						if (exit.equals(nearestExit(spot))) {
							return spot;
						}
					}
				}
				throw new IllegalStateException("no spot near an exit other than " + first.exit());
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
			assertFalse(first.equals(second), "the thief is still nearest " + first.exit());
			PaperServer.awaitUntil(() -> second.location().equals(chase.guard().retreat()), DISENGAGE_TICKS);
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardIgnoresAThiefInSightBeyondRange() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeBeyondRange(round.guard(), thief);
			selectOtherSlot(round.guard());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			// The guard roams meanwhile: it may come within range, and engage only then
			// (half a block of slack: the brain ticks at another point of the tick)
			int[] farTicks = {0};
			var wasEngaged = new boolean[1];
			var engaged = new String[1];
			// Watched from the brain's first tick on
			var watcher = PaperServer.onMain(() -> {
				var chase = install(round.guard());
				return watch(() -> {
					boolean now = chase.guard().target() != null;
					boolean starts = now && !wasEngaged[0];
					wasEngaged[0] = now;
					if (guardPlayer.getLocation().distance(thiefPlayer.getLocation()) <= GuardBrain.ENGAGE_RANGE
							+ 0.5) {
						return;
					}
					farTicks[0]++;
					if (starts && engaged[0] == null) {
						engaged[0] = "engaged at tick " + Bukkit.getCurrentTick() + " beyond range";
					}
				});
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
					PaperServer.onMain(() -> spots(guardAnchor(round), 3, GuardBrain.ENGAGE_RANGE - 2)), false,
					List.of());
			selectOtherSlot(round.guard());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			// The guard roams meanwhile: it may come into sight, and engage only then
			var sightSeen = new boolean[1];
			int[] blindTicks = {0};
			var engaged = new String[1];
			// Watched from the brain's first tick on
			var watcher = PaperServer.onMain(() -> {
				var chase = install(round.guard());
				return watch(() -> {
					sightSeen[0] |= guardPlayer.hasLineOfSight(thiefPlayer);
					if (chase.guard().target() != null) {
						if (!sightSeen[0] && engaged[0] == null) {
							engaged[0] = "engaged at tick " + Bukkit.getCurrentTick()
									+ " with the thief never in sight";
						}
					} else if (!sightSeen[0]) {
						blindTicks[0]++;
					}
				});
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
							.distance(thiefPlayer.getLocation()) <= GuardBrain.ENGAGE_RANGE) {
						hiddenTicks[0]++;
					}
					if (chase.guard().target() != null && engaged[0] == null) {
						engaged[0] = "engaged " + chase.guard().target().getName() + " at tick "
								+ Bukkit.getCurrentTick();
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
				return spots(from, 3, GuardBrain.ENGAGE_RANGE - 2).stream()
						.filter(s -> yawGap(yaw(from, s), yaw(from, seenAt)) >= HIDDEN_GAP && blocked(seenEye, s))
						.toList();
			});
			var watched = new ArrayList<String>();
			int[] samples = {0};
			int[] apart = {0};
			var offPace = new String[1];
			double[] closest = {Double.POSITIVE_INFINITY};
			// On the last tick the thief was still searched for: this thread may wake up
			// after the guard gave it up
			double[] fromLive = {0};
			var watcher = watch(() -> {
				var seen = chase.guard().lastSeen();
				if (!chase.guard().targetLost() || seen == null) {
					return;
				}
				if (chase.roaming().walker(guard).getPace() != Pace.FASTEST && offPace[0] == null) {
					offPace[0] = chase.roaming().walker(guard).getPace() + " at tick " + Bukkit.getCurrentTick();
				}
				fromLive[0] = seen.distance(thiefPlayer.getLocation());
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
				PaperServer.awaitUntil(chase.guard()::targetLost, DISENGAGE_TICKS);
				// Long enough to walk there, short of giving the thief up
				PaperServer.awaitTicks(GuardBrain.LOSE_TICKS - 10);
			} finally {
				cancel(watcher);
			}
			assertNull(offPace[0], "the searching guard's walker is not at its fastest pace");
			// The first lost ticks may still show the controller's look
			assertTrue(watched.size() <= 2, "the guard looks elsewhere than where it saw the thief: " + watched);
			assertTrue(samples[0] >= 5, "only " + samples[0] + " lost ticks away from the last seen point");
			assertTrue(apart[0] >= 3,
					"only " + apart[0] + " ticks looking at the last seen point, away from the thief");
			// The controller's last goal is a block from the thief, toward its exit
			assertTrue(closest[0] <= 2.5, "the guard never reached where it saw the thief, closest " + closest[0]);
			assertTrue(fromLive[0] >= 2, "the last seen point follows the thief, " + fromLive[0] + " from it");
			assertCleanLog(capture);
		}
	}

	/** Half the width of the test platform, rim included, in blocks. */
	private static final int PLATFORM_HALF = 8;

	/**
	 * Builds a flat stone platform above the map, over {@code near}: a floor
	 * {@code 2 * PLATFORM_HALF + 1} blocks wide with a 2-high rim, so no bot walks
	 * off it, saving every block it changes in {@code saved}; main thread only. The
	 * map's own clutter (slabs, low ceilings) would make the shapes built on it
	 * depend on where they stand.
	 *
	 * @return the feet location at the platform's centre block
	 */
	private static Location platform(Location near, Map<Block, BlockData> saved) {
		var world = near.getWorld();
		int cx = near.getBlockX();
		int cz = near.getBlockZ();
		int top = world.getMinHeight();
		for (int dx = -PLATFORM_HALF - 2; dx <= PLATFORM_HALF + 2; dx++) {
			for (int dz = -PLATFORM_HALF - 2; dz <= PLATFORM_HALF + 2; dz++) {
				top = Math.max(top, world.getHighestBlockYAt(cx + dx, cz + dz));
			}
		}
		int y = top + 3;
		for (int dx = -PLATFORM_HALF; dx <= PLATFORM_HALF; dx++) {
			for (int dz = -PLATFORM_HALF; dz <= PLATFORM_HALF; dz++) {
				set(world.getBlockAt(cx + dx, y, cz + dz), Material.STONE, saved);
				if (Math.abs(dx) == PLATFORM_HALF || Math.abs(dz) == PLATFORM_HALF) {
					set(world.getBlockAt(cx + dx, y + 1, cz + dz), Material.STONE, saved);
					set(world.getBlockAt(cx + dx, y + 2, cz + dz), Material.STONE, saved);
				}
			}
		}
		return new Location(world, cx + 0.5, y + 1, cz + 0.5);
	}

	/**
	 * Sets {@code block} to {@code material}, saving its old data in {@code saved}
	 * first; main thread only.
	 */
	private static void set(Block block, Material material, Map<Block, BlockData> saved) {
		saved.putIfAbsent(block, block.getBlockData());
		block.setType(material, false);
	}

	private static void restore(Map<Block, BlockData> saved) throws Exception {
		PaperServer.onMain(() -> {
			saved.forEach((block, data) -> block.setBlockData(data, false));
			return null;
		});
	}

	@Test
	void aSearchingGuardWalksToTheFloorBelowAThiefLostMidAir() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			var guard = round.guard();
			var guardPlayer = guard.player();
			var thiefPlayer = thief.player();
			Map<Block, BlockData> saved = new HashMap<>();
			try {
				// The thief stands on a block 4 blocks above the floor, in the guard's
				// sight: deeper than the 3 blocks A* drops a goal in the air by, so a
				// walk to the raw point gets stuck, within the snap depth. A 5-high wall
				// hides the spot it is moved to from both
				var centre = PaperServer.onMain(() -> {
					var at = platform(guardPlayer.getLocation(), saved);
					var feet = at.getBlock();
					set(feet.getRelative(0, 3, 0), Material.STONE, saved);
					for (int dz = -4; dz <= 4; dz++) {
						for (int dy = 0; dy < 5; dy++) {
							set(feet.getRelative(3, dy, dz), Material.STONE, saved);
						}
					}
					return at;
				});
				var floor = centre;
				var raised = centre.clone().add(0, 4, 0);
				var hidden = centre.clone().add(5, 0, 0);
				Vi6TestHooks.place(guardPlayer, centre.clone().add(-6, 0, 0));
				Vi6TestHooks.place(thiefPlayer, raised);
				// Maybe within the guard's reach up there: a hit's knockback would drop it
				var shield = new Listener() {
					@EventHandler
					public void onDamage(EntityDamageByEntityEvent event) {
						if (event.getEntity().equals(thiefPlayer)) {
							event.setCancelled(true);
						}
					}
				};
				var chase = PaperServer.onMain(() -> {
					Bukkit.getPluginManager().registerEvents(shield, JavaPlugin.getPlugin(Vi6Main.class));
					assertTrue(guardPlayer.hasLineOfSight(thiefPlayer), "the raised thief is out of sight");
					return install(guard);
				});
				PaperServer.awaitUntil(() -> {
					var seen = chase.guard().lastSeen();
					return chase.guard().target() != null && seen != null && seen.getY() >= raised.getY() - 0.01;
				}, ENGAGE_TICKS);
				var statuses = new ArrayList<String>();
				var lostAt = new int[]{-1};
				var trace = new ArrayList<String>();
				var hideError = new String[1];
				var watcher = watch(() -> {
					var walker = chase.roaming().walker(guard);
					if (lostAt[0] < 0 && Bukkit.getCurrentTick() % 20 == 0 && trace.size() < 30) {
						var path = walker.getPath();
						trace.add(Bukkit.getCurrentTick() + ": before " + walker.getStatus() + " at "
								+ guardPlayer.getLocation().toVector() + " thief "
								+ thiefPlayer.getLocation().toVector() + " path end "
								+ (path == null || path.getFinalPoint() == null
										? null
										: path.getFinalPoint().toVector() + " reaches " + path.canReachFinalPoint()));
					}
					if (lostAt[0] < 0) {
						// Once the guard's walker stopped below the raised thief, so the search
						// walks at once: out of sight, and the block it stood on gone, in one
						// tick
						if (hideError[0] == null && chase.guard().target() != null
								&& walker.getStatus() != WalkStatus.WALKING
								&& thiefPlayer.getLocation().distance(raised) < 0.1) {
							floor.getBlock().getRelative(0, 3, 0).setType(Material.AIR, false);
							if (thiefPlayer.teleport(hidden) && !guardPlayer.hasLineOfSight(thiefPlayer)) {
								lostAt[0] = Bukkit.getCurrentTick();
							} else {
								hideError[0] = "the hidden spot is in the guard's sight";
							}
						}
						return;
					}
					if ((Bukkit.getCurrentTick() - lostAt[0]) % 5 == 0) {
						trace.add(Bukkit.getCurrentTick() + ": lost " + chase.guard().targetLost() + " target "
								+ (chase.guard().target() != null) + " sight " + guardPlayer.hasLineOfSight(thiefPlayer)
								+ " " + walker.getStatus() + " at " + guardPlayer.getLocation().toVector());
					}
					if (!chase.guard().targetLost()) {
						return;
					}
					var status = walker.getStatus().toString();
					if (statuses.isEmpty() || !statuses.getLast().endsWith(":" + status)) {
						statuses.add(Bukkit.getCurrentTick() + ":" + status);
					}
				});
				try {
					try {
						PaperServer.awaitUntil(() -> lostAt[0] >= 0 || hideError[0] != null, 1000);
					} catch (AssertionError e) {
						throw new AssertionError("the walker never stopped below the raised thief: " + trace, e);
					}
					assertNull(hideError[0]);
					PaperServer.awaitUntil(chase.guard()::targetLost, DISENGAGE_TICKS);
					PaperServer.awaitUntil(
							() -> !chase.guard().targetLost()
									|| chase.roaming().walker(guard).getStatus() == WalkStatus.ARRIVED,
							GuardBrain.LOSE_TICKS);
				} finally {
					cancel(watcher);
					PaperServer.onMain(() -> {
						HandlerList.unregisterAll(shield);
						return null;
					});
				}
				var at = PaperServer.onMain(() -> guardPlayer.getLocation());
				var lost = PaperServer.onMain(chase.guard()::targetLost);
				var status = PaperServer.onMain(() -> chase.roaming().walker(guard).getStatus());
				var seen = PaperServer.onMain(chase.guard()::lastSeen);
				assertTrue(lost,
						"the guard gave the thief up or saw it again, walker " + statuses + ", trace " + trace);
				assertEquals(WalkStatus.ARRIVED, status, "the search walk did not arrive: " + statuses);
				// The last walk is the search's: it ended arrived, never stuck
				assertTrue(statuses.getLast().endsWith(":ARRIVED"), "walker " + statuses);
				assertEquals(floor.getBlockX(), at.getBlockX(), "x of the guard's block, at " + at.toVector()
						+ ", seen " + seen + ", walker " + statuses + ", trace " + trace);
				assertEquals(floor.getBlockY(), at.getBlockY(), "y of the guard's block, at " + at.toVector());
				assertEquals(floor.getBlockZ(), at.getBlockZ(), "z of the guard's block, at " + at.toVector());
				assertNotNull(seen);
				assertEquals(raised.getY(), seen.getY(), 0.01, "the last seen point is not the raw one");
			} finally {
				restore(saved);
			}
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardDropsAStillThiefItSeesButCannotReach() throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			var guard = round.guard();
			var guardPlayer = guard.player();
			var thiefPlayer = thief.player();
			Map<Block, BlockData> saved = new HashMap<>();
			try {
				// A 5-high pillar with the thief on top. A 2-high ring around it keeps the
				// guard 2 blocks out, from where it sees the thief over the pillar's top;
				// right at the pillar's foot, the pillar itself would hide the thief
				var base = PaperServer.onMain(() -> {
					var at = platform(guardPlayer.getLocation(), saved);
					var feet = at.getBlock();
					for (int dy = 0; dy < 5; dy++) {
						set(feet.getRelative(0, dy, 0), Material.STONE, saved);
					}
					for (int dx = -1; dx <= 1; dx++) {
						for (int dz = -1; dz <= 1; dz++) {
							if (dx != 0 || dz != 0) {
								set(feet.getRelative(dx, 0, dz), Material.STONE, saved);
								set(feet.getRelative(dx, 1, dz), Material.STONE, saved);
							}
						}
					}
					return at;
				});
				var top = base.clone().add(0, 5, 0);
				Vi6TestHooks.place(guardPlayer, base.clone().add(-6, 0, 0));
				Vi6TestHooks.place(thiefPlayer, top);
				PaperServer.onMain(() -> {
					assertTrue(guardPlayer.hasLineOfSight(thiefPlayer), "the thief on the pillar is out of sight");
					return null;
				});
				var chase = PaperServer.onMain(() -> install(guard));
				int[] fightTicks = {0};
				int[] droppedAt = {-1};
				var lastLost = new boolean[1];
				var atDrop = new String[1];
				var reengaged = new String[1];
				var trace = new ArrayList<String>();
				var watcher = watch(() -> {
					var walker = chase.roaming().walker(guard);
					if (droppedAt[0] < 0) {
						if (chase.guard().target() != null) {
							lastLost[0] = chase.guard().targetLost();
							fightTicks[0]++;
							if (Bukkit.getCurrentTick() % 20 == 0) {
								trace.add(Bukkit.getCurrentTick() + ": " + walker.getStatus() + " lost "
										+ chase.guard().targetLost() + " at " + guardPlayer.getLocation().toVector());
							}
						} else if (fightTicks[0] > 0) {
							droppedAt[0] = Bukkit.getCurrentTick();
							atDrop[0] = "sight " + guardPlayer.hasLineOfSight(thiefPlayer) + " distance "
									+ guardPlayer.getLocation().distance(thiefPlayer.getLocation()) + " pace "
									+ walker.getPace() + " goal " + chase.roaming().goal();
						}
					} else if (chase.guard().target() != null && reengaged[0] == null) {
						reengaged[0] = "engaged " + chase.guard().target().getName() + " "
								+ (Bukkit.getCurrentTick() - droppedAt[0]) + " ticks after the drop";
					}
				});
				try {
					PaperServer.awaitUntil(() -> chase.guard().target() != null, ENGAGE_TICKS);
					PaperServer.awaitUntil(() -> droppedAt[0] >= 0, 2000);
					int dropped = droppedAt[0];
					// Polled on the main thread
					PaperServer.awaitUntil(() -> Bukkit.getCurrentTick() >= dropped + GuardBrain.IGNORE_TICKS - 10,
							GuardBrain.IGNORE_TICKS + 20);
				} finally {
					cancel(watcher);
				}
				assertFalse(lastLost[0], "the guard dropped a thief out of its sight: " + trace);
				assertTrue(fightTicks[0] >= GuardBrain.UNREACHABLE_TICKS - 2,
						"dropped after only " + fightTicks[0] + " ticks: " + trace);
				assertTrue(atDrop[0].startsWith("sight true"), "at the drop: " + atDrop[0]);
				assertTrue(atDrop[0].contains("pace " + Pace.FASTEST), "at the drop: " + atDrop[0]);
				assertFalse(atDrop[0].endsWith("goal null"), "the guard does not roam: " + atDrop[0]);
				assertNull(reengaged[0], "the guard re-engaged within the ignore time");
				var thiefAt = PaperServer.onMain(() -> thiefPlayer.getLocation());
				assertTrue(thiefAt.distance(top) < 0.5, "the thief left the pillar: " + thiefAt.toVector());
				// Once the ignore time is over, a thief it can reach is engaged again
				int dropped = droppedAt[0];
				PaperServer.awaitUntil(() -> Bukkit.getCurrentTick() >= dropped + GuardBrain.IGNORE_TICKS + 2, 30);
				var moved = PaperServer.onMain(() -> {
					var from = guardPlayer.getLocation();
					var spots = new ArrayList<Location>();
					for (int dx = -6; dx <= 6; dx++) {
						for (int dz = -6; dz <= 6; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) >= 2) {
								spots.add(base.clone().add(dx, 0, dz));
							}
						}
					}
					spots.sort(Comparator.comparingDouble((Location s) -> s.distanceSquared(from))
							.thenComparingDouble(Location::getX).thenComparingDouble(Location::getZ));
					for (var spot : spots) {
						if (spot.distance(from) >= 2 && thiefPlayer.teleport(spot)
								&& guardPlayer.hasLineOfSight(thiefPlayer)
								&& spot.distance(from) <= GuardBrain.ENGAGE_RANGE - 1) {
							return spot;
						}
					}
					throw new IllegalStateException("no reachable spot in the guard's sight on the platform");
				});
				try {
					PaperServer.awaitUntil(() -> thiefPlayer.equals(chase.guard().target()), ENGAGE_TICKS);
				} catch (AssertionError e) {
					throw new AssertionError("the guard did not engage the thief again at " + moved.toVector(), e);
				}
			} finally {
				restore(saved);
			}
			assertCleanLog(capture);
		}
	}

	/** What a thief does on a roof no guard can reach. */
	private enum OnTheRoof {
		STEPS_OUT_OF_SIGHT, PACES, STANDS_ON_A_WALL
	}

	/** Ticks a thief on the roof stays in or out of sight, in turn. */
	private static final int FLICKER_TICKS = 10;

	@ParameterizedTest
	@EnumSource
	void aGuardDropsAThiefThatMovesWhereItCannotReach(OnTheRoof does) throws Exception {
		try (var capture = new LogCapture()) {
			var round = round(1);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			var guard = round.guard();
			var guardPlayer = guard.player();
			var thiefPlayer = thief.player();
			Map<Block, BlockData> saved = new HashMap<>();
			float rate = PaperServer.onMain(() -> Bukkit.getServerTickManager().getTickRate());
			try {
				// A roof 5 high, 5 long for a thief that paces, and a 2-high step around it
				// that keeps the guard out from where it sees the thief
				int half = does == OnTheRoof.PACES ? 2 : 0;
				var base = PaperServer.onMain(() -> {
					var at = platform(guardPlayer.getLocation(), saved);
					var feet = at.getBlock();
					for (int dx = -1; dx <= 1; dx++) {
						for (int dz = -half - 1; dz <= half + 1; dz++) {
							int height = dx == 0 && Math.abs(dz) <= half ? 5 : 2;
							for (int dy = 0; dy < height; dy++) {
								set(feet.getRelative(dx, dy, dz), Material.STONE, saved);
							}
						}
					}
					if (does == OnTheRoof.STANDS_ON_A_WALL) {
						set(feet.getRelative(0, 4, 0), Material.COBBLESTONE_WALL, saved);
					}
					return at;
				});
				var top = base.clone().add(0, does == OnTheRoof.STANDS_ON_A_WALL ? 5.5 : 5, 0);
				Vi6TestHooks.place(guardPlayer, base.clone().add(-6, 0, 0));
				Vi6TestHooks.place(thiefPlayer, top);
				// Searches cost a tick or two, as on a real server, not dozens
				PaperServer.onMain(() -> {
					Bukkit.getServerTickManager().setTickRate(100);
					return null;
				});
				var chase = PaperServer.onMain(() -> install(guard));
				PaperServer.awaitUntil(() -> chase.guard().target() != null, ENGAGE_TICKS);
				int engaged = Bukkit.getCurrentTick();
				int[] droppedAt = {-1};
				var trace = new ArrayList<String>();
				var watcher = watch(() -> {
					int since = Bukkit.getCurrentTick() - engaged;
					if (droppedAt[0] < 0 && chase.guard().target() == null) {
						droppedAt[0] = since;
					}
					if (droppedAt[0] >= 0) {
						return;
					}
					switch (does) {
						case STEPS_OUT_OF_SIGHT -> {
							var plugin = JavaPlugin.getPlugin(Vi6Main.class);
							if (since / FLICKER_TICKS % 2 == 0) {
								guardPlayer.showEntity(plugin, thiefPlayer);
							} else {
								guardPlayer.hideEntity(plugin, thiefPlayer);
							}
						}
						case PACES -> {
							double z = thiefPlayer.getLocation().getZ() - top.getZ();
							if (Math.abs(z) > half - 0.5 || !thief.isForward()) {
								thief.setLook(z > 0 ? 180 : 0, 0);
								thief.setForward(true);
							}
						}
						case STANDS_ON_A_WALL -> {
						}
					}
					if (since % 7 == 0) {
						var walker = chase.roaming().walker(guard);
						var path = walker.getPath();
						trace.add(since + ": " + walker.getStatus()
								+ (path == null ? " no path" : path.canReachFinalPoint() ? " reaches" : " partial")
								+ (chase.guard().targetLost() ? " lost" : "") + " guard "
								+ guardPlayer.getLocation().toVector().subtract(base.toVector()) + " thief "
								+ thiefPlayer.getLocation().toVector().subtract(base.toVector()));
					}
				});
				try {
					PaperServer.awaitUntil(() -> droppedAt[0] >= 0, 6 * GuardBrain.UNREACHABLE_TICKS);
				} catch (AssertionError e) {
					throw new AssertionError("the guard never dropped the thief: " + trace, e);
				} finally {
					cancel(watcher);
				}
				JavaPlugin.getPlugin(Vi6Main.class).getLogger()
						.info("a guard drops a thief that " + does + " after " + droppedAt[0] + " ticks: " + trace);
				assertTrue(droppedAt[0] >= GuardBrain.UNREACHABLE_TICKS,
						"dropped after " + droppedAt[0] + ": " + trace);
				PaperServer.onMain(() -> {
					assertTrue(thiefPlayer.getLocation().getY() >= top.getY() - 0.1, "the thief fell off the roof");
					return null;
				});
			} finally {
				PaperServer.onMain(() -> {
					Bukkit.getServerTickManager().setTickRate(rate);
					return null;
				});
				restore(saved);
			}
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
			PaperServer.awaitUntil(() -> chase.guard().target() == null, DISENGAGE_TICKS);
			PaperServer.awaitUntil(() -> chase.roaming().goalsPicked() > picksBefore, DISENGAGE_TICKS);
			PaperServer.onMain(() -> {
				assertEquals(Pace.FASTEST, chase.roaming().walker(fight.round().guard()).getPace(),
						"pace once roaming");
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
			int[] lostAt = {-1};
			int[] droppedAt = {-1};
			var watcher = watch(() -> {
				if (droppedAt[0] < 0 && lostAt[0] >= 0 && chase.guard().target() == null) {
					droppedAt[0] = Bukkit.getCurrentTick();
				}
			});
			try {
				PaperServer.onMain(() -> {
					var from = fight.round().guard().player().getLocation();
					var candidates = new ArrayList<Location>();
					candidates.addAll(Vi6TestHooks.guardSpawns());
					map().getArtefacts().values()
							.forEach(a -> candidates.add(Vi6MapSpots.standableSpot(a.getBoundingBox(), null)));
					var farthest = candidates.stream().max(Comparator.comparingDouble(l -> l.distance(from)))
							.orElseThrow();
					assertTrue(farthest.distance(from) >= FAR,
							"no spot " + FAR + " blocks from the guard, farthest " + farthest.distance(from));
					assertTrue(thief.player().teleport(farthest), "teleport refused");
					lostAt[0] = Bukkit.getCurrentTick();
					return null;
				});
				PaperServer.awaitUntil(() -> droppedAt[0] >= 0, GuardBrain.LOSE_TICKS + 20);
			} finally {
				cancel(watcher);
			}
			int lostFor = droppedAt[0] - lostAt[0];
			assertTrue(lostFor >= GuardBrain.LOSE_TICKS - 2 && lostFor <= GuardBrain.LOSE_TICKS + 5,
					"dropped after " + lostFor + " ticks, expected about " + GuardBrain.LOSE_TICKS);
			PaperServer.onMain(() -> {
				assertEquals(InMapState.INSIDE, inMapWrapper(thief.player()).getState(), "thief state");
				assertNotNull(chase.roaming().goal(), "the guard does not roam again");
				assertEquals(Pace.FASTEST, chase.roaming().walker(fight.round().guard()).getPace(),
						"pace once roaming");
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
			PaperServer.awaitUntil(() -> chase.guard().target() == null, DISENGAGE_TICKS);
			PaperServer.onMain(() -> {
				assertEquals(WalkStatus.IDLE, chase.roaming().walker(guard).getStatus(), "walker status");
				assertEquals(Pace.WALK, chase.roaming().walker(guard).getPace(), "pace once halted");
				assertNull(chase.roaming().goal(), "roaming goal");
				assertFalse(guard.isForward(), "forward still held");
				return null;
			});
			assertCleanLog(capture);
		}
	}
}
