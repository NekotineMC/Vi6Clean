package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.areas;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.cell;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.holding;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.roam;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.search;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.HintedPathResult;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathMove;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.physics.BlockModel;
import fr.nekotine.core.navigation.physics.BlockModel.Kind;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Leg;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Seen;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Walk;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;

/**
 * Story 7.22: a thief gets into the map from every thief spawn of the loaded
 * map, by the entrance of its spawn's name. For each spawn, a search from it
 * finds a way through that entrance's trigger box, and a thief with the real
 * brain, walker and finder, left on its spawn, walks through the box, is inside
 * and goes on to its goal.
 *
 * <p>
 * The game lets an entering thief in through any entrance: a thief, or a path,
 * that goes through another one first fails here, and the message names it.
 * Only {@link #ALSO_IN_BY} makes an exception.
 */
class Vi6SpawnEntranceIT {

	/**
	 * By spawn, the entrances that count as well as the one of its name. The
	 * Prototype spawn is on a roof whose only ways down are hatches: getting in by
	 * the FabLab one, nearer to most goals, is as good (human decision).
	 */
	private static final Map<String, Set<String>> ALSO_IN_BY = Map.of("Prototype", Set.of("FabLab"));

	/** Between two samples of a path, in blocks: every box is a block or more. */
	private static final double SAMPLE = 1 / 16.0;

	/** Points of a path, or blocks of a trail, in a message. */
	private static final int SHOWN = 12;

	/** How far from its spawn point a thief may stand, in blocks. */
	private static final double ON_SPAWN = 0.5;

	/**
	 * The legs with a path a thief may take to get in: more means its way in does
	 * not work reliably. A leg with no path does not count: the walker gives up
	 * after 40 ticks with no answer, which at 1000 TPS only measures search time.
	 */
	private static final int MAX_TRIES = 2;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** Whether a thief from {@code spawn} may get in by {@code entrance}. */
	private static boolean counts(String spawn, @Nullable String entrance) {
		return entrance != null
				&& (entrance.equals(spawn) || ALSO_IN_BY.getOrDefault(spawn, Set.of()).contains(entrance));
	}

	/** @return every thief spawn of the map the next round loads, by name */
	static Stream<String> spawns() throws Exception {
		return PaperServer.onMain(() -> {
			assertEquals("SolarIndustries", game().getMapName(), "not on the default map");
			var spawns = Vi6TestHooks.currentMap().getThiefSpawns().keySet().stream().sorted().toList();
			assertFalse(spawns.isEmpty(), "the map has no thief spawn");
			return spawns;
		}).stream();
	}

	/** A thief on its spawn, the round begun, and the map's trigger boxes. */
	private record Stage(Bot thief, String spawn, Map<String, BoundingBox> boxes) {

		BoundingBox box() {
			return boxes.get(spawn);
		}
	}

	private static Stage stage(String spawn) throws Exception {
		var thief = Vi6Fights.round(1, spawn, Vi6PaceUpIT::roamOnly).thieves().getFirst();
		// In the map's order, the one the game looks for an entrance in
		var boxes = PaperServer.onMain(() -> {
			var all = new LinkedHashMap<String, BoundingBox>();
			map().getEntrances().forEach((name, entrance) -> all.put(name, entrance.getEntranceTriggerBox().clone()));
			return all;
		});
		assertNotNull(boxes.get(spawn), () -> "no entrance named after the thief spawn " + spawn + ": " + boxes);
		return new Stage(thief, spawn, boxes);
	}

	/**
	 * @return the entrance the game lets a thief in by when it moves to {@code at}
	 */
	private static @Nullable String entranceAt(Map<String, BoundingBox> boxes, Vector at) {
		return boxes.entrySet().stream().filter(e -> e.getValue().contains(at)).map(Map.Entry::getKey).findFirst()
				.orElse(null);
	}

	/**
	 * @return the entrances {@code path} goes through, in order: a body follows it
	 *         at the height of the higher of two points, straight up over the first
	 *         or straight down over the second, so a fall counts. Points are block
	 *         heights: over a slab the body is lower, and a jump's arc is not
	 *         modelled; the walk test covers it
	 */
	private static Set<String> crossed(PathResult path, Map<String, BoundingBox> boxes) {
		var crossed = new LinkedHashSet<String>();
		Vector last = null;
		for (var point : path.getPoints()) {
			var next = new Vector(point.getBlockX() + 0.5, point.getBlockY(), point.getBlockZ() + 0.5);
			var from = last == null ? next : last;
			double top = Math.max(from.getY(), next.getY());
			var over = from.clone().setY(top);
			var above = next.clone().setY(top);
			sample(from, over, boxes, crossed);
			sample(over, above, boxes, crossed);
			sample(above, next, boxes, crossed);
			last = next;
		}
		return crossed;
	}

	private static void sample(Vector from, Vector to, Map<String, BoundingBox> boxes, Set<String> crossed) {
		int steps = (int) Math.ceil(from.distance(to) / SAMPLE);
		for (int i = 0; i <= steps; i++) {
			double part = steps == 0 ? 0 : (double) i / steps;
			var name = entranceAt(boxes, from.clone().add(to.clone().subtract(from).multiply(part)));
			if (name != null) {
				crossed.add(name);
			}
		}
	}

	/** What a search from the spawn found. */
	private record Found(Cell to, Pace pace, boolean reaches, List<Cell> points, Set<String> crossed) {

		Cell end() {
			return points.getLast();
		}

		/** The entrance a thief that walks it gets in by, or {@code null}. */
		@Nullable String entersBy() {
			return !reaches || crossed.isEmpty() ? null : crossed.iterator().next();
		}

		@Override
		public String toString() {
			return pace + " to " + to + (reaches ? ": reached" : ": stops at " + end()) + ", through entrances "
					+ crossed + ", last points " + points.subList(Math.max(0, points.size() - SHOWN), points.size());
		}
	}

	/**
	 * Searches as the brain does, at a walk, then paced up if walking finds no way.
	 *
	 * @return the searches made: the last one is the way the brain takes
	 */
	private static List<Found> searches(Stage stage, Location from, Cell to) throws Exception {
		var world = PaperServer.onMain(() -> game().getWorld());
		var made = new ArrayList<Found>();
		for (var pace : List.of(Pace.WALK, Pace.FASTEST)) {
			var path = search(stage.thief(), from, to.feet(world), () -> Vi6PathRules.thiefOutside(map()), pace);
			var found = new Found(to, pace, path.canReachFinalPoint(),
					path.getPoints().stream().map(Vi6PaceUpIT::cell).toList(), crossed(path, stage.boxes()));
			made.add(found);
			if (found.reaches()) {
				break;
			}
		}
		return made;
	}

	/**
	 * @return where a search through {@code box} goes: a cell in it the finder
	 *         stands a body in, the top edge of an open trapdoor included, else (a
	 *         hatch, or a drop) the first one below it, nearest its centre; main
	 *         thread only
	 */
	private static Cell target(BoundingBox box) {
		var world = game().getWorld();
		int bottom = (int) Math.ceil(box.getMinY());
		var columns = new ArrayList<Vector>();
		for (double x = box.getMinX() + 0.5; x < box.getMaxX(); x++) {
			for (double z = box.getMinZ() + 0.5; z < box.getMaxZ(); z++) {
				columns.add(new Vector(x, bottom, z));
			}
		}
		var centre = box.getCenter().setY(bottom);
		columns.sort(Comparator.comparingDouble((Vector c) -> c.distanceSquared(centre))
				.thenComparingDouble(Vector::getX).thenComparingDouble(Vector::getZ));
		for (var column : columns) {
			for (int y = bottom; y < box.getMaxY(); y++) {
				var feet = world.getBlockAt(column.getBlockX(), y, column.getBlockZ());
				if (standable(feet)) {
					return cell(feet.getLocation());
				}
			}
		}
		for (var column : columns) {
			var feet = world.getBlockAt(column.getBlockX(), bottom - 1, column.getBlockZ());
			while (feet.getY() > world.getMinHeight() && passable(feet)) {
				if (standable(feet)) {
					return cell(feet.getLocation());
				}
				feet = feet.getRelative(BlockFace.DOWN);
			}
		}
		throw new IllegalStateException("no floor in or below " + box);
	}

	/** Whether the finder stands a body with its feet in {@code feet}. */
	private static boolean standable(Block feet) {
		return holds(feet.getRelative(BlockFace.DOWN)) && passable(feet) && passable(feet.getRelative(BlockFace.UP));
	}

	/** The finder's floor rule, as {@code RoamAreas.holds} reads it. */
	private static boolean holds(Block floor) {
		var kind = kind(floor);
		return kind == Kind.FLOOR || kind == Kind.SCAFFOLD
				|| kind == Kind.EDGE && BlockModel.climbFaces(floor.getBlockData(), floor.getWorld()) == 0;
	}

	/** Whether the finder lets a body's feet or head in: a carpet does. */
	private static boolean passable(Block block) {
		var kind = kind(block);
		return kind == Kind.OPEN || kind == Kind.DOOR || kind == Kind.EDGE || kind == Kind.SCAFFOLD;
	}

	private static Kind kind(Block block) {
		return BlockModel.read(block.getBlockData(), block.getWorld()).kind();
	}

	/** @return the thief spawn's point on the map; main thread only */
	private static Location spawnPoint(String spawn) {
		return Vi6TestHooks.thiefSpawn(spawn).getSpawnPoint().clone().toLocation(game().getWorld());
	}

	private static void log(String line) {
		JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("spawn entrance: " + line);
	}

	@ParameterizedTest
	@MethodSource("spawns")
	void aSearchFromTheSpawnGetsInByItsEntrance(String spawn) throws Exception {
		try (var capture = new LogCapture()) {
			var stage = stage(spawn);
			var from = PaperServer.onMain(() -> spawnPoint(spawn));
			var world = from.getWorld();
			var low = cell(stage.box().getMin().toLocation(world));
			var high = cell(stage.box().getMax().toLocation(world));
			holding(List.of(cell(from), low, high), () -> {
				var target = PaperServer.onMain(() -> target(stage.box()));
				var searches = searches(stage, from, target);
				assertTrue(counts(spawn, searches.getLast().entersBy()),
						() -> "no path from the thief spawn " + spawn + ", " + from.toVector()
								+ ", gets in by an entrance of its own " + stage.box() + ": " + searches);
				log(spawn + " search from " + from.toVector() + " gets in at " + searches.getLast());
			});
			assertCleanLog(capture);
		}
	}

	/** @return the areas, nearest {@code from} first */
	private static List<Cell> nearestAreas(List<Cell> areas, Vector from) {
		return areas.stream()
				.sorted(Comparator
						.comparingDouble((Cell c) -> new Vector(c.x() + 0.5, c.y(), c.z() + 0.5).distanceSquared(from))
						.thenComparing(Cell::toString))
				.toList();
	}

	/**
	 * Watches a thief get in, then go on to its goal. The game lets it in on a
	 * move, by the entrance its destination is in: heard after the game, the first
	 * move that leaves the thief inside is that one, whatever the ticks a sample
	 * would miss. Main thread only.
	 */
	private static final class Entering implements Listener {

		private final Player player;

		private final Map<String, BoundingBox> boxes;

		/** The walk watched, once it is. */
		private @Nullable Walk walk;

		private int from;

		/** The move that got the thief inside, or {@code null}. */
		private @Nullable String move;

		/** The entrance that move ends in, or {@code null}. */
		private @Nullable String by;

		/** Where it first stood once inside, or {@code null}. */
		private @Nullable String landing;

		private boolean gone;

		/** The damage the thief took before it was inside, and since. */
		private final List<String> damageOutside = new ArrayList<>();

		private final List<String> damageInside = new ArrayList<>();

		/** The teleports of the thief, and the moves the server refused it. */
		private final List<String> notWalked = new ArrayList<>();

		/** The last blocks its feet were in. */
		private final ArrayDeque<Cell> trail = new ArrayDeque<>();

		Entering(Player player, Map<String, BoundingBox> boxes) {
			this.player = player;
			this.boxes = boxes;
		}

		private @Nullable InMapState state() {
			return Ioc.resolve(WrappingModule.class).getWrapperOptional(player, InMapPhasePlayerWrapper.class)
					.map(InMapPhasePlayerWrapper::getState).orElse(null);
		}

		/** Once per tick. */
		void sample(Walk walk) {
			if (this.walk == null) {
				this.walk = walk;
				from = Bukkit.getCurrentTick();
			}
			var state = state();
			gone |= state != InMapState.ENTERING && state != InMapState.INSIDE;
			if (move != null && landing == null && walk.bot.body().isOnGround()) {
				landing = player.getLocation().toVector() + ", health " + player.getHealth();
			}
		}

		/** Whether there is nothing left to wait for. */
		boolean over(Seen live) {
			var crossing = crossing(live);
			return gone || crossing != null && live.after(crossing) != null;
		}

		@EventHandler(priority = EventPriority.MONITOR)
		public void onMove(PlayerMoveEvent event) {
			if (!event.getPlayer().equals(player)) {
				return;
			}
			var to = event.getTo().toVector();
			if (event.isCancelled()) {
				notWalked.add(at() + " move to " + to + " cancelled");
				return;
			}
			if (trail.isEmpty() || !trail.getLast().equals(cell(event.getTo()))) {
				trail.add(cell(event.getTo()));
				if (trail.size() > SHOWN) {
					trail.removeFirst();
				}
			}
			if (move != null || state() != InMapState.INSIDE) {
				return;
			}
			by = entranceAt(boxes, to);
			var walker = walk == null ? null : walk.brain.walker(walk.bot);
			move = "from " + event.getFrom().toVector() + " to " + to + ", " + (Bukkit.getCurrentTick() - from)
					+ " ticks after it set off" + (walker == null ? "" : ", at " + walker.getPace());
		}

		private String at() {
			return (move == null ? "outside" : "inside") + ", tick " + (Bukkit.getCurrentTick() - from) + ", "
					+ player.getLocation().toVector() + ":";
		}

		@EventHandler(priority = EventPriority.MONITOR)
		public void onFailMove(PlayerFailMoveEvent event) {
			if (event.getPlayer().equals(player)) {
				notWalked.add(at() + " " + event.getFailReason() + " to " + event.getTo().toVector());
			}
		}

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onDamage(EntityDamageEvent event) {
			if (event.getEntity().equals(player)) {
				(move == null ? damageOutside : damageInside)
						.add(at() + " " + event.getCause() + " " + event.getFinalDamage());
			}
		}

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onTeleport(PlayerTeleportEvent event) {
			if (event.getPlayer().equals(player)) {
				notWalked.add(at() + " teleport " + event.getCause() + " to " + event.getTo().toVector());
			}
		}
	}

	/** @return the leg the thief got inside on, or {@code null} */
	private static @Nullable Leg crossing(Seen seen) {
		return seen.legs().stream().filter(l -> l.crossedAt != null).findFirst().orElse(null);
	}

	/** What an {@link Entering} saw, copied for the test thread. */
	private record Entry(int from, @Nullable String move, @Nullable String by, @Nullable String landing,
			List<String> damageOutside, List<String> damageInside, List<String> notWalked, List<Cell> trail) {

		static Entry of(Entering seen) {
			return new Entry(seen.from, seen.move, seen.by, seen.landing, List.copyOf(seen.damageOutside),
					List.copyOf(seen.damageInside), List.copyOf(seen.notWalked), List.copyOf(seen.trail));
		}
	}

	@ParameterizedTest
	@MethodSource("spawns")
	void aThiefWalksInFromItsSpawnThenToItsGoal(String spawn) throws Exception {
		walksIn(spawn, Vi6SpawnEntranceIT::nearestGoals, by -> counts(spawn, by));
	}

	/**
	 * @return the two areas nearest the spawn. Production draws any area: both are
	 *         ones the brain's own search gets to by an entrance that counts
	 */
	private static List<Cell> nearestGoals(Stage stage, Location from, List<Cell> areas, List<Found> searches)
			throws Exception {
		var goals = nearestAreas(areas, from.toVector()).subList(0, 2);
		searches.addAll(goalsReached(stage, from, goals));
		return goals;
	}

	/**
	 * @return the brain's searches to {@code goals}, each checked to get there by
	 *         an entrance that counts
	 */
	private static List<Found> goalsReached(Stage stage, Location from, List<Cell> goals) throws Exception {
		var searches = new ArrayList<Found>();
		for (var goal : goals) {
			var made = searches(stage, from, goal);
			searches.addAll(made);
			assertTrue(counts(stage.spawn(), made.getLast().entersBy()),
					() -> "the area " + goal + " from the thief spawn " + stage.spawn()
							+ " is not reached by its entrance " + stage.box() + ": " + made);
		}
		return searches;
	}

	/**
	 * The areas nearest the Prototype spawn are reached by the FabLab hatch: here
	 * the thief is sent to the two nearest its own hatch that are reached by it.
	 */
	@Test
	void aThiefFromPrototypeDropsInByItsOwnHatchToo() throws Exception {
		var spawn = "Prototype";
		walksIn(spawn, (stage, from, areas, searches) -> {
			var goals = new ArrayList<Cell>();
			for (var goal : nearestAreas(areas, stage.box().getCenter())) {
				var made = searches(stage, from, goal);
				if (spawn.equals(made.getLast().entersBy())) {
					searches.addAll(made);
					goals.add(goal);
					if (goals.size() == 2) {
						return goals;
					}
				}
			}
			throw new AssertionError("no two areas are reached from " + from.toVector() + " by its own hatch "
					+ stage.box() + ": " + goals);
		}, spawn::equals);
	}

	/** Picks where a thief goes: its goal, then the one it may try next. */
	private interface Goals {
		List<Cell> pick(Stage stage, Location from, List<Cell> areas, List<Found> searches) throws Exception;
	}

	/**
	 * Leaves a thief on its spawn, with a real brain, and checks that it walks in
	 * by an entrance {@code mayEnterBy} takes, then to the goal it set off for, on
	 * the same leg, unhurt.
	 */
	private static void walksIn(String spawn, Goals pick, Predicate<String> mayEnterBy) throws Exception {
		try (var capture = new LogCapture()) {
			var stage = stage(spawn);
			var thief = stage.thief();
			var from = PaperServer.onMain(() -> thief.player().getLocation());
			var areas = PaperServer.onMain(Vi6PaceUpIT::areas);
			var held = new ArrayList<>(areas);
			held.add(cell(from));
			var entering = new Entering(thief.player(), stage.boxes());
			holding(held, () -> {
				var searches = new ArrayList<Found>();
				var goals = pick.pick(stage, from, areas, searches);
				PaperServer.onMain(() -> {
					var at = thief.player().getLocation();
					var point = spawnPoint(spawn);
					assertEquals(InMapState.ENTERING, entering.state(), "the state of the thief before it sets off");
					assertTrue(Math.hypot(at.getX() - point.getX(), at.getZ() - point.getZ()) <= ON_SPAWN,
							() -> "the thief stands at " + at.toVector() + ", not on its spawn " + point.toVector());
					Bukkit.getPluginManager().registerEvents(entering, JavaPlugin.getPlugin(Vi6Main.class));
					return null;
				});
				try {
					roam(thief, goals.get(0), goals.get(1), entering::sample, walk -> {
						// It logs every leg: the messages only give the last one
						var seen = walk.await(entering::over, Vi6PaceUpIT.WALK_TIMEOUT_TICKS);
						assertWalkedIn(stage, seen, PaperServer.onMain(() -> Entry.of(entering)), mayEnterBy,
								"searches from " + from.toVector() + ": " + searches);
					});
				} finally {
					unregister(entering);
				}
			});
			assertCleanLog(capture);
		}
	}

	private static void assertWalkedIn(Stage stage, Seen seen, Entry entry, Predicate<String> mayEnterBy,
			String searches) {
		var thief = "the thief from " + stage.spawn();
		var legs = seen.legs();
		var crossing = crossing(seen);
		var story = entry + ", " + legs.size() + " legs, crossing on " + crossing + ", last "
				+ (legs.isEmpty() ? null : legs.getLast()) + "; " + searches;
		assertNotNull(entry.move(),
				() -> thief + " never got inside, its entrance " + stage.box() + " in " + stage.boxes() + ": " + story);
		assertTrue(mayEnterBy.test(entry.by()),
				() -> thief + " got inside, but by " + entry.by() + ", on the move " + entry.move() + ": " + story);
		assertNotNull(crossing, () -> thief + " changed goal as it got inside: " + story);
		long tries = legs.stream().filter(l -> l.from <= crossing.from && (l.reaching || l.partialEnd != null)).count();
		log(stage.spawn() + " thief to " + crossing.goal + ": inside by " + entry.by() + " on the move " + entry.move()
				+ ", stood at " + entry.landing() + ", " + crossing.status + " "
				+ (crossing.from + crossing.ticks - entry.from()) + " ticks after it set off, " + tries
				+ " tries, health from " + crossing.minHealth + ", damage outside " + entry.damageOutside());
		assertTrue(tries <= MAX_TRIES, () -> thief + " took " + tries + " tries to get in: " + story);
		assertEquals(WalkStatus.ARRIVED, crossing.status,
				() -> thief + " did not go on to the goal it got in for: " + story);
		assertEquals(List.of(), entry.notWalked(), () -> thief + " did not just walk: " + story);
		assertEquals(List.of(), entry.damageOutside(), () -> thief + " was hurt outside: " + story);
		assertEquals(List.of(), entry.damageInside(), () -> thief + " was hurt inside: " + story);
	}

	/** What a thief holds and where it is, once per tick. */
	private record Tick(int tick, Vector at, boolean inside, boolean hasPath, Pace pace, boolean forward,
			boolean sprint, boolean jump, boolean onGround, boolean wet) {

		static Tick of(Walk walk) {
			var bot = walk.bot;
			var at = bot.player().getLocation();
			var walker = walk.brain.walker(bot);
			return new Tick(Bukkit.getCurrentTick(), at.toVector(), inMapWrapper(bot.player()).isInside(),
					walker.getPath() != null, walker.getPace(), bot.isForward(), bot.isSprint(), bot.isJump(),
					bot.body().isOnGround(), at.getBlock().isLiquid());
		}

		@Override
		public String toString() {
			return tick + ": " + at + " " + pace + (inside ? " inside" : "") + (hasPath ? "" : " no path")
					+ (forward ? " forward" : "") + (sprint ? " sprint" : "") + (jump ? " jump" : "")
					+ (onGround ? " ground" : "") + (wet ? " wet" : "");
		}
	}

	/**
	 * Watches a thief get inside with a leap ahead of it, until it has come down
	 * and has its new path. Main thread only.
	 */
	private static final class Crossing {

		/** From the tick before it was inside. */
		private final List<Tick> ticks = new ArrayList<>();

		/** The path it got inside on. */
		private @Nullable PathResult path;

		/** Where the leap ahead of it on that path takes off and lands. */
		private @Nullable Vector takeOff;

		private @Nullable Vector landing;

		/** The first tick it stood, or swam, nearer the landing. */
		private @Nullable Tick down;

		void sample(Walk walk) {
			if (over()) {
				return;
			}
			var tick = Tick.of(walk);
			if (!tick.inside()) {
				path = walk.brain.walker(walk.bot).getPath();
				ticks.clear();
			} else if (ticks.size() == 1 && path != null) {
				leapAhead(tick.at());
			}
			ticks.add(tick);
			if (down == null && landing != null && (tick.onGround() || tick.wet())
					&& flat(tick.at(), landing) < flat(tick.at(), takeOff)) {
				down = tick;
			}
		}

		boolean over() {
			return down != null && ticks.getLast().hasPath();
		}

		/** Finds the first leap past the point of the path nearest {@code at}. */
		private void leapAhead(Vector at) {
			var points = path.getPoints().stream().map(p -> p.toVector().add(new Vector(0.5, 0, 0.5))).toList();
			int nearest = 0;
			for (int i = 1; i < points.size(); i++) {
				if (points.get(i).distanceSquared(at) < points.get(nearest).distanceSquared(at)) {
					nearest = i;
				}
			}
			for (int i = nearest + 1; i < points.size(); i++) {
				var move = ((HintedPathResult) path).getMove(i);
				if (move == PathMove.GAP_JUMP || move == PathMove.PARKOUR) {
					takeOff = points.get(i - 1);
					landing = points.get(i);
					return;
				}
			}
		}

		private static double flat(Vector a, Vector b) {
			return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
		}

		/**
		 * Whether it left the ground for the last time, before it came down, with a
		 * jump.
		 */
		boolean leapt() {
			boolean jump = false;
			for (var tick : ticks) {
				if (tick == down) {
					return jump;
				}
				jump = tick.jump() || jump && !tick.onGround();
			}
			return false;
		}
	}

	/** What a {@link Crossing} saw, copied for the test thread. */
	private record Crossed(List<Tick> ticks, @Nullable Vector takeOff, @Nullable Vector landing, @Nullable Tick down,
			boolean leapt) {

		/**
		 * The ticks from its new role on, until its new path landed or it came down:
		 * the walker may rightly let go of the keys from there.
		 */
		List<Tick> carried() {
			return ticks.stream().takeWhile(t -> !t.equals(down)).filter(Tick::inside).dropWhile(Tick::hasPath)
					.takeWhile(t -> !t.hasPath()).toList();
		}
	}

	/**
	 * Two spawns whose way in takes a leap at an entrance's box: over the pond,
	 * where the thief gets in on its run-up, and off a ledge, where it gets in as
	 * it leaves the ground.
	 *
	 * <p>
	 * Each by two columns, which the goal chooses. At x 188 the thief leaps off a
	 * trapdoor behind iron bars, from the near edge of the block; at z 146 it comes
	 * to the ledge down half a block, with one tick to leap on at some strides.
	 *
	 * <p>
	 * Camion only with fall damage on: deeper drops give it a way in without the
	 * leap. The thief then loses half a heart on landing. Jardin only with its
	 * walked way in {@link Vi6PaceUpIT#sprintedIn closed}.
	 */
	private enum LeapIn {
		JARDIN("Jardin", false, new Cell(191, 9, 104), new Cell(192, 9, 108), new Cell(192, 9, 112)),
		//
		JARDIN_BY_THE_BARS("Jardin", false, new Cell(188, 9, 104), new Cell(130, 9, 159), new Cell(126, 16, 105)),
		//
		CAMION("Camion", true, new Cell(107, 13, 148), new Cell(105, 9, 158), new Cell(106, 9, 160)),
		//
		CAMION_BY_THE_STEP("Camion", true, new Cell(107, 13, 146), new Cell(106, 9, 112), new Cell(110, 9, 129));

		final String spawn;

		final boolean fallDamage;

		/** Where the leap to either goal lands. */
		final Cell landing;

		final List<Cell> goals;

		LeapIn(String spawn, boolean fallDamage, Cell landing, Cell... goals) {
			this.spawn = spawn;
			this.fallDamage = fallDamage;
			this.landing = landing;
			this.goals = List.of(goals);
		}
	}

	/**
	 * A thief's rule changes as it crosses the box: shortly before a leap, or in
	 * it, it carries on, keys held, until the path it searches from there lands.
	 * The keys are what this guards for {@code JARDIN} and {@code CAMION}: a brain
	 * that let go of them for the time of the search still made those two leaps.
	 */
	@ParameterizedTest
	@EnumSource
	void aThiefThatGetsInAtALeapMakesIt(LeapIn in) throws Exception {
		try (var capture = new LogCapture()) {
			var stage = stage(in.spawn);
			if (in.fallDamage) {
				Vi6TestHooks.fallDamage();
			}
			var from = PaperServer.onMain(() -> stage.thief().player().getLocation());
			var held = new ArrayList<>(in.goals);
			held.add(cell(from));
			holding(held, () -> {
				var searches = goalsReached(stage, from, in.goals);
				var crossing = new Crossing();
				roam(stage.thief(), in.goals.get(0), in.goals.get(1), crossing::sample, walk -> {
					var seen = walk.await(_ -> crossing.over(), Vi6PaceUpIT.WALK_TIMEOUT_TICKS);
					var crossed = PaperServer.onMain(() -> new Crossed(List.copyOf(crossing.ticks), crossing.takeOff,
							crossing.landing, crossing.down, crossing.leapt()));
					log(in + " thief gets in at a leap: " + crossed);
					assertCarriesOn(in, crossed, crossed + ", " + seen + ", " + searches);
				}, Vi6PaceUpIT::sprintedIn);
			});
			assertCleanLog(capture);
		}
	}

	private static void assertCarriesOn(LeapIn in, Crossed crossed, String story) {
		assertNotNull(crossed.landing(), () -> "no leap ahead of the thief as it gets in: " + story);
		assertEquals(new Vector(in.landing.x() + 0.5, in.landing.y(), in.landing.z() + 0.5), crossed.landing(),
				() -> "the leap ahead is not the one tested, the map moved: " + story);
		assertFalse(crossed.carried().isEmpty(), () -> "the thief never waited for a new path: " + story);
		for (var tick : crossed.carried()) {
			assertTrue(tick.forward(), () -> "the thief let go of forward at " + tick + ": " + story);
			assertTrue(tick.sprint() || tick.pace() != Pace.FASTEST,
					() -> "the thief let go of sprint at " + tick + ": " + story);
		}
		var down = crossed.down();
		assertNotNull(down, () -> "the thief never came down past the leap: " + story);
		assertTrue(crossed.leapt(), () -> "the thief did not leap: " + story);
		assertTrue(crossed.ticks().stream().noneMatch(Tick::wet), () -> "the leap fell in the water: " + story);
		assertEquals(crossed.landing().getY(), down.at().getY(), 0.5, () -> "the leap fell short: " + story);
	}

	private static void unregister(Listener listener) throws Exception {
		PaperServer.onMain(() -> {
			HandlerList.unregisterAll(listener);
			return null;
		});
	}
}
