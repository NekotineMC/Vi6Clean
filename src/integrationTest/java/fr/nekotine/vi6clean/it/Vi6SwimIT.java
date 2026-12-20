package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.exitContaining;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.waterPlant;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.hold;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.release;
import static fr.nekotine.vi6clean.it.Vi6StealIT.ESCAPE_DELAY;
import static fr.nekotine.vi6clean.it.Vi6StealIT.LEAVE_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6StealIT.REACHABLE_EXITS;
import static fr.nekotine.vi6clean.it.Vi6StealIT.steal;
import static fr.nekotine.vi6clean.it.Vi6StealIT.stealWith;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.RoamingBrain;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Region;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 7.17 (V1): the Jardin pond acceptance. A thief of {@link Vi6StealIT}'s
 * steal-and-leave flow, dropped into the pond's water the tick it starts
 * leaving, must adopt a path searched from the pond that reaches its final
 * point, never give up while its body stands in the liquid, and leave through
 * the exit that path led to with the health it had when placed.
 *
 * <p>
 * Bots cannot swim yet: A* reads water and its plants as walls, so a search
 * settled in the pond has no route out, and {@link PathWalker} does not
 * re-search on a teleport: the drop is not synchronised with the brain's
 * in-flight search, so the walker keeps following paths searched where the body
 * stood before it. Today, then, no path starting at the pond is ever adopted;
 * should one be, the walker is left STUCK with the body in the liquid. This
 * suite is committed red on purpose: that failure is the target of the story's
 * search and walker packages, and its passing is their finish line.
 *
 * <p>
 * {@link #theJardinPondIsWaterUnderTheTrapdoors} probes the pond's cells on the
 * real map and logs the table: it pins the facts the main test drops into. The
 * world is the running map phase's ({@link Vi6TestHooks#game()}), never the
 * map's name string.
 */
class Vi6SwimIT {

	/** The Jardin exit's name, as {@link Vi6ParkourIT}. */
	private static final String JARDIN = "Jardin";

	/**
	 * The pond, its floor, walls and fountain area: water at y 8 under the
	 * trapdoors, sandstone at y 5 and 6.
	 */
	private static final Region POND = new Region(new Cell(180, 5, 95), new Cell(199, 12, 114));

	/**
	 * The Jardin exit's box, its x widened to the hole's ledge: y 10..12, z
	 * 99..100.
	 */
	private static final Region HOLE = new Region(new Cell(186, 10, 99), new Cell(191, 12, 100));

	/**
	 * The drop cell: water under the trapdoors, feet at 8, the spec's pond cell.
	 */
	private static final Cell DROP = new Cell(187, 8, 102);

	/**
	 * Margin of the chunks held around the pond, as {@link Vi6ParkourIT#MARGIN}.
	 */
	private static final int MARGIN = AStarPathFinder.DEFAULT_MARGIN;

	/** Ticks between the position lines of the leaving walk's trace. */
	private static final int TRACE_TICKS = 20;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** The pond as the map holds it now: the table, the drop cell and the exit. */
	private record Pond(List<String> table, String drop, boolean water, @Nullable BoundingBox exit) {
	}

	/**
	 * The drop: when, where, in what block, with what health and air, walking what.
	 */
	private record Drop(int tick, Vector at, String block, double health, int air, WalkStatus walker) {

		@Override
		public String toString() {
			return "at tick " + tick + " at " + at + " in " + block + ", health " + health + ", air " + air
					+ ", walker " + walker;
		}
	}

	@Test
	void theJardinPondIsWaterUnderTheTrapdoors() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			var pond = PaperServer.onMain(() -> {
				var world = game().getWorld();
				var block = DROP.block(world);
				return new Pond(POND.probe(world), block.getType() + " " + block.getBlockData(),
						block.getType() == Material.WATER || waterPlant(block), map().getExits().get(JARDIN));
			});
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			logger.info("swim pond probe " + POND.from() + " to " + POND.to() + ": " + pond.table().size()
					+ " non-air cells, spawn " + round.spawn());
			pond.table().forEach(line -> logger.info("swim pond " + line));
			assertTrue(pond.water(), "the pond's drop cell " + DROP + " is neither water nor a water plant: it is "
					+ pond.drop() + ", the map moved, the pond reads " + String.join("; ", pond.table()));
			assertNotNull(pond.exit(), "the map has no " + JARDIN + " exit, a leaving thief has nowhere to go, the "
					+ "map's exits are " + PaperServer.onMain(() -> map().getExits().keySet()));
			assertCleanLog(capture);
		}
	}

	@Test
	void aThiefDroppedIntoTheJardinPondSwimsOutAndLeaves() throws Exception {
		try (var capture = new LogCapture()) {
			// Vi6StealIT's flow: the thief steals, the artefact is captured, and the
			// roaming brain starts walking to an exit
			var steal = steal(ESCAPE_DELAY);
			var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
			var brain = stealWith(steal, artefact);
			var thief = steal.thief();
			var player = thief.player();
			try {
				PaperServer.awaitUntil(brain::leaving, LEAVE_TIMEOUT_TICKS);
			} catch (AssertionError e) {
				var state = PaperServer.onMain(() -> "thief at " + player.getLocation().toVector() + ", stealing "
						+ brain.stealing() + ", leaving " + brain.leaving() + ", may leave "
						+ inMapWrapper(player).canLeaveMap() + ", captured " + artefact.isCaptured());
				throw new AssertionError(
						"the thief never started leaving after stealing " + steal.artefact() + ": " + state, e);
			}
			// The pond's chunks: an unloaded cell reads as a wall to a search
			var held = PaperServer
					.onMain(() -> hold(POND.from().feet(game().getWorld()), POND.to().feet(game().getWorld()), MARGIN));
			try {
				// The drop is not synchronised with the brain's search: an in-flight
				// search of before lands when it may. The story's first path is the
				// first one whose settled start stands within a step of the drop cell,
				// the only paths A* put the teleported body at
				Vi6TestHooks.place(player, PaperServer.onMain(() -> DROP.feet(game().getWorld())));
				var drop = PaperServer.onMain(() -> {
					var block = player.getLocation().getBlock();
					return new Drop(Bukkit.getCurrentTick(), player.getLocation().toVector(),
							block.getType() + (waterPlant(block) ? " plant" : ""), player.getHealth(),
							player.getRemainingAir(), brain.walker(thief).getStatus());
				});
				var trace = new ArrayList<String>();
				var paths = new ArrayList<String>();
				var lastStart = new Location[1];
				var adopted = new String[1];
				var exitAtAdoption = new String[1];
				var reachesFinal = new boolean[1];
				var stuckInLiquid = new String[1];
				var firstDamage = new String[1];
				var hasLeft = new boolean[1];
				var leftTick = new int[]{-1};
				var exitAtLeave = new String[1];
				var watcherFailed = new String[1];
				var goals = new ArrayList<String>();
				var lastGoal = new Location[1];
				var lastSample = new int[]{drop.tick() - TRACE_TICKS};
				var watcher = Vi6Fights.watch(() -> {
					try {
						// The round ends once its only thief has left, or died
						if (hasLeft[0] || game().getPhaseMachine().getPhase(Vi6PhaseInMap.class) == null) {
							return;
						}
						var now = Bukkit.getCurrentTick();
						var walker = brain.walker(thief);
						var path = walker.getPath();
						var at = player.getLocation();
						var feet = at.getBlock();
						// Every path the walker swaps to, and the first searched from the pond
						var points = path == null ? null : path.getPoints();
						var start = points == null || points.isEmpty() ? null : points.get(0);
						if (start != null && !sameBlock(start, lastStart[0])) {
							lastStart[0] = start;
							paths.add(now + ": " + pathWord(points));
							if (adopted[0] == null && fromDrop(start)) {
								reachesFinal[0] = path.canReachFinalPoint();
								exitAtAdoption[0] = exitContaining(points.get(points.size() - 1).toVector());
								adopted[0] = now + ": " + pathWord(points) + (reachesFinal[0] ? "" : ", not reaching")
										+ ", exit " + exitAtAdoption[0] + ", goal " + goalExit(brain.goal());
							}
						}
						// Each goal the brain picks, as Vi6StealIT keeps its history
						var g = brain.goal();
						if (g != null && !sameBlock(g, lastGoal[0])) {
							lastGoal[0] = g;
							goals.add(now + ": to " + g.toVector() + " of exit " + exitContaining(g.toVector())
									+ " from " + at.toVector());
						}
						// Wading is a state to walk through, never one to give up in
						if (stuckInLiquid[0] == null && walker.getStatus() == WalkStatus.STUCK
								&& (player.isInWater() || feet.isLiquid() || waterPlant(feet))) {
							stuckInLiquid[0] = now + ": STUCK at " + at.toVector() + " feet " + feet.getType()
									+ (player.isInWater() ? " in-water" : "") + ", air " + player.getRemainingAir();
						}
						if (firstDamage[0] == null && player.getHealth() < drop.health()) {
							firstDamage[0] = now + ": health " + player.getHealth() + " under the placed "
									+ drop.health() + " at " + at.toVector() + ", air " + player.getRemainingAir();
						}
						if (now - lastSample[0] >= TRACE_TICKS) {
							lastSample[0] = now;
							trace.add(spot(now, player, walker, brain));
						}
						if (inMapWrapper(player).hasLeft()) {
							hasLeft[0] = true;
							leftTick[0] = now;
							return;
						}
						// Where it stands before the move that leaves, as Vi6StealIT reads it
						exitAtLeave[0] = exitContaining(at.toVector());
					} catch (Throwable t) {
						if (watcherFailed[0] == null) {
							watcherFailed[0] = Bukkit.getCurrentTick() + ": " + t;
						}
					}
				});
				try {
					PaperServer.awaitUntil(() -> hasLeft[0] || firstDamage[0] != null || stuckInLiquid[0] != null
							|| (adopted[0] != null && !reachesFinal[0]), LEAVE_TIMEOUT_TICKS);
				} catch (AssertionError ignored) {
					// None in the budget: the state logged below says why
				} finally {
					Vi6Fights.cancel(watcher);
				}
				var state = "dropped " + drop + ", adopted "
						+ (adopted[0] == null ? "none searched from the pond, paths seen " + paths : adopted[0])
						+ (stuckInLiquid[0] == null ? "" : ", STUCK in liquid: " + stuckInLiquid[0]) + ", left "
						+ hasLeft[0]
						+ (hasLeft[0]
								? " via " + exitAtLeave[0] + " " + (leftTick[0] - drop.tick()) + " ticks after the drop"
								: "")
						+ (firstDamage[0] == null ? "" : ", health dropped: " + firstDamage[0])
						+ (watcherFailed[0] == null ? "" : ", watcher failed: " + watcherFailed[0]) + ", goals " + goals
						+ ", trace " + trace + ", " + PaperServer.onMain(() -> liveState(brain, thief, player));
				var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
				logger.info("swim: " + state);
				assertNull(watcherFailed[0], () -> "the leaving watcher failed to read the state: " + state);
				assertNotNull(adopted[0],
						() -> "no path searched from the pond was adopted after the drop, the walker kept walking"
								+ " where it stood before it: " + state);
				assertTrue(reachesFinal[0],
						() -> "the first path the walker took up after the pond drop does not reach its final"
								+ " point: " + state);
				assertNull(stuckInLiquid[0],
						() -> "the walker gave up STUCK while the body stood in the pond's" + " liquid: " + state);
				assertTrue(hasLeft[0], () -> "the thief did not leave the map after the pond drop: " + state);
				assertNull(firstDamage[0], () -> "the thief lost health in the pond (drowning or a fall): " + state);
				assertNotNull(exitAtLeave[0], () -> "the thief left the map but not through an exit: " + state);
				assertEquals(exitAtAdoption[0], exitAtLeave[0],
						() -> "the thief did not leave through the exit its first path led to (" + exitAtAdoption[0]
								+ "): " + state);
				assertTrue(REACHABLE_EXITS.contains(exitAtLeave[0]),
						() -> "the thief did not leave through an exit bots can reach: " + exitAtLeave[0] + ", "
								+ state);
				assertCleanLog(capture);
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
		}
	}

	/**
	 * One trace line of the leaving walk: where the body stands, whether in liquid,
	 * its air and health, the walker's status and remaining path (its first and
	 * last points, the last marked when it stands in the Jardin hole's box), and
	 * the brain's current goal and its exit. Main thread only.
	 */
	private static String spot(int tick, Player player, PathWalker walker, RoamingBrain brain) {
		var at = player.getLocation();
		var feet = at.getBlock();
		var points = walker.getPath() == null ? null : walker.getPath().getPoints();
		var goal = brain.goal();
		return tick + ": " + at.toVector() + " feet " + feet.getType() + (feet.isLiquid() ? " liquid" : "")
				+ (player.isInWater() ? " in-water" : "") + ", air " + player.getRemainingAir() + ", health "
				+ player.getHealth() + ", walker " + walker.getStatus() + " " + pathWord(points) + ", goal "
				+ goalExit(goal);
	}

	/**
	 * @return whether two locations stand in the same block, {@code null} matching
	 *         only itself
	 */
	private static boolean sameBlock(@Nullable Location at, @Nullable Location other) {
		if (at == null || other == null) {
			return at == other;
		}
		return at.getBlockX() == other.getBlockX() && at.getBlockY() == other.getBlockY()
				&& at.getBlockZ() == other.getBlockZ();
	}

	/**
	 * @return whether A* settled its search at the drop cell: whether {@code start}
	 *         stands within 2 blocks of {@link #DROP}, horizontally and vertically,
	 *         the walkable room of a body teleported into the pond's water
	 */
	private static boolean fromDrop(Location start) {
		return Math.abs(start.getBlockX() - DROP.x()) <= 2 && Math.abs(start.getBlockY() - DROP.y()) <= 2
				&& Math.abs(start.getBlockZ() - DROP.z()) <= 2;
	}

	/**
	 * @return the walker's remaining path as "N points A to B", "B in the hole"
	 *         when its last point stands in {@link #HOLE}, or "no path"; main
	 *         thread only
	 */
	private static String pathWord(@Nullable List<Location> points) {
		if (points == null || points.isEmpty()) {
			return "no path";
		}
		var first = points.get(0).toVector();
		var last = points.get(points.size() - 1).toVector();
		return points.size() + " points " + first + " to " + last + (HOLE.holds(last) ? " in the hole" : "");
	}

	/**
	 * @return the brain's goal and the exit whose box holds it, or its absence;
	 *         main thread only
	 */
	private static String goalExit(@Nullable Location goal) {
		if (goal == null) {
			return "none";
		}
		String name;
		try {
			// No map phase once the round ended: the goal then stands unnamed
			name = String.valueOf(exitContaining(goal.toVector()));
		} catch (RuntimeException e) {
			name = "unreadable: " + e;
		}
		return goal.toVector() + " of exit " + name;
	}

	/**
	 * The body, the walker and the pond as they are when the walk gave up. Main
	 * thread.
	 */
	private static String liveState(RoamingBrain brain, Bot thief, Player player) {
		var walker = brain.walker(thief);
		var points = walker.getPath() == null ? null : walker.getPath().getPoints();
		var at = player.getLocation();
		var inMap = game().getPhaseMachine().getPhase(Vi6PhaseInMap.class) != null;
		var liquid = POND.liquid(game().getWorld());
		return (inMap ? "map phase present, " : "no map phase, ") + "now at " + at.toVector() + ", feet "
				+ at.getBlock().getType() + ", in water " + player.isInWater() + ", air " + player.getRemainingAir()
				+ ", health " + player.getHealth() + ", walker " + walker.getStatus() + ", path " + pathWord(points)
				+ ", leaving " + brain.leaving() + ", goal " + goalExit(brain.goal()) + ", goals picked "
				+ brain.goalsPicked() + ", exits " + (inMap ? map().getExits().keySet() : "unreadable") + ", pond "
				+ liquid.size() + " liquid cells: " + String.join("; ", liquid);
	}
}
