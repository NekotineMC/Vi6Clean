package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.enterMap;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.exitContaining;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.stepInto;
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
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.random.RandomGenerator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.BlockView;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.Passage;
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
 * body with no stamina never paces up. Story 7.11: a roaming guard is at
 * {@link Pace#FASTEST} all the time.
 *
 * <p>
 * The tests only place bodies, aim the brain's random source ({@link Aim}), set
 * the config, the food and the phase, hold back an answer of the real finder
 * ({@link Searches}), and watch ({@link Walk}). The walker gives up a first
 * search after 40 ticks, a few dozen milliseconds on this harness: the brain
 * then picks another goal. So the aim draws the tested goal whenever it may be
 * drawn, and a test waits for the attempt it is about rather than assuming the
 * first is it. Each test first checks, with a finder of its own, the map facts
 * it stands on ({@link #assertReach}).
 */
class Vi6PaceUpIT {

	/** The area the thieves start from, drawn between two tries of a goal. */
	private static final Cell START = new Cell(130, 9, 159);

	/**
	 * An area only a sprint jump, its path's last move, reaches, from the top of a
	 * ladder.
	 */
	private static final Cell SPRINT_GOAL = new Cell(130, 15, 151);

	/** An area reached at a walk. */
	private static final Cell WALK_GOAL = new Cell(126, 16, 105);

	/** An area with a glass pane on its north side. */
	private static final Cell PANE_AREA = new Cell(113, 12, 186);

	/** An area no pace reaches. */
	private static final Cell NO_GOAL = new Cell(141, 9, 147);

	/**
	 * A thief spawn whose way in takes a sprint jump, once its walked one is
	 * {@link #sprintedIn closed}: the only one, every other has more.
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
	static final int WALK_TIMEOUT_TICKS = 6000;

	/**
	 * Walks that ended STUCK on a partial path with no pace-up before a test gives
	 * up waiting for one.
	 */
	private static final int MAX_PARTIAL_WALKS = 3;

	/** Ticks a search may take to land. */
	private static final int SEARCH_TIMEOUT_TICKS = 2000;

	/** Ticks a late answer is given to spoil what goes on. */
	private static final int LATE_TICKS = 10;

	/** Ticks a thief is seen waiting at the end of its partial path. */
	private static final int WAIT_TICKS = 5;

	/**
	 * How far, in blocks, a body may stand from its partial path's last point, on
	 * each axis, and count as at its end: it coasts a little once stopped, and may
	 * be stopped by a wall in the last block.
	 */
	private static final double END_REACH = 1;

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

	/**
	 * The block a body stands in on the take-off of the jump to
	 * {@link #SPRINT_GOAL}: the path's point is 129 15 148, but its floor is a
	 * bottom slab, whose top is at y 14.5.
	 */
	private static final Cell TAKE_OFF = new Cell(129, 14, 148);

	private static final double TAKE_OFF_Y = 14.5;

	/**
	 * Ticks a thief that arrived in the exit box may take to be out of the map: its
	 * brain has picked the next exit by then.
	 */
	private static final int LEAVE_TICKS = 5;

	/** Where a thief leaving by the Secretariat walks. */
	private static final Cell SECRETARIAT_EXIT = new Cell(200, 13, 146);

	/** The rules a thief searches under, for {@link #assertReach}. */
	private static final Supplier<PathRule> INSIDE = () -> Vi6PathRules.thiefInside(map(), false);

	private static final Supplier<PathRule> OUTSIDE = () -> sprintedIn(Vi6PathRules.thiefOutside(map()));

	private static final Supplier<PathRule> LEAVING = () -> Vi6PathRules.thiefInside(map(), true);

	private static final Supplier<PathRule> GUARD = () -> Vi6PathRules.guard(map());

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	private static Cell cell(Vector at) {
		return new Cell(at.getBlockX(), at.getBlockY(), at.getBlockZ());
	}

	static Cell cell(Location at) {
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
	static List<Cell> areas() {
		return roamAreas("areas").stream().map(area -> cell((Location) area)).toList();
	}

	/** @return where a leaving thief walks, one per exit; main thread only */
	static List<Cell> exitSpots() {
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

		private int want;

		private int other;

		/** The brain's current goal; set once the brain is built. */
		private Supplier<@Nullable Location> goal = () -> null;

		Aim(List<Cell> areas, Cell want, Cell other) {
			this.areas = areas;
			at(want, other);
		}

		/** Aims anew, from the next pick on; main thread only once in use. */
		void at(Cell want, Cell other) {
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

	/** A search asked of the finder, at the walker's pace then. */
	private record Search(int tick, Cell to, Pace pace, Pace walkerPace) {

		/**
		 * Whether the brain asked for it, to know if pacing up helps: the walker, when
		 * it searches at FASTEST, is at that pace already.
		 */
		boolean isBrains() {
			return pace == Pace.FASTEST && walkerPace == Pace.WALK;
		}
	}

	/** A real answer, {@code real}, that the asker gets only once released. */
	private record Held(CompletableFuture<PathResult> real, CompletableFuture<PathResult> given) {
	}

	/** Which of the brain's searches at FASTEST have their answer held back. */
	private enum Hold {
		NONE, NEXT, ALL
	}

	/**
	 * The production finder, noting the pace and goal of each search asked of it.
	 * It may hold back the answers to the brain's own searches at FASTEST, never to
	 * the walker's. Main thread only.
	 */
	private static final class Searches implements PathFinder {

		private final PathFinder finder = new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class));

		private final List<Search> all = new ArrayList<>();

		private final UnaryOperator<PathRule> closing;

		Searches(UnaryOperator<PathRule> closing) {
			this.closing = closing;
		}

		/** The walker's pace; set once the brain is built. */
		private Supplier<Pace> walkerPace = () -> Pace.WALK;

		private Hold hold = Hold.NONE;

		/** The answer held back, or {@code null}. */
		private @Nullable Held held;

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule) {
			return find(from, to, rule, Pace.WALK);
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace) {
			return answer(note(to, pace), finder.find(from, to, closing.apply(rule), pace));
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace,
				double stepHeight) {
			return answer(note(to, pace), finder.find(from, to, closing.apply(rule), pace, stepHeight));
		}

		private Search note(Location to, Pace pace) {
			var search = new Search(Bukkit.getCurrentTick(), cell(to), pace, walkerPace.get());
			all.add(search);
			return search;
		}

		private CompletableFuture<PathResult> answer(Search search, CompletableFuture<PathResult> real) {
			if (hold == Hold.NONE || !search.isBrains()) {
				return real;
			}
			if (hold == Hold.NEXT) {
				hold = Hold.NONE;
			}
			held = new Held(real, new CompletableFuture<>());
			return held.given();
		}

		/** Whether an answer is held back that could be released now. */
		boolean landed() {
			return held != null && held.real().isDone();
		}

		/**
		 * Gives the asker the real answer held back, which reaches the goal: one that
		 * did not would pace nobody up.
		 */
		void release() {
			var answer = held;
			assertNotNull(answer, "no answer is held back");
			assertTrue(answer.real().isDone(), "the search has not landed yet");
			var path = answer.real().join();
			assertTrue(path.canReachFinalPoint(), "the answer held back does not reach the goal");
			held = null;
			answer.given().complete(path);
		}
	}

	/**
	 * @return {@code rule}, less the grass before the Jardin's entrance, from which
	 *         a thief steps up onto the trapdoors since Story 7.29: the leap onto
	 *         them is left
	 */
	static PathRule sprintedIn(PathRule rule) {
		return new PathRule() {
			@Override
			public boolean allows(BlockView view, int x, int y, int z) {
				return !(x >= 187 && x <= 191 && y == 9 && (z == 98 || z == 99)) && rule.allows(view, x, y, z);
			}

			@Override
			public double cost(BlockView view, int x, int y, int z) {
				return rule.cost(view, x, y, z);
			}

			@Override
			public Passage passage(BlockView view, int x, int y, int z) {
				return rule.passage(view, x, y, z);
			}
		};
	}

	/** What was seen of the walk to one goal, one sample per tick. */
	static final class Leg implements Cloneable {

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

		/** Where the body was at the last sample. */
		Vector end = new Vector();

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

		/**
		 * Whether it was last seen STUCK at its partial path's end, never paced up.
		 */
		boolean gaveUpWalking() {
			return partialEnd != null && !fastest() && status == WalkStatus.STUCK
					&& Math.abs(end.getX() - partialEnd.x() - 0.5) <= END_REACH
					&& Math.abs(end.getY() - partialEnd.y()) <= END_REACH
					&& Math.abs(end.getZ() - partialEnd.z() - 0.5) <= END_REACH;
		}

		Leg copy() {
			try {
				var copy = (Leg) clone();
				copy.end = end.clone();
				return copy;
			} catch (CloneNotSupportedException e) {
				throw new IllegalStateException(e);
			}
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
	 * What was seen of a roaming bot: its {@link Leg legs} and the searches made
	 * for them. The one a {@link Walk} fills is for the main thread only; a
	 * {@link #copy} is the test's.
	 */
	record Seen(List<Leg> legs, List<Search> searches, String state) {

		/** By its first tick: {@code leg} may come from another copy. */
		private int index(Leg leg) {
			for (int i = 0; i < legs.size(); i++) {
				if (legs.get(i).from == leg.from) {
					return i;
				}
			}
			throw new IllegalArgumentException("not a leg seen: " + leg);
		}

		Leg same(Leg leg) {
			return legs.get(index(leg));
		}

		/** @return the leg after {@code leg}, or {@code null} while it is the last */
		@Nullable Leg after(Leg leg) {
			int next = index(leg) + 1;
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

		/** @return the ended legs that gave up at the end of a partial path */
		List<Leg> gaveUpOn(Cell goal) {
			return to(goal).stream().filter(l -> l.gaveUpWalking() && after(l) != null).toList();
		}

		/** Whether waiting longer for a pace-up is pointless. */
		boolean neverPacesUp(int walks) {
			return legs.stream().noneMatch(Leg::fastest) && legs.stream().filter(Leg::gaveUpWalking).count() >= walks;
		}

		long fastestTo(Cell to) {
			return searches.stream().filter(s -> s.to().equals(to) && s.pace() == Pace.FASTEST).count();
		}

		/**
		 * @return the searches made from the tick {@code leg} began, which is the one
		 *         its goal was picked on, to the one before the next leg's
		 */
		List<Search> during(Leg leg) {
			var next = after(leg);
			int end = next == null ? Integer.MAX_VALUE : next.from;
			return searches.stream().filter(s -> s.tick() >= leg.from && s.tick() < end).toList();
		}

		/** @return the brain's own searches at FASTEST made during {@code leg} */
		long brainsDuring(Leg leg) {
			return during(leg).stream().filter(Search::isBrains).count();
		}

		Seen copy(String state) {
			return new Seen(legs.stream().map(Leg::copy).toList(), List.copyOf(searches), state);
		}

		@Override
		public String toString() {
			return state;
		}
	}

	/**
	 * Watches a roaming bot, once per tick: its {@link Leg legs}, split where the
	 * brain's goal changes, then the test's own {@code step}. A sample reads what
	 * the brain's tick before it left.
	 */
	static final class Walk implements Runnable {

		final Bot bot;

		final RoamingBrain brain;

		final Searches searches;

		final Aim aim;

		/** What was seen so far; main thread only. */
		final Seen live;

		private final BotBrain inMap;

		private final Consumer<Walk> step;

		private @Nullable String failure;

		private @Nullable Leg current;

		Walk(Bot bot, Brains brains, Searches searches, Aim aim, Consumer<Walk> step) {
			this.bot = bot;
			this.brain = brains.roaming();
			this.inMap = brains.inMap();
			this.searches = searches;
			this.aim = aim;
			this.live = new Seen(new ArrayList<>(), searches.all, "live");
			this.step = step;
		}

		/** Gives the bot its brain, or gives it back; main thread only. */
		void start() {
			vi6Bots().setBrain(bot, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, inMap));
		}

		/** @return the leg being walked, or {@code null}; main thread only */
		@Nullable Leg current() {
			return current;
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
			if (goal == null || brain.stealing() != null) {
				// A steal ends the leg, though the brain keeps its goal until it is over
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
				live.legs().add(leg);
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
			leg.end = at.toVector();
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

		/**
		 * Whether the bot walks to {@code goal}, on a leg begun after {@code tick} and
		 * a path that reaches it.
		 */
		boolean onItsWayTo(Cell goal, int tick) {
			var leg = current;
			return leg != null && leg.from > tick && leg.goal.equals(goal) && leg.status == WalkStatus.WALKING
					&& leg.reaching;
		}

		/** @return the state now, for messages; main thread only */
		private String describe() {
			var searched = searches.all;
			return "at " + bot.player().getLocation().toVector() + ", food " + bot.player().getFoodLevel() + ", health "
					+ bot.player().getHealth() + ", walker " + brain.walker(bot).getStatus() + " "
					+ brain.walker(bot).getPace() + ", goal " + brain.goal() + ", legs " + live.legs()
					+ ", last searches " + searched.subList(Math.max(0, searched.size() - 10), searched.size());
		}

		String state() throws Exception {
			return PaperServer.onMain(this::describe);
		}

		/**
		 * Waits until {@code done}, asked on the main thread, or the watcher failed, or
		 * the budget is spent: the caller's asserts say what is missing.
		 *
		 * @return what was seen until then, copied on the main thread: the watcher goes
		 *         on
		 */
		Seen await(Predicate<Seen> done, int timeoutTicks) throws Exception {
			try {
				PaperServer.awaitUntil(() -> failure != null || done.test(live), timeoutTicks);
			} catch (AssertionError ignored) {
				// Out of budget: the asserts on what was seen say why
			}
			var failed = new String[1];
			var seen = PaperServer.onMain(() -> {
				failed[0] = failure;
				return live.copy(describe());
			});
			JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("pace-up: " + seen);
			assertNull(failed[0], () -> "the watcher failed: " + seen);
			return seen;
		}
	}

	/** What a test does while a {@link Walk} watches its thief. */
	interface Body {
		void run(Walk walk) throws Exception;
	}

	/** Neither steals nor leaves, in a round longer than any test. */
	static void roamOnly(InfiltrationPhaseConfig config) {
		config.lostDuration(NEVER);
		config.delayBetweenCapture(NEVER);
		config.delayBeforeEscape(NEVER);
	}

	/** A guard with no brain, and a thief with none yet. */
	private record Stage(Bot guard, Bot thief) {
	}

	/** A guard standing at {@code at}, the thief left outside the map. */
	private static Bot guardAt(Cell at) throws Exception {
		var guard = Vi6Fights.round(1, Vi6PaceUpIT::roamOnly).guard();
		placeAt(guard, at);
		return guard;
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
		assertEquals(at, now, "the bot does not stand where it was placed: the map moved");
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
		var world = PaperServer.onMain(() -> game().getWorld());
		return search(thief, from.feet(world), to.feet(world), rule, pace).canReachFinalPoint();
	}

	/**
	 * @return the answer of a finder of the test's own, for {@code thief}'s body;
	 *         the chunks around must be {@link #holding held}
	 */
	static PathResult search(Bot thief, Location from, Location to, Supplier<PathRule> rule, Pace pace)
			throws Exception {
		return PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class)).find(from, to,
				rule.get(), pace, thief.body().getStepHeight())).get(30, TimeUnit.SECONDS);
	}

	/** Runs {@code body} with the chunks around {@code cells} loaded. */
	static void holding(List<Cell> cells, Holding body) throws Exception {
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

	interface Holding {
		void run() throws Exception;
	}

	/**
	 * Gives the thief a roaming brain aimed at {@code want}, then runs {@code body}
	 * while it walks, {@code step} running each tick.
	 */
	static void roam(Bot thief, Cell want, Cell other, Consumer<Walk> step, Body body) throws Exception {
		roam(thief, want, other, step, body, UnaryOperator.identity());
	}

	/** The same, every search made under the brain's rule less what it closes. */
	static void roam(Bot thief, Cell want, Cell other, Consumer<Walk> step, Body body, UnaryOperator<PathRule> closing)
			throws Exception {
		walk(thief, want, other, step, body, closing, (aim, finder) -> {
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

	private static void walk(Bot thief, Cell want, Cell other, Consumer<Walk> step, Body body,
			UnaryOperator<PathRule> closing, Builder builder) throws Exception {
		var walk = PaperServer.onMain(() -> {
			var aim = new Aim(areas(), want, other);
			var searches = new Searches(closing);
			var brains = builder.build(aim, searches);
			aim.goal = brains.roaming()::goal;
			searches.walkerPace = () -> brains.roaming().walker(thief).getPace();
			return new Walk(thief, brains, searches, aim, step);
		});
		var watcher = Vi6Fights.watch(walk);
		try {
			PaperServer.onMain(() -> {
				walk.start();
				return null;
			});
			body.run(walk);
		} finally {
			Vi6Fights.cancel(watcher);
		}
	}

	private static void assertAtFastest(Walk walk) {
		if (walk.current() != null) {
			assertEquals(Pace.FASTEST, walk.brain.walker(walk.bot).getPace(), "pace of a roaming guard");
		}
	}

	private static void watchOnly(Walk walk) {
		// The legs say it all
	}

	/** Asserts that each goal was picked at a walk, the leg before it ended. */
	private static void assertWalksAfterEachLeg(Seen seen) {
		for (var leg : seen.legs()) {
			assertEquals(Pace.WALK, leg.firstPace,
					() -> "not back at WALK the tick after a leg ended, on " + leg + ": " + seen);
		}
	}

	private static void assertNeverPacedUp(Seen seen, List<Leg> legs) {
		for (var leg : legs) {
			assertFalse(leg.fastest(), () -> "the bot paced up on " + leg + ": " + seen);
			assertFalse(leg.sprinted, () -> "the bot sprinted on " + leg + ": " + seen);
		}
	}

	@Test
	void aThiefPacesUpToAGoalOnlyASprintJumpReaches() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				roam(thief, SPRINT_GOAL, START, Vi6PaceUpIT::watchOnly, walk -> {
					var seen = walk.await(
							live -> live.arrivedAt(SPRINT_GOAL) != null || live.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertTrue(seen.legs().stream().anyMatch(Leg::fastest),
							() -> "the thief never paced up to " + SPRINT_GOAL + ": " + seen);
					var arrived = seen.arrivedAt(SPRINT_GOAL);
					assertNotNull(arrived, () -> "the thief never reached " + SPRINT_GOAL + ": " + seen);
					assertTrue(arrived.fastest(), () -> "it arrived without FASTEST: " + seen);
					assertTrue(arrived.sprinted, () -> "it arrived without sprinting: " + seen);
					assertWalksAfterEachLeg(seen);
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
					var seen = walk.await(live -> live.arrivedAt(WALK_GOAL) != null, WALK_TIMEOUT_TICKS);
					assertNotNull(seen.arrivedAt(WALK_GOAL),
							() -> "the thief never reached " + WALK_GOAL + ": " + seen);
					assertNeverPacedUp(seen, seen.to(WALK_GOAL));
					assertEquals(0, seen.fastestTo(WALK_GOAL),
							() -> "a search at FASTEST for a goal walking reaches: " + seen);
					for (var leg : seen.to(WALK_GOAL)) {
						assertEquals(FULL_FOOD, leg.minFood, () -> "walking cost food on " + leg + ": " + seen);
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
					var seen = walk.await(live -> live.gaveUpOn(NO_GOAL).size() >= 2, WALK_TIMEOUT_TICKS);
					// Never vacuous: twice, a partial path was walked to its end, then a new goal
					assertNeverPacedUp(seen, seen.to(NO_GOAL));
					var gaveUp = seen.gaveUpOn(NO_GOAL);
					assertTrue(gaveUp.size() >= 2, () -> "the thief did not twice walk a partial path toward " + NO_GOAL
							+ " to its end, then go on to another goal: " + seen);
					for (var leg : gaveUp) {
						assertEquals(1, seen.brainsDuring(leg),
								() -> "searches at FASTEST once walking found no way, on " + leg + ": " + seen);
					}
					for (var leg : seen.to(NO_GOAL)) {
						long asked = seen.during(leg).stream().filter(s -> s.pace() == Pace.FASTEST).count();
						assertTrue(asked <= 1,
								() -> asked + " searches at FASTEST, more than one extra, on " + leg + ": " + seen);
					}
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aRoamingGuardIsAlwaysAtFastest() throws Exception {
		try (var capture = new LogCapture()) {
			var guard = guardAt(START);
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(guard, SPRINT_GOAL, GUARD, false, true);
				food(guard.player(), FULL_FOOD);
				PaperServer.onMain(() -> {
					assertTrue(guard.body().canSprint(), "the guard cannot sprint: it would only walk");
					return null;
				});
				roam(guard, SPRINT_GOAL, START, Vi6PaceUpIT::assertAtFastest, walk -> {
					var seen = walk.await(live -> live.arrivedAt(SPRINT_GOAL) != null, WALK_TIMEOUT_TICKS);
					var arrived = seen.arrivedAt(SPRINT_GOAL);
					assertNotNull(arrived, () -> "the guard never reached " + SPRINT_GOAL + ": " + seen);
					assertTrue(arrived.sprinted, () -> "it arrived without sprinting: " + seen);
					assertEquals(List.of(), seen.searches().stream().filter(s -> s.pace() != Pace.FASTEST).toList(),
							() -> "a guard searched at another pace than FASTEST: " + seen);
					PaperServer.onMain(() -> {
						vi6Bots().setBrain(guard, null);
						assertEquals(Pace.WALK, walk.brain.walker(guard).getPace(), "the pace once halted");
						return null;
					});
				});
			});
			assertCleanLog(capture);
		}
	}

	/**
	 * Seen on the dev server: a guard that sprints to this area coasts back over
	 * the edge of the cell of the glass pane behind it.
	 */
	@Test
	void aGuardAtRestInTheCellOfAPaneWalksOn() throws Exception {
		try (var capture = new LogCapture()) {
			var guard = guardAt(PANE_AREA);
			holding(List.of(PANE_AREA, START), () -> {
				var rest = PaperServer.onMain(() -> new Location(game().getWorld(), 113.44, 12, 185.96));
				assertTrue(PaperServer.onMain(() -> rest.getBlock().getType().name().endsWith("GLASS_PANE")),
						"no glass pane at " + rest.toVector() + ": the test-bundle map changed");
				Vi6TestHooks.place(guard.player(), rest);
				assertEquals(cell(rest), PaperServer.onMain(() -> cell(guard.player().getLocation())),
						"the guard is not in the pane's cell");
				food(guard.player(), FULL_FOOD);
				roam(guard, START, PANE_AREA, Vi6PaceUpIT::watchOnly, walk -> {
					var seen = walk.await(live -> live.arrivedAt(START) != null, WALK_TIMEOUT_TICKS);
					assertNotNull(seen.arrivedAt(START), () -> "the guard never reached " + START + ": " + seen);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aRoamingGuardGivesUpAGoalNoPaceReaches() throws Exception {
		try (var capture = new LogCapture()) {
			var guard = guardAt(START);
			holding(List.of(START, NO_GOAL), () -> {
				assertReach(guard, NO_GOAL, GUARD, false, false);
				food(guard.player(), FULL_FOOD);
				roam(guard, NO_GOAL, START, Vi6PaceUpIT::assertAtFastest, walk -> {
					Predicate<Seen> gaveUp = live -> live.to(NO_GOAL).stream().anyMatch(
							l -> l.partialEnd != null && l.status == WalkStatus.STUCK && live.after(l) != null);
					var seen = walk.await(gaveUp, WALK_TIMEOUT_TICKS);
					assertTrue(gaveUp.test(seen), () -> "the guard did not walk a partial path toward " + NO_GOAL
							+ " to its end, then go on to another goal: " + seen);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefAtItsPartialPathsEndWaitsForTheAnswerThenPacesUp() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				// The walk started again may outlast the walker's wait for a first path and
				// be tried anew: every leg gets its answer late
				var waiting = new Leg[1];
				int[] stuckTicks = {0};
				var gaveUp = new String[1];
				var answeredLate = new ArrayList<Leg>();
				roam(thief, SPRINT_GOAL, START, walk -> {
					walk.searches.hold = Hold.ALL;
					if (walk.searches.held == null) {
						return;
					}
					var leg = walk.current();
					if (waiting[0] == null) {
						waiting[0] = leg;
						stuckTicks[0] = 0;
					}
					if (leg != waiting[0]) {
						gaveUp[0] = waiting[0] + " became " + leg;
						walk.searches.hold = Hold.NONE;
						walk.searches.held = null;
						return;
					}
					if (leg.status == WalkStatus.STUCK && ++stuckTicks[0] >= WAIT_TICKS && walk.searches.landed()) {
						assertTrue(leg.gaveUpWalking(), "it does not stand at its partial path's end: " + leg);
						walk.searches.release();
						answeredLate.add(leg);
						waiting[0] = null;
					}
				}, walk -> {
					var seen = walk.await(live -> gaveUp[0] != null || live.arrivedAt(SPRINT_GOAL) != null,
							WALK_TIMEOUT_TICKS);
					assertNull(gaveUp[0],
							() -> "the thief did not wait for the answer, it changed goal: " + gaveUp[0] + ", " + seen);
					assertFalse(answeredLate.isEmpty(), () -> "no answer was held until the thief was STUCK: " + seen);
					var arrived = seen.arrivedAt(SPRINT_GOAL);
					assertNotNull(arrived, () -> "the thief never reached " + SPRINT_GOAL + ": " + seen);
					assertTrue(answeredLate.stream().anyMatch(l -> l.from == arrived.from),
							() -> "it arrived on a leg that did not wait, " + arrived + ": " + seen);
					assertTrue(arrived.fastest() && arrived.sprinted, () -> "it arrived without FASTEST: " + seen);
					assertWalksAfterEachLeg(seen);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aHaltedThiefIgnoresTheAnswerItWaitedFor() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL, WALK_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				assertReach(thief, WALK_GOAL, INSIDE, true, true);
				assertReach(thief, WALK_GOAL, SPRINT_GOAL, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				int[] cutAt = {0};
				roam(thief, SPRINT_GOAL, START, holdThen(cutAt, walk -> vi6Bots().setBrain(thief, null)), walk -> {
					awaitCut(walk, cutAt);
					PaperServer.awaitTicks(LATE_TICKS);
					PaperServer.onMain(() -> {
						assertEquals(Pace.WALK, walk.brain.walker(thief).getPace(), "the pace once halted");
						assertNull(walk.brain.goal(), "the goal once halted");
						walk.aim.at(WALK_GOAL, SPRINT_GOAL);
						walk.start();
						return null;
					});
					releaseOnTheWayToWalkGoal(walk, cutAt[0]);
					assertUnspoiled(walk, cutAt[0], WALK_GOAL);
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefThatFledIgnoresTheAnswerItWaitedFor() throws Exception {
		try (var capture = new LogCapture()) {
			var stage = inside(START);
			var thief = stage.thief();
			var player = thief.player();
			var guard = stage.guard().player();
			holding(List.of(START, SPRINT_GOAL, WALK_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				assertReach(thief, WALK_GOAL, SPRINT_GOAL, INSIDE, false, true);
				food(player, FULL_FOOD);
				var chase = new ChaseBrain[1];
				int[] cutAt = {0};
				walk(thief, SPRINT_GOAL, START, holdThen(cutAt, _ -> guard.teleport(inSightOf(player))), walk -> {
					awaitCut(walk, cutAt);
					var fled = walk.await(_ -> chase[0].fleeing(), LATE_TICKS);
					PaperServer.onMain(() -> {
						assertTrue(chase[0].fleeing(), () -> "the thief does not flee the guard: " + fled);
						walk.aim.at(WALK_GOAL, SPRINT_GOAL);
						return null;
					});
					PaperServer.awaitTicks(FLEE_TICKS);
					PaperServer.onMain(() -> guard.teleport(farFrom(player)));
					// Not while it flees: it is at FASTEST then, whatever the answer does
					releaseOnTheWayToWalkGoal(walk, cutAt[0]);
					assertUnspoiled(walk, cutAt[0], WALK_GOAL);
				}, UnaryOperator.identity(), (random, finder) -> {
					chase[0] = new ChaseBrain(random, finder);
					return new Brains(chase[0], chase[0].roaming());
				});
			});
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefThatStealsIgnoresTheAnswerItWaitedFor() throws Exception {
		try (var capture = new LogCapture()) {
			var steal = steal(NEVER);
			var thief = steal.thief();
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
			var zone = PaperServer.onMain(() -> cell(artefact.getBoundingBox().getCenter()));
			placeAt(thief, START);
			holding(List.of(START, SPRINT_GOAL, zone), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				food(thief.player(), FULL_FOOD);
				int[] cutAt = {0};
				roam(thief, SPRINT_GOAL, START, holdThen(cutAt, walk -> walk.aim.at(START, SPRINT_GOAL)), walk -> {
					awaitCut(walk, cutAt);
					stepInto(thief, artefact.getBoundingBox(), artefact.getBlockPosition());
					var stealing = walk.await(live -> walk.searches.landed(), SEARCH_TIMEOUT_TICKS);
					PaperServer.onMain(() -> {
						assertEquals(steal.artefact(), walk.brain.stealing(),
								() -> "the thief does not steal where it was placed: " + stealing);
						walk.searches.release();
						return null;
					});
					// Not the other walkable goal: it is this artefact's own area
					assertReach(thief, START, INSIDE, true, true);
					PaperServer.awaitTicks(LATE_TICKS);
					PaperServer.onMain(() -> {
						var walker = walk.brain.walker(thief);
						assertEquals(steal.artefact(), walk.brain.stealing(), "the late answer ended the steal");
						assertEquals(WalkStatus.IDLE, walker.getStatus(), "walker status of a stealing thief");
						assertEquals(Pace.WALK, walker.getPace(), "pace of a stealing thief");
						return null;
					});
					assertUnspoiled(walk, cutAt[0], START);
				});
			});
			assertCleanLog(capture);
		}
	}

	/**
	 * @return a step that holds back the answer to the brain's first search at
	 *         FASTEST and runs {@code cut} the tick it is asked for, noted in
	 *         {@code cutAt}
	 */
	private static Consumer<Walk> holdThen(int[] cutAt, Consumer<Walk> cut) {
		var armed = new boolean[1];
		return walk -> {
			if (!armed[0]) {
				armed[0] = true;
				walk.searches.hold = Hold.NEXT;
			} else if (cutAt[0] == 0 && walk.searches.held != null) {
				cutAt[0] = Bukkit.getCurrentTick();
				cut.accept(walk);
			}
		};
	}

	private static void awaitCut(Walk walk, int[] cutAt) throws Exception {
		var seen = walk.await(live -> cutAt[0] > 0 || live.neverPacesUp(MAX_PARTIAL_WALKS), WALK_TIMEOUT_TICKS);
		assertTrue(cutAt[0] > 0, () -> "the thief never searched " + SPRINT_GOAL + " at FASTEST: " + seen);
	}

	/**
	 * Releases the answer held back while the thief, interrupted at {@code cutAt},
	 * roams again to {@link #WALK_GOAL} on a path that reaches it, then checks that
	 * it still walks.
	 */
	private static void releaseOnTheWayToWalkGoal(Walk walk, int cutAt) throws Exception {
		var seen = walk.await(_ -> walk.onItsWayTo(WALK_GOAL, cutAt) && walk.searches.landed(), WALK_TIMEOUT_TICKS);
		var began = PaperServer.onMain(() -> {
			assertTrue(walk.onItsWayTo(WALK_GOAL, cutAt),
					() -> "the thief never walked to " + WALK_GOAL + " once interrupted: " + seen);
			walk.searches.release();
			return walk.current();
		});
		PaperServer.awaitTicks(LATE_TICKS);
		var later = walk.await(_ -> true, 1);
		var leg = later.same(began);
		assertNull(later.after(leg), () -> "the late answer ended " + leg + ": " + later);
		assertNeverPacedUp(later, List.of(leg));
	}

	/**
	 * Checks that a thief interrupted at {@code cutAt}, its answer released since,
	 * goes for {@code walkGoal}, on a path that reaches it, at a walk to the end of
	 * the leg, arrives, then may ask again for {@link #SPRINT_GOAL}.
	 */
	private static void assertUnspoiled(Walk walk, int cutAt, Cell walkGoal) throws Exception {
		Predicate<Seen> walked = seen -> seen.to(walkGoal).stream()
				.anyMatch(l -> l.from > cutAt && l.status == WalkStatus.ARRIVED && seen.after(l) != null);
		Predicate<Seen> asksAgain = seen -> seen.to(SPRINT_GOAL).stream()
				.anyMatch(l -> l.from > cutAt && seen.brainsDuring(l) > 0);
		var seen = walk.await(walked.and(asksAgain), WALK_TIMEOUT_TICKS);
		assertTrue(walked.test(seen), () -> "the thief did not reach " + walkGoal + " once interrupted: " + seen);
		var since = seen.to(walkGoal).stream().filter(l -> l.from > cutAt && l.reaching).toList();
		assertNeverPacedUp(seen, since);
		for (var leg : since) {
			assertEquals(0, seen.brainsDuring(leg),
					() -> "a search at FASTEST for a goal walking reaches, on " + leg + ": " + seen);
		}
		assertTrue(asksAgain.test(seen),
				() -> "once interrupted, the thief never again searches " + SPRINT_GOAL + " at FASTEST: " + seen);
		assertWalksAfterEachLeg(seen);
	}

	@Test
	void aThiefWithNoStaminaDoesNotPaceUp() throws Exception {
		try (var capture = new LogCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, SPRINT_GOAL), () -> {
				assertReach(thief, SPRINT_GOAL, INSIDE, false, true);
				Vi6TestHooks.noFoodRegeneration();
				food(thief.player(), TIRED_FOOD);
				roam(thief, SPRINT_GOAL, START, Vi6PaceUpIT::watchOnly, walk -> {
					var seen = walk.await(live -> !live.gaveUpOn(SPRINT_GOAL).isEmpty(), WALK_TIMEOUT_TICKS);
					assertNeverPacedUp(seen, seen.to(SPRINT_GOAL));
					assertEquals(0, seen.fastestTo(SPRINT_GOAL),
							() -> "a search at FASTEST for a body that cannot sprint: " + seen);
					assertFalse(seen.gaveUpOn(SPRINT_GOAL).isEmpty(),
							() -> "the thief did not walk a partial path toward " + SPRINT_GOAL
									+ " to its end, then go on to another goal: " + seen);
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
				Vi6TestHooks.noFoodRegeneration();
				food(player, FULL_FOOD);
				double health = PaperServer.onMain(player::getHealth);
				var tired = new Leg[1];
				// The tick it takes up the path with the jump: the walker's own search, at
				// FASTEST, has landed, and the jump is the path's last move
				roam(thief, SPRINT_GOAL, START, walk -> {
					if (tired[0] == null && walk.pacedUpTo(SPRINT_GOAL)) {
						tired[0] = walk.current();
						// Before, it may have slid down the ladder, waiting for the search
						tired[0].restartDrop();
						player.setFoodLevel(TIRED_FOOD);
					}
				}, walk -> {
					var seen = walk.await(live -> tired[0] != null && live.after(tired[0]) != null
							|| live.neverPacesUp(MAX_PARTIAL_WALKS), WALK_TIMEOUT_TICKS);
					var began = tired[0];
					assertNotNull(began, () -> "the thief never paced up to " + SPRINT_GOAL + ": " + seen);
					var leg = seen.same(began);
					var next = seen.after(leg);
					assertNotNull(next, () -> "out of stamina, the thief kept its goal: " + seen);
					assertEquals(WalkStatus.STUCK, leg.status, () -> "it did not stop STUCK, on " + leg + ": " + seen);
					assertEquals(TAKE_OFF, cell(leg.end),
							() -> "it did not stop on the take-off, on " + leg + ": " + seen);
					assertEquals(TAKE_OFF_Y, leg.end.getY(), 1e-6,
							() -> "it does not stand on the take-off, on " + leg + ": " + seen);
					assertTrue(leg.drop <= MAX_DROP, () -> "it fell, on " + leg + ": " + seen);
					assertEquals(health, leg.minHealth, () -> "it lost health, on " + leg + ": " + seen);
					assertEquals(Pace.WALK, next.firstPace, () -> "it is not back at WALK, on " + next + ": " + seen);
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
					var seen = walk.await(live -> live.arrivedAt(START) != null || live.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertTrue(seen.legs().stream().anyMatch(Leg::fastest),
							() -> "the thief never paced up to get in: " + seen);
					PaperServer.onMain(() -> {
						assertTrue(inMapWrapper(thief.player()).isInside(), "the thief never got inside: " + seen);
						return null;
					});
					var crossing = seen.legs().stream().filter(l -> l.crossedAt != null).findFirst().orElse(null);
					assertNotNull(crossing, () -> "the thief changed goal as it crossed its entrance: " + seen);
					assertEquals(Pace.FASTEST, crossing.crossedAt,
							() -> "the thief slowed down as it crossed its entrance, on " + crossing + ": " + seen);
					assertNull(crossing.slowInside,
							() -> "the thief slowed down before its goal, on " + crossing + ": " + seen);
					// The search started inside may outlast the walker's wait for a first
					// path: only then may the leg end short of its goal
					assertTrue(crossing.status == WalkStatus.ARRIVED || !crossing.pathAtEnd,
							() -> "the thief did not reach the goal it got in for, on " + crossing + ": " + seen);
					assertNotNull(seen.arrivedAt(START), () -> "the thief never reached " + START + ": " + seen);
					assertWalksAfterEachLeg(seen);
				}, Vi6PaceUpIT::sprintedIn);
			});
			assertCleanLog(capture);
		}
	}

	/**
	 * With fall damage on, so that the thief may not drop off the slab it starts
	 * from: deeper drops lead to an exit at a walk from every area any pace leaves.
	 * Its falls may then cost the thief a heart, which is not checked.
	 */
	@Test
	void aLeavingThiefPacesUpToAnExit() throws Exception {
		leavesPacedUp(SPRINT_GOAL, Vi6PaceUpIT::exitSpots, Vi6TestHooks::fallDamage);
	}

	/** Story 7.29: up a panel's top, a ladder and through the window. */
	@Test
	void aThiefLeavesByTheSecretariat() throws Exception {
		assertEquals("Secretariat", leavesPacedUp(new Cell(191, 9, 147), () -> List.of(SECRETARIAT_EXIT), () -> {
		}));
	}

	/**
	 * @param from
	 *            where the thief, its artefact stolen, starts its walk out
	 * @param exitSpots
	 *            the exit spots it may walk to, none reached at a walk
	 * @return the exit it left by
	 */
	private static String leavesPacedUp(Cell from, Supplier<List<Cell>> exitSpots, Holding setUp) throws Exception {
		try (var capture = new LogCapture()) {
			var steal = steal(Duration.ofSeconds(1));
			setUp.run();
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
			var exits = PaperServer.onMain(exitSpots::get);
			var around = new ArrayList<>(exits);
			around.add(from);
			var exitAtLeave = new String[1];
			holding(around, () -> {
				placeAt(thief, from);
				// The capture capped it: whether it is enough for the way out is not the point
				food(player, FULL_FOOD);
				var reached = new ArrayList<Cell>();
				for (var exit : exits) {
					assertFalse(reaches(thief, from, exit, LEAVING, Pace.WALK),
							"the map moved: exit spot " + exit + " is reached at WALK from " + from);
					if (reaches(thief, from, exit, LEAVING, Pace.FASTEST)) {
						reached.add(exit);
					}
				}
				assertFalse(reached.isEmpty(),
						"the map moved: no exit of " + exits + " is reached at FASTEST from " + from);
				var hasLeft = new boolean[1];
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
					var seen = walk.await(live -> hasLeft[0] || live.neverPacesUp(exits.size()), LEAVE_TIMEOUT_TICKS);
					var legs = new ArrayList<>(seen.legs());
					if (legs.size() > 1 && legs.getLast().ticks <= LEAVE_TICKS) {
						legs.removeLast();
					}
					assertTrue(legs.stream().allMatch(l -> exits.contains(l.goal)),
							() -> "the thief walked elsewhere than to " + exits + ": " + seen);
					assertTrue(seen.legs().stream().anyMatch(Leg::fastest),
							() -> "the leaving thief never paced up: " + seen);
					assertTrue(hasLeft[0], () -> "the thief did not leave the map: " + seen);
					var left = legs.getLast();
					assertTrue(left.fastest() && left.sprinted,
							() -> "the thief did not pace up on the walk it left by, " + left + ": " + seen);
					assertNotNull(exitAtLeave[0], () -> "the thief did not leave through an exit: " + seen);
					assertWalksAfterEachLeg(seen);
					PaperServer.awaitTicks(2);
					assertEquals(Pace.WALK, PaperServer.onMain(() -> walk.brain.walker(thief).getPace()),
							() -> "not back at WALK once it left: " + seen);
				});
			});
			assertCleanLog(capture);
			return exitAtLeave[0];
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
					var seen = walk.await(live -> roamed[0] != null || live.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
					assertNotNull(guardAt[0], () -> "the thief never paced up to " + SPRINT_GOAL + ": " + seen);
					assertTrue(fleeTicks[0] >= FLEE_TICKS, () -> "the thief fled for " + fleeTicks[0]
							+ " ticks from the guard at " + guardAt[0].toVector() + ": " + seen);
					assertNull(slowFlee[0], () -> "the thief did not flee at FASTEST: " + slowFlee[0] + ", " + seen);
					assertEquals(Pace.WALK, roamed[0],
							() -> "the pace of the first roaming tick after the flight: " + seen);
				}, UnaryOperator.identity(), (random, finder) -> {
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
					var before = walk.await(live -> done[0] || live.neverPacesUp(MAX_PARTIAL_WALKS),
							WALK_TIMEOUT_TICKS);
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
