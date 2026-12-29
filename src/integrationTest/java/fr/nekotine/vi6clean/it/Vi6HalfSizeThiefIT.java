package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.InstantFinder.instantFinder;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.cell;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.RoamAreas;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Stories 8.8 and 8.9: thieves with the {@code minifier} rune walk to the exits
 * and from the spawns it once cut them off from, to or from every roam area, on
 * real searches, at the pace the brain takes: no way at a walk leads to the
 * Secretariat's exit or to Camion.
 */
class Vi6HalfSizeThiefIT {

	private static final int CREW = 24;

	private static final int TIMEOUT_TICKS = 1500;

	private static final int SETTLE_TICKS = 8;

	private static final int FULL_FOOD = 20;

	private record Route(Cell from, Cell to, PathRule rule, Pace pace) {
	}

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	@Test
	void aHalfSizeThiefLeavesByTheJardinTheSecretariatAndCamion() throws Exception {
		walk(12, () -> {
			var rule = Vi6PathRules.thiefInside(map(), true);
			var routes = new ArrayList<Route>();
			for (var spot : RoamAreas.exitSpots(map(), game().getWorld())) {
				if (List.of("Jardin", "Secretariat", "Camion").contains(spot.exit())) {
					var pace = spot.exit().equals("Jardin") ? Pace.WALK : Pace.FASTEST;
					Vi6PaceUpIT.areas().forEach(area -> routes.add(new Route(area, cell(spot.location()), rule, pace)));
				}
			}
			return routes;
		});
	}

	@Test
	void aHalfSizeThiefGetsInFromTheHangarAndTheSecretariat() throws Exception {
		walk(17, () -> {
			var rule = Vi6PathRules.thiefOutside(map());
			var areas = Vi6PaceUpIT.areas();
			return Stream.of("Hangar", "Secretariat")
					.map(name -> cell(Vi6TestHooks.thiefSpawn(name).getSpawnPoint().toLocation(game().getWorld())))
					.flatMap(spawn -> areas.stream().map(area -> new Route(spawn, area, rule, Pace.WALK))).toList();
		});
	}

	/**
	 * @param noPath
	 *            how many of the routes have no path, known of the map
	 */
	private static void walk(int noPath, Callable<List<Route>> wanted) throws Exception {
		var round = Vi6Fights.round(CREW, Vi6PaceUpIT::roamOnly);
		var routes = PaperServer.onMain(wanted);
		for (var thief : round.thieves()) {
			Vi6TestHooks.giveTool(thief.player(), "minifier");
		}
		Vi6PaceUpIT.holding(routes.stream().flatMap(route -> Stream.of(route.from(), route.to())).distinct().toList(),
				() -> {
					var todo = new ArrayDeque<>(routes);
					var failures = new ArrayList<String>();
					var finder = instantFinder(AStarPathFinder.DEFAULT_MARGIN);
					var walkers = PaperServer.onMain(() -> {
						var plugin = JavaPlugin.getPlugin(Vi6Main.class);
						var all = new ArrayList<Walker>();
						for (var thief : round.thieves()) {
							assertEquals(0.5, thief.body().getScale());
							thief.player().setCollidable(false);
							thief.player().setInvulnerable(true);
							inMapWrapper(thief.player()).setState(InMapState.LEFT);
							var walker = new Walker(thief, finder, todo, failures);
							Bukkit.getPluginManager().registerEvents(walker, plugin);
							all.add(walker);
						}
						return all;
					});
					try {
						PaperServer.awaitUntil(() -> walkers.stream().allMatch(Walker::done),
								(routes.size() / CREW + 2) * (TIMEOUT_TICKS + SETTLE_TICKS));
					} finally {
						BotDriver.stop(walkers);
					}
					assertEquals(List.of(), failures);
					assertEquals(noPath, routes.size() - walkers.stream().mapToInt(walker -> walker.walked).sum(),
							"routes with no path, of " + routes.size());
				});
	}

	/** Takes one route after the other. */
	public static final class Walker extends BotDriver {
		private final Bot bot;
		private final PathFinder finder;
		private final Queue<Route> todo;
		private final List<String> failures;
		private final PathWalker walker;
		private @Nullable Route route;
		private int ticks;
		private int walked;
		private boolean onCamionLedge;

		private Walker(Bot bot, PathFinder finder, Queue<Route> todo, List<String> failures) {
			this.bot = bot;
			this.finder = finder;
			this.todo = todo;
			this.failures = failures;
			walker = new PathWalker(bot.body());
		}

		private boolean done() {
			return failed() || route == null && todo.isEmpty();
		}

		@Override
		protected void tick(Bot ticked) {
			if (ticked != bot || done()) {
				return;
			}
			var world = game().getWorld();
			if (route == null) {
				route = todo.remove();
				ticks = 0;
				onCamionLedge = false;
				bot.player().teleport(route.from().feet(world));
			}
			bot.player().setFoodLevel(FULL_FOOD);
			// The ledge past the posts to Camion, the floor five blocks under it
			var at = bot.player().getLocation();
			onCamionLedge |= at.getBlockY() == 14 && at.getBlockZ() == 142 && at.getBlockX() >= 105
					&& at.getBlockX() <= 119;
			if (onCamionLedge && at.getY() < 13) {
				failures.add(route.from() + " -> " + route.to() + ": fell off the ledge at " + at.toVector());
				onCamionLedge = false;
			}
			if (++ticks < SETTLE_TICKS) {
				return;
			}
			if (ticks == SETTLE_TICKS) {
				walker.setPace(route.pace());
				walker.walkTo(route.to().feet(world), finder, route.rule());
			}
			var status = walker.tick();
			if (ticks == SETTLE_TICKS) {
				if (!walker.getPath().canReachFinalPoint()) {
					walker.stop();
					route = null;
					return;
				}
				walked++;
			}
			if (status == WalkStatus.WALKING && ticks < TIMEOUT_TICKS) {
				return;
			}
			if (status != WalkStatus.ARRIVED) {
				failures.add(route.from() + " -> " + route.to() + " at " + walker.getPace() + ": " + status + " at "
						+ bot.player().getLocation().toVector());
			}
			walker.stop();
			route = null;
		}
	}
}
