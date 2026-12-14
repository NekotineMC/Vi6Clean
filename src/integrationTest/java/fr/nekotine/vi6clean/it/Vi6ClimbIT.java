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
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.HintedPathResult;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathMove;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.TrapDoor;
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
 * Story 7.14: brain-free bot of {@link Vi6Fights#round(int)} walks the routes
 * the map's ladders and vines open, on the loaded map at {@link Pace#FASTEST}
 * and with the thieves' exit rule
 * ({@link Vi6PathRules#thiefInside(fr.nekotine.vi6clean.map.Vi6Map, boolean)}
 * leaving). Three routes, walked by four cases, all of them on the real blocks:
 * <ul>
 * <li>the Camion's vines, from the ledge's east entry {@code 119 14 142} (as
 * {@link Vi6PostLedgeIT}) or pressed into the vine at {@code 104 15 142}, out
 * onto {@code 103 16 143} and inside the Camion exit box to the spot
 * {@link #brainSpot} picks (the box is x 102..103 as a {@link BoundingBox}, so
 * column 103's centre sits outside it and only column 102 qualifies);</li>
 * <li>the Hangar's two ladders: from the floor south of {@code 130 9 106}, up
 * that column to the wall top at {@code 130 14 105}, across the corner into
 * {@code 129 14 106} -- the second column's foot, hung over an open trapdoor on
 * a shaft, the only cell of it a body reaches from that top -- and out onto
 * {@code 128 16 106};</li>
 * <li>the Camion's ladder: from {@code 129 9 149}, under a rung that hangs a
 * block over the floor, up {@code 129 10..13 149} and onto the bottom-slab roof
 * at {@code 129 15 148}, one and a half blocks above the body's own level at
 * the last rung, which no walk and no step up reaches.</li>
 * </ul>
 * Each asserts the map still holds the route's cells as the story's probe found
 * them ({@link #checkRoute}: the rungs climbable, the take-off, top and goal
 * standable, the trapdoor open, the roof a slab), then walks it and requires
 * {@link WalkStatus#ARRIVED} with no STUCK (the status is terminal, so an
 * arrival proves it never happened), no {@link PlayerFailMoveEvent} and
 * unchanged health, the bot at the goal, and the path logged with its per-point
 * {@link PathMove} hints: at least one CLIMB point, and for the last two the
 * cell of the move that only this story gives -- the column leapt into across
 * the corner, the rung jumped up into and the slab floor climbed onto. The
 * story decided a rise out of a column is a climb and never a walked one.
 *
 * <p>
 * The bot's wrapper of the map phase is set to {@link InMapState#LEFT} for the
 * walk. The Camion goal is inside the {@link #CAMION} exit box, and the phase
 * guards that box as a game rule, not as a movement rule: it cancels a guard's
 * every step into it, which pins the body at the box's edge, and a thief that
 * may leave is switched to spectator and ends its round the moment it steps in.
 * Neither lets the walker reach the goal. Those rules are {@link Vi6StealIT}'s
 * and {@link Vi6FleeIT}'s to test; this one holds the route itself and the
 * {@link PathWalker} that follows it.
 *
 * <p>
 * The world is the running map phase's ({@link Vi6TestHooks#game()}, never the
 * map's name string), and no route is a built structure.
 */
class Vi6ClimbIT {

	/** The exit the vine route ends in. */
	private static final String CAMION = "Camion";

	/** The ledge's east entry, east of its x 118 post (Story 7.18). */
	private static final Cell LEDGE_ENTRY = new Cell(119, 14, 142);

	/** The top of the z 142 vines, where the second case starts the bot. */
	private static final Cell VINE_TOP = new Cell(104, 15, 142);

	/** The Hangar ladder that stands on the floor, and the wall top it ends at. */
	private static final Cell LADDER_ONE = new Cell(130, 9, 106);

	private static final Cell WALL_TOP = new Cell(130, 14, 105);

	/**
	 * The second column's foot: leapt into across the corner, over an open leaf.
	 */
	private static final Cell LADDER_TWO = new Cell(129, 14, 106);

	private static final Cell LEAF = new Cell(129, 13, 106);

	/** The prismarine top the second ladder hands the bot off to. */
	private static final Cell HANGAR_ROOF = new Cell(128, 16, 106);

	/**
	 * The floor under the Camion ladder's hung lowest rung, which the bot stands
	 * on.
	 */
	private static final Cell LADDER_FOOT = new Cell(129, 9, 149);

	/** The rung a block over that floor, the first of the column. */
	private static final Cell LADDER_RUNG = new Cell(129, 10, 149);

	/** The Camion roof, the cell whose floor is the slab at {@code 129 14 148}. */
	private static final Cell CAMION_ROOF = new Cell(129, 15, 148);

	private static final Cell CAMION_ROOF_FLOOR = new Cell(129, 14, 148);

	/** Margin of the searches, and so of the chunks held for them. */
	private static final int MARGIN = AStarPathFinder.DEFAULT_MARGIN;

	/**
	 * Ticks the walk may take, path searches included: the ledge's 15 blocks of
	 * {@link Vi6PostLedgeIT}, plus the climb of a 4- to 5-block column at climbing
	 * speed and the span of each async search at the harness's 1000 TPS (a walker
	 * waiting for a path gives up on its own after
	 * {@link PathWalker#DEFAULT_STUCK_TICKS}). Well under the 300 s lost timer
	 * {@link Vi6Fights#round(int, java.util.function.Consumer)} sets, so the round
	 * cannot end on it mid-walk.
	 */
	private static final int WALK_TICKS = 1800;

	/** The route's west end, read once per case for a failure message. */
	private String region;

	/** Who stood around the goal when the walk ended, read with it. */
	private String entities;

	/**
	 * The Camion route, as Story 7.14's probe of the map found it: along the ledge,
	 * up the vine column {@code 104 14..15 142} and {@code 104 15 143}, out onto
	 * {@code 103 16 143} and into the exit box. {@code fromTheVines} starts the bot
	 * pressed into the column (the Camion case deferred from Story 7.10).
	 */
	private static Route vines(String label, Cell start, boolean fromTheVines) {
		var checks = new ArrayList<Check>();
		checks.add(new Check(start, fromTheVines ? "the vine the bot starts pressed into" : "the ledge's east entry",
				block -> fromTheVines ? Tag.CLIMBABLE.isTagged(block.getType()) : standable(block)));
		checks.add(new Check(new Cell(104, 14, 142), "the vine column's foot",
				block -> Tag.CLIMBABLE.isTagged(block.getType())));
		checks.add(new Check(VINE_TOP, "the vine column's top", block -> Tag.CLIMBABLE.isTagged(block.getType())));
		checks.add(new Check(new Cell(104, 15, 143), "the corner vine of the route",
				block -> Tag.CLIMBABLE.isTagged(block.getType())));
		return new Route(label, start, fromTheVines, null, List.copyOf(checks), List.of("104 15 143"),
				new Region(new Cell(100, 13, 141), new Cell(106, 18, 148)));
	}

	/**
	 * The Hangar's two ladders: the floor south of {@code 130 9 106} to
	 * {@code 128 16 106}, which needs the leap across the corner into the second
	 * column. Nothing else reaches that foot -- the wall is behind it, its own leaf
	 * under it and the shaft everywhere else.
	 */
	private static Route hangar() {
		return new Route("the Hangar's ladders", new Cell(130, 9, 107), false, HANGAR_ROOF, List.of(
				new Check(new Cell(130, 9, 107), "the floor south of the first ladder",
						block -> standable(block) && !Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(LADDER_ONE, "the first ladder's foot",
						block -> Tag.CLIMBABLE.isTagged(block.getType()) && solid(block.getRelative(BlockFace.DOWN))),
				new Check(new Cell(130, 13, 106), "the first ladder's top",
						block -> Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(WALL_TOP, "the wall top the leap starts from", block -> standable(block)),
				new Check(LADDER_TWO, "the second ladder's foot", block -> Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(LEAF, "the leaf hung open under that foot",
						block -> block.getBlockData() instanceof TrapDoor leaf && leaf.isOpen()
								&& !solid(block.getRelative(BlockFace.DOWN))),
				new Check(HANGAR_ROOF, "the top the second ladder ends at", block -> standable(block))),
				List.of("129 14 106"), new Region(new Cell(127, 9, 104), new Cell(131, 17, 107)));
	}

	/**
	 * The Camion's ladder and roof: {@code 129 9 149}, under a rung a block over
	 * the floor, to the cell stood on at the top of the slabs at
	 * {@code 129 14 148}, one above the body's own level at the last rung. The
	 * ladder's foot is no floor and the slabs leave no cell beside the rungs to
	 * stand in, so only the new moves get there: the jump up into the column and
	 * the climb out onto the low floor.
	 */
	private static Route ladder() {
		return new Route("the Camion ladder and roof", LADDER_FOOT, false, CAMION_ROOF, List.of(
				new Check(LADDER_FOOT, "the floor under the ladder's foot",
						block -> fits(block) && !Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(LADDER_RUNG, "the lowest rung, a block over that floor",
						block -> Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(new Cell(129, 13, 149), "the ladder's top rung",
						block -> Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(CAMION_ROOF_FLOOR, "the slab floor of the roof",
						block -> block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.BOTTOM),
				new Check(CAMION_ROOF, "the cell on that roof", block -> standable(block))),
				List.of("129 10 149", "129 15 148"), new Region(new Cell(128, 8, 146), new Cell(131, 16, 150)));
	}

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** A block cell of the route, addressed by its probe coordinates. */
	private record Cell(int x, int y, int z) {

		Block block(World world) {
			return world.getBlockAt(x, y, z);
		}

		/** @return the feet location of this cell's block centre */
		Location feet(World world) {
			return new Location(world, x + 0.5, y, z + 0.5);
		}

		@Override
		public String toString() {
			return x + " " + y + " " + z;
		}
	}

	/**
	 * One cell of a route and what the map must still say about it: {@link #holds}
	 * fails with the block that was found there, which is how a moved map reads.
	 */
	private record Check(Cell cell, String what, Predicate<Block> holds) {
	}

	/**
	 * A route's box of cells: probed for the message of a walk that did not arrive,
	 * and wide enough to hold the goal and the column beside it.
	 */
	private record Region(Cell from, Cell to) {

		/**
		 * @return every non-air block of the box as "x y z data" -- the column, its
		 *         wall, the goal's cells and the floor beside them
		 */
		String describe(World world) {
			var out = new ArrayList<String>();
			for (int y = from.y(); y <= to.y(); y++) {
				for (int z = from.z(); z <= to.z(); z++) {
					for (int x = from.x(); x <= to.x(); x++) {
						var block = world.getBlockAt(x, y, z);
						if (block.getType() != Material.AIR) {
							out.add(x + " " + y + " " + z + " " + block.getBlockData());
						}
					}
				}
			}
			return String.join(", ", out);
		}

		/**
		 * @return every entity whose location lies in the box widened by {@code margin}
		 *         cells, as "type at location, box": an entity in the goal's cell
		 *         blocks the walk with its hitbox, which the block probe cannot show
		 */
		String entities(World world, int margin) {
			var out = new ArrayList<String>();
			for (var entity : world.getEntities()) {
				if (holds(entity.getLocation(), margin)) {
					out.add(entity.getType() + " " + entity.getLocation().toVector() + " " + entity.getBoundingBox()
							+ " passengers " + entity.getPassengers().size());
				}
			}
			return String.join(", ", out);
		}

		boolean holds(Location at, int margin) {
			return at.getX() >= from.x() - margin && at.getX() < to.x() + 1 + margin && at.getY() >= from.y() - margin
					&& at.getY() < to.y() + 1 + margin && at.getZ() >= from.z() - margin
					&& at.getZ() < to.z() + 1 + margin;
		}
	}

	/**
	 * One case of the class: where the bot starts and what it is sent to, and what
	 * the map has to still hold for the walk to be the route the story describes.
	 *
	 * @param label
	 *            the route's name, in every message of its case
	 * @param start
	 *            the cell the bot is placed in
	 * @param hanging
	 *            whether the bot starts inside a column, off the ground, and is
	 *            walked as soon as the teleport lands (so it never settles), or on
	 *            the ground, and is left to settle first
	 * @param goal
	 *            the cell to walk to, or {@code null} for {@link #CAMION}'s exit
	 *            spot as the brain picks it
	 * @param checks
	 *            the route's cells as the probe found them
	 * @param climbed
	 *            the cells whose path points must have been hinted CLIMB, besides
	 *            the case's at-least-one: the moves this story gave the route
	 * @param region
	 *            the box to probe when the walk failed
	 */
	private record Route(String label, Cell start, boolean hanging, @Nullable Cell goal, List<Check> checks,
			List<String> climbed, Region region) {
	}

	/**
	 * One tick of the walking bot: where its feet are, how it is driven, its block.
	 */
	private record Sample(int tick, double x, double y, double z, float yaw, boolean ground, boolean climb,
			Material feet, Material below) {

		@Override
		public String toString() {
			return tick + ": " + String.format("%.2f %.2f %.2f yaw %.0f%s%s feet %s below %s", x, y, z, yaw,
					ground ? " g" : "", climb ? " c" : "", feet, below);
		}
	}

	/** Where the bot stood when its walk was ordered. */
	private record StartState(Material feet, boolean onGround, Vector at) {

		@Override
		public String toString() {
			return "feet " + feet + " at " + at + ", on ground " + onGround;
		}
	}

	/** Ticks the walker from the bot's tick event and records what it followed. */
	private static final class Walk implements Listener {

		final Bot bot;
		final PathWalker walker;
		final ConcurrentLinkedQueue<Sample> samples = new ConcurrentLinkedQueue<>();
		final ConcurrentLinkedQueue<String> statuses = new ConcurrentLinkedQueue<>();
		final ConcurrentLinkedQueue<String> fails = new ConcurrentLinkedQueue<>();
		volatile WalkStatus status = WalkStatus.IDLE;
		volatile PathResult path;

		/**
		 * Every cell of every path the walker followed that the search hinted CLIMB:
		 * the union of its plans, which a single {@link #path} is not when the walk
		 * re-plans.
		 */
		final Set<String> climbed = ConcurrentHashMap.newKeySet();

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
			var feet = at.getBlock();
			samples.add(new Sample(Bukkit.getCurrentTick(), at.getX(), at.getY(), at.getZ(), at.getYaw(),
					bot.body().isOnGround(), bot.player().isClimbing(), feet.getType(),
					feet.getRelative(BlockFace.DOWN).getType()));
			var next = walker.tick();
			if (next != status && statuses.size() < 20) {
				statuses.add(Bukkit.getCurrentTick() + ":" + next);
			}
			status = next;
			var followed = walker.getPath();
			if (followed != null) {
				path = followed;
				var hinted = followed instanceof HintedPathResult h ? h : null;
				var points = followed.getPoints();
				for (int i = 0; i < points.size(); i++) {
					if (hinted != null && hinted.getMove(i) == PathMove.CLIMB) {
						var point = points.get(i);
						climbed.add(point.getBlockX() + " " + point.getBlockY() + " " + point.getBlockZ());
					}
				}
			}
		}

		@EventHandler
		public void onFailMove(PlayerFailMoveEvent event) {
			if (event.getPlayer().equals(bot.player())) {
				fails.add(Bukkit.getCurrentTick() + ":" + event.getFailReason());
			}
		}

		/**
		 * @return the {@code n} last recorded samples, for a failure message
		 */
		List<String> tail(int n) {
			var all = List.copyOf(samples);
			return all.subList(Math.max(0, all.size() - n), all.size()).stream().map(Sample::toString).toList();
		}

		/**
		 * @return the samples of the route's climb, where the body is in the box: the
		 *         last 150 ticks from the first one seen there, for a failure message
		 */
		List<String> climbTrace(Region region) {
			var all = List.copyOf(samples);
			int first = 0;
			for (int i = 0; i < all.size(); i++) {
				var s = all.get(i);
				if (region.holds(new Location(null, s.x(), s.y(), s.z()), 1)) {
					first = i;
					break;
				}
			}
			return all.subList(Math.max(first, all.size() - 150), all.size()).stream().map(Sample::toString).toList();
		}
	}

	@Test
	void aBotClimbsFromTheLedgeToTheCamion() throws Exception {
		walksTo(vines("from the ledge's east entry", LEDGE_ENTRY, false));
	}

	@Test
	void aBotClimbsToTheCamionFromTheVinesItStartsPressedIn() throws Exception {
		walksTo(vines("pressed into the vines at " + VINE_TOP, VINE_TOP, true));
	}

	@Test
	void aBotLeapsFromTheHangarLadderToTheOneOverTheShaft() throws Exception {
		walksTo(hangar());
	}

	@Test
	void aBotClimbsTheCamionLadderOntoItsSlabRoof() throws Exception {
		walksTo(ladder());
	}

	/**
	 * Walks the bot of a fresh round along {@code route}, at the fastest pace under
	 * the thieves' exit rule, and asserts the arrival, the clean run and the CLIMB
	 * points of its path. When the route starts {@link Route#hanging()}, the bot is
	 * placed inside a column and starts walking as soon as its teleport is acked,
	 * so the search starts while the body hangs there, off the ground; else it
	 * settles on the ground first, as {@link Vi6PostLedgeIT}.
	 */
	private void walksTo(Route route) throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			var bot = round.guard();
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			PathFinder finder = PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class),
					MARGIN, AStarPathFinder.DEFAULT_NODE_BUDGET));
			var startAt = PaperServer.onMain(() -> route.start.feet(game().getWorld()));
			// The route's cells, the goal and its box checked and logged before
			// walking: checkRoute loads the world's own chunks, on the main thread.
			var goal = PaperServer.onMain(() -> checkRoute(route));
			assertNotNull(goal, "the route " + route.label + " has no goal on the loaded map");
			region = PaperServer.onMain(() -> route.region.describe(game().getWorld()));
			logger.info("climb " + route.label + ": goal " + goal.toVector());
			// A search reads an unloaded chunk as impassable: hold the route's chunks
			var held = PaperServer.onMain(() -> hold(startAt, goal, MARGIN));
			try {
				PathRule leaving = PaperServer.onMain(() -> Vi6PathRules.thiefInside(map(), true));
				Walk walk = null;
				try {
					Vi6TestHooks.place(bot.player(), startAt);
					if (!route.hanging) {
						PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
					}
					// Where the bot stands, its health and the walk ordered in one
					// main-thread step, so no tick lands the hanging body before the walk starts
					var started = new StartState[1];
					var health = new double[1];
					walk = PaperServer.onMain(() -> {
						var player = bot.player();
						var at = player.getLocation();
						started[0] = new StartState(at.getBlock().getType(), bot.body().isOnGround(), at.toVector());
						// The route may end inside an exit box, and the map phase polices
						// those boxes, not the walker: a guard's move into one is cancelled
						// (guards cannot leave, so the body is pinned at its edge, hovering),
						// and a thief that may leave is switched to spectator and ends its
						// round the moment it steps in. The walk here is of the leaving
						// thieves' rule ({@link
						// Vi6PathRules#thiefInside(fr.nekotine.vi6clean.map.Vi6Map, boolean)}),
						// so the bot is taken out of the phase's in-map state for it: what the
						// walker can do over the blocks is what is under test, and the phase's
						// own exit rules are Vi6StealIT's and Vi6FleeIT's to cover.
						Ioc.resolve(WrappingModule.class).getWrapper(player, InMapPhasePlayerWrapper.class)
								.setState(InMapState.LEFT);
						var w = new Walk(bot);
						w.walker.setPace(Pace.FASTEST);
						w.walker.walkTo(goal, finder, leaving);
						w.status = WalkStatus.WALKING;
						health[0] = player.getHealth();
						// Registered last: nothing above may throw with the listener left on
						// the bus, since the walk it belongs to is only handed out here and the
						// cleanup of the finally block has nothing to take off otherwise. The
						// main thread is held through this step, so no tick is missed.
						Bukkit.getPluginManager().registerEvents(w, JavaPlugin.getPlugin(Vi6Main.class));
						return w;
					});
					if (route.hanging) {
						assertTrue(Tag.CLIMBABLE.isTagged(started[0].feet()),
								"the bot's walk did not start pressed into a column at " + route.start + ": "
										+ started[0]);
						assertFalse(started[0].onGround(),
								"the bot had landed before its walk started at " + route.start + ": " + started[0]);
					}
					var running = walk;
					try {
						PaperServer.awaitUntil(() -> running.status != WalkStatus.WALKING, WALK_TICKS);
					} catch (AssertionError e) {
						var at = PaperServer.onMain(() -> bot.player().getLocation());
						entities = PaperServer.onMain(() -> route.region.entities(game().getWorld(), 1));
						throw new AssertionError("the bot never finished walking " + route.label + " from "
								+ startAt.toVector() + ": at " + at.toVector() + ", statuses " + running.statuses
								+ ", last ticks " + running.tail(5) + ", trace " + running.climbTrace(route.region)
								+ ", region " + region + ", entities " + entities, e);
					}
					// Read with the location, on the main thread: a player's vehicle is not
					// the test thread's to ask about.
					var riding = new boolean[1];
					var at = PaperServer.onMain(() -> {
						riding[0] = bot.player().isInsideVehicle();
						return bot.player().getLocation();
					});
					entities = PaperServer.onMain(() -> route.region.entities(game().getWorld(), 1));
					List<String> points = running.path == null ? List.of() : withMoves(running.path);
					// Logged before the asserts: a failing run must leave a record too
					logger.info("climb " + route.label + ": " + running.status + " at " + at.toVector() + " after "
							+ running.samples.size() + " ticks, statuses " + running.statuses + ", path " + points
							+ ", climbed " + List.copyOf(running.climbed) + ", in vehicle " + riding[0]);
					assertNotNull(running.path, "the walker never had a path");
					assertEquals(WalkStatus.ARRIVED, running.status,
							"the walk of " + route.label + " ended " + running.statuses + " at " + at.toVector()
									+ ", path " + points + ", last ticks " + running.tail(5) + ", trace "
									+ running.climbTrace(route.region) + ", region " + region + ", entities "
									+ entities);
					assertFalse(running.statuses.stream().anyMatch(s -> s.endsWith(":STUCK")),
							"the walk of " + route.label + " reported STUCK: " + running.statuses);
					assertEquals(List.of(), List.copyOf(running.fails), "PlayerFailMoveEvent fired for the bot");
					assertFalse(running.climbed.isEmpty(),
							"no path of the walk of " + route.label + " held a CLIMB point (the rise out of a column"
									+ " must be a climb, never a walked one): last path " + points + ", statuses "
									+ running.statuses);
					var missing = route.climbed.stream().filter(cell -> !running.climbed.contains(cell)).toList();
					assertEquals(List.of(), missing,
							"the walk of " + route.label + " never climbed " + missing
									+ " -- the route's own moves: climbed " + List.copyOf(running.climbed) + ", path "
									+ points);
					assertTrue(
							Math.hypot(at.getX() - goal.getX(), at.getZ() - goal.getZ()) <= PathWalker.ARRIVAL_RADIUS
									+ 0.1,
							"the bot did not reach the goal of " + route.label + ": " + at.toVector() + ", goal "
									+ goal.toVector());
					assertEquals(goal.getBlockX(), at.getBlockX(), "the bot did not stand in the goal's column: " + at);
					assertEquals(goal.getBlockZ(), at.getBlockZ(), "the bot did not stand in the goal's column: " + at);
					// The feet stand in the goal's cell, or on the top of the half-block
					// they are in (the Camion roof): the same level to a body, and what
					// PathWalker reads as the goal's cell.
					var feetBlock = PaperServer.onMain(() -> at.getBlock().getBlockData());
					double stand = feetBlock instanceof Slab slab && slab.getType() == Slab.Type.BOTTOM ? 0.5 : 0.0;
					assertTrue(at.getY() + stand >= goal.getBlockY() - 0.05 && at.getY() < goal.getBlockY() + 1,
							"the bot's feet are not in the goal's cell: " + at.toVector() + ", feet block "
									+ feetBlock);
					var endHealth = PaperServer.onMain(() -> bot.player().getHealth()).doubleValue();
					assertEquals(health[0], endHealth, 1e-3, "the bot's health changed walking " + route.label + ": "
							+ health[0] + " at the start, " + endHealth + " at the end");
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
	 * @return {@code path}'s points as "x y z MOVE", in order; {@code "?"} where
	 *         the path carries no move hints
	 */
	private static List<String> withMoves(PathResult path) {
		var hinted = path instanceof HintedPathResult h ? h : null;
		var points = path.getPoints();
		var out = new ArrayList<String>(points.size());
		for (int i = 0; i < points.size(); i++) {
			var point = points.get(i);
			out.add(point.getBlockX() + " " + point.getBlockY() + " " + point.getBlockZ() + " "
					+ (hinted == null ? "?" : hinted.getMove(i)));
		}
		return out;
	}

	/**
	 * Asserts the loaded map still holds the route as {@link #vines},
	 * {@link #hangar} and {@link #ladder} describe it -- every {@link Check} of it,
	 * and, for an exit route, a brain spot inside the {@link #CAMION} box -- and
	 * returns the feet location to walk to. Main thread only: reads the live world,
	 * loading chunks.
	 */
	private static Location checkRoute(Route route) {
		var world = game().getWorld();
		for (var check : route.checks()) {
			var block = check.cell().block(world);
			assertTrue(check.holds().test(block),
					"the map moved: " + check.what() + " at " + check.cell() + " is " + block.getBlockData() + " of "
							+ block.getType() + ", route " + route.label + ", region " + route.region.describe(world));
		}
		if (route.goal() == null) {
			var box = map().getExits().get(CAMION);
			assertNotNull(box, "the map has no " + CAMION + " exit: " + map().getExits().keySet());
			var goal = brainSpot(box, world);
			assertNotNull(goal, "the " + CAMION + " exit box " + box + " has no standable spot: the map moved");
			assertTrue(box.contains(goal.toVector()),
					"the " + CAMION + " exit spot " + goal.toVector() + " is not inside its box " + box);
			return goal;
		}
		return route.goal().feet(world);
	}

	/**
	 * The exit spot {@code RoamAreas.standableSpot} picks, which the brain walks
	 * to: the box's columns whose block centre is inside it, nearest the centre
	 * first (then by x, then z), and in the first with one, the lowest standable
	 * feet block of the box's height. Main thread only: reads the live world,
	 * loading chunks.
	 *
	 * @return the spot's feet location, at its block centre, or {@code null} with
	 *         none
	 */
	private static @Nullable Location brainSpot(BoundingBox box, World world) {
		var centre = box.getCenter();
		var columns = new ArrayList<int[]>();
		for (int x = (int) Math.floor(box.getMinX()); x < box.getMaxX(); x++) {
			for (int z = (int) Math.floor(box.getMinZ()); z < box.getMaxZ(); z++) {
				double cx = x + 0.5;
				double cz = z + 0.5;
				if (cx >= box.getMinX() && cx < box.getMaxX() && cz >= box.getMinZ() && cz < box.getMaxZ()) {
					columns.add(new int[]{x, z});
				}
			}
		}
		columns.sort(Comparator
				.comparingDouble((int[] c) -> square(c[0] + 0.5 - centre.getX()) + square(c[1] + 0.5 - centre.getZ()))
				.thenComparingInt(c -> c[0]).thenComparingInt(c -> c[1]));
		for (var column : columns) {
			for (int y = (int) Math.ceil(box.getMinY()); y < box.getMaxY(); y++) {
				var feet = world.getBlockAt(column[0], y, column[1]);
				if (standable(feet)) {
					return new Location(world, column[0] + 0.5, y, column[1] + 0.5);
				}
			}
		}
		return null;
	}

	private static double square(double v) {
		return v * v;
	}

	/**
	 * @return whether a body stands at {@code feet}: solid below, room for feet and
	 *         head, as {@link Vi6PostLedgeIT} finds its cells
	 */
	private static boolean standable(Block feet) {
		return solid(feet.getRelative(BlockFace.DOWN)) && passable(feet) && passable(feet.getRelative(BlockFace.UP));
	}

	private static boolean solid(Block block) {
		return block.getType().isSolid();
	}

	/**
	 * @return whether a body has room to stand at {@code feet} the way the search
	 *         reads the map: solid below, feet and head free, a climbable block
	 *         over the head included. The rungs of a column rising from that floor
	 *         are the case: a body fits among them, and {@link Block#isPassable()}
	 *         calls a ladder solid. {@link #standable} is the game's own reading,
	 *         the one {@link #brainSpot} mirrors, and stays untouched by this.
	 */
	private static boolean fits(Block feet) {
		var head = feet.getRelative(BlockFace.UP);
		return solid(feet.getRelative(BlockFace.DOWN)) && passable(feet)
				&& (passable(head) || Tag.CLIMBABLE.isTagged(head.getType()));
	}
}
