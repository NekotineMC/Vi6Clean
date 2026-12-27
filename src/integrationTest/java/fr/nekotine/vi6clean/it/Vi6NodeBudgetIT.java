package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.standableSpot;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;
import fr.nekotine.core.navigation.HintedPathResult;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathMove;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.core.navigation.astar.SearchStats;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.bukkit.Chunk;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Story 7.13: long searches on the loaded map with Vi6's path rules, at
 * {@link Pace#WALK}, {@link Pace#SPRINT} and {@link Pace#FASTEST}, with the
 * production finder (default margin and node budget, as {@code Vi6Bots}): each
 * route is reached at every pace, and the search's own numbers
 * ({@link SearchStats}) are logged, one line per route and pace, with the time
 * it took, on the main thread and in all.
 *
 * <p>
 * The map phase turns fall damage off, so paths may walk off deep edges (Story
 * 7.19). A goal that is not reached is searched twice then, and its nodes are
 * those of both searches: {@link #unreachable} goals, the longest searches of
 * all, are held to the same threshold.
 */
class Vi6NodeBudgetIT {

	/**
	 * The story's risk threshold: a search at any pace expanding more nodes than
	 * this, both searches of an unreached goal together, calls for a fix (the
	 * default budget is 100 000 for each). The most measured is about 38 000.
	 */
	private static final int NODE_THRESHOLD = 50_000;

	/**
	 * The least nodes a search expands for a goal no pace reaches, from where a
	 * thief or a guard goes about the map: fewer, and its start is shut in.
	 */
	private static final int UNREACHED_FLOOR = 2_000;

	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	private record Route(String name, Location from, Location to, PathRule rule) {
	}

	/** Two roam areas no pace reaches. */
	private static final Cell AREA_141 = new Cell(141, 9, 147);

	private static final Cell AREA_190 = new Cell(190, 10, 177);

	/** The numbers of one search. */
	private record Row(String route, Pace pace, boolean reached, int expanded, double cost, double length, int points,
			int gapJumps, double mainMillis, double millis) {

		@Override
		public String toString() {
			return String.format(Locale.ROOT,
					"node budget: route=%s pace=%s reached=%s expanded=%d cost=%.3f length=%.3f points=%d gapJumps=%d mainMs=%.2f ms=%.1f",
					route, pace, reached, expanded, cost, length, points, gapJumps, mainMillis, millis);
		}
	}

	private static void infiltration() throws Exception {
		Vi6TestHooks.reset();
		var bots = Vi6TestHooks.spawnBots(2);
		Vi6TestHooks.putOnTeams(List.of(bots.get(0).player()), List.of(bots.get(1).player()));
		Vi6TestHooks.forceKoths();
		var spawn = PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit);
		Vi6TestHooks.goToInfiltration(spawn);
	}

	/** A named spot, for picks that break ties by name. */
	private record Spot(String name, Location location) {
	}

	/**
	 * @return the spot of {@code spots} farthest from {@code from}, ties to the
	 *         first by name
	 */
	private static Spot farthest(Location from, List<Spot> spots) {
		Spot best = null;
		for (var spot : spots.stream().sorted(Comparator.comparing(Spot::name)).toList()) {
			if (best == null || spot.location().distance(from) > best.location().distance(from)) {
				best = spot;
			}
		}
		if (best == null) {
			throw new IllegalStateException("no spot to pick from");
		}
		return best;
	}

	/** @return the standable spot of each artefact, by name; main thread only */
	private static List<Spot> artefactSpots() {
		return map().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey())
				.map(e -> new Spot(e.getKey(), standableSpot(e.getValue().getBoundingBox(), null))).toList();
	}

	/** @return the standable spot inside the trigger box of the named entrance */
	private static Location entranceSpot(String name) {
		var entrance = map().getEntrances().get(name);
		if (entrance == null) {
			throw new IllegalStateException("the map has no entrance " + name);
		}
		return standableSpot(entrance.getEntranceTriggerBox(), null);
	}

	/** @return the 3 routes, picked deterministically; main thread only */
	private static List<Route> routes() {
		var map = map();
		var routes = new ArrayList<Route>();

		// A thief leaving: entrance Hangar's inside spot to entrance Livraison's (the
		// factory side of the Livraison exit). The exit spots themselves need sneaking,
		// climbing or real collision shapes (Stories 7.8-7.10).
		routes.add(new Route("thief-leaving entrance Hangar -> entrance Livraison", entranceSpot("Hangar"),
				entranceSpot("Livraison"), Vi6PathRules.thiefInside(map, true)));

		// A guard across the map: the first guard spawn (by x, then z) to the artefact
		// farthest from it.
		var guardRule = Vi6PathRules.guard(map);
		var spawn = Vi6TestHooks.guardSpawns().getFirst();
		var artefacts = artefactSpots();
		var far = farthest(spawn, artefacts);
		routes.add(new Route("guard-across spawn " + spawn.getBlockX() + " " + spawn.getBlockY() + " "
				+ spawn.getBlockZ() + " -> artefact " + far.name(), spawn, far.location(), guardRule));

		// A guard between the two artefacts farthest apart, ties to the first pair by
		// name.
		Spot from = null;
		Spot to = null;
		double best = -1;
		for (int i = 0; i < artefacts.size(); i++) {
			for (int j = i + 1; j < artefacts.size(); j++) {
				double d = artefacts.get(i).location().distance(artefacts.get(j).location());
				if (d > best) {
					best = d;
					from = artefacts.get(i);
					to = artefacts.get(j);
				}
			}
		}
		if (from == null) {
			throw new IllegalStateException("fewer than 2 artefacts");
		}
		routes.add(new Route("guard-between artefact " + from.name() + " -> artefact " + to.name(), from.location(),
				to.location(), guardRule));
		return routes;
	}

	/** @return routes no pace finds the end of; main thread only */
	private static List<Route> unreachable() {
		var map = map();
		var world = game().getWorld();
		var from = Vi6TestHooks.thiefSpawn("Hangar").getSpawnPoint().toLocation(world);
		var guard = Vi6TestHooks.guardSpawns().getFirst();
		return List.of(
				new Route("thief-entering spawn Hangar -> " + AREA_190, from, AREA_190.feet(world),
						Vi6PathRules.thiefOutside(map)),
				new Route("thief-roaming entrance Hangar -> " + AREA_141, entranceSpot("Hangar"), AREA_141.feet(world),
						Vi6PathRules.thiefInside(map, false)),
				new Route("guard-across first spawn -> " + AREA_190, guard, AREA_190.feet(world),
						Vi6PathRules.guard(map)));
	}

	/**
	 * Loads and holds, with a plugin ticket until {@link #release}, the chunks over
	 * the box of {@code a} and {@code b} plus {@code margin}: unloaded chunks read
	 * as impassable. Main thread only.
	 */
	private static List<Chunk> hold(Location a, Location b, int margin) {
		var world = a.getWorld();
		var plugin = JavaPlugin.getPlugin(Vi6Main.class);
		var chunks = new ArrayList<Chunk>();
		for (int cx = (Math.min(a.getBlockX(), b.getBlockX()) - margin) >> 4; cx <= (Math.max(a.getBlockX(),
				b.getBlockX()) + margin) >> 4; cx++) {
			for (int cz = (Math.min(a.getBlockZ(), b.getBlockZ()) - margin) >> 4; cz <= (Math.max(a.getBlockZ(),
					b.getBlockZ()) + margin) >> 4; cz++) {
				var chunk = world.getChunkAt(cx, cz);
				chunk.addPluginChunkTicket(plugin);
				chunks.add(chunk);
			}
		}
		return chunks;
	}

	private static void release(List<Chunk> chunks) {
		var plugin = JavaPlugin.getPlugin(Vi6Main.class);
		chunks.forEach(chunk -> chunk.removePluginChunkTicket(plugin));
	}

	private static Row measure(PathFinder finder, Route route, Pace pace) throws Exception {
		long[] asked = new long[2];
		PathResult path = PaperServer.onMain(() -> {
			asked[0] = System.nanoTime();
			var answer = finder.find(route.from(), route.to(), route.rule(), pace);
			asked[1] = System.nanoTime();
			return answer;
		}).get(30, TimeUnit.SECONDS);
		double millis = (System.nanoTime() - asked[0]) / 1e6;
		assertTrue(path instanceof SearchStats, "the finder's result reports no search stats: " + path);
		assertTrue(path instanceof HintedPathResult, "the finder's result has no hints: " + path);
		var stats = (SearchStats) path;
		var hinted = (HintedPathResult) path;
		var points = path.getPoints();
		double length = 0;
		int gapJumps = 0;
		for (int i = 1; i < points.size(); i++) {
			length += points.get(i - 1).distance(points.get(i));
			if (hinted.getMove(i) == PathMove.GAP_JUMP) {
				gapJumps++;
			}
		}
		return new Row(route.name(), pace, path.canReachFinalPoint(), stats.getExpandedNodes(), stats.getCost(), length,
				points.size(), gapJumps, (asked[1] - asked[0]) / 1e6, millis);
	}

	/** Searches each route twice at every pace, its chunks held. */
	private static List<Row> measure(List<Route> routes) throws Exception {
		assertEquals(false, PaperServer.onMain(() -> game().getWorld().getGameRuleValue(GameRules.FALL_DAMAGE)),
				"fall damage is on: no path walks off a deep edge");
		var finder = new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class));
		var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
		var rows = new ArrayList<Row>();
		for (var route : routes) {
			var held = PaperServer.onMain(() -> hold(route.from(), route.to(), AStarPathFinder.DEFAULT_MARGIN));
			try {
				for (var pace : List.of(Pace.WALK, Pace.SPRINT, Pace.FASTEST)) {
					var row = measure(finder, route, pace);
					logger.info(row.toString());
					rows.add(row);
					var again = measure(finder, route, pace);
					assertEquals(row.expanded(), again.expanded(), "expanded differs on a second search: " + row);
					assertEquals(row.cost(), again.cost(), "cost differs on a second search: " + row);
					assertEquals(row.points(), again.points(), "point count differs on a second search: " + row);
				}
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
		}
		for (var row : rows) {
			assertTrue(row.expanded() > 0, "no node expanded: " + row);
			assertTrue(row.expanded() <= NODE_THRESHOLD,
					"more than the " + NODE_THRESHOLD + "-node threshold expanded: " + row);
			assertTrue(row.cost() > 0, "no path cost: " + row);
		}
		return rows;
	}

	@Test
	void longRoutesAreReachedAtEveryPaceWithinTheNodeBudget() throws Exception {
		infiltration();
		for (var row : measure(PaperServer.onMain(Vi6NodeBudgetIT::routes))) {
			assertTrue(row.reached(), "not reached within the default node budget: " + row);
		}
	}

	@Test
	void goalsNoPaceReachesAreGivenUpWithinTheNodeBudget() throws Exception {
		infiltration();
		// The starts are read from the map: spawns, and an entrance's spot
		var areas = PaperServer.onMain(Vi6PaceUpIT::areas);
		for (var goal : List.of(AREA_141, AREA_190)) {
			assertTrue(areas.contains(goal), "the map moved: no roam area at " + goal + ": " + areas);
		}
		for (var row : measure(PaperServer.onMain(Vi6NodeBudgetIT::unreachable))) {
			assertFalse(row.reached(), "the map moved: this goal is reached: " + row);
			assertTrue(row.expanded() >= UNREACHED_FLOOR,
					"fewer than " + UNREACHED_FLOOR + " nodes expanded, the start is shut in: " + row);
		}
	}
}
