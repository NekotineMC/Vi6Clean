package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6Fights.NEAR;
import static fr.nekotine.vi6clean.it.Vi6Fights.cancel;
import static fr.nekotine.vi6clean.it.Vi6Fights.exitSpot;
import static fr.nekotine.vi6clean.it.Vi6Fights.guardAnchor;
import static fr.nekotine.vi6clean.it.Vi6Fights.install;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeBeyondRange;
import static fr.nekotine.vi6clean.it.Vi6Fights.placeThief;
import static fr.nekotine.vi6clean.it.Vi6Fights.spotOf;
import static fr.nekotine.vi6clean.it.Vi6Fights.spots;
import static fr.nekotine.vi6clean.it.Vi6Fights.watch;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.ThiefBrain;
import fr.nekotine.vi6clean.configuration.InfiltrationPhaseConfig;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.status.flag.InvisibilityStatusFlag;
import fr.nekotine.vi6clean.it.Vi6Fights.Hits;
import fr.nekotine.vi6clean.it.Vi6Fights.Round;
import fr.nekotine.vi6clean.wrapper.InfiltrationPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * A thief bot with a {@link ChaseBrain} flees the guards it sees, to its
 * nearest exit, and roams again once clear. The guard keeps no brain except
 * where both bots chase. A fleeing thief's walker is at its fastest pace, and
 * walks again once clear; out of stamina, it still flees, walking; a guard at
 * its fastest pace catches a thief fleeing behind a wall.
 */
class Vi6FleeIT {

	/** Ticks the thief may take to start fleeing a guard in sight. */
	private static final int FLEE_TICKS = 5;

	/** Ticks the thief is watched not fleeing. */
	private static final int IGNORE_TICKS = 60;

	/** Ticks a flee may take to end once its cause happened. */
	private static final int END_TICKS = 3;

	/** Ticks a thief that may leave has to walk out. */
	private static final int LEAVE_TICKS = 1500;

	/** Ticks the guard trails a thief walking out by, and between its moves. */
	private static final int TRAIL_TICKS = 10;

	/** Ticks both bots chase in the fight test. */
	private static final int FIGHT_TICKS = 600;

	/** Ticks the thief of the fight test may take to get its flee path. */
	private static final int PATH_TICKS = 200;

	/**
	 * The roaming seed of the fight test: the guard's pick and the thief's areas.
	 */
	private static final long ROUTE_SEED = 1;

	/**
	 * Where the thief of the fight test starts, in the guard's sight from its spawn
	 * on solar_industries: from there it flees along the far side of a wall from
	 * the guard. Measured with both bots stepping 1.1 blocks: of the 57 spots in
	 * the guard's sight within 3 to 11.5 blocks of its spawn, this is the only one
	 * where the guard hits the thief after losing sight of it, in 11 of 11 runs
	 * (191 to 203 ticks, 41 to 66 of them lost); from 16, 167.5 9 152.5 among them,
	 * the thief outruns it for 600 ticks, and from the other 40 the guard hits it
	 * within 37 ticks, never losing sight. With the race at 20 TPS: 12 of 12 runs,
	 * 228 to 231 ticks, 127 of them lost.
	 */
	private static final Vector WALL_FLEE_SPOT = new Vector(168.5, 9, 151.5);

	/** Ticks the out-of-stamina thief is watched fleeing. */
	private static final int TIRED_TICKS = 100;

	/** The food level of an out-of-stamina thief: vanilla sprint needs more. */
	private static final int TIRED_FOOD = 6;

	/**
	 * How much closer, in blocks, the out-of-stamina thief must come to one of its
	 * flee goals.
	 */
	private static final double TIRED_PROGRESS = 2;

	/**
	 * Ticks the guard of the fight test must have its target out of sight before
	 * the hit: more than a sight flicker (a sprint-jump, a corner clip), well under
	 * the 41 to 66 measured at {@link #WALL_FLEE_SPOT}, so a wall hid the thief.
	 */
	private static final int WALL_LOST_TICKS = 20;

	/** How far from the thief the guard is moved to clear it, in blocks. */
	private static final double FAR = ThiefBrain.FLEE_RANGE + 15;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** Thieves may not leave for the whole test unless it says so. */
	private static final Consumer<InfiltrationPhaseConfig> NO_ESCAPE = config -> config
			.delayBeforeEscape(Duration.ofSeconds(300));

	/**
	 * @return the standable spots of the map's exits, by exit name, as
	 *         {@code RoamAreas.exitSpots} finds them; main thread only
	 */
	private static List<Location> exitSpots() {
		var world = game().getWorld();
		var spots = new ArrayList<Location>();
		map().getExits().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
			var spot = exitSpot(world, e.getValue());
			if (spot != null) {
				spots.add(spot);
			}
		});
		return spots;
	}

	/**
	 * @return the standable exit spots, nearest {@code from} first, ties by exit
	 *         name
	 */
	private static List<Location> nearestExitSpots(Location from) {
		var spots = exitSpots();
		assertFalse(spots.isEmpty(), "the map has no exit with a standable spot");
		// Stable sort: equal distances keep the name order
		spots.sort(Comparator.comparingDouble(s -> s.distanceSquared(from)));
		return spots;
	}

	/**
	 * An inside thief fleeing a brainless guard; {@code order} holds the exit
	 * spots, nearest the thief at flee start first.
	 */
	private record Flee(Round round, Bot thief, ChaseBrain chase, List<Location> order) {

		Location expected() {
			return order.getFirst();
		}
	}

	/**
	 * @param entering
	 *            how many more thieves stay entering, at their spawn
	 */
	private static Flee flee(int entering) throws Exception {
		return flee(entering, false);
	}

	/**
	 * @param entering
	 *            how many more thieves stay entering, at their spawn
	 * @param nearSpawnExit
	 *            whether the thief flees from near the exit named after its spawn,
	 *            the way it came in, that exit then nearest; else from near the
	 *            guard
	 */
	private static Flee flee(int entering, boolean nearSpawnExit) throws Exception {
		var round = Vi6Fights.round(1 + entering, NO_ESCAPE);
		var thief = round.thieves().getFirst();
		enterMap(thief, round.spawn());
		if (nearSpawnExit) {
			var at = PaperServer.onMain(() -> {
				var exit = spotOf(round.spawn());
				return spots(exit, 3, NEAR).stream().filter(s -> exit.equals(nearestExitSpots(s).getFirst()))
						.findFirst().orElseThrow(() -> new IllegalStateException("no spot nearest " + exit));
			});
			Vi6TestHooks.place(thief.player(), at);
			placeThief(thief, round.guard(), PaperServer.onMain(() -> spots(at, 2, NEAR)), true, List.of(at));
		} else {
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
		}
		var started = PaperServer.onMain(() -> {
			// The thief idles until its brain is installed: it flees from here
			var order = nearestExitSpots(thief.player().getLocation());
			return new Object[]{order, install(thief)};
		});
		@SuppressWarnings("unchecked")
		var order = (List<Location>) started[0];
		var chase = (ChaseBrain) started[1];
		PaperServer.awaitUntil(chase.thief()::fleeing, FLEE_TICKS);
		return new Flee(round, thief, chase, order);
	}

	/**
	 * Has the brainless guard trail the thief, so that it keeps fleeing: every
	 * {@link #TRAIL_TICKS} ticks, until the thief has left, the guard is teleported
	 * where the thief was {@link #TRAIL_TICKS} ticks before; then runs
	 * {@code sample}, each tick.
	 */
	private static BukkitTask trail(Flee flee, Runnable sample) throws Exception {
		return trail(flee.thief().player(), flee.round().guard().player(), sample);
	}

	/**
	 * As {@link #trail(Flee, Runnable)}, for any thief and guard: the guard stays
	 * on the thief's path, a few blocks behind it.
	 */
	private static BukkitTask trail(Player thief, Player guard, Runnable sample) throws Exception {
		var behind = new ArrayDeque<Location>();
		return watch(() -> {
			behind.addLast(thief.getLocation());
			if (behind.size() > TRAIL_TICKS) {
				var trail = behind.removeFirst();
				if (Bukkit.getCurrentTick() % TRAIL_TICKS == 0 && !inMapWrapper(thief).hasLeft()) {
					guard.teleport(trail);
				}
			}
			sample.run();
		});
	}

	private static boolean guardInRangeAndSight(Player thief, Player guard) {
		return thief.getLocation().distance(guard.getLocation()) <= ThiefBrain.FLEE_RANGE
				&& thief.hasLineOfSight(guard);
	}

	@Test
	void aThiefFleesAGuardInSightToItsNearestExit() throws Exception {
		try (var capture = new LogCapture()) {
			var flee = flee(0);
			var chase = flee.chase();
			var thief = flee.thief();
			PaperServer.onMain(() -> {
				assertEquals(flee.expected(), chase.thief().fleeGoal(), "flee goal");
				assertNull(chase.roaming().goal(), "the thief still roams");
				assertEquals(Pace.FASTEST, chase.roaming().walker(thief).getPace(), "pace once fleeing");
				return null;
			});
			PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
			PaperServer.onMain(() -> {
				assertTrue(chase.thief().fleeing(), "the thief stopped fleeing");
				var status = chase.roaming().walker(thief).getStatus();
				assertTrue(status != WalkStatus.IDLE, "walker status " + status);
				assertEquals(InMapState.INSIDE, inMapWrapper(thief.player()).getState(), "thief state");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefKeepsRoamingWithAGuardBehindAWall() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief,
					PaperServer.onMain(() -> spots(guardAnchor(round), 3, ThiefBrain.FLEE_RANGE - 2)), false,
					List.of());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			var chase = PaperServer.onMain(() -> install(thief));
			// The thief roams meanwhile: it may come into range and sight, and flee only
			// then (that tick or the one before: the brain ticks at another point of the
			// tick)
			var wasFleeing = new boolean[1];
			var wasSeen = new boolean[1];
			int[] blindTicks = {0};
			var fled = new String[1];
			var watcher = watch(() -> {
				boolean seen = thiefPlayer.getLocation().distance(guardPlayer.getLocation()) <= ThiefBrain.FLEE_RANGE
						+ 0.5 && thiefPlayer.hasLineOfSight(guardPlayer);
				boolean now = chase.thief().fleeing();
				if (now && !wasFleeing[0] && !seen && !wasSeen[0] && fled[0] == null) {
					fled[0] = "fled at tick " + Bukkit.getCurrentTick() + " with the guard out of range or sight";
				}
				if (!now && !thiefPlayer.hasLineOfSight(guardPlayer)) {
					blindTicks[0]++;
				}
				wasFleeing[0] = now;
				wasSeen[0] = seen;
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(fled[0], "the thief fled a guard behind a wall");
			assertTrue(blindTicks[0] >= 10, "only " + blindTicks[0] + " ticks with the guard out of sight");
			assertTrue(PaperServer.onMain(() -> chase.roaming().goalsPicked()) >= 1, "the thief never roamed");
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefKeepsRoamingWithAnInvisibleGuardInSight() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			try {
				PaperServer.onMain(() -> {
					// As an invisibility tool does: Vi6 hides the guard from the thieves
					InvisibilityStatusFlag.get().addFlag(guardPlayer);
					assertFalse(thiefPlayer.canSee(guardPlayer), "the invisible guard is shown to the thief");
					return null;
				});
				// The thief roams meanwhile, on a random route that may soon take it out of
				// the guard's sight (behind a block 8-9 ticks in, from some spots): the guard
				// trails it so that it stays in its range and sight
				int[] hiddenTicks = {0};
				var fled = new String[1];
				var chase = new ChaseBrain[1];
				var watcher = PaperServer.onMain(() -> {
					chase[0] = install(thief);
					return trail(thiefPlayer, guardPlayer, () -> {
						if (guardInRangeAndSight(thiefPlayer, guardPlayer)) {
							hiddenTicks[0]++;
						}
						if (chase[0].thief().fleeing() && fled[0] == null) {
							fled[0] = "fled at tick " + Bukkit.getCurrentTick();
						}
					});
				});
				try {
					PaperServer.awaitTicks(IGNORE_TICKS);
				} finally {
					cancel(watcher);
				}
				assertNull(fled[0], "the thief fled an invisible guard");
				assertTrue(hiddenTicks[0] >= 10,
						"only " + hiddenTicks[0] + " ticks with the invisible guard in sight and range");
			} finally {
				PaperServer.onMain(() -> {
					InvisibilityStatusFlag.get().removeFlag(guardPlayer);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefKeepsRoamingWithAGuardInSightBeyondRange() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeBeyondRange(round.guard(), thief);
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			PaperServer.onMain(() -> {
				assertTrue(thiefPlayer.getLocation().distance(guardPlayer.getLocation()) > ThiefBrain.FLEE_RANGE,
						"the guard is within range");
				return null;
			});
			var chase = PaperServer.onMain(() -> install(thief));
			// The thief roams meanwhile: it may come within range, and flee only then
			// (half a block of slack: the brain ticks at another point of the tick)
			int[] farTicks = {0};
			var wasFleeing = new boolean[1];
			var fled = new String[1];
			var watcher = watch(() -> {
				boolean now = chase.thief().fleeing();
				boolean starts = now && !wasFleeing[0];
				wasFleeing[0] = now;
				if (thiefPlayer.getLocation().distance(guardPlayer.getLocation()) <= ThiefBrain.FLEE_RANGE + 0.5
						|| !thiefPlayer.hasLineOfSight(guardPlayer)) {
					return;
				}
				farTicks[0]++;
				if (starts && fled[0] == null) {
					fled[0] = "fled at tick " + Bukkit.getCurrentTick() + " beyond range";
				}
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(fled[0], "the thief fled a guard beyond range");
			assertTrue(farTicks[0] >= 10, "only " + farTicks[0] + " ticks with the guard in sight beyond range");
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefRoamsAgainOnceClearForClearTicks() throws Exception {
		try (var capture = new LogCapture()) {
			var flee = flee(0);
			var chase = flee.chase();
			var thief = flee.thief().player();
			var guard = flee.round().guard().player();
			var far = PaperServer.onMain(() -> {
				var from = thief.getLocation();
				var candidates = new ArrayList<Location>();
				candidates.addAll(Vi6TestHooks.guardSpawns());
				map().getArtefacts().values()
						.forEach(a -> candidates.add(Vi6MapSpots.standableSpot(a.getBoundingBox(), null)));
				var farthest = candidates.stream().max(Comparator.comparingDouble(l -> l.distance(from))).orElseThrow();
				assertTrue(farthest.distance(from) >= FAR,
						"no spot " + FAR + " blocks from the thief, farthest " + farthest.distance(from));
				return farthest;
			});
			int[] picksBefore = {0};
			int[] clearAt = {-1};
			int[] endedAt = {-1};
			var watcher = watch(() -> {
				if (endedAt[0] < 0 && clearAt[0] >= 0 && !chase.thief().fleeing()) {
					endedAt[0] = Bukkit.getCurrentTick();
				}
			});
			try {
				PaperServer.onMain(() -> {
					picksBefore[0] = chase.roaming().goalsPicked();
					assertTrue(guard.teleport(far), "teleport refused");
					clearAt[0] = Bukkit.getCurrentTick();
					return null;
				});
				PaperServer.awaitUntil(() -> endedAt[0] >= 0, ThiefBrain.CLEAR_TICKS + 20);
			} finally {
				cancel(watcher);
			}
			int clearFor = endedAt[0] - clearAt[0];
			assertTrue(clearFor >= ThiefBrain.CLEAR_TICKS - 2 && clearFor <= ThiefBrain.CLEAR_TICKS + 5,
					"stopped fleeing after " + clearFor + " ticks, expected about " + ThiefBrain.CLEAR_TICKS);
			PaperServer.onMain(() -> {
				assertNull(chase.thief().fleeGoal(), "flee goal");
				assertTrue(chase.roaming().goalsPicked() > picksBefore[0], "no new roaming goal");
				assertNotNull(chase.roaming().goal(), "the thief does not roam again");
				assertEquals(Pace.WALK, chase.roaming().walker(flee.thief()).getPace(), "pace once clear");
				assertEquals(InMapState.INSIDE, inMapWrapper(thief).getState(), "thief state");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefAlreadyLeavingKeepsLeaving() throws Exception {
		try (var capture = new LogCapture()) {
			// A second thief, still entering, keeps the round going once this one left
			var round = Vi6Fights.round(2, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			var guard = round.guard();
			enterMap(thief, round.spawn());
			placeThief(guard, thief, PaperServer.onMain(() -> spots(guardAnchor(round), 3, ThiefBrain.FLEE_RANGE - 2)),
					false, List.of());
			var thiefPlayer = thief.player();
			var guardPlayer = guard.player();
			var chase = PaperServer.onMain(() -> {
				// It has stolen and may leave: its roaming brain walks out on its first tick
				var artefact = map().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey()).findFirst()
						.orElseThrow().getValue();
				Ioc.resolve(WrappingModule.class).getWrapper(thiefPlayer, InfiltrationPhasePlayerWrapper.class)
						.getStolenArtefacts().add(artefact);
				inMapWrapper(thiefPlayer).setCanLeaveMap(true);
				assertFalse(guardInRangeAndSight(thiefPlayer, guardPlayer), "the guard is in sight");
				return install(thief);
			});
			int[] sightTicks = {0};
			var fled = new String[1];
			var watcher = watch(() -> {
				if (chase.thief().fleeing() && fled[0] == null) {
					fled[0] = "fled at tick " + Bukkit.getCurrentTick();
				}
				if (!inMapWrapper(thiefPlayer).hasLeft() && thiefPlayer.getGameMode() != GameMode.SPECTATOR
						&& guardInRangeAndSight(thiefPlayer, guardPlayer)) {
					sightTicks[0]++;
				}
			});
			try {
				PaperServer.awaitUntil(() -> chase.roaming().leaving(), FLEE_TICKS);
				// The guard right where it walks out: in its range and sight for a while
				PaperServer.onMain(() -> {
					assertTrue(guardPlayer.teleport(thiefPlayer.getLocation()), "teleport refused");
					return null;
				});
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(fled[0], "a leaving thief fled");
			assertTrue(sightTicks[0] >= 1, "the guard was never in the leaving thief's range and sight");
			PaperServer.onMain(() -> {
				assertTrue(chase.roaming().leaving() || inMapWrapper(thiefPlayer).hasLeft(),
						"the thief stopped leaving");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aFleeingThiefThatMayLeaveWalksOut() throws Exception {
		try (var capture = new LogCapture()) {
			// A second thief, still entering, keeps the round going once this one left.
			// It flees to the exit it came in by: one it can walk to
			var flee = flee(1, true);
			var chase = flee.chase();
			var thief = flee.thief().player();
			var trace = new ArrayList<String>();
			var fleeingInside = new boolean[1];
			var otherGoal = new String[1];
			// The spot walked to when it may leave: it walks out through that exit
			var flipGoal = new Location[1];
			var tracer = trail(flee, () -> {
				if (!inMapWrapper(thief).hasLeft()) {
					fleeingInside[0] = chase.thief().fleeing();
					var goal = chase.thief().fleeGoal();
					if (flipGoal[0] != null && !flipGoal[0].equals(goal) && otherGoal[0] == null) {
						otherGoal[0] = "goal " + goal + " at tick " + Bukkit.getCurrentTick();
					}
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": t " + thief.getLocation().toVector() + " fleeing "
							+ chase.thief().fleeing() + " goal " + chase.thief().fleeGoal() + " walker "
							+ chase.roaming().walker(flee.thief()).getStatus() + " may leave "
							+ inMapWrapper(thief).canLeaveMap());
				}
			});
			try {
				PaperServer.onMain(() -> {
					assertFalse(inMapWrapper(thief).canLeaveMap(), "the thief may already leave");
					flipGoal[0] = chase.thief().fleeGoal();
					assertNotNull(flipGoal[0], "not fleeing at the flip");
					inMapWrapper(thief).setCanLeaveMap(true);
					return null;
				});
				PaperServer.awaitUntil(() -> inMapWrapper(thief).hasLeft(), LEAVE_TICKS);
			} catch (AssertionError e) {
				throw new AssertionError(e.getMessage() + ": " + String.join(" | ", trace), e);
			} finally {
				cancel(tracer);
			}
			assertTrue(fleeingInside[0], "the thief walked out while not fleeing: " + String.join(" | ", trace));
			assertNull(otherGoal[0], "the thief left for another spot than " + flipGoal[0] + ": " + otherGoal[0] + " "
					+ String.join(" | ", trace));
			PaperServer.awaitUntil(() -> !chase.thief().fleeing(), END_TICKS);
			PaperServer.onMain(() -> {
				assertNotNull(game().getPhaseMachine().getPhase(Vi6PhaseInMap.class), "the round ended");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aFleeingThiefThatMayNotLeaveCyclesToTheNextExit() throws Exception {
		try (var capture = new LogCapture()) {
			var flee = flee(0);
			var chase = flee.chase();
			var thief = flee.thief();
			assertTrue(flee.order().size() >= 2, "fewer than 2 exit spots: " + flee.order());
			var first = flee.order().get(0);
			var second = flee.order().get(1);
			var stopped = new String[1];
			var trace = new ArrayList<String>();
			var tracer = trail(flee, () -> {
				var status = chase.roaming().walker(thief).getStatus();
				if (stopped[0] == null && first.equals(chase.thief().fleeGoal())
						&& (status == WalkStatus.STUCK || status == WalkStatus.ARRIVED)) {
					stopped[0] = status + " at tick " + Bukkit.getCurrentTick();
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": t " + thief.player().getLocation().toVector() + " fleeing "
							+ chase.thief().fleeing() + " goal " + chase.thief().fleeGoal() + " walker " + status);
				}
			});
			try {
				PaperServer.onMain(() -> {
					assertEquals(first, chase.thief().fleeGoal(), "first flee goal");
					return null;
				});
				PaperServer.awaitUntil(() -> !first.equals(chase.thief().fleeGoal()), LEAVE_TICKS);
			} catch (AssertionError e) {
				throw new AssertionError(e.getMessage() + ": " + String.join(" | ", trace), e);
			} finally {
				cancel(tracer);
			}
			assertNotNull(stopped[0], "the goal changed with no stop: " + String.join(" | ", trace));
			PaperServer.onMain(() -> {
				assertTrue(chase.thief().fleeing(), "the thief stopped fleeing");
				assertEquals(second, chase.thief().fleeGoal(), "second flee goal");
				assertFalse(inMapWrapper(thief.player()).hasLeft(), "the thief left");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void anEnteringThiefNeverFlees() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			var guardPlayer = round.guard().player();
			var thiefPlayer = thief.player();
			var chase = PaperServer.onMain(() -> {
				assertEquals(InMapState.ENTERING, inMapWrapper(thiefPlayer).getState(), "thief state");
				assertTrue(guardInRangeAndSight(thiefPlayer, guardPlayer), "the guard is out of range or sight");
				return install(thief);
			});
			int[] seenTicks = {0};
			var fled = new String[1];
			var watcher = watch(() -> {
				if (inMapWrapper(thiefPlayer).getState() != InMapState.ENTERING) {
					return;
				}
				if (chase.thief().fleeing() && fled[0] == null) {
					fled[0] = "fled at tick " + Bukkit.getCurrentTick();
				}
				if (guardInRangeAndSight(thiefPlayer, guardPlayer)) {
					seenTicks[0]++;
				}
			});
			try {
				PaperServer.awaitTicks(IGNORE_TICKS);
			} finally {
				cancel(watcher);
			}
			assertNull(fled[0], "an entering thief fled");
			assertTrue(seenTicks[0] >= 3, "only " + seenTicks[0] + " entering ticks with the guard in range and sight");
			assertCleanLog(capture);
		}
	}

	@Test
	void aFleeingThiefStopsWhenThePhaseEnds() throws Exception {
		try (var capture = new LogCapture()) {
			var flee = flee(0);
			var chase = flee.chase();
			var thief = flee.thief();
			PaperServer.onMain(() -> {
				game().getPhaseMachine().goTo(Vi6PhaseLobby.class, null);
				return null;
			});
			PaperServer.awaitUntil(() -> !chase.thief().fleeing(), END_TICKS);
			PaperServer.onMain(() -> {
				assertNull(chase.thief().fleeGoal(), "flee goal");
				assertEquals(WalkStatus.IDLE, chase.roaming().walker(thief).getStatus(), "walker status");
				assertEquals(Pace.WALK, chase.roaming().walker(thief).getPace(), "pace once halted");
				assertNull(chase.roaming().goal(), "roaming goal");
				assertFalse(thief.isForward(), "forward still held");
				return null;
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefOutOfStaminaStillFlees() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			enterMap(thief, round.spawn());
			placeThief(round.guard(), thief, PaperServer.onMain(() -> spots(guardAnchor(round), NEAR - 1, NEAR + 1)),
					true, List.of());
			var thiefPlayer = thief.player();
			var guardPlayer = round.guard().player();
			Vi6TestHooks.noFoodRegeneration();
			var chase = PaperServer.onMain(() -> {
				// As asthma leaves a thief after a long sprint
				thiefPlayer.setFoodLevel(TIRED_FOOD);
				assertEquals(TIRED_FOOD, thiefPlayer.getFoodLevel(), "food level");
				return install(thief);
			});
			PaperServer.awaitUntil(chase.thief()::fleeing, FLEE_TICKS);
			var sprinted = new String[1];
			var offPace = new String[1];
			int[] maxFood = {0};
			// The goal walked to, the distance to it when it became the goal, and the
			// closest approach since; the best progress toward any goal
			var goal = new Location[1];
			double[] from = {0};
			double[] closest = {0};
			double[] progress = {0};
			var trace = new ArrayList<String>();
			var tracer = trail(thiefPlayer, guardPlayer, () -> {
				if (thiefPlayer.isSprinting() && sprinted[0] == null) {
					sprinted[0] = "sprinting at tick " + Bukkit.getCurrentTick();
				}
				maxFood[0] = Math.max(maxFood[0], thiefPlayer.getFoodLevel());
				var pace = chase.roaming().walker(thief).getPace();
				if (chase.thief().fleeing() && pace != Pace.FASTEST && offPace[0] == null) {
					offPace[0] = pace + " at tick " + Bukkit.getCurrentTick();
				}
				var current = chase.thief().fleeGoal();
				if (current != null) {
					double d = current.distance(thiefPlayer.getLocation());
					if (!current.equals(goal[0])) {
						goal[0] = current;
						from[0] = d;
						closest[0] = d;
					}
					closest[0] = Math.min(closest[0], d);
					progress[0] = Math.max(progress[0], from[0] - closest[0]);
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": t " + thiefPlayer.getLocation().toVector() + " food "
							+ thiefPlayer.getFoodLevel() + " fleeing " + chase.thief().fleeing() + " goal "
							+ chase.thief().fleeGoal() + " walker " + chase.roaming().walker(thief).getStatus());
				}
			});
			try {
				PaperServer.awaitTicks(TIRED_TICKS);
			} finally {
				cancel(tracer);
			}
			var context = String.join(" | ", trace);
			assertNull(sprinted[0], "the thief sprinted with no stamina: " + context);
			assertTrue(maxFood[0] <= TIRED_FOOD, "the food level rose to " + maxFood[0] + ": " + context);
			assertNull(offPace[0], "the fleeing thief's walker is not at its fastest pace: " + context);
			PaperServer.onMain(() -> {
				assertTrue(chase.thief().fleeing(), "the thief stopped fleeing: " + context);
				return null;
			});
			assertTrue(progress[0] >= TIRED_PROGRESS,
					"the thief came only " + progress[0] + " blocks closer to any flee goal: " + context);
			assertCleanLog(capture);
		}
	}

	@Test
	void aGuardCatchesAThiefFleeingBehindAWall() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1, NO_ESCAPE);
			var thief = round.thieves().getFirst();
			var guard = round.guard();
			enterMap(thief, round.spawn());
			assertEquals("SolarIndustries", PaperServer.onMain(() -> game().getMapName()),
					"WALL_FLEE_SPOT is a SolarIndustries spot: the test-bundle map changed");
			var spot = PaperServer.onMain(() -> WALL_FLEE_SPOT.toLocation(game().getWorld()));
			double fromGuard = PaperServer.onMain(() -> spot.distance(guard.player().getLocation()));
			assertTrue(fromGuard <= ThiefBrain.FLEE_RANGE, "the guard spawn is " + fromGuard
					+ " blocks from WALL_FLEE_SPOT, beyond FLEE_RANGE: the test-bundle map or its spawns changed");
			placeThief(guard, thief, List.of(spot), true, List.of());
			var hits = new Hits();
			var guardPlayer = guard.player();
			var thiefPlayer = thief.player();
			var thiefChase = PaperServer.onMain(() -> {
				Bukkit.getPluginManager().registerEvents(hits, JavaPlugin.getPlugin(Vi6Main.class));
				vi6Bots().seedRandom(ROUTE_SEED);
				return install(thief);
			});
			// The flee search is async and the thief stands still until
			// its path lands: the guard would spend that window closing
			// the gap, which decides the test on the search's cost
			// instead of on the chase. Let the search land, put the
			// thief back on the spot its path starts from, and only
			// then wake the guard: the race starts with both bots able
			// to move, however long the search took.
			PaperServer.awaitUntil(
					() -> thiefChase.thief().fleeing() && thiefChase.roaming().walker(thief).getPath() != null,
					PATH_TICKS);
			Vi6TestHooks.place(thiefPlayer, spot);
			float rate = PaperServer.onMain(() -> Bukkit.getServerTickManager().getTickRate());
			// Both bots search again as they run: at the harness's rate each search
			// costs many ticks, and which bot waits longer decided the race
			var guardChase = PaperServer.onMain(() -> {
				Bukkit.getServerTickManager().setTickRate(20);
				return install(guard);
			});
			var fled = new boolean[1];
			int[] lostTicks = {0};
			var sprinted = new boolean[1];
			var offPace = new ArrayList<String>();
			var trace = new ArrayList<String>();
			var tracer = watch(() -> {
				fled[0] |= thiefChase.thief().fleeing();
				if (guardChase.guard().targetLost()) {
					lostTicks[0]++;
				}
				var guardPace = guardChase.roaming().walker(guard).getPace();
				sprinted[0] |= guardChase.guard().target() != null && guardPlayer.isSprinting();
				if (guardChase.guard().target() != null && guardPace != Pace.FASTEST && offPace.size() < 3) {
					offPace.add("guard " + guardPace + " at tick " + Bukkit.getCurrentTick());
				}
				var thiefPace = thiefChase.roaming().walker(thief).getPace();
				if (thiefChase.thief().fleeing() && thiefPace != Pace.FASTEST && offPace.size() < 3) {
					offPace.add("thief " + thiefPace + " at tick " + Bukkit.getCurrentTick());
				}
				if (Bukkit.getCurrentTick() % 20 == 0) {
					trace.add(Bukkit.getCurrentTick() + ": g " + guardPlayer.getLocation().toVector() + " t "
							+ thiefPlayer.getLocation().toVector() + " target " + guardChase.guard().target() + " lost "
							+ lostTicks[0] + " fleeing " + thiefChase.thief().fleeing() + " goal "
							+ thiefChase.thief().fleeGoal());
				}
			});
			try {
				PaperServer.awaitUntil(() -> hits.count(guardPlayer, thiefPlayer) >= 1, FIGHT_TICKS);
			} catch (AssertionError e) {
				throw new AssertionError(
						"the guard never hit the thief: " + hits.hits + " " + String.join(" | ", trace), e);
			} finally {
				PaperServer.onMain(() -> {
					Bukkit.getServerTickManager().setTickRate(rate);
					HandlerList.unregisterAll(hits);
					return null;
				});
				cancel(tracer);
			}
			assertTrue(fled[0], "the thief never fled: " + String.join(" | ", trace));
			assertTrue(lostTicks[0] >= WALL_LOST_TICKS, "the guard lost sight of the thief for only " + lostTicks[0]
					+ " ticks: no wall on its flee: " + String.join(" | ", trace));
			assertTrue(sprinted[0], "the guard never sprinted while it had a target: " + String.join(" | ", trace));
			assertEquals(0, hits.count(thiefPlayer, guardPlayer), "the thief hit the guard: " + hits.hits);
			assertTrue(offPace.isEmpty(), "a chasing bot's walker is not at its fastest pace: " + offPace);
			assertCleanLog(capture);
		}
	}
}
