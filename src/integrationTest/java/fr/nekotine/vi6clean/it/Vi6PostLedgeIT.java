package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.passable;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.hold;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.release;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;
import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotTickEvent;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.vi6clean.Vi6Main;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Wall;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Story 7.18: on the map's Camion ledge (top slabs at y 13, z 142, x 103-118,
 * the building north, a drop south, and 2-high andesite wall columns at x 109,
 * 111 and 118), a brain-free bot's walker at {@link Pace#FASTEST} walks west
 * from the ledge's east entry to 104 14 142, the foot of the vines: it passes
 * the three columns, off the block centre and over the drop side, without its
 * body box ever intersecting one of their collision boxes, never falls, and
 * arrives with its health unchanged.
 *
 * <p>
 * The ledge is reached through {@link Vi6MapSpots#map()}, its world is the
 * running map phase's ({@code Vi6Game.getWorld()}, never the map's
 * {@code Vi6Map.getWorldName()} string), and the searches use
 * {@link PathRule#ANY}: what is pinned here is that the real map's posts let a
 * body through, not a Vi6 rule (the Camion exit route itself, which needs
 * climbing, stays with Story 7.14).
 */
class Vi6PostLedgeIT {

	/** The ledge's feet level, its z, and the x of its west end (the vines). */
	private static final int LEDGE_Y = 14;

	private static final int LEDGE_Z = 142;

	private static final int GOAL_X = 104;

	/** The easternmost column: the start is looked for east of it. */
	private static final int EAST_POST_X = 118;

	/** The westernmost column: the bot must walk past it, below this x. */
	private static final int LAST_POST_X = 109;

	/** The x the A* probe starts from, and the east bound of the search. */
	private static final int PROBE_X = 105;

	private static final int EAST_LIMIT_X = 124;

	/** The x of the ledge's wall columns. */
	private static final List<Integer> POSTS = List.of(109, 111, 118);

	/** The walking body's box: half-width 0.3, feet to feet + 1.8. */
	private static final double BODY_HALF = 0.3;

	private static final double BODY_HEIGHT = 1.8;

	/**
	 * Bounds the walk keeps: never north of the building face, never so far south
	 * it loses the slab, never below its own feet level (the design's gap is 143.05
	 * to 143.25, 143.3 is where the body's box stops overlapping the slab).
	 */
	private static final double MIN_Z = 142.0;

	private static final double MAX_Z = 143.3;

	private static final double MIN_Y = 13.99;

	/** Margin of the searches, and so of the chunks held for them. */
	private static final int MARGIN = AStarPathFinder.DEFAULT_MARGIN;

	/**
	 * Ticks the walk may take, path searches included: 15 blocks of ledge, plus the
	 * span of each async search at the harness's 1000 TPS (a walker waiting for a
	 * path gives up on its own after {@link PathWalker#DEFAULT_STUCK_TICKS}). Well
	 * under the 300 s lost timer
	 * {@link Vi6Fights#round(int, java.util.function.Consumer)} sets, so the round
	 * cannot end on it mid-walk.
	 */
	private static final int WALK_TICKS = 1200;

	/** Ticks the A* probe may take to land: its search is async, like a walk's. */
	private static final int PROBE_TICKS = 600;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** One tick's feet position of the walking bot. */
	private record Sample(int tick, double x, double y, double z) {

		@Override
		public String toString() {
			return tick + ": " + x + " " + y + " " + z;
		}
	}

	/** Ticks the walker from the bot's tick event and records where it stands. */
	private static final class Walk implements Listener {

		final Bot bot;
		final PathWalker walker;
		final ConcurrentLinkedQueue<Sample> samples = new ConcurrentLinkedQueue<>();
		final ConcurrentLinkedQueue<String> statuses = new ConcurrentLinkedQueue<>();
		final ConcurrentLinkedQueue<String> fails = new ConcurrentLinkedQueue<>();
		volatile WalkStatus status = WalkStatus.IDLE;
		volatile PathResult path;

		/**
		 * Every block cell of every path the walker followed, as "x y z": the union of
		 * its plans, which a single {@link #path} is not when the walk re-plans.
		 */
		final Set<String> planned = ConcurrentHashMap.newKeySet();

		Walk(Bot bot) {
			this.bot = bot;
			this.walker = new PathWalker(bot.body());
		}

		@EventHandler
		public void onTick(BotTickEvent event) {
			if (event.getBot() != bot) {
				return;
			}
			var at = bot.player().getLocation();
			samples.add(new Sample(Bukkit.getCurrentTick(), at.getX(), at.getY(), at.getZ()));
			var next = walker.tick();
			if (next != status && statuses.size() < 20) {
				statuses.add(Bukkit.getCurrentTick() + ":" + next);
			}
			status = next;
			var followed = walker.getPath();
			if (followed != null) {
				path = followed;
				for (var point : followed.getPoints()) {
					planned.add(point.getBlockX() + " " + point.getBlockY() + " " + point.getBlockZ());
				}
			}
		}

		@EventHandler
		public void onFailMove(PlayerFailMoveEvent event) {
			if (event.getPlayer().equals(bot.player())) {
				fails.add(Bukkit.getCurrentTick() + ":" + event.getFailReason());
			}
		}

		/** @return the {@code n} last recorded samples, for a failure message */
		List<String> tail(int n) {
			var all = List.copyOf(samples);
			return all.subList(Math.max(0, all.size() - n), all.size()).stream().map(Sample::toString).toList();
		}
	}

	/** The walk's first cell, and how it was found. */
	private record Entry(Location feet, String how) {
	}

	@Test
	void aBotWalksWestPastTheCamionLedgePosts() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			var bot = round.guard();
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			PathFinder finder = PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class),
					MARGIN, AStarPathFinder.DEFAULT_NODE_BUDGET));
			// A search reads an unloaded chunk as impassable: hold the ledge's chunks
			var held = PaperServer.onMain(
					() -> hold(ledge(PROBE_X, LEDGE_Y, LEDGE_Z), ledge(EAST_LIMIT_X, LEDGE_Y, LEDGE_Z), MARGIN));
			try {
				PaperServer.onMain(Vi6PostLedgeIT::checkLedge);
				var entry = eastEntry(finder);
				var goal = PaperServer.onMain(() -> ledge(GOAL_X, LEDGE_Y, LEDGE_Z));
				logger.info("post ledge: start " + entry.feet().toVector() + " by " + entry.how());
				Walk walk = null;
				try {
					Vi6TestHooks.place(bot.player(), entry.feet());
					PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
					// Health read and walk ordered in one main-thread step, as PathWalkerIT
					var health = new double[1];
					walk = PaperServer.onMain(() -> {
						var w = new Walk(bot);
						Bukkit.getPluginManager().registerEvents(w, JavaPlugin.getPlugin(Vi6Main.class));
						w.walker.setPace(Pace.FASTEST);
						w.walker.walkTo(goal, finder, PathRule.ANY);
						w.status = WalkStatus.WALKING;
						health[0] = bot.player().getHealth();
						return w;
					});
					var running = walk;
					try {
						PaperServer.awaitUntil(() -> running.status != WalkStatus.WALKING, WALK_TICKS);
					} catch (AssertionError e) {
						var at = PaperServer.onMain(() -> bot.player().getLocation());
						throw new AssertionError("the bot never finished walking the Camion ledge from "
								+ entry.feet().toVector() + " to " + goal.toVector() + ": at " + at.toVector()
								+ ", statuses " + running.statuses + ", last ticks " + running.tail(5), e);
					}
					var at = PaperServer.onMain(() -> bot.player().getLocation());
					List<String> points = running.path == null ? List.of() : blocks(running.path);
					var lowestX = running.samples.stream().mapToDouble(Sample::x).min()
							.orElse(Double.POSITIVE_INFINITY);
					var offLedge = running.samples.stream().filter(s -> s.z() < MIN_Z || s.z() > MAX_Z || s.y() < MIN_Y)
							.limit(5).toList();
					// Logged before the asserts: a failing run must leave a record too
					logger.info("post ledge: " + running.status + " at " + at.toVector() + " after "
							+ running.samples.size() + " ticks, statuses " + running.statuses + ", lowest x " + lowestX
							+ ", path " + points);
					assertNotNull(running.path, "the walker never had a path");
					assertEquals(WalkStatus.ARRIVED, running.status,
							"the walk of the Camion ledge from " + entry.feet().toVector() + " to " + goal.toVector()
									+ " ended " + running.statuses + " at " + at.toVector() + ", path " + points
									+ ", last ticks " + running.tail(5));
					assertTrue(lowestX < LAST_POST_X,
							"the bot never walked past the x " + LAST_POST_X + " column: lowest recorded x " + lowestX
									+ " of " + running.samples.size() + " ticks, path " + points);
					assertTrue(offLedge.isEmpty(), "the bot left the ledge (z must stay " + MIN_Z + " to " + MAX_Z
							+ ", y at least " + MIN_Y + "): " + offLedge + " of " + running.samples.size() + " ticks");
					assertTrue(
							Math.hypot(at.getX() - goal.getX(), at.getZ() - goal.getZ()) <= PathWalker.ARRIVAL_RADIUS
									+ 0.1,
							"the bot did not reach the foot of the vines: " + at.toVector() + ", goal "
									+ goal.toVector());
					assertEquals(List.of(), List.copyOf(running.fails), "PlayerFailMoveEvent fired for the bot");
					// Review pass 2 rows 41/42: the plan itself crosses the wall's columns, and
					// the union of the walk's plans is what it walked, not one of them.
					var planned = List.copyOf(running.planned);
					for (var x : POSTS) {
						assertTrue(planned.contains(x + " " + LEDGE_Y + " " + LEDGE_Z),
								"no path ever planned the post cell at " + x + " " + LEDGE_Y + " " + LEDGE_Z + ": "
										+ planned);
					}
					var endHealth = PaperServer.onMain(() -> bot.player().getHealth()).doubleValue();
					assertEquals(health[0], endHealth, 1e-3, "the bot's health changed walking the Camion ledge: "
							+ health[0] + " at the start, " + endHealth + " at the end");
					// Review pass 1 row 13: past the columns is not enough, it must never graze one
					var touched = PaperServer.onMain(() -> {
						var boxes = new ArrayList<BoundingBox>();
						for (var x : POSTS) {
							for (int y : new int[]{LEDGE_Y, LEDGE_Y + 1}) {
								var post = game().getWorld().getBlockAt(x, y, LEDGE_Z);
								for (var shape : post.getCollisionShape().getBoundingBoxes()) {
									boxes.add(shape.shift(x, y, LEDGE_Z));
								}
							}
						}
						return List.copyOf(running.samples).stream().filter(s -> {
							var body = new BoundingBox(s.x() - BODY_HALF, s.y(), s.z() - BODY_HALF, s.x() + BODY_HALF,
									s.y() + BODY_HEIGHT, s.z() + BODY_HALF);
							return boxes.stream().anyMatch(body::overlaps);
						}).limit(5).toList();
					});
					assertEquals(List.of(), touched, "the bot's body box intersected a wall column's collision box: "
							+ touched + " of " + running.samples.size() + " ticks");
				} finally {
					var w = walk;
					PaperServer.onMain(() -> {
						if (w != null) {
							HandlerList.unregisterAll(w);
							w.walker.stop();
						}
						return null;
					});
				}
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	/**
	 * @return the feet location of the block centre {@code x y z} of the loaded
	 *         map's world; main thread only
	 */
	private static Location ledge(int x, int y, int z) {
		return new Location(game().getWorld(), x + 0.5, y, z + 0.5);
	}

	/**
	 * @return the first standable cell east of the x {@link #EAST_POST_X} column,
	 *         at the ledge's level and z, up to {@link #EAST_LIMIT_X}; {@code null}
	 *         with none; main thread only
	 */
	private static @Nullable Location firstStandableEast() {
		var world = game().getWorld();
		for (int x = EAST_POST_X + 1; x <= EAST_LIMIT_X; x++) {
			if (standable(world.getBlockAt(x, LEDGE_Y, LEDGE_Z))) {
				return ledge(x, LEDGE_Y, LEDGE_Z);
			}
		}
		return null;
	}

	/**
	 * @return the point of {@code path} that is on the ledge and east of the
	 *         {@link #EAST_POST_X} column, furthest east, at block centre;
	 *         {@code null} with none
	 */
	private static @Nullable Location furthestEast(PathResult path) {
		Location best = null;
		for (var point : path.getPoints()) {
			if (point.getBlockX() <= EAST_POST_X || point.getBlockY() != LEDGE_Y || point.getBlockZ() != LEDGE_Z) {
				continue;
			}
			if (best == null || point.getBlockX() > best.getBlockX()) {
				best = point;
			}
		}
		return best == null
				? null
				: new Location(best.getWorld(), best.getBlockX() + 0.5, best.getBlockY(), best.getBlockZ() + 0.5);
	}

	/**
	 * @return the ledge's east entry: the first standable cell east of the x
	 *         {@link #EAST_POST_X} column or, with none, the cell the A* probe from
	 *         {@link #PROBE_X} reaches furthest east past it, and which case
	 *         applied
	 */
	private static Entry eastEntry(PathFinder finder) throws Exception {
		var standable = PaperServer.onMain(Vi6PostLedgeIT::firstStandableEast);
		if (standable != null) {
			return new Entry(standable, "the first standable cell east of the x " + EAST_POST_X + " column");
		}
		// No cell to stand on east of the column: ask the search how far east it comes
		var probe = PaperServer.onMain(() -> finder.find(ledge(PROBE_X, LEDGE_Y, LEDGE_Z),
				ledge(EAST_LIMIT_X, LEDGE_Y, LEDGE_Z), PathRule.ANY, Pace.FASTEST));
		// The finder completes its future on the main thread: wait it out in ticks
		PaperServer.awaitUntil(probe::isDone, PROBE_TICKS);
		var path = probe.join();
		var reached = furthestEast(path);
		assertNotNull(reached,
				"the Camion ledge has no east entry: no standable cell east of the x " + EAST_POST_X
						+ " column up to x " + EAST_LIMIT_X + ", and the probe from " + PROBE_X + " " + LEDGE_Y + " "
						+ LEDGE_Z + " reached " + blocks(path));
		return new Entry(reached, "the point east of the x " + EAST_POST_X + " column that the A* probe from " + PROBE_X
				+ " " + LEDGE_Y + " " + LEDGE_Z + " reaches furthest");
	}

	/**
	 * @return whether a body stands at {@code feet}: solid below, room for feet and
	 *         head, as {@link Vi6Fights#exitSpot} finds its spots
	 */
	private static boolean standable(Block feet) {
		return feet.getRelative(BlockFace.DOWN).getType().isSolid() && passable(feet)
				&& passable(feet.getRelative(BlockFace.UP));
	}

	/** @return {@code path}'s points as "x y z", in order */
	private static List<String> blocks(PathResult path) {
		return path.getPoints().stream().map(p -> p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ()).toList();
	}

	/**
	 * Asserts the loaded map's ledge is the one Story 7.18 describes: the wall
	 * columns, the slab floor, the drop south of it, the goal and the probe start
	 * standable, and none of the ledge under an exit or a blocking box (so the walk
	 * is the geometry, never a game leave). The chunks must already be held. Main
	 * thread only.
	 */
	private static Void checkLedge() {
		var map = map();
		var world = game().getWorld();
		for (var x : POSTS) {
			for (int y : new int[]{LEDGE_Y, LEDGE_Y + 1}) {
				var post = world.getBlockAt(x, y, LEDGE_Z);
				assertTrue(Tag.WALLS.isTagged(post.getType()), "the ledge column at " + x + " " + y + " " + LEDGE_Z
						+ " is " + post.getType() + ", not a wall");
				if (y == LEDGE_Y) {
					// The post the walker passes: a body beside it, never on or through it
					assertTrue(post.getBlockData() instanceof Wall wall && wall.isUp(), "the ledge column at " + x + " "
							+ y + " " + LEDGE_Z + " is not a post: " + post.getBlockData());
				}
			}
			var drop = world.getBlockAt(x, LEDGE_Y - 1, LEDGE_Z + 1);
			assertFalse(drop.getType().isSolid(), "the ledge has no drop south of the column at " + x + ": "
					+ drop.getType() + " at " + x + " " + (LEDGE_Y - 1) + " " + (LEDGE_Z + 1));
		}
		for (int x = GOAL_X; x <= EAST_POST_X; x++) {
			var floor = world.getBlockAt(x, LEDGE_Y - 1, LEDGE_Z);
			assertTrue(floor.getType().isSolid(),
					"the ledge has no floor at " + x + " " + (LEDGE_Y - 1) + " " + LEDGE_Z + ": " + floor.getType());
		}
		assertTrue(Tag.SLABS.isTagged(world.getBlockAt(PROBE_X, LEDGE_Y - 1, LEDGE_Z).getType()),
				"the ledge at " + PROBE_X + " " + (LEDGE_Y - 1) + " " + LEDGE_Z + " is not a slab");
		assertTrue(standable(world.getBlockAt(PROBE_X, LEDGE_Y, LEDGE_Z)),
				"the ledge is not standable at the probe start " + PROBE_X + " " + LEDGE_Y + " " + LEDGE_Z);
		assertTrue(standable(world.getBlockAt(GOAL_X, LEDGE_Y, LEDGE_Z)),
				"the ledge is not standable at the goal " + GOAL_X + " " + LEDGE_Y + " " + LEDGE_Z);
		var boxes = new ArrayList<BoundingBox>(map.getExits().values());
		map.getEntrances().values().forEach(entrance -> boxes.add(entrance.getBlockingBox()));
		for (int x = GOAL_X; x <= EAST_LIMIT_X; x++) {
			for (int y : new int[]{LEDGE_Y, LEDGE_Y + 1}) {
				var at = new Vector(x + 0.5, y, LEDGE_Z + 0.5);
				assertTrue(boxes.stream().noneMatch(box -> box.contains(at)),
						"the ledge at " + x + " " + y + " " + LEDGE_Z + " is in an exit or a blocking box: " + at);
			}
		}
		return null;
	}
}
