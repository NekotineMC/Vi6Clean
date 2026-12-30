package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.cell;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotTickEvent;
import fr.nekotine.core.navigation.HintedPathResult;
import fr.nekotine.core.navigation.Hop;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathMove;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.core.navigation.physics.BlockModel;
import fr.nekotine.core.navigation.physics.BlockModel.Kind;
import fr.nekotine.core.navigation.physics.ParkourReach;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;

/**
 * Story 7.26: every route a brain can ask for on the loaded map. Searches each
 * pair of roam areas, each area to each exit and each spawn to each area, under
 * the rule and at the paces of the brain that asks, then has the real walker
 * walk found routes until every special move, from every side a route comes to
 * it, was walked once. Not tried: a flight before the thief may leave, whose
 * goal is forbidden by its own rule, and the new search a thief makes once
 * inside ({@link Vi6SpawnEntranceIT} walks that).
 *
 * <p>
 * A thief may hold the {@code minifier} rune, which halves its size, gravity
 * and step height: its routes are swept once more with it.
 *
 * <p>
 * What fails is compared with a list of known failures,
 * {@code route-sweep/full.txt} or {@code sample.txt} in the test resources, or
 * the same with {@code -half-size} for a thief with that rune: a failure not in
 * it fails the test, and so does one of the list that is gone. Run it whole
 * after a change to the search or the walker. Each run writes that list, and
 * what it saw, to {@code build/reports/route-sweep/}: once a change is
 * understood, copy the new list over the old one.
 *
 * <p>
 * {@code *-moves.txt} there says how each move ended, with the parts of each
 * parkour hop: a plate it leaves, a ceiling, posts it lands beside, a pillar.
 * {@code *-traces.txt} holds each tick of every walk, with the keys of the tick
 * before: a change to the walker that must move no bot leaves it the same byte
 * for byte. It does not show a walk's last keys, door clicks, or what no walk
 * here does: a path adopted on the way, a new rule, a hungry body.
 *
 * <p>
 * A walk is given the route the search found, at once: it depends on no
 * search's timing, and gives the same positions tick for tick.
 */
class Vi6RouteSweepIT {

	/** Searches asked for in one tick. */
	private static final int BATCH = 32;

	/** The sample takes one route in this many. */
	private static final int SAMPLE = 41;

	/** How many of its routes the sample walks: the ones with the most moves. */
	private static final int SAMPLE_WALKED = 40;

	/**
	 * The bot's ticks from its teleport to its walk: it acks the teleport, and at
	 * half size falls two blocks, between the trapdoors at {@code 139 11 186}.
	 */
	private static final int SETTLE_TICKS = 15;

	private static final int WALK_TIMEOUT_TICKS = 4000;

	/**
	 * How many routes are tried for a move with its whole run-up, when walks end
	 * before it, and in all.
	 */
	private static final int RUN_UP_TRIES = 3;

	private static final int MAX_TRIES = 6;

	/** Longer than the game leaves a door open. */
	private static final int DOOR_TIMEOUT_TICKS = 400;

	/** How far back from a take-off a route's side of approach is read. */
	private static final int APPROACH_POINTS = 3;

	/** How many points a body may pass between two ticks on the ground. */
	private static final int SKIPPED_POINTS = 14;

	/** How far from a point's centre a body has reached it, in blocks. */
	private static final double POINT_REACH = 0.7;

	/** Lower than the floor of a bottom trapdoor, in a point's own block. */
	private static final double LOWEST_FLOOR = 0.85;

	private static final int FULL_FOOD = 20;

	private static final Path REPORTS = Path.of(System.getProperty("vi6.routeSweepReports"));

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	private enum Role {
		GUARD, INSIDE, LEAVING, ENTERING;

		PathRule rule() {
			return switch (this) {
				case GUARD -> Vi6PathRules.guard(map());
				case INSIDE -> Vi6PathRules.thiefInside(map(), false);
				case LEAVING -> Vi6PathRules.thiefInside(map(), true);
				case ENTERING -> Vi6PathRules.thiefOutside(map());
			};
		}
	}

	private record Route(Role role, Cell from, Cell to, Pace pace) {

		@Override
		public String toString() {
			return role + " " + pace + " " + from + " -> " + to;
		}
	}

	/**
	 * A special move, and the point a route comes to it from,
	 * {@link #APPROACH_POINTS} before its take-off. A climb, a swim, a sneak or a
	 * way past posts is one move from end to end.
	 */
	private record Move(String kind, Cell takeOff, Cell landing, Pace pace, Cell approach) {

		@Override
		public String toString() {
			return kind + " " + pace + " " + takeOff + " -> " + landing + " by " + approach;
		}
	}

	/**
	 * A move in a path, by the indexes of its take-off and landing, with the parts
	 * of a parkour hop.
	 */
	private record Step(Move move, int from, int to, String hop) {
	}

	private record Found(Route route, boolean reached, List<Step> steps) {
	}

	/** What went wrong, and where the body was then. */
	private record Failure(String how, String where) {
	}

	@Test
	void aFixedSampleOfRoutesFailsOnlyWhereKnown() throws Exception {
		sweep("sample", false, SAMPLE, SAMPLE_WALKED);
	}

	@Test
	void aHalfSizeThiefFailsOnAFixedSampleOnlyWhereKnown() throws Exception {
		sweep("sample-half-size", true, SAMPLE, SAMPLE_WALKED);
	}

	@Test
	void everyRouteFailsOnlyWhereKnown() throws Exception {
		Assumptions.assumeTrue(Boolean.getBoolean("vi6.fullSweep"), "run with -Pvi6.fullSweep");
		sweep("full", false, 1, Integer.MAX_VALUE);
	}

	@Test
	void aHalfSizeThiefFailsOnEveryRouteOnlyWhereKnown() throws Exception {
		Assumptions.assumeTrue(Boolean.getBoolean("vi6.fullSweep"), "run with -Pvi6.fullSweep");
		sweep("full-half-size", true, 1, Integer.MAX_VALUE);
	}

	private static void sweep(String name, boolean halfSize, int oneIn, int maxRoutes) throws Exception {
		try (var capture = new LogCapture()) {
			var bots = Bots.join();
			if (halfSize) {
				Vi6TestHooks.giveTool(bots.thief().player(), "minifier");
				assertEquals(0.5, PaperServer.onMain(() -> bots.thief().body().getScale()));
			}
			var routes = PaperServer.onMain(Vi6RouteSweepIT::routes).stream()
					.filter(r -> Math.floorMod(r.toString().hashCode(), oneIn) == 0)
					.filter(r -> !halfSize || r.role() != Role.GUARD).toList();
			var ends = routes.stream().flatMap(r -> Stream.of(r.from(), r.to())).distinct().toList();
			var fails = new LinkedHashSet<String>();
			Vi6PaceUpIT.holding(ends, () -> {
				var finder = PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class)));

				// SEARCHES
				var posts = new HashMap<Cell, Boolean>();
				var found = new ArrayList<Found>();
				for (int i = 0; i < routes.size(); i += BATCH) {
					var batch = routes.subList(i, Math.min(routes.size(), i + BATCH));
					var answers = PaperServer
							.onMain(() -> batch.stream().map(route -> bots.find(finder, route)).toList());
					CompletableFuture.allOf(answers.toArray(CompletableFuture[]::new)).get(60, TimeUnit.SECONDS);
					PaperServer.onMain(() -> {
						for (int k = 0; k < batch.size(); k++) {
							var path = (HintedPathResult) answers.get(k).join();
							found.add(new Found(batch.get(k), path.canReachFinalPoint(),
									path.canReachFinalPoint() ? steps(path, batch.get(k).pace(), posts) : List.of()));
						}
						return null;
					});
				}

				// PAIRS WITH NO PATH, by the end most of its pairs fail at, then by goal
				var rest = new ArrayList<>(found);
				for (boolean byGoal : new boolean[]{false, true}) {
					var groups = new TreeMap<>(rest.stream().collect(Collectors.groupingBy(f -> f.route().role() + " "
							+ f.route().pace() + (byGoal ? " to " + f.route().to() : " from " + f.route().from()))));
					groups.forEach((end, pairs) -> {
						var others = pairs.stream().collect(Collectors.partitioningBy(Found::reached, Collectors
								.mapping(f -> byGoal ? f.route().from() : f.route().to(), Collectors.toList())));
						var reached = others.get(true);
						var not = others.get(false);
						if (not.size() > reached.size()) {
							fails.add(end + (reached.isEmpty() ? ": none reached" : ": only reached " + reached));
							rest.removeAll(pairs);
						} else if (byGoal && !not.isEmpty()) {
							fails.add(end + ": not reached " + not);
						}
					});
				}

				// WALKS: the route with the most moves not walked yet, until none has any
				var left = new LinkedHashSet<Move>();
				var hops = new HashMap<Move, String>();
				found.forEach(f -> f.steps().forEach(step -> {
					left.add(step.move());
					hops.put(step.move(), step.hop());
				}));
				var tries = new HashMap<Move, Integer>();
				int moves = left.size();
				var untried = new ArrayList<>(found);
				var failedMoves = new TreeSet<String>();
				var outcomes = new TreeSet<String>();
				var stories = new ArrayList<String>();
				var traces = new ArrayList<String>();
				int walked = 0;
				for (; walked < maxRoutes; walked++) {
					Found best = null;
					long most = 0;
					for (var f : untried) {
						long gain = f.steps().stream().filter(
								step -> left.contains(step.move()) && tries.getOrDefault(step.move(), 0) < MAX_TRIES)
								.count();
						if (gain > most) {
							best = f;
							most = gain;
						}
					}
					if (best == null) {
						break;
					}
					untried.remove(best);
					best.steps().forEach(step -> tries.merge(step.move(), 1, Integer::sum));
					var route = best.route();
					var path = (HintedPathResult) PaperServer.onMain(() -> bots.find(finder, route)).get(60,
							TimeUnit.SECONDS);
					var cells = path.getPoints().stream().map(Vi6PaceUpIT::cell).toList();
					for (int start = 0; start >= 0;) {
						int from = start;
						var walk = Walk.run(bots.of(route), route, path, from);
						traces.add(route + ", from point " + from + ": " + walk);
						traces.addAll(walk.trace);
						boolean arrived = walk.status == WalkStatus.ARRIVED;
						int last = from + walk.progress;
						// By the point reached before it
						var failed = new TreeMap<Integer, Failure>();
						var went = arrived ? ", went on and arrived" : "";
						walk.falls.forEach((at, where) -> failed.put(from + at, new Failure("FELL" + went, where)));
						walk.refusals
								.forEach((at, where) -> failed.put(from + at, new Failure("REFUSED" + went, where)));
						if (!arrived) {
							failed.putIfAbsent(last, new Failure(walk.end(), walk.at));
						}

						// WHICH MOVES FAILED: one the walk began on the run-up of counts only when
						// no other route gets to it
						int next = last + 1;
						var blamed = new HashSet<Integer>();
						for (var step : best.steps()) {
							boolean runUp = from == 0 || step.from() - APPROACH_POINTS >= from;
							if (step.from() < from || step.from() > last
									|| !runUp && tries.get(step.move()) < RUN_UP_TRIES) {
								continue;
							}
							var near = runUp ? "" : ", from a start on its run-up";
							var first = failed.subMap(step.from(), step.to()).firstEntry();
							if (first == null && last < step.to()) {
								continue;
							}
							left.remove(step.move());
							if (first == null) {
								outcomes.add(step.move() + step.hop() + ": arrived" + near);
							} else {
								failedMoves.add(step.move() + ": " + first.getValue().how() + near);
								outcomes.add(step.move() + step.hop() + ": " + first.getValue().how() + near + ", at "
										+ first.getValue().where() + " on " + route);
								blamed.addAll(failed.subMap(step.from(), step.to()).keySet());
								next = Math.max(next, step.to());
							}
						}
						failed.forEach((at, failure) -> {
							if (!blamed.contains(at)) {
								failedMoves.add("POINT " + route.pace() + " " + cells.get(at)
										+ (at + 1 < cells.size() ? " -> " + cells.get(at + 1) : ", the goal") + ": "
										+ failure.how());
							}
						});
						if (!failed.isEmpty()) {
							var around = IntStream.range(Math.max(0, last - 6), Math.min(cells.size(), last + 6))
									.mapToObj(i -> (i == last ? "> " : "") + cells.get(i) + " " + path.getMove(i))
									.toList();
							stories.add(route + ", from point " + from + ": " + walk + "\n    route " + around
									+ "\n    ticks " + walk.trail);
						}

						// THE REST OF THE ROUTE, from the first plain spot past the failure
						int past = next;
						start = arrived ? -1 : PaperServer.onMain(() -> {
							var world = game().getWorld();
							for (int i = past; i < cells.size() - 1; i++) {
								var feet = cells.get(i).block(world);
								if (kind(feet) == Kind.OPEN && kind(feet.getRelative(BlockFace.UP)) == Kind.OPEN
										&& kind(feet.getRelative(BlockFace.DOWN)) == Kind.FLOOR) {
									return i;
								}
							}
							return -1;
						});
					}
				}
				left.forEach(move -> outcomes.add(move + hops.get(move) + ": UNWALKED"));
				if (maxRoutes == Integer.MAX_VALUE) {
					left.forEach(move -> failedMoves.add(move + ": UNWALKED"));
				}
				fails.addAll(failedMoves);

				// REPORTS
				var summary = name + ": " + found.size() + " routes, "
						+ found.stream().filter(f -> !f.reached()).count() + " not reached; " + moves + " moves, "
						+ left.size() + " not walked; " + walked + " routes walked";
				Files.createDirectories(REPORTS);
				Files.write(REPORTS.resolve(name + "-summary.txt"), List.of(summary));
				Files.write(REPORTS.resolve(name + ".txt"), fails);
				Files.write(REPORTS.resolve(name + "-moves.txt"), outcomes);
				Files.write(REPORTS.resolve(name + "-failed-walks.txt"), stories);
				Files.write(REPORTS.resolve(name + "-traces.txt"), traces);
				JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("route sweep " + summary);
			});
			assertCleanLog(capture);
			var known = new LinkedHashSet<String>();
			try (var in = Vi6RouteSweepIT.class.getResourceAsStream("/route-sweep/" + name + ".txt")) {
				assertNotNull(in, "no list of known failures for " + name);
				new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().forEach(known::add);
			}
			var fresh = fails.stream().filter(line -> !known.contains(line)).toList();
			var gone = known.stream().filter(line -> !fails.contains(line)).toList();
			assertTrue(fresh.isEmpty() && gone.isEmpty(), () -> "new failures:\n" + String.join("\n", fresh)
					+ "\nknown failures not seen any more:\n" + String.join("\n", gone) + "\nsee " + REPORTS);
		}
	}

	/**
	 * A guard and a thief that touch no other player, the map phase, whose checks
	 * at the exits would hold them back, done with both.
	 */
	private record Bots(Bot guard, Bot thief) {

		static Bots join() throws Exception {
			var round = Vi6Fights.round(1, Vi6PaceUpIT::roamOnly);
			var bots = new Bots(round.guard(), round.thieves().getFirst());
			PaperServer.onMain(() -> {
				for (var bot : List.of(bots.guard, bots.thief)) {
					bot.player().setCollidable(false);
					inMapWrapper(bot.player()).setState(InMapState.LEFT);
				}
				return null;
			});
			return bots;
		}

		Bot of(Route route) {
			return route.role() == Role.GUARD ? guard : thief;
		}

		/** Main thread only. */
		CompletableFuture<PathResult> find(PathFinder finder, Route route) {
			var world = game().getWorld();
			return finder.find(route.from().feet(world), route.to().feet(world), route.role().rule(), route.pace(),
					of(route).body().getStepHeight());
		}
	}

	/** Every pair a brain can ask for, in a fixed order; main thread only. */
	private static List<Route> routes() {
		var world = game().getWorld();
		var areas = Vi6PaceUpIT.areas();
		var exits = Vi6PaceUpIT.exitSpots();
		var guardSpawns = Vi6TestHooks.guardSpawns().stream().map(Vi6PaceUpIT::cell).toList();
		var thiefSpawns = new TreeMap<>(map().getThiefSpawns()).values().stream()
				.map(s -> cell(s.getSpawnPoint().toLocation(world))).toList();
		var routes = new LinkedHashSet<Route>();
		for (var pace : List.of(Pace.WALK, Pace.FASTEST)) {
			for (var from : areas) {
				areas.stream().filter(to -> !to.equals(from)).forEach(to -> {
					routes.add(new Route(Role.GUARD, from, to, pace));
					routes.add(new Route(Role.INSIDE, from, to, pace));
				});
				exits.forEach(to -> routes.add(new Route(Role.LEAVING, from, to, pace)));
			}
			for (var to : areas) {
				thiefSpawns.forEach(from -> routes.add(new Route(Role.ENTERING, from, to, pace)));
				guardSpawns.forEach(from -> routes.add(new Route(Role.GUARD, from, to, pace)));
			}
		}
		return List.copyOf(routes);
	}

	/** Main thread only. */
	private static List<Step> steps(HintedPathResult path, Pace pace, Map<Cell, Boolean> posts) {
		var world = game().getWorld();
		var cells = path.getPoints().stream().map(Vi6PaceUpIT::cell).toList();
		var steps = new ArrayList<Step>();
		for (int i = 1; i < cells.size(); i++) {
			var move = path.getMove(i);
			int from = i - 1;
			switch (move) {
				case GAP_JUMP, DROP -> steps.add(step(move.name(), pace, cells, from, i, ""));
				case PARKOUR -> {
					var hop = path.getHop(i);
					var parts = new ArrayList<String>();
					switch (hop.takeOff()) {
						case ParkourReach.TAKE_OFF_FAR_PLATE -> parts.add("far plate");
						case ParkourReach.TAKE_OFF_NEAR_PLATE -> parts.add("near plate");
						case ParkourReach.TAKE_OFF_SIDE_PLATE -> parts.add("side plate");
						default -> {
						}
					}
					if (hop.apex() < ParkourReach.APEX) {
						parts.add("ceiling");
					}
					if (hop.band() != null) {
						parts.add("posts");
					}
					if (hop.pillar() != null) {
						parts.add("pillar");
					}
					steps.add(step(move.name(), pace, cells, from, i, parts.isEmpty() ? "" : " " + parts));
				}
				case CLIMB, SWIM, SNEAK -> {
					while (i + 1 < cells.size() && path.getMove(i + 1) == move) {
						i++;
					}
					steps.add(step(move.name(), pace, cells, from, i, ""));
				}
				default -> {
					// Walks, small steps and doors are no special move
				}
			}
		}
		int past = -1;
		for (int i = 1; i < cells.size(); i++) {
			boolean post = posts.computeIfAbsent(cells.get(i), c -> kind(c.block(world)) == Kind.POST
					|| kind(c.block(world).getRelative(BlockFace.UP)) == Kind.POST);
			if (post && past < 0) {
				past = i - 1;
			}
			if (past >= 0 && (!post || i == cells.size() - 1)) {
				steps.add(step("POST", pace, cells, past, i, ""));
				past = -1;
			}
		}
		return steps;
	}

	private static Step step(String kind, Pace pace, List<Cell> cells, int from, int to, String hop) {
		return new Step(
				new Move(kind, cells.get(from), cells.get(to), pace, cells.get(Math.max(0, from - APPROACH_POINTS))),
				from, to, hop);
	}

	private static Kind kind(Block block) {
		return BlockModel.read(block.getBlockData(), block.getWorld()).kind();
	}

	/** A walk of a route, or of the end of it, by the real walker. */
	private static final class Walk implements Listener, PathFinder {

		private final Bot bot;

		private final Route route;

		private final HintedPathResult path;

		private final List<Cell> cells;

		private final PathWalker walker;

		private final Map<Block, BlockData> doors = new HashMap<>();

		private int settled;

		private int searches;

		private int ticks;

		private WalkStatus status = WalkStatus.WALKING;

		/** The furthest point reached. */
		private int progress;

		private String at = "";

		/** Where the body landed too low, by the point reached before. */
		private final Map<Integer, String> falls = new TreeMap<>();

		/** The moves the server refused, by the point reached before. */
		private final Map<Integer, String> refusals = new TreeMap<>();

		private final List<String> trail = new ArrayList<>();

		/** Each tick: the body as it finds it, and the keys the last tick wrote. */
		private final List<String> trace = new ArrayList<>();

		private Walk(Bot bot, Route route, HintedPathResult path) {
			this.bot = bot;
			this.route = route;
			this.path = path;
			this.cells = path.getPoints().stream().map(Vi6PaceUpIT::cell).toList();
			this.walker = new PathWalker(bot.body());
		}

		/** Walks {@code path} from its point {@code from} on. */
		static Walk run(Bot bot, Route route, HintedPathResult path, int from) throws Exception {
			var world = PaperServer.onMain(() -> game().getWorld());
			var walk = new Walk(bot, route, from == 0 ? path : new Rest(path, from));
			PaperServer.onMain(() -> {
				for (var cell : walk.cells) {
					for (var block : List.of(cell.block(world), cell.block(world).getRelative(BlockFace.UP))) {
						if (kind(block) == Kind.DOOR) {
							walk.doors.put(block, block.getBlockData());
						}
					}
				}
				assertTrue(bot.player().teleport(walk.cells.getFirst().feet(world)), "teleport refused: " + route);
				Bukkit.getPluginManager().registerEvents(walk, JavaPlugin.getPlugin(Vi6Main.class));
				return null;
			});
			try {
				PaperServer.awaitUntil(() -> walk.status != WalkStatus.WALKING, WALK_TIMEOUT_TICKS + 100);
			} finally {
				PaperServer.onMain(() -> {
					HandlerList.unregisterAll(walk);
					walk.walker.stop();
					return null;
				});
				// The game closes a door some time after it was opened: the next walk finds
				// every door as this one did
				PaperServer.awaitUntil(
						() -> walk.doors.entrySet().stream()
								.allMatch(door -> door.getKey().getBlockData().equals(door.getValue())),
						DOOR_TIMEOUT_TICKS);
			}
			return walk;
		}

		/** Gives the route, then no answer: only a body off its route asks again. */
		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule) {
			return ++searches == 1
					? CompletableFuture.completedFuture(path)
					: CompletableFuture.failedFuture(new IllegalStateException("off its route"));
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace) {
			return find(from, to, rule);
		}

		@Override
		public CompletableFuture<PathResult> find(Location from, Location to, PathRule rule, Pace pace,
				double stepHeight) {
			return find(from, to, rule);
		}

		@EventHandler
		public void onTick(BotTickEvent event) {
			if (event.getBot() != bot || status != WalkStatus.WALKING) {
				return;
			}
			if (settled < SETTLE_TICKS) {
				// Counted here: a wait on the test thread may last a tick more or less, and a
				// body still falling would then start its walk elsewhere
				if (++settled == SETTLE_TICKS) {
					walker.setPace(route.pace());
					walker.walkTo(route.to().feet(game().getWorld()), this, route.role().rule());
				}
				return;
			}
			ticks++;
			// Stamina is not what is tried here
			bot.player().setFoodLevel(FULL_FOOD);
			var location = bot.player().getLocation();
			trace.add(ticks + " " + location.getX() + " " + location.getY() + " " + location.getZ()
					+ (bot.body().isOnGround() ? " ground" : " air") + " heading " + bot.getHeading() + " look "
					+ bot.getLookYaw() + " " + bot.getLookPitch() + (bot.isForward() ? " forward" : "")
					+ (bot.isBackward() ? " backward" : "") + (bot.isLeft() ? " left" : "")
					+ (bot.isRight() ? " right" : "") + (bot.isJump() ? " jump" : "") + (bot.isSneak() ? " sneak" : "")
					+ (bot.isSprint() ? " sprint" : ""));
			boolean stands = bot.body().isOnGround() || location.getBlock().isLiquid();
			for (int i = progress + 1; i < Math.min(cells.size(), progress + SKIPPED_POINTS)
					&& (stands || bot.player().isClimbing()); i++) {
				var cell = cells.get(i);
				double above = location.getY() - cell.y();
				if (Math.hypot(location.getX() - cell.x() - 0.5, location.getZ() - cell.z() - 0.5) <= POINT_REACH
						&& above > -LOWEST_FLOOR && above < 1) {
					progress = i;
				}
			}
			at = String.format(Locale.ROOT, "%.2f %.2f %.2f", location.getX(), location.getY(), location.getZ());
			int lowest = cells.subList(progress, Math.min(cells.size(), progress + 3)).stream().mapToInt(Cell::y).min()
					.orElseThrow();
			// Not at the start: some areas' spots are over an open trapdoor, where a body
			// put at the block's centre falls
			if (progress > 0 && stands && location.getY() < lowest - LOWEST_FLOOR) {
				falls.putIfAbsent(progress, at);
			}
			status = walker.tick();
			if (status == WalkStatus.ARRIVED) {
				progress = cells.size() - 1;
			} else if (ticks == WALK_TIMEOUT_TICKS) {
				status = WalkStatus.IDLE;
			}
			trail.add(ticks + ": " + at + (stands ? " stands" : "") + (bot.isJump() ? " jumps" : "") + " past "
					+ progress);
			if (trail.size() > 60) {
				trail.removeFirst();
			}
		}

		@EventHandler
		public void onFailMove(PlayerFailMoveEvent event) {
			if (event.getPlayer().equals(bot.player())) {
				refusals.putIfAbsent(progress, event.getFailReason() + " at " + event.getFrom().toVector());
			}
		}

		private String end() {
			return switch (status) {
				case ARRIVED -> "ARRIVED";
				case STUCK -> searches > 1 ? "STRAYED" : "STUCK";
				default -> "TIMEOUT";
			};
		}

		@Override
		public String toString() {
			return end() + " at " + at + " after " + ticks + " ticks, falls " + falls + ", refused moves " + refusals;
		}
	}

	/** The end of a path, from one of its points on. */
	private record Rest(HintedPathResult path, int from) implements HintedPathResult {

		@Override
		public List<Location> getPoints() {
			var points = path.getPoints();
			return points.subList(from, points.size());
		}

		@Override
		public int getNextPointIndex() {
			return 0;
		}

		@Override
		public Location getNextPoint() {
			return getPoints().getFirst();
		}

		@Override
		public Location getFinalPoint() {
			return path.getFinalPoint();
		}

		@Override
		public boolean canReachFinalPoint() {
			return path.canReachFinalPoint();
		}

		@Override
		public PathMove getMove(int index) {
			return index == 0 ? PathMove.START : path.getMove(from + index);
		}

		@Override
		public Hop getHop(int index) {
			return index == 0 ? null : path.getHop(from + index);
		}
	}
}
