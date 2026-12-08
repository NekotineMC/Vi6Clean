package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6Fights.NEAR;
import static fr.nekotine.vi6clean.it.Vi6Fights.blocked;
import static fr.nekotine.vi6clean.it.Vi6Fights.cancel;
import static fr.nekotine.vi6clean.it.Vi6Fights.guardAnchor;
import static fr.nekotine.vi6clean.it.Vi6Fights.install;
import static fr.nekotine.vi6clean.it.Vi6Fights.nearestExit;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeBeyondRange;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeThief;
import static fr.nekotine.vi6clean.it.Vi6Fights.round;
import static fr.nekotine.vi6clean.it.Vi6Fights.spotOf;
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
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.BotBrain;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6Fights.Hits;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.status.flag.InvisibilityStatusFlag;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 6.2: a guard bot with a {@link ChaseBrain} engages an inside thief it
 * sees, hits it, and roams again once the fight is over. Epic 6 retro: it
 * ignores a thief hidden from it, and searches a lost thief where it last saw
 * it. Story 7.5: the hit is tested on a thief standing still, and a guard
 * catches a thief walking away. Story 7.6: the guard's walker is at its fastest
 * pace while it fights or searches, and walks again once it roams.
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

	/** Where a thief out of reach must be, from the guard, in blocks. */
	private static final double FAR = ChaseBrain.ENGAGE_RANGE + 13;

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
		PaperServer.awaitUntil(() -> chase.target() != null, ENGAGE_TICKS);
		PaperServer.onMain(() -> {
			assertSame(thief.player(), chase.target(), "target");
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
				sprinted[0] |= chase.target() != null && guardPlayer.isSprinting();
				if (chase.targetLost()) {
					lost[0]++;
				}
				var pace = chase.roaming().walker(round.guard()).getPace();
				if (chase.target() != null && pace != Pace.FASTEST && offPace[0] == null) {
					offPace[0] = pace + " at tick " + Bukkit.getCurrentTick()
							+ (chase.targetLost() ? ", searching" : "");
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
			assertNull(offPace[0], "the engaged guard's walker is not at its fastest pace");
			assertTrue(sprinted[0], "the guard never sprinted while it had a target: " + String.join(" | ", trace));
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
			var offPace = new String[1];
			double[] closest = {Double.POSITIVE_INFINITY};
			var watcher = watch(() -> {
				var seen = chase.lastSeen();
				if (!chase.targetLost() || seen == null) {
					return;
				}
				if (chase.roaming().walker(guard).getPace() != Pace.FASTEST && offPace[0] == null) {
					offPace[0] = chase.roaming().walker(guard).getPace() + " at tick " + Bukkit.getCurrentTick();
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
			assertNull(offPace[0], "the searching guard's walker is not at its fastest pace");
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
				assertEquals(Pace.WALK, chase.roaming().walker(fight.round().guard()).getPace(), "pace once roaming");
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
				assertEquals(Pace.WALK, chase.roaming().walker(fight.round().guard()).getPace(), "pace once roaming");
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
				assertEquals(Pace.WALK, chase.roaming().walker(guard).getPace(), "pace once halted");
				assertNull(chase.roaming().goal(), "roaming goal");
				assertFalse(guard.isForward(), "forward still held");
				return null;
			});
			assertCleanLog(capture);
		}
	}
}
