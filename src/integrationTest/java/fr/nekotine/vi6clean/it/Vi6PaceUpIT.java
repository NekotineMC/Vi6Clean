package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.exitContaining;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.hold;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.release;
import static fr.nekotine.vi6clean.it.Vi6StealIT.LEAVE_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6StealIT.steal;
import static fr.nekotine.vi6clean.it.Vi6StealIT.stealWith;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.BotBrain;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.RoamingBrain;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.configuration.InfiltrationPhaseConfig;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseLobby;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 7.21: a roaming thief paces up when walking finds no way. On the real
 * map, with the real brain, walker and finder: a goal only a sprint jump
 * reaches is walked to at {@link Pace#FASTEST} and {@link Pace#WALK} comes back
 * at the end of the leg; a goal reached at a walk, a goal no pace reaches, or a
 * body with no stamina never paces up.
 *
 * <p>
 * The tests only place bodies, aim the brain's random source ({@link Aim}), set
 * the config, the food and the phase, and watch ({@link Walk}). The walker
 * gives up a first search after 40 ticks, a few dozen milliseconds on this
 * harness: the brain then picks another goal. So the aim draws the tested goal
 * whenever it may be drawn, and a test waits for the attempt it is about rather
 * than assuming the first is it. Each test first checks, with a finder of its
 * own, the map facts it stands on ({@link #assertReach}).
 */
class Vi6PaceUpIT {

	/** The area the thieves start from, drawn between two tries of a goal. */
	private static final Cell START = new Cell(130, 9, 159);

	/**
	 * An area only a sprint jump, its path's last move, reaches, from the top of a
	 * ladder.
	 */
	private static final Cell SPRINT_GOAL = new Cell(130, 15, 151);

	/** An area only a sprint jump, near its path's end, reaches, with a run-up. */
	private static final Cell RUN_UP_GOAL = new Cell(154, 10, 130);

	/** An area reached at a walk. */
	private static final Cell WALK_GOAL = new Cell(126, 16, 105);

	/** An area no pace reaches. */
	private static final Cell NO_GOAL = new Cell(141, 9, 147);

	/**
	 * A thief spawn whose way in takes a sprint jump. Not Camion: a thief from
	 * there walks through its entrance box on a partial path, so whether it crosses
	 * paced up depends on how fast a search lands.
	 */
	private static final String SPRINT_SPAWN = "Jardin";

	/** Where walking leads from {@link #SPRINT_SPAWN}: short of its entrance. */
	private static final Cell SPRINT_SPAWN_DEAD_END = new Cell(186, 9, 99);

	/** Longer than any test. */
	private static final Duration NEVER = Duration.ofHours(1);

	private static final int FULL_FOOD = 20;

	/** The food level of an out-of-stamina thief: vanilla sprint needs more. */
	private static final int TIRED_FOOD = 6;

	/** Ticks a test may wait for its walk, several tries of the goal included. */
	private static final int WALK_TIMEOUT_TICKS = 6000;

	/**
	 * Walks that ended STUCK on a partial path with no pace-up before a test gives
	 * up waiting for one.
	 */
	private static final int MAX_PARTIAL_WALKS = 3;

	/** Ticks a lone thief may take to capture an artefact. */
	private static final int CAPTURE_TICKS = 300;

	/** Ticks a thief flees before the guard is taken away. */
	private static final int FLEE_TICKS = 20;

	/**
	 * How far, in blocks, a body may come down from the highest point of its walk
	 * to {@link #SPRINT_GOAL}, which only goes up, without having fallen: a jump's
	 * apex and a step.
	 */
	private static final double MAX_DROP = 2.3;

	/** The rules a thief searches under, for {@link #assertReach}. */
	private static final Supplier<PathRule> INSIDE = () -> Vi6PathRules.thiefInside(map(), false);

	private static final Supplier<PathRule> OUTSIDE = () -> Vi6PathRules.thiefOutside(map());

	private static final Supplier<PathRule> LEAVING = () -> Vi6PathRules.thiefInside(map(), true);

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	private static Cell cell(Location at) {
		return new Cell(at.getBlockX(), at.getBlockY(), at.getBlockZ());
	}

	/** Calls a package-private static method of {@code RoamAreas}. */
	private static List<?> roamAreas(String method) {
		try {
			var type = Vi6PathRules.class.getClassLoader().loadClass("fr.nekotine.vi6clean.bot.RoamAreas");
			var call = type.getDeclaredMethod(method, Vi6Map.class, World.class);
			call.setAccessible(true);
			return (List<?>) call.invoke(null, map(), game().getWorld());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("RoamAreas." + method + " is not callable", e);
		}
	}

	/** @return the goals a roaming brain draws from, in order; main thread only */
	private static List<Cell> areas() {
		return roamAreas("areas").stream().map(area -> cell((Location) area)).toList();
	}

	/** @return where a leaving thief walks, one per exit; main thread only */
	private static List<Cell> exitSpots() {
		return roamAreas("exitSpots").stream().map(spot -> {
			try {
				var location = spot.getClass().getDeclaredMethod("location");
				location.setAccessible(true);
				return cell((Location) location.invoke(spot));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException("ExitSpot.location is not callable", e);
			}
		}).toList();
	}

	/**
	 * Aims the brain's area picks: {@code want} whenever it may be drawn,
	 * {@code other} when {@code want} is the current goal, which is never drawn
	 * twice in a row.
	 */
	private static final class Aim implements RandomGenerator {

		private final List<Cell> areas;

		private final int want;

		private final int other;

		/** The brain's current goal; set once the brain is built. */
		private Supplier<@Nullable Location> goal = () -> null;

		Aim(List<Cell> areas, Cell want, Cell other) {
			this.areas = areas;
			this.want = areas.indexOf(want);
			this.other = areas.indexOf(other);
			assertTrue(this.want >= 0, "no roam area at " + want + ", the map moved: " + areas);
			assertTrue(this.other >= 0, "no roam area at " + other + ", the map moved: " + areas);
		}

		@Override
		public int nextInt(int bound) {
			var current = goal.get();
			int skip = current == null ? -1 : areas.indexOf(cell(current));
			int index = skip == want ? other : want;
			int expected = skip < 0 ? areas.size() : areas.size() - 1;
			if (bound != expected) {
				throw new IllegalStateException("a draw among " + bound + " areas, expected " + expected
						+ ": RoamAreas.pick changed, the picks are no longer aimed");
			}
			return skip >= 0 && index > skip ? index - 1 : index;
		}

		@Override
		public long nextLong() {
			throw new IllegalStateException("only area picks are aimed");
		}
	}

	/**
	 * The production finder, noting the pace and goal of each search asked of it.
	 */
	private static final class Searches implements PathFinder {

		private record Search(int tick, Cell to, Pace pace) {
		}

		private final PathFinder finder = new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class));

		private final List<Search> all = new ArrayList<>();

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule) {
			return find(from, to, rule, Pace.WALK);
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace) {
			note(to, pace);
			return finder.find(from, to, rule, pace);
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace,
				double stepHeight) {
			note(to, pace);
			return finder.find(from, to, rule, pace, stepHeight);
		}

		private void note(Location to, Pace pace) {
			all.add(new Search(Bukkit.getCurrentTick(), cell(to), pace));
		}

		long fastestTo(Cell to) {
			return all.stream().filter(s -> s.to().equals(to) && s.pace() == Pace.FASTEST).count();
		}
	}

	/** What was seen of the walk to one goal, one sample per tick. */
	private static final class Leg {

		final Cell goal;

		final int from;

		final String at;

		/** The pace of the leg's first tick, the one that picked its goal. */
		final Pace firstPace;

		int ticks;

		/** The last points of the partial and of the reaching path walked. */
		@Nullable Cell partialEnd;

		boolean reaching;

		/** Whether a path was held at the last sample. */
		boolean pathAtEnd;

		boolean sprinted;

		int fastestAt = -1;

		/** The first tick inside still walking and not at FASTEST. */
		@Nullable String slowInside;

		boolean seenEntering;

		/** The pace of the first tick inside, of a leg begun outside. */
		@Nullable Pace crossedAt;

		int minFood = Integer.MAX_VALUE;

		double minHealth = Double.POSITIVE_INFINITY;

		double top = Double.NEGATIVE_INFINITY;

		double drop;

		WalkStatus status = WalkStatus.IDLE;

		String last = "";

		Leg(Cell goal, Location at, Pace pace) {
			this.goal = goal;
			this.from = Bukkit.getCurrentTick();
			this.at = at.toVector().toString();
			this.firstPace = pace;
		}

		boolean fastest() {
			return fastestAt >= 0;
		}

		/** Measures {@link #drop} from the next sample on. */
		void restartDrop() {
			top = Double.NEGATIVE_INFINITY;
			drop = 0;
		}

		/** Whether it ended at its partial path's end, never paced up. */
		boolean gaveUpWalking() {
			return partialEnd != null && !fastest() && status == WalkStatus.STUCK;
		}

		@Override
		public String toString() {
			return "[" + from + " to " + goal + " from " + at + " at " + firstPace + ", " + ticks + " ticks"
					+ (partialEnd == null ? "" : ", partial to " + partialEnd) + (reaching ? ", reaching" : "")
					+ (partialEnd == null && !reaching ? ", no path" : "")
					+ (fastest() ? ", FASTEST from " + fastestAt : ", never FASTEST") + (sprinted ? ", sprinted" : "")
					+ (crossedAt == null ? "" : ", inside at " + crossedAt) + ", food from " + minFood
					+ ", health from " + minHealth + ", drop " + drop + ", last " + last + "]";
		}
	}

	/**
	 * Watches a roaming thief, once per tick: its {@link Leg legs}, split where the
	 * brain's goal changes, then the test's own {@code step}. A sample reads what
	 * the brain's tick before it left.
	 */
	private static final class Walk implements Runnable {

		final Bot bot;

		final RoamingBrain brain;

		final Searches searches;

		final List<Leg> legs = new ArrayList<>();

		private final Consumer<Walk> step;

		private @Nullable String failure;

		private @Nullable Leg current;

		Walk(Bot bot, RoamingBrain brain, Searches searches, Consumer<Walk> step) {
			this.bot = bot;
			this.brain = brain;
			this.searches = searches;
			this.step = step;
		}

		@Override
		public void run() {
			if (failure != null) {
				return;
			}
			try {
				sample();
				step.accept(this);
			} catch (Throwable t) {
				failure = Bukkit.getCurrentTick() + ": " + t;
			}
		}

		private void sample() {
			var goal = brain.goal();
			if (goal == null) {
				current = null;
				return;
			}
			var walker = brain.walker(bot);
			var player = bot.player();
			var at = player.getLocation();
			var pace = walker.getPace();
			var leg = current;
			if (leg == null || !leg.goal.equals(cell(goal))) {
				leg = new Leg(cell(goal), at, pace);
				legs.add(leg);
				current = leg;
			}
			leg.ticks++;
			leg.status = walker.getStatus();
			var path = walker.getPath();
			leg.pathAtEnd = path != null;
			if (path != null && path.canReachFinalPoint()) {
				leg.reaching = true;
			} else if (path != null) {
				leg.partialEnd = cell(path.getPoints().getLast());
			}
			if (pace != Pace.WALK && leg.fastestAt < 0) {
				leg.fastestAt = Bukkit.getCurrentTick();
			}
			leg.sprinted |= player.isSprinting();
			var state = Ioc.resolve(WrappingModule.class).getWrapperOptional(player, InMapPhasePlayerWrapper.class)
					.map(InMapPhasePlayerWrapper::getState).orElse(null);
			if (state == InMapState.ENTERING) {
				leg.seenEntering = true;
			} else if (state == InMapState.INSIDE) {
				if (leg.seenEntering && leg.crossedAt == null) {
					leg.crossedAt = pace;
				}
				if (leg.status == WalkStatus.WALKING && pace != Pace.FASTEST && leg.slowInside == null) {
					leg.slowInside = Bukkit.getCurrentTick() + ": " + pace + " at " + at.toVector();
				}
			}
			leg.minFood = Math.min(leg.minFood, player.getFoodLevel());
			leg.minHealth = Math.min(leg.minHealth, player.getHealth());
			leg.top = Math.max(leg.top, at.getY());
			leg.drop = Math.max(leg.drop, leg.top - at.getY());
			leg.last = Bukkit.getCurrentTick() + ": " + leg.status + " " + pace + " at " + at.toVector() + ", food "
					+ player.getFoodLevel() + (player.isSprinting() ? ", sprinting" : "");
		}

		/** Whether the thief is at FASTEST on a path that reaches {@code goal}. */
		boolean pacedUpTo(Cell goal) {
			var leg = current;
			var path = brain.walker(bot).getPath();
			return leg != null && leg.goal.equals(goal) && leg.status == WalkStatus.WALKING
					&& brain.walker(bot).getPace() == Pace.FASTEST && path != null && path.canReachFinalPoint();
		}

		/** @return the leg after {@code leg}, or {@code null} while it is the last */
		@Nullable Leg after(Leg leg) {
			int next = legs.indexOf(leg) + 1;
			return next < legs.size() ? legs.get(next) : null;
		}

		List<Leg> to(Cell goal) {
			return legs.stream().filter(l -> l.goal.equals(goal)).toList();
		}

		/** @return the first ended leg to {@code goal} that arrived, or null */
		@Nullable Leg arrivedAt(Cell goal) {
			return to(goal).stream().filter(l -> l.status == WalkStatus.ARRIVED && after(l) != null).findFirst()
					.orElse(null);
		}

		/** @return the first ended leg that gave up on a partial path, or null */
		@Nullable Leg gaveUpOn(Cell goal) {
			return to(goal).stream().filter(l -> l.gaveUpWalking() && after(l) != null).findFirst().orElse(null);
		}

		/** Whether waiting longer for a pace-up is pointless. */
		boolean neverPacesUp(int walks) {
			return legs.stream().noneMatch(Leg::fastest) && legs.stream().filter(Leg::gaveUpWalking).count() >= walks;
		}

		String state() throws Exception {
			return PaperServer.onMain(() -> "at " + bot.player().getLocation().toVector() + ", food "
					+ bot.player().getFoodLevel() + ", health " + bot.player().getHealth() + ", walker "
					+ brain.walker(bot).getStatus() + " " + brain.walker(bot).getPace() + ", goal " + brain.goal()
					+ ", legs " + legs + ", last searches "
					+ searches.all.subList(Math.max(0, searches.all.size() - 10), searches.all.size()));
		}

		/**
		 * Waits until {@code done}, or the watcher failed, or the budget is spent: the
		 * caller's asserts say what is missing.
		 *
		 * @return the state then, for messages
		 */
		String await(BooleanSupplier done, int timeoutTicks) throws Exception {
			try {
				PaperServer.awaitUntil(() -> failure != null || done.getAsBoolean(), timeoutTicks);
			} catch (AssertionError ignored) {
				// Out of budget: the asserts on the state say why
			}
			var state = state();
			JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("pace-up: " + state);
			assertNull(failure, () -> "the watcher failed: " + state);
			return state;
		}
	}

	/** What a test does while a {@link Walk} watches its thief. */
	private interface Body {
		void run(Walk walk) throws Exception;
	}

	/** Neither steals nor leaves, in a round longer than any test. */
	private static void roamOnly(InfiltrationPhaseConfig config) {
		config.lostDuration(NEVER);
		config.delayBetweenCapture(NEVER);
		config.delayBeforeEscape(NEVER);
	}

	/** A guard with no brain, and a thief with none yet. */
	private record Stage(Bot guard, Bot thief) {
	}

	/** A thief inside the map, standing at {@code at}, that only roams. */
	private static Stage inside(Cell at) throws Exception {
		var round = Vi6Fights.round(1, Vi6PaceUpIT::roamOnly);
		var thief = round.thieves().getFirst();
		enterMap(thief, round.spawn());
		placeAt(thief, at);
		return new Stage(round.guard(), thief);
	}

	private static void placeAt(Bot bot, Cell at) throws Exception {
		Vi6TestHooks.place(bot.player(), PaperServer.onMain(() -> at.feet(game().getWorld())));
		var now = PaperServer.onMain(() -> cell(bot.player().getLocation()));
		assertEquals(at, now, "the thief does not stand where it was placed: the map moved");
	}

	/** Keeps food where it is but for sprinting. */
	private static void noRegeneration() throws Exception {
		PaperServer.onMain(() -> {
			var asthma = Ioc.resolve(ConfigManager.class).getConfig().game().mechanics().asthma();
			asthma.walkRegenerationDelay(NEVER);
			asthma.idleRegenerationDelay(NEVER);
			return null;
		});
	}

	private static void food(Player player, int level) throws Exception {
		PaperServer.onMain(() -> {
			player.setFoodLevel(level);
			assertEquals(level, player.getFoodLevel(), "food level");
			return null;
		});
	}

	/** Checks which paces reach {@code to} from where the thief stands. */
	private static void assertReach(Bot thief, Cell to, Supplier<PathRule> rule, boolean walking, boolean fastest)
			throws Exception {
		assertReach(thief, PaperServer.onMain(() -> cell(thief.player().getLocation())), to, rule, walking, fastest);
	}

	private static void assertReach(Bot thief, Cell from, Cell to, Supplier<PathRule> rule, boolean walking,
			boolean fastest) throws Exception {
		assertEquals(walking, reaches(thief, from, to, rule, Pace.WALK),
				"the map moved: whether " + to + " is reached at WALK from " + from);
		assertEquals(fastest, reaches(thief, from, to, rule, Pace.FASTEST),
				"the map moved: whether " + to + " is reached at FASTEST from " + from);
	}

	private static boolean reaches(Bot thief, Cell from, Cell to, Supplier<PathRule> rule, Pace pace) throws Exception {
		return PaperServer.onMain(() -> {
			var world = game().getWorld();
			return new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class)).find(from.feet(world), to.feet(world),
					rule.get(), pace, thief.body().getStepHeight());
		}).get(30, TimeUnit.SECONDS).canReachFinalPoint();
	}

	/** Runs {@code body} with the chunks around {@code cells} loaded. */
	private static void holding(List<Cell> cells, Holding body) throws Exception {
		var held = PaperServer.onMain(() -> {
			var world = game().getWorld();
			var low = new Location(world, cells.stream().mapToInt(Cell::x).min().orElseThrow(), 0,
					cells.stream().mapToInt(Cell::z).min().orElseThrow());
			var high = new Location(world, cells.stream().mapToInt(Cell::x).max().orElseThrow(), 0,
					cells.stream().mapToInt(Cell::z).max().orElseThrow());
			return hold(low, high, AStarPathFinder.DEFAULT_MARGIN);
		});
		try {
			body.run();
		} finally {
			PaperServer.onMain(() -> {
				release(held);
				return null;
			});
		}
	}

	private interface Holding {
		void run() throws Exception;
	}

	/**
	 * Gives the thief a roaming brain aimed at {@code want}, then runs {@code body}
	 * while it walks, {@code step} running each tick.
	 */
	private static void roam(Bot thief, Cell want, Cell other, Consumer<Walk> step, Body body) throws Exception {
		walk(thief, want, other, step, body, (aim, finder) -> {
			var brain = new RoamingBrain(aim, finder);
			return new Brains(brain, brain);
		});
	}

	/** A bot's in-map brain, and the roaming brain in it. */
	private record Brains(BotBrain inMap, RoamingBrain roaming) {
	}

	private interface Builder {
		Brains build(RandomGenerator random, PathFinder finder);
	}

	private static void walk(Bot thief, Cell want, Cell other, Consumer<Walk> step, Body body, Builder builder)
			throws Exception {
		var inMap = new BotBrain[1];
		var walk = PaperServer.onMain(() -> {
			var aim = new Aim(areas(), want, other);
			var searches = new Searches();
			var brains = builder.build(aim, searches);
			aim.goal = brains.roaming()::goal;
			inMap[0] = brains.inMap();
			return new Walk(thief, brains.roaming(), searches, step);
		});
		var watcher = Vi6Fights.watch(walk);
		try {
			PaperServer.onMain(() -> {
				vi6Bots().setBrain(thief, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, inMap[0]));
				return null;
			});
			body.run(walk);
		} finally {
			Vi6Fights.cancel(watcher);
		}
	}

	private static void watchOnly(Walk walk) {
		// The legs say it all
	}

	/** Asserts that each goal was picked at a walk, the leg before it ended. */
	private static void assertWalksAfterEachLeg(Walk walk, String state) {
		for (var leg : walk.legs) {
			assertEquals(Pace.WALK, leg.firstPace,
					() -> "not back at WALK the tick after a leg ended, on " + leg + ": " + state);
		}
	}

	private static void assertNeverPacedUp(Walk walk, Cell goal, String state) {
		for (var leg : walk.to(goal)) {
			assertFalse(leg.fastest(), () -> "the thief paced up on " + leg + ": " + state);
			assertFalse(leg.sprinted, () -> "the thief sprinted on " + leg + ": " + state);
		}
	}

	@Test
	void aThiefPacesUpToAGoalOnlyASprintJumpReaches() throws Exception {
		arrivesPacedUp(RUN_UP_GOAL);
	}

	@Test
	void aThiefPacesUpToTheAreaASprintJumpFromALadderReaches() throws Exception {
		arrivesPacedUp(SPRINT_GOAL);
	}

	private static void arrivesPacedUp(Cell goal) throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, goal), () -> {
				assertReach(thief, goal, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				roam(thief, goal, START, Vi6PaceUpIT::watchOnly, walk -> {
					var state = walk.await(() -> walk.arrivedAt(goal) != null || walk.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertTrue(walk.legs.stream().anyMatch(Leg::fastest),
							() -> "the thief never paced up to " + goal + ": " + state);
					var arrived = walk.arrivedAt(goal);
					assertNotNull(arrived, () -> "the thief never reached " + goal + ": " + state);
					assertTrue(arrived.fastest(), () -> "it arrived without FASTEST: " + state);
					assertTrue(arrived.sprinted, () -> "it arrived without sprinting: " + state);
					assertWalksAfterEachLeg(walk, state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefWalksToAGoalWalkingReaches() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, WALK_GOAL), () -> {
				assertReach(thief, WALK_GOAL, INSIDE, true, true);
				food(thief.player(), FULL_FOOD);
				roam(thief, WALK_GOAL, START, Vi6PaceUpIT::watchOnly, walk -> {
					var state = walk.await(() -> walk.arrivedAt(WALK_GOAL) != null, WALK_TIMEOUT_TICKS);
					assertNotNull(walk.arrivedAt(WALK_GOAL),
							() -> "the thief never reached " + WALK_GOAL + ": " + state);
					assertNeverPacedUp(walk, WALK_GOAL, state);
					assertEquals(0, walk.searches.fastestTo(WALK_GOAL),
							() -> "a search at FASTEST for a goal walking reaches: " + state);
					for (var leg : walk.to(WALK_GOAL)) {
						assertEquals(FULL_FOOD, leg.minFood, () -> "walking cost food on " + leg + ": " + state);
					}
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefDoesNotPaceUpToAGoalNoPaceReaches() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, NO_GOAL), () -> {
				assertReach(thief, NO_GOAL, INSIDE, false, false);
				food(thief.player(), FULL_FOOD);
				roam(thief, NO_GOAL, START, Vi6PaceUpIT::watchOnly, walk -> {
					var state = walk.await(() -> walk.gaveUpOn(NO_GOAL) != null, WALK_TIMEOUT_TICKS);
					// Never vacuous: a partial path was walked to its end, then a new goal
					assertNeverPacedUp(walk, NO_GOAL, state);
					assertNotNull(walk.gaveUpOn(NO_GOAL), () -> "the thief did not walk a partial path toward "
							+ NO_GOAL + " to its end, then go on to another goal: " + state);
					assertTrue(walk.searches.fastestTo(NO_GOAL) <= walk.to(NO_GOAL).size(),
							() -> "more than one extra search per walk: " + state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefWithNoStaminaDoesNotPaceUp() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				noRegeneration();
				food(thief.player(), TIRED_FOOD);
				roam(thief, SPRINT_GOAL, START, Vi6PaceUpIT::watchOnly, walk -> {
					var state = walk.await(() -> walk.gaveUpOn(SPRINT_GOAL) != null, WALK_TIMEOUT_TICKS);
					assertNeverPacedUp(walk, SPRINT_GOAL, state);
					assertEquals(0, walk.searches.fastestTo(SPRINT_GOAL),
							() -> "a search at FASTEST for a body that cannot sprint: " + state);
					assertNotNull(walk.gaveUpOn(SPRINT_GOAL), () -> "the thief did not walk a partial path toward "
							+ SPRINT_GOAL + " to its end, then go on to another goal: " + state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefOutOfStaminaMidLegStopsBeforeTheJump() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			var player = thief.player();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				noRegeneration();
				food(player, FULL_FOOD);
				double health = PaperServer.onMain(player::getHealth);
				var tired = new Leg[1];
				// The tick it takes up the path with the jump: the walker's own search, at
				// FASTEST, has landed, and the jump is the path's last move
				roam(thief, SPRINT_GOAL, START, walk -> {
					if (tired[0] == null && walk.pacedUpTo(SPRINT_GOAL)) {
						tired[0] = walk.legs.getLast();
						// Before, it may have slid down the ladder, waiting for the search
						tired[0].restartDrop();
						player.setFoodLevel(TIRED_FOOD);
					}
				}, walk -> {
					var state = walk.await(() -> tired[0] != null && walk.after(tired[0]) != null
							|| walk.neverPacesUp(MAX_PARTIAL_WALKS), WALK_TIMEOUT_TICKS);
					var leg = tired[0];
					assertNotNull(leg, () -> "the thief never paced up to " + SPRINT_GOAL + ": " + state);
					var next = walk.after(leg);
					assertNotNull(next, () -> "out of stamina, the thief kept its goal: " + state);
					assertEquals(WalkStatus.STUCK, leg.status, () -> "it did not stop STUCK, on " + leg + ": " + state);
					assertTrue(leg.drop <= MAX_DROP, () -> "it fell, on " + leg + ": " + state);
					assertEquals(health, leg.minHealth, () -> "it lost health, on " + leg + ": " + state);
					assertEquals(Pace.WALK, next.firstPace, () -> "it is not back at WALK, on " + next + ": " + state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefThatPacedUpToGetInStaysFastestUntilItsGoal() throws Exception {
		try (var capture = new LogCapture()) {
			var bots = Vi6TestHooks.spawnBots(2);
			var thief = bots.get(1);
			Vi6TestHooks.putOnTeams(List.of(bots.get(0).player()), List.of(thief.player()));
			Vi6TestHooks.forceKoths();
			PaperServer.onMain(() -> {
				roamOnly(Ioc.resolve(ConfigManager.class).getConfig().game().infiltration());
				return null;
			});
			Vi6TestHooks.goToInfiltration(SPRINT_SPAWN);
			PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
			var spawn = PaperServer.onMain(() -> cell(thief.player().getLocation()));
			holding(List.of(spawn, WALK_GOAL, START), () -> {
				// Inside, both goals are reached at a walk: only the leg begun outside, not
				// the way left to walk, keeps the thief at FASTEST
				assertReach(thief, WALK_GOAL, OUTSIDE, false, true);
				assertReach(thief, START, OUTSIDE, false, true);
				assertReach(thief, SPRINT_SPAWN_DEAD_END, START, OUTSIDE, false, true);
				assertReach(thief, WALK_GOAL, START, INSIDE, true, true);
				roam(thief, START, WALK_GOAL, Vi6PaceUpIT::watchOnly, walk -> {
					var state = walk.await(() -> walk.arrivedAt(START) != null || walk.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertTrue(walk.legs.stream().anyMatch(Leg::fastest),
							() -> "the thief never paced up to get in: " + state);
					PaperServer.onMain(() -> {
						assertTrue(inMapWrapper(thief.player()).isInside(), "the thief never got inside: " + state);
						return null;
					});
					var crossing = walk.legs.stream().filter(l -> l.crossedAt != null).findFirst().orElse(null);
					assertNotNull(crossing, () -> "the thief changed goal as it crossed its entrance: " + state);
					assertEquals(Pace.FASTEST, crossing.crossedAt,
							() -> "the thief slowed down as it crossed its entrance, on " + crossing + ": " + state);
					assertNull(crossing.slowInside,
							() -> "the thief slowed down before its goal, on " + crossing + ": " + state);
					// The search started inside may outlast the walker's wait for a first
					// path: only then may the leg end short of its goal
					assertTrue(crossing.status == WalkStatus.ARRIVED || !crossing.pathAtEnd,
							() -> "the thief did not reach the goal it got in for, on " + crossing + ": " + state);
					assertNotNull(walk.arrivedAt(START), () -> "the thief never reached " + START + ": " + state);
					assertWalksAfterEachLeg(walk, state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aLeavingThiefPacesUpToAnExit() throws Exception {
		try (var capture = new LogCapture()) {
			var steal = steal(Duration.ofSeconds(1));
			var thief = steal.thief();
			var player = thief.player();
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
			stealWith(steal, artefact);
			PaperServer.awaitUntil(artefact::isCaptured, CAPTURE_TICKS);
			// Idle until it may leave, so that its walk out starts where it is placed
			PaperServer.onMain(() -> {
				vi6Bots().setBrain(thief, null);
				return null;
			});
			PaperServer.awaitUntil(() -> inMapWrapper(player).canLeaveMap(), CAPTURE_TICKS);
			var exits = PaperServer.onMain(Vi6PaceUpIT::exitSpots);
			var around = new ArrayList<>(exits);
			around.add(SPRINT_GOAL);
			holding(around, () -> {
				placeAt(thief, SPRINT_GOAL);
				var reached = new ArrayList<Cell>();
				for (var exit : exits) {
					assertFalse(reaches(thief, SPRINT_GOAL, exit, LEAVING, Pace.WALK),
							"the map moved: exit spot " + exit + " is reached at WALK from " + SPRINT_GOAL);
					if (reaches(thief, SPRINT_GOAL, exit, LEAVING, Pace.FASTEST)) {
						reached.add(exit);
					}
				}
				assertFalse(reached.isEmpty(),
						"the map moved: no exit of " + exits + " is reached at FASTEST from " + SPRINT_GOAL);
				var hasLeft = new boolean[1];
				var exitAtLeave = new String[1];
				roam(thief, START, WALK_GOAL, walk -> {
					if (hasLeft[0]) {
						return;
					}
					if (inMapWrapper(player).hasLeft()) {
						hasLeft[0] = true;
						return;
					}
					// Where it stands before the move that leaves
					exitAtLeave[0] = exitContaining(player.getLocation().toVector());
				}, walk -> {
					var state = walk.await(() -> hasLeft[0] || walk.neverPacesUp(exits.size()), LEAVE_TIMEOUT_TICKS);
					assertTrue(walk.legs.stream().allMatch(l -> exits.contains(l.goal)),
							() -> "the thief walked elsewhere than to an exit: " + state);
					assertTrue(walk.legs.stream().anyMatch(l -> l.fastest() && l.sprinted),
							() -> "the leaving thief never paced up: " + state);
					assertTrue(hasLeft[0], () -> "the thief did not leave the map: " + state);
					assertNotNull(exitAtLeave[0], () -> "the thief did not leave through an exit: " + state);
					assertWalksAfterEachLeg(walk, state);
					PaperServer.awaitTicks(2);
					assertEquals(Pace.WALK, PaperServer.onMain(() -> walk.brain.walker(thief).getPace()),
							() -> "not back at WALK once it left: " + state);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aPacedUpThiefFleesAtFastestThenRoamsAtAWalk() throws Exception {
		try (var capture = new LogCapture()) {
			var stage = inside(START);
			var thief = stage.thief();
			var player = thief.player();
			var guard = stage.guard().player();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				food(player, FULL_FOOD);
				var chase = new ChaseBrain[1];
				var guardAt = new Location[1];
				int[] fleeTicks = {0};
				var slowFlee = new String[1];
				var roamed = new Pace[1];
				walk(thief, SPRINT_GOAL, START, walk -> {
					var pace = walk.brain.walker(thief).getPace();
					if (guardAt[0] == null) {
						if (walk.pacedUpTo(SPRINT_GOAL)) {
							guardAt[0] = inSightOf(player);
							guard.teleport(guardAt[0]);
						}
					} else if (chase[0].fleeing()) {
						if (pace != Pace.FASTEST && slowFlee[0] == null) {
							slowFlee[0] = Bukkit.getCurrentTick() + ": " + pace;
						}
						if (++fleeTicks[0] == FLEE_TICKS) {
							guard.teleport(farFrom(player));
						}
					} else if (fleeTicks[0] > 0 && roamed[0] == null) {
						roamed[0] = pace;
					}
				}, walk -> {
					var state = walk.await(() -> roamed[0] != null || walk.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertNotNull(guardAt[0], () -> "the thief never paced up to " + SPRINT_GOAL + ": " + state);
					assertTrue(fleeTicks[0] >= FLEE_TICKS, () -> "the thief fled for " + fleeTicks[0]
							+ " ticks from the guard at " + guardAt[0].toVector() + ": " + state);
					assertNull(slowFlee[0], () -> "the thief did not flee at FASTEST: " + slowFlee[0] + ", " + state);
					assertEquals(Pace.WALK, roamed[0],
							() -> "the pace of the first roaming tick after the flight: " + state);
				}, (random, finder) -> {
					chase[0] = new ChaseBrain(random, finder);
					return new Brains(chase[0], chase[0].roaming());
				});
			});
			assertCleanLog(capture);
		}
	}

	/** @return a spot a guard sees {@code thief} from; main thread only */
	private static Location inSightOf(Player thief) {
		var at = thief.getLocation();
		return Vi6Fights.spots(at, 2, Vi6Fights.NEAR).stream()
				.filter(s -> !Vi6Fights.blocked(s.clone().add(0, 1.62, 0), at)).findFirst()
				.orElseThrow(() -> new IllegalStateException("no spot in sight of the thief at " + at.toVector()));
	}

	/** @return the thief spawn, outside the map, farthest from the thief */
	private static Location farFrom(Player thief) {
		var at = thief.getLocation().toVector();
		return map().getThiefSpawns().values().stream().map(s -> s.getSpawnPoint().toVector())
				.max(Comparator.comparingDouble(at::distance)).orElseThrow().toLocation(game().getWorld());
	}

	@Test
	void aPacedUpThiefWalksAgainOnceThePhaseEnds() throws Exception {
		interrupted("the phase ended", _ -> game().getPhaseMachine().goTo(Vi6PhaseLobby.class, null));
	}

	@Test
	void aPacedUpThiefWalksAgainOnceHalted() throws Exception {
		interrupted("the brain was halted", walk -> vi6Bots().setBrain(walk.bot, null));
	}

	/** Runs {@code cut}, which halts the brain, on a paced-up thief's leg. */
	private static void interrupted(String what, Consumer<Walk> cut) throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				var done = new boolean[1];
				roam(thief, SPRINT_GOAL, START, walk -> {
					if (!done[0] && walk.pacedUpTo(SPRINT_GOAL)) {
						done[0] = true;
						cut.accept(walk);
					}
				}, walk -> {
					var before = walk.await(() -> done[0] || walk.neverPacesUp(MAX_PARTIAL_WALKS), WALK_TIMEOUT_TICKS);
					assertTrue(done[0], () -> "the thief never paced up to " + SPRINT_GOAL + ": " + before);
					PaperServer.awaitTicks(3);
					var state = "after " + what + ": " + walk.state();
					PaperServer.onMain(() -> {
						var walker = walk.brain.walker(thief);
						assertEquals(Pace.WALK, walker.getPace(), () -> "pace " + state);
						assertEquals(WalkStatus.IDLE, walker.getStatus(), () -> "walker status " + state);
						assertNull(walk.brain.goal(), () -> "goal " + state);
						assertFalse(thief.isForward(), () -> "forward held " + state);
						assertFalse(thief.isSprint(), () -> "sprint held " + state);
						assertFalse(thief.isJump(), () -> "jump held " + state);
						assertNull(thief.getHeading(), () -> "heading set " + state);
						return null;
					});
				});
			});
			assertCleanLog(capture);
		}
	}
}
