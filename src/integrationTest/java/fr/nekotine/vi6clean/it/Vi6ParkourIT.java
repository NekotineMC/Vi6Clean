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
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Region;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Story 7.16 (C2): the bots of {@link Vi6Fights#round(int)} walk the two exits
 * the parkour jumps open on the loaded map, modelled on {@link Vi6ClimbIT}:
 * every {@link Check} of a route is probed first, so a moved map fails with the
 * block found there, and each walk asserts the arrival, the clean run and the
 * hops.
 *
 * <ul>
 * <li>{@link #aBotWalksTheJardinAtWalkPace} and
 * {@link #aBotWalksTheJardinAtFastestPace}: from the bank at {@code 190 9 103}
 * over the pond column onto the leaf at {@code 190 9 101} (a PARKOUR hop at
 * walking pace, landing at feet {@code 190 10 101}), then into the Jardin box
 * at its spot {@code 189 10 99}, through the hole {@code 189 10 100} or beside
 * the iron bars' stub at {@code 190 10 100} (a post since Story 7.16): the walk
 * asserts the hop and the box, not which of the two cells it passes.</li>
 * <li>{@link #aBotClimbsTheSecretariatLadderAndLeapsIntoTheHall}: one search
 * from the ladder's foot {@code 197 9 151} up to the bottom slab, the straight
 * head-hitter PARKOUR jump onto the terracotta edge {@code 199 13 150}, then
 * the pane strip walk down past the wall hole {@code 199 13 146} into the
 * Secretariat box at {@code 200 13 147}. The search refuses the (2,1) corner
 * hop onto {@code 199 13 149} it once cut with: a capped diagonal is judged by
 * the arc's height at the landing's lip, where the body grazed the sill's face
 * and fell.</li>
 * <li>{@link #theWindowEdgeOfSecretariatAIsReachedOntoThePaneStrip}: the spec's
 * route (a), the window jump onto the terracotta edge at {@code 199 13 150}
 * beside the panes and the strip walk on.</li>
 * <li>{@link #theSearchRefusesTheSecretariatTwoByDiagonalUnderTheLowCeiling}:
 * the spec's route (b) re-scoped to its search-side rule — the (2,2) corner hop
 * onto {@code 199 13 148} is refused under the 2.5 ceiling (it needs 3.0), so
 * the edge is walked to, never hopped onto.</li>
 * <li>{@link #theSearchFindsNoWindowJumpAtWalkPace}: the Secretariat window is
 * refused at {@link Pace#WALK} (the head-hitter's ceiling), so no PARKOUR hop
 * appears in the walking search.</li>
 * </ul>
 *
 * <p>
 * The world is the running map phase's ({@link Vi6TestHooks#game()}, never the
 * map's name string). The bot's wrapper of the map phase is set to
 * {@link InMapState#LEFT} for the walk, as {@link Vi6ClimbIT} does, so the
 * phase's exit guards do not pin the body at the box.
 */
class Vi6ParkourIT {

	/** The Jardin exit's name in the map's exits. */
	private static final String JARDIN = "Jardin";

	/** The Secretariat exit's name in the map's exits. */
	private static final String SECRETARIAT = "Secretariat";

	/** Margin of the searches, and so of the chunks held for them. */
	private static final int MARGIN = AStarPathFinder.DEFAULT_MARGIN;

	/** Ticks a walk may take, as {@link Vi6ClimbIT#WALK_TICKS}. */
	private static final int WALK_TICKS = 1800;

	/** The bank: the grass the Jardin jump starts from, feet at 9. */
	private static final Cell JARDIN_BANK = new Cell(190, 9, 103);

	/** The leaf's landing over the pond's column, its feet above the open leaf. */
	private static final Cell JARDIN_LEAF = new Cell(190, 9, 101);

	/**
	 * The hole through the Jardin wall, beside the iron bars at {@code 190 10 100}.
	 */
	private static final Cell JARDIN_HOLE = new Cell(189, 10, 100);

	/** The Jardin exit spot, inside its box (x 188..191, y 10..12, z 99..100). */
	private static final Cell JARDIN_SPOT = new Cell(189, 10, 99);

	/** The ladder's lowest cell, where the Secretariat route starts. */
	private static final Cell LADDER_FOOT = new Cell(197, 9, 151);

	/** The bottom slab the ladder leaves onto, feet at 12.5 over its cell. */
	private static final Cell SLAB = new Cell(197, 12, 150);

	/**
	 * The window's terracotta edge, route (a)'s landing: its feet cell is the pane.
	 */
	private static final Cell WINDOW_A = new Cell(199, 13, 150);

	/**
	 * The window's corner-cut: the (2,1) hop onto it the C2b body fell from, now
	 * refused by the search.
	 */
	private static final Cell WINDOW_CORNER = new Cell(199, 13, 149);

	/**
	 * Route (b)'s goal on the pane strip: walked to, the (2,2) hop onto it refused.
	 */
	private static final Cell WINDOW_B = new Cell(199, 13, 148);

	/** The wall hole into the Secretariat box, its mycelium under it. */
	private static final Cell SECRET_HOLE = new Cell(199, 13, 146);

	/**
	 * The Secretariat exit spot, inside its box (x 200..201, y 13..15, z 145..148).
	 */
	private static final Cell SECRET_SPOT = new Cell(200, 13, 147);

	/** Probed by every route that reads the map, so a moved map says where. */
	private static final Region JARDIN_REGION = new Region(new Cell(186, 8, 98), new Cell(192, 12, 105));

	private static final Region SECRET_REGION = new Region(new Cell(194, 8, 143), new Cell(203, 16, 153));

	/** The route's west end, read once per case for a failure message. */
	private String region;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** One cell and what the map must still say about it. */
	private record Check(Cell cell, String what, Predicate<Block> holds) {
	}

	/**
	 * One case: where the bot starts, the legs it walks in turn, and what the map
	 * must still hold.
	 *
	 * @param legs
	 *            the feet cells walked to in order, each from where the last ended
	 * @param hops
	 *            cells whose path points must be hinted {@link PathMove#PARKOUR}
	 * @param noHops
	 *            cells whose path points must never be hinted
	 *            {@link PathMove#PARKOUR}
	 * @param through
	 *            cells every followed path of the case must pass
	 * @param box
	 *            the exit whose box the walk must end inside, or {@code null}
	 */
	private record Route(String label, Cell start, List<Cell> legs, Pace pace, List<Check> checks, List<String> hops,
			List<String> noHops, List<String> through, @org.jetbrains.annotations.Nullable String box, Region region) {
	}

	/** One tick of the walking bot. */
	private record Sample(int tick, double x, double y, double z, boolean ground, Material feet, boolean liquid) {

		@Override
		public String toString() {
			return tick + ": " + String.format("%.2f %.2f %.2f%s feet %s", x, y, z, ground ? " g" : "", feet)
					+ (liquid ? " liquid" : "");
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

		/** Every cell of every path the walker followed, whatever its move. */
		final Set<String> followed = ConcurrentHashMap.newKeySet();

		/** The cells of followed points the search hinted PARKOUR. */
		final Set<String> parkour = ConcurrentHashMap.newKeySet();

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
			samples.add(new Sample(Bukkit.getCurrentTick(), at.getX(), at.getY(), at.getZ(), bot.body().isOnGround(),
					feet.getType(), feet.isLiquid()));
			var next = walker.tick();
			if (next != status && statuses.size() < 20) {
				statuses.add(Bukkit.getCurrentTick() + ":" + next);
			}
			status = next;
			var followedPath = walker.getPath();
			if (followedPath != null) {
				path = followedPath;
				var hinted = followedPath instanceof HintedPathResult h ? h : null;
				var waypoints = followedPath.getPoints();
				for (int i = 0; i < waypoints.size(); i++) {
					var point = waypoints.get(i);
					var cell = point.getBlockX() + " " + point.getBlockY() + " " + point.getBlockZ();
					followed.add(cell);
					if (hinted != null && hinted.getMove(i) == PathMove.PARKOUR) {
						parkour.add(cell);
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

		List<String> tail(int n) {
			var all = List.copyOf(samples);
			return all.subList(Math.max(0, all.size() - n), all.size()).stream().map(Sample::toString).toList();
		}
	}

	@Test
	void aBotWalksTheJardinAtWalkPace() throws Exception {
		walksTo(jardin(Pace.WALK));
	}

	@Test
	void aBotWalksTheJardinAtFastestPace() throws Exception {
		walksTo(jardin(Pace.FASTEST));
	}

	@Test
	void aBotClimbsTheSecretariatLadderAndLeapsIntoTheHall() throws Exception {
		// C2c: the search judges a capped diagonal by the arc's height at the
		// landing's lip, so the (2,1) corner hop onto 199 13 149 that the C2b body
		// fell from is refused, and the route is one search again: the straight
		// head-hitter jump onto 199 13 150, then the pane strip down past the hole
		// into the box.
		walksTo(secretariat(Pace.FASTEST, List.of(SECRET_SPOT), List.of(WINDOW_A), List.of(WINDOW_CORNER),
				List.of(SECRET_HOLE)));
	}

	@Test
	void aBotLeapsOffTheSlabItClimbedToFromTheLandingsSide() throws Exception {
		// Story 7.24: up the ladder at 129 10..13 149 the body enters the slab at
		// 129 15 148 from the south, past the seam of the hop back south to the slab
		// at 130 15 151, which it pressed moving north and fell short of.
		// A sprint carries on over the slab after the arrival, and the body rests on
		// it with its centre past the edge: the second leg leaves from there.
		walksTo(new Route("the hop past the ladder top of 129 149", new Cell(130, 9, 159),
				List.of(new Cell(130, 15, 151), new Cell(126, 15, 146)), Pace.FASTEST, List.of(), List.of("130 15 151"),
				List.of(), List.of(), null, new Region(new Cell(126, 8, 146), new Cell(133, 17, 153))), true, false);
	}

	/** Starts of a walk, spread over one sprint stride. */
	private static final int STRIDES = 8;

	@Test
	void aBotSprintsFromTheCamionSpawnOverAOneBlockSlab() throws Exception {
		// Story 7.25: the hop 121 14 105 -> 123 15 105 has air behind its landing. The
		// body slid off it and ended STUCK at 124 10 106, on every stride.
		walksAtEveryStride(
				() -> Vi6TestHooks.thiefSpawn("Camion").getSpawnPoint().clone().toLocation(game().getWorld()),
				new Cell(123, 15, 105), new Cell(126, 16, 105), () -> Vi6PathRules.thiefOutside(map()), Pace.FASTEST,
				new Vector(1, 0, 0));
	}

	@Test
	void aBotTurnsIntoTheHopBesideTheAzalea() throws Exception {
		// Story 7.30: the way turns into the hop 192 10 117 -> 194 11 117. The body
		// stepped onto the azalea at 193 10 116, off its take-off's row, walked off it
		// and fell in the pond.
		walksAtEveryStride(() -> new Cell(192, 9, 108).feet(game().getWorld()), new Cell(194, 11, 117),
				new Cell(194, 11, 117), () -> Vi6PathRules.guard(map()), Pace.WALK, new Vector(0, 0, 1));
	}

	/**
	 * Walks to the goal over {@code via}, from starts spread {@code along} the way.
	 */
	private static void walksAtEveryStride(Supplier<Location> start, Cell via, Cell to, Supplier<PathRule> rule,
			Pace pace, Vector along) throws Exception {
		try (var capture = new LogCapture()) {
			var bot = Vi6Fights.round(1).guard();
			var finder = finder();
			var first = PaperServer.onMain(start::get);
			var goal = PaperServer.onMain(() -> to.feet(game().getWorld()));
			var held = PaperServer.onMain(() -> hold(first, goal, MARGIN));
			var failures = new ArrayList<String>();
			try {
				for (int stride = 0; stride < STRIDES; stride++) {
					var from = first.clone().add(along.clone().multiply(stride * 0.2806 / STRIDES));
					Vi6TestHooks.place(bot.player(), from);
					PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
					var path = PaperServer
							.onMain(() -> finder.find(from, goal, rule.get(), pace, bot.body().getStepHeight()))
							.get(20, TimeUnit.SECONDS);
					assertTrue(path.canReachFinalPoint(), "no way from " + from.toVector() + ": " + withMoves(path));
					var walk = PaperServer.onMain(() -> {
						Ioc.resolve(WrappingModule.class).getWrapper(bot.player(), InMapPhasePlayerWrapper.class)
								.setState(InMapState.LEFT);
						var w = new Walk(bot);
						w.walker.setPace(pace);
						w.walker.follow(path);
						w.status = WalkStatus.WALKING;
						Bukkit.getPluginManager().registerEvents(w, JavaPlugin.getPlugin(Vi6Main.class));
						return w;
					});
					try {
						PaperServer.awaitUntil(() -> walk.status != WalkStatus.WALKING, WALK_TICKS);
					} finally {
						PaperServer.onMain(() -> {
							HandlerList.unregisterAll(walk);
							walk.walker.stop();
							return null;
						});
					}
					assertTrue(walk.followed.contains(via.toString()),
							"the way does not hop onto " + via + ": " + withMoves(path));
					if (walk.status != WalkStatus.ARRIVED || !walk.fails.isEmpty()) {
						failures.add("stride " + stride + ": " + walk.status + ", " + walk.fails + ", " + walk.tail(5));
					}
				}
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
			assertEquals(List.of(), failures);
			assertCleanLog(capture);
		}
	}

	@Test
	void aBotDropsOffTheSlabOntoTheLeavesBelowItAtWalkPace() throws Exception {
		walksTo(slabOverLeaves(Pace.WALK), false, true);
	}

	@Test
	void aBotDropsOffTheSlabOntoTheLeavesBelowItAtFastestPace() throws Exception {
		walksTo(slabOverLeaves(Pace.FASTEST), false, true);
	}

	/**
	 * From the artefact at 126 16 105 over the shaft onto the slab under 123 13
	 * 104, then back down the shaft onto the leaf at 124 9 104, whose plate hangs
	 * against the slab's side: the body used to stop on the slab's edge, over the
	 * plate's middle, and never fell. Walked with fall damage on: a deeper drop
	 * would pass it by.
	 */
	private static Route slabOverLeaves(Pace pace) {
		var start = new Cell(126, 16, 105);
		var goal = new Cell(124, 9, 112);
		return new Route("the slab over the leaves of 124 104 at " + pace, start, List.of(goal), pace,
				List.of(new Check(new Cell(123, 12, 104), "the slab the shaft is left from",
						block -> block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.TOP),
						new Check(new Cell(124, 9, 104), "the open leaf below its edge",
								block -> block.getBlockData() instanceof TrapDoor leaf && leaf.isOpen()
										&& leaf.getFacing() == BlockFace.EAST)),
				List.of(), List.of(), List.of("123 13 104", "124 10 104"), null,
				new Region(new Cell(122, 8, 103), new Cell(127, 17, 113)));
	}

	@Test
	void theWindowEdgeOfSecretariatAIsReachedOntoThePaneStrip() throws Exception {
		walksTo(secretariat(Pace.FASTEST, List.of(WINDOW_A, SECRET_SPOT), List.of(WINDOW_A), List.of(),
				List.of(WINDOW_A)));
	}

	@Test
	void theSearchRefusesTheSecretariatTwoByDiagonalUnderTheLowCeiling() throws Exception {
		// C2b re-scope of route (b), per the spec's Change Log: the slab's 2.5 of
		// headroom caps the arc at 0.70 and a (2,2) corner hop onto the edge lands
		// well short (ParkourReachIT's win-25-2-2 fell; the (2,2) only lands from
		// 3.0), so R's reach law refuses the hop and the route walks the last cell
		// instead. The (2,1) corner-cut onto 149 is refused by the search too since
		// C2c, a capped diagonal judged at the landing's lip, so this pins only the
		// refusal and the walked edge.
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			var finder = finder();
			var held = PaperServer.onMain(() -> hold(SECRET_REGION.from().feet(game().getWorld()),
					SECRET_REGION.to().feet(game().getWorld()), MARGIN));
			try {
				var from = PaperServer.onMain(() -> LADDER_FOOT.feet(game().getWorld()));
				var goal = PaperServer.onMain(() -> WINDOW_B.feet(game().getWorld()));
				var path = search(finder, round.guard(), from, goal, Pace.FASTEST);
				var points = withMoves(path);
				logger.info("parkour the window's two-by diagonal at FASTEST: reached " + path.canReachFinalPoint()
						+ ", points " + points);
				assertTrue(path.canReachFinalPoint(),
						"the search cannot reach the window's edge B " + WINDOW_B + " at FASTEST: points " + points);
				assertFalse(points.contains(WINDOW_B + " PARKOUR"), "the search hopped the (2,2) diagonal onto the"
						+ " window's edge B under its 2.5 ceiling, which the body drops short of: points " + points);
				assertTrue(points.contains(WINDOW_B + " WALK"),
						"the search did not walk the last cell onto the" + " window's edge B: points " + points);
				assertTrue(round != null);
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	@Test
	void theSearchFindsNoWindowJumpAtWalkPace() throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			var finder = finder();
			var held = PaperServer.onMain(() -> hold(SECRET_REGION.from().feet(game().getWorld()),
					SECRET_REGION.to().feet(game().getWorld()), MARGIN));
			try {
				var from = PaperServer.onMain(() -> LADDER_FOOT.feet(game().getWorld()));
				var goal = PaperServer.onMain(() -> SECRET_SPOT.feet(game().getWorld()));
				var path = search(finder, round.guard(), from, goal, Pace.WALK);
				var points = withMoves(path);
				logger.info("parkour walk-pace search to the Secretariat spot: reached " + path.canReachFinalPoint()
						+ ", points " + points);
				var parkour = points.stream().filter(p -> p.endsWith(" PARKOUR")).toList();
				assertEquals(List.of(), parkour, "the walking search jumped the Secretariat window: points " + points);
				assertTrue(round != null);
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	private static Route jardin(Pace pace) {
		return new Route("the Jardin from the bank at " + JARDIN_BANK + " at " + pace, JARDIN_BANK,
				List.of(JARDIN_SPOT), pace,
				List.of(new Check(JARDIN_BANK, "the bank, grass under it", Vi6ParkourIT::standable),
						new Check(new Cell(190, 9, 102), "the pond gap, air over the water",
								block -> passable(block)
										&& block.getRelative(BlockFace.DOWN).getType() == Material.WATER),
						new Check(JARDIN_LEAF, "the open leaf the landing stands over",
								block -> block.getBlockData() instanceof TrapDoor leaf && leaf.isOpen()),
						new Check(new Cell(189, 9, 101), "the ledge's open leaf",
								block -> block.getBlockData() instanceof TrapDoor leaf && leaf.isOpen()),
						new Check(new Cell(189, 9, 100), "the mycelium under the hole",
								block -> block.getType() == Material.MYCELIUM),
						new Check(JARDIN_HOLE, "the hole", Vi6ParkourIT::standable),
						new Check(JARDIN_SPOT, "the exit spot", Vi6ParkourIT::standable)),
				List.of(new Cell(190, 10, 101).toString()), List.of(), List.of(), JARDIN, JARDIN_REGION);
	}

	private static Route secretariat(Pace pace, List<Cell> legs, List<Cell> hops, List<Cell> noHops,
			List<Cell> through) {
		var checks = List.of(
				new Check(LADDER_FOOT, "the ladder's foot, solid under it",
						block -> Tag.CLIMBABLE.isTagged(block.getType()) && solid(block.getRelative(BlockFace.DOWN))),
				new Check(new Cell(197, 11, 151), "the ladder's top rung",
						block -> Tag.CLIMBABLE.isTagged(block.getType())),
				new Check(SLAB, "the bottom slab the ladder leaves onto",
						block -> block.getBlockData() instanceof Slab slab && slab.getType() == Slab.Type.BOTTOM),
				new Check(new Cell(198, 15, 150), "the ceiling over the jump", block -> solid(block)),
				new Check(new Cell(199, 12, 150), "the window's terracotta edge", block -> solid(block)),
				new Check(WINDOW_A, "the pane strip", block -> block.getType().name().endsWith("GLASS_PANE")),
				new Check(new Cell(198, 12, 147), "the open leaf under the hall's landing",
						block -> block.getBlockData() instanceof TrapDoor leaf && leaf.isOpen()),
				new Check(SECRET_HOLE, "the hole in the wall",
						block -> passable(block) && passable(block.getRelative(BlockFace.UP))),
				new Check(new Cell(199, 12, 146), "the mycelium under the hole",
						block -> block.getType() == Material.MYCELIUM),
				new Check(SECRET_SPOT, "the exit spot", Vi6ParkourIT::standable));
		return new Route("the Secretariat from the ladder's foot at " + pace, LADDER_FOOT, legs, pace, checks,
				hops.stream().map(Cell::toString).toList(), noHops.stream().map(Cell::toString).toList(),
				through.stream().map(Cell::toString).toList(), SECRETARIAT, SECRET_REGION);
	}

	/**
	 * Probes the route's cells, then walks each leg with the bot of a fresh round
	 * at the route's pace, and asserts the arrival, the clean run, the hops, the
	 * cells that stayed unhopped and the cells every path passes.
	 */
	private void walksTo(Route route) throws Exception {
		walksTo(route, false, false);
	}

	/**
	 * @param coasts
	 *            whether the body may rest with its centre past the edge of the
	 *            block it arrived on, its box still standing on it
	 * @param fallDamage
	 *            whether fall damage is on, so that no drop is deeper than 3 blocks
	 */
	private void walksTo(Route route, boolean coasts, boolean fallDamage) throws Exception {
		try (var capture = new LogCapture()) {
			var round = Vi6Fights.round(1);
			if (fallDamage) {
				Vi6TestHooks.fallDamage();
			}
			var bot = round.guard();
			var logger = JavaPlugin.getPlugin(Vi6Main.class).getLogger();
			var finder = finder();
			// The route's cells, the legs and the exit box checked on the main thread,
			// where the live world is read and its chunks loaded.
			var legGoals = new ArrayList<Location>();
			var startAt = PaperServer.onMain(() -> route.start().feet(game().getWorld()));
			PaperServer.onMain(() -> {
				checkRoute(route);
				for (var leg : route.legs()) {
					legGoals.add(leg.feet(game().getWorld()));
				}
				return null;
			});
			region = PaperServer.onMain(() -> route.region().describe(game().getWorld()));
			var regionFrom = route.region().from().feet(game().getWorld());
			var regionTo = route.region().to().feet(game().getWorld());
			var held = PaperServer.onMain(() -> hold(regionFrom, regionTo, MARGIN));
			try {
				Vi6TestHooks.place(bot.player(), startAt);
				PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
				var health = PaperServer.onMain(() -> bot.player().getHealth());
				var followed = new ArrayList<String>();
				var parkour = new ArrayList<String>();
				for (int i = 0; i < legGoals.size(); i++) {
					var goal = legGoals.get(i);
					var from = PaperServer.onMain(() -> bot.player().getLocation());
					var search = search(finder, bot, from, goal, route.pace());
					assertTrue(search.canReachFinalPoint(),
							"the search cannot reach " + route.legs().get(i) + " at " + route.pace() + " from "
									+ from.toVector() + " in " + route.label() + ": points " + withMoves(search)
									+ ", region " + region);
					logger.info("parkour " + route.label() + " leg " + i + " search: " + withMoves(search));
					var walk = PaperServer.onMain(() -> {
						var player = bot.player();
						// The route may end inside an exit box, and the map phase polices those
						// boxes: the bot is taken out of the phase's in-map state, as Vi6ClimbIT
						// does, so what the walker can do over the blocks is what is under test.
						Ioc.resolve(WrappingModule.class).getWrapper(player, InMapPhasePlayerWrapper.class)
								.setState(InMapState.LEFT);
						var w = new Walk(bot);
						w.walker.setPace(route.pace());
						w.walker.walkTo(goal, finder, leaving());
						w.status = WalkStatus.WALKING;
						Bukkit.getPluginManager().registerEvents(w, JavaPlugin.getPlugin(Vi6Main.class));
						return w;
					});
					try {
						PaperServer.awaitUntil(() -> walk.status != WalkStatus.WALKING, WALK_TICKS);
					} catch (AssertionError e) {
						var at = PaperServer.onMain(() -> bot.player().getLocation());
						throw new AssertionError("the bot never finished leg " + i + " " + route.legs().get(i) + " of "
								+ route.label() + ": at " + at.toVector() + ", last ticks " + walk.tail(5) + ", region "
								+ region, e);
					} finally {
						PaperServer.onMain(() -> {
							HandlerList.unregisterAll(walk);
							walk.walker.stop();
							return null;
						});
					}
					var at = PaperServer.onMain(() -> bot.player().getLocation());
					var path = walk.path == null ? List.<String>of() : withMoves(walk.path);
					logger.info("parkour " + route.label() + " leg " + i + ": " + walk.status + " at " + at.toVector()
							+ " after " + walk.samples.size() + " ticks, statuses " + walk.statuses + ", path " + path);

					assertNotNull(walk.path, "the walker never had a path on leg " + i + " of " + route.label());
					assertEquals(WalkStatus.ARRIVED, walk.status,
							"leg " + i + " " + route.legs().get(i) + " of " + route.label() + " ended " + walk.statuses
									+ " at " + at.toVector() + ", path " + path + ", last ticks " + walk.tail(5)
									+ ", region " + region);
					assertFalse(walk.statuses.stream().anyMatch(s -> s.endsWith(":STUCK")),
							"leg " + i + " of " + route.label() + " reported STUCK: " + walk.statuses);
					assertEquals(List.of(), List.copyOf(walk.fails),
							"PlayerFailMoveEvent fired for the bot on leg " + i);
					assertTrue(walk.samples.stream().noneMatch(Sample::liquid),
							"the bot stood in water on leg " + i + " of " + route.label() + ": "
									+ walk.samples.stream().filter(Sample::liquid).limit(5).toList());
					if (coasts) {
						PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
						var rest = PaperServer.onMain(() -> bot.player().getLocation());
						// Half a block under the cell on a bottom slab.
						assertTrue(goal.getY() - rest.getY() <= 0.5 + 1e-3,
								"the bot slid off leg " + i + "'s block: " + rest.toVector());
						assertTrue(
								Math.abs(rest.getX() - goal.getX()) < 0.8 && Math.abs(rest.getZ() - goal.getZ()) < 0.8,
								"the bot does not stand on leg " + i + "'s block: " + rest.toVector());
					} else {
						assertTrue(
								Math.hypot(at.getX() - goal.getX(),
										at.getZ() - goal.getZ()) <= PathWalker.ARRIVAL_RADIUS + 0.1,
								"the bot did not reach " + route.legs().get(i) + " of " + route.label() + ": "
										+ at.toVector());
						assertEquals(goal.getBlockX(), at.getBlockX(),
								"the bot did not stand in leg " + i + "'s column: " + at);
						assertEquals(goal.getBlockZ(), at.getBlockZ(),
								"the bot did not stand in leg " + i + "'s column: " + at);
					}
					followed.addAll(walk.followed);
					parkour.addAll(walk.parkour);
				}
				var missingHops = route.hops().stream().filter(cell -> !parkour.contains(cell)).toList();
				assertEquals(List.of(), missingHops, "the walk of " + route.label() + " never leapt (PARKOUR) at "
						+ missingHops + ": PARKOUR points " + parkour);
				var refusedHops = route.noHops().stream().filter(parkour::contains).toList();
				assertEquals(List.of(), refusedHops, "the walk of " + route.label() + " leapt (PARKOUR) onto "
						+ refusedHops + ": PARKOUR points " + parkour);
				var missingThrough = route.through().stream().filter(cell -> !followed.contains(cell)).toList();
				assertEquals(List.of(), missingThrough,
						"the walk of " + route.label() + " never passed " + missingThrough + ": points " + followed);
				if (route.box() != null) {
					var box = PaperServer.onMain(() -> map().getExits().get(route.box()));
					assertNotNull(box, "the map has no " + route.box() + " exit");
					var end = PaperServer.onMain(() -> bot.player().getLocation());
					assertTrue(box.contains(end.toVector()),
							"the bot did not end inside the " + route.box() + " box " + box + ": " + end.toVector());
				}
				var endHealth = PaperServer.onMain(() -> bot.player().getHealth());
				assertEquals(health, endHealth, 1e-3, "the bot's health changed walking " + route.label());
			} finally {
				PaperServer.onMain(() -> {
					release(held);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}

	/** Holds the route's cells and legs' goals; main thread only. */
	private static void checkRoute(Route route) {
		var world = game().getWorld();
		for (var check : route.checks()) {
			var block = check.cell().block(world);
			assertTrue(check.holds().test(block),
					"the map moved: " + check.what() + " at " + check.cell() + " is " + block.getBlockData() + " of "
							+ block.getType() + ", route " + route.label() + ", region "
							+ route.region().describe(world));
		}
	}

	private static PathRule leaving() {
		return Vi6PathRules.thiefInside(map(), true);
	}

	private static PathFinder finder() throws Exception {
		return PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class), MARGIN,
				AStarPathFinder.DEFAULT_NODE_BUDGET));
	}

	/**
	 * One search at {@code pace} and {@code bot}'s step height under the thieves'
	 * exit rule, its chunks held.
	 */
	private static PathResult search(PathFinder finder, Bot bot, Location from, Location to, Pace pace)
			throws Exception {
		var held = PaperServer.onMain(() -> hold(from, to, MARGIN));
		try {
			return PaperServer.onMain(() -> finder.find(from, to, leaving(), pace, bot.body().getStepHeight())).get(20,
					TimeUnit.SECONDS);
		} finally {
			PaperServer.onMain(() -> {
				release(held);
				return null;
			});
		}
	}

	/** @return {@code path}'s points as "x y z MOVE", in order */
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
	 * @return whether a body stands at {@code feet}: solid below, room for feet and
	 *         head
	 */
	private static boolean standable(Block feet) {
		return solid(feet.getRelative(BlockFace.DOWN)) && passable(feet) && passable(feet.getRelative(BlockFace.UP));
	}

	private static boolean solid(Block block) {
		return block.getType().isSolid();
	}
}
