package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.astar.BlockModel;
import fr.nekotine.core.navigation.astar.BlockModel.Kind;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Walk;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 7.22: a thief gets into the map from every thief spawn of the loaded
 * map, by the entrance of its spawn's name. For each spawn, a search from it
 * finds a way through that entrance's trigger box, and a thief with the real
 * brain, walker and finder, left on its spawn, walks through the box and is
 * inside.
 *
 * <p>
 * The game lets an entering thief in through any entrance: a thief, or a path,
 * that goes through another one first fails here, and the message names it.
 */
class Vi6SpawnEntranceIT {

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

		/** Whether a thief that walks it gets in by {@code entrance}. */
		boolean entersBy(String entrance) {
			return reaches && !crossed.isEmpty() && crossed.iterator().next().equals(entrance);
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
				assertTrue(searches.getLast().entersBy(spawn), () -> "no path from the thief spawn " + spawn + ", "
						+ from.toVector() + ", gets in by its entrance " + stage.box() + ": " + searches);
				log(spawn + " search from " + from.toVector() + " gets in at " + searches.getLast());
			});
			assertCleanLog(capture);
		}
	}

	/** @return the two areas nearest {@code from}, nearest first */
	private static List<Cell> nearestAreas(List<Cell> areas, Vector from) {
		return areas.stream()
				.sorted(Comparator
						.comparingDouble((Cell c) -> new Vector(c.x() + 0.5, c.y(), c.z() + 0.5).distanceSquared(from))
						.thenComparing(Cell::toString))
				.limit(2).toList();
	}

	/**
	 * Watches a thief get in. The game lets it in on a move, by the entrance its
	 * destination is in: heard after the game, the first move that leaves the thief
	 * inside is that one, whatever the ticks a sample would miss. Main thread only.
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

		private boolean gone;

		/** The damage the thief took before it was inside. */
		private final List<String> damage = new ArrayList<>();

		/** The teleports of the thief before it was inside. */
		private final List<String> teleports = new ArrayList<>();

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
		}

		/** Whether there is nothing left to wait for. */
		boolean over() {
			return move != null || gone;
		}

		@EventHandler(priority = EventPriority.MONITOR)
		public void onMove(PlayerMoveEvent event) {
			if (!event.getPlayer().equals(player) || move != null) {
				return;
			}
			var to = event.getTo().toVector();
			if (trail.isEmpty() || !trail.getLast().equals(cell(event.getTo()))) {
				trail.add(cell(event.getTo()));
				if (trail.size() > SHOWN) {
					trail.removeFirst();
				}
			}
			if (state() != InMapState.INSIDE) {
				return;
			}
			by = entranceAt(boxes, to);
			var walker = walk == null ? null : walk.brain.walker(walk.bot);
			move = "from " + event.getFrom().toVector() + " to " + to + ", " + (Bukkit.getCurrentTick() - from)
					+ " ticks after it set off" + (walker == null ? "" : ", at " + walker.getPace());
		}

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onDamage(EntityDamageEvent event) {
			if (event.getEntity().equals(player) && move == null) {
				damage.add(event.getCause() + " " + event.getFinalDamage() + " at " + player.getLocation().toVector());
			}
		}

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onTeleport(PlayerTeleportEvent event) {
			if (event.getPlayer().equals(player) && move == null) {
				teleports.add(event.getCause() + " to " + event.getTo().toVector());
			}
		}
	}

	/** What an {@link Entering} saw, copied for the test thread. */
	private record Entry(@Nullable String move, @Nullable String by, List<String> damage, List<String> teleports,
			List<Cell> trail) {
	}

	@ParameterizedTest
	@MethodSource("spawns")
	void aThiefWalksInFromItsSpawnByItsEntrance(String spawn) throws Exception {
		try (var capture = new LogCapture()) {
			var stage = stage(spawn);
			var thief = stage.thief();
			var from = PaperServer.onMain(() -> thief.player().getLocation());
			var areas = PaperServer.onMain(Vi6PaceUpIT::areas);
			var held = new ArrayList<>(areas);
			held.add(cell(from));
			var entering = new Entering(thief.player(), stage.boxes());
			holding(held, () -> {
				// Production draws any area. Both the thief may be sent to are ones the
				// brain's own search gets to by this entrance
				var goals = nearestAreas(areas, from.toVector());
				var searches = new ArrayList<Found>();
				boolean reached = true;
				for (var goal : goals) {
					var made = searches(stage, from, goal);
					searches.addAll(made);
					reached &= made.getLast().entersBy(spawn);
				}
				assertTrue(reached, () -> "the areas nearest the thief spawn " + spawn + ", " + goals
						+ ", are not both reached by its entrance " + stage.box() + ": " + searches);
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
						var seen = walk.await(_ -> entering.over(), Vi6PaceUpIT.WALK_TIMEOUT_TICKS);
						var entry = PaperServer
								.onMain(() -> new Entry(entering.move, entering.by, List.copyOf(entering.damage),
										List.copyOf(entering.teleports), List.copyOf(entering.trail)));
						var legs = seen.legs();
						long tries = legs.stream().filter(l -> l.reaching || l.partialEnd != null).count();
						var story = "last blocks " + entry.trail() + ", damage " + entry.damage() + ", " + legs.size()
								+ " legs, " + tries + " with a path, last " + (legs.isEmpty() ? null : legs.getLast())
								+ "; searches from " + from.toVector() + ": " + searches;
						assertNotNull(entry.move(), () -> "the thief from " + spawn + " never got inside, its entrance "
								+ stage.box() + ": " + story);
						log(spawn + " thief inside by " + entry.by() + " on the move " + entry.move() + ", " + tries
								+ " tries, damage " + entry.damage());
						assertEquals(spawn, entry.by(),
								() -> "the thief from " + spawn
										+ " got inside, but not by its own entrance, on the move " + entry.move() + ": "
										+ story);
						assertEquals(List.of(), entry.teleports(),
								() -> "the thief from " + spawn + " did not just walk in: " + story);
						assertTrue(tries <= MAX_TRIES,
								() -> "the thief from " + spawn + " took " + tries + " tries to get in: " + story);
					});
				} finally {
					PaperServer.onMain(() -> {
						HandlerList.unregisterAll(entering);
						return null;
					});
				}
			});
			assertCleanLog(capture);
		}
	}
}
