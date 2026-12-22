package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.passable;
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
import org.bukkit.FluidCollisionMode;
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
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Leg;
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

	/** Lines of a trail, or of a list of path ends, in a message. */
	private static final int SHOWN = 12;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** @return every thief spawn of the map the next round loads, by name */
	static Stream<String> spawns() throws Exception {
		return PaperServer.onMain(() -> {
			assertEquals("SolarIndustries", game().getMapName(), "not on the default map");
			var map = Vi6TestHooks.currentMap();
			var spawns = map.getThiefSpawns().keySet().stream().sorted().toList();
			assertFalse(spawns.isEmpty(), "the map has no thief spawn");
			for (var spawn : spawns) {
				assertNotNull(map.getEntrances().get(spawn), "no entrance named after the thief spawn " + spawn);
			}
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
	 *         or straight down over the second, so a fall counts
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

		double endsFrom(BoundingBox box) {
			return new Vector(end().x() + 0.5, end().y(), end().z() + 0.5).distance(box.getCenter());
		}

		@Override
		public String toString() {
			return pace + " to " + to + (reaches ? ": reached" : ": stops at " + end()) + ", through entrances "
					+ crossed + ", last points " + points.subList(Math.max(0, points.size() - SHOWN), points.size());
		}
	}

	private static Found look(Stage stage, Location from, Cell to, Pace pace) throws Exception {
		var world = PaperServer.onMain(() -> game().getWorld());
		var path = search(stage.thief(), from, to.feet(world), () -> Vi6PathRules.thiefOutside(map()), pace);
		return new Found(to, pace, path.canReachFinalPoint(), path.getPoints().stream().map(Vi6PaceUpIT::cell).toList(),
				crossed(path, stage.boxes()));
	}

	/**
	 * @return where a search through {@code box} goes: a cell in it the finder
	 *         stands a body in, the top edge of an open trapdoor included, else (a
	 *         hatch, or a drop) the first floor below it, nearest its centre; main
	 *         thread only
	 */
	private static Cell target(BoundingBox box) {
		var world = game().getWorld();
		var columns = new ArrayList<Vector>();
		for (double x = box.getMinX() + 0.5; x < box.getMaxX(); x++) {
			for (double z = box.getMinZ() + 0.5; z < box.getMaxZ(); z++) {
				columns.add(new Vector(x, box.getMinY(), z));
			}
		}
		var centre = box.getCenter().setY(box.getMinY());
		columns.sort(Comparator.comparingDouble((Vector c) -> c.distanceSquared(centre))
				.thenComparingDouble(Vector::getX).thenComparingDouble(Vector::getZ));
		for (var column : columns) {
			for (int y = (int) Math.ceil(box.getMinY()); y < box.getMaxY(); y++) {
				var feet = world.getBlockAt(column.getBlockX(), y, column.getBlockZ());
				if (holds(feet.getRelative(BlockFace.DOWN)) && passable(feet)
						&& passable(feet.getRelative(BlockFace.UP))) {
					return cell(feet.getLocation());
				}
			}
		}
		for (var column : columns) {
			var hit = world.rayTraceBlocks(column.toLocation(world), new Vector(0, -1, 0),
					box.getMinY() - world.getMinHeight(), FluidCollisionMode.NEVER, true);
			if (hit == null || hit.getHitBlockFace() != BlockFace.UP) {
				continue;
			}
			// A path's point over a slab is the block above it
			var feet = world.getBlockAt(column.getBlockX(), (int) Math.ceil(hit.getHitPosition().getY()),
					column.getBlockZ());
			if (passable(feet) && passable(feet.getRelative(BlockFace.UP))) {
				return cell(feet.getLocation());
			}
		}
		throw new IllegalStateException("no floor in or below " + box);
	}

	/** The finder's floor rule, as {@code RoamAreas.holds} reads it. */
	private static boolean holds(Block floor) {
		var data = floor.getBlockData();
		var kind = BlockModel.read(data, floor.getWorld()).kind();
		return kind == Kind.FLOOR || kind == Kind.SCAFFOLD
				|| kind == Kind.EDGE && BlockModel.climbFaces(data, floor.getWorld()) == 0;
	}

	private static void log(String line) {
		JavaPlugin.getPlugin(Vi6Main.class).getLogger().info("spawn entrance: " + line);
	}

	@ParameterizedTest
	@MethodSource("spawns")
	void aSearchFromTheSpawnGetsInByItsEntrance(String spawn) throws Exception {
		try (var capture = new LogCapture()) {
			var stage = stage(spawn);
			var from = PaperServer
					.onMain(() -> Vi6TestHooks.thiefSpawn(spawn).getSpawnPoint().clone().toLocation(game().getWorld()));
			var centre = stage.box().getCenter();
			holding(List.of(cell(from), new Cell(centre.getBlockX(), centre.getBlockY(), centre.getBlockZ())), () -> {
				var target = PaperServer.onMain(() -> target(stage.box()));
				var tried = new ArrayList<Found>();
				for (var pace : List.of(Pace.WALK, Pace.FASTEST)) {
					var found = look(stage, from, target, pace);
					tried.add(found);
					if (found.entersBy(spawn)) {
						log(spawn + " search from " + from.toVector() + " gets in at " + found);
						return;
					}
				}
				throw new AssertionError("no path from the thief spawn " + spawn + ", " + from.toVector()
						+ ", gets in by its entrance " + stage.box() + ": " + tried);
			});
			assertCleanLog(capture);
		}
	}

	/**
	 * The areas a thief is sent to.
	 *
	 * @param want
	 *            the area it walks to
	 * @param other
	 *            the one it walks to between two tries of {@code want}
	 * @param why
	 *            what the searches say of them, for messages
	 */
	private record Aims(Cell want, Cell other, String why) {
	}

	/**
	 * Picks the two areas nearest {@code from} that the brain's search (at a walk,
	 * else paced up) reaches by the spawn's own entrance: production draws any
	 * area, and the way to one may lead through another entrance. With none, or
	 * one, the areas nearest the entrance stand in, for the thief to walk anyway.
	 */
	private static Aims aims(Stage stage, Location from, List<Cell> areas) throws Exception {
		var box = stage.box();
		var centre = box.getCenter();
		var through = new ArrayList<Found>();
		var partial = new ArrayList<Found>();
		var elsewhere = new ArrayList<String>();
		for (var area : byDistance(areas, from.toVector())) {
			var found = look(stage, from, area, Pace.WALK);
			if (!found.reaches()) {
				partial.add(found);
				found = look(stage, from, area, Pace.FASTEST);
			}
			if (found.entersBy(stage.spawn())) {
				through.add(found);
				if (through.size() == 2) {
					break;
				}
			} else if (found.reaches()) {
				elsewhere.add(found.pace() + " to " + area + " through " + found.crossed());
			} else {
				partial.add(found);
			}
		}
		var picked = new ArrayList<>(through.stream().map(Found::to).toList());
		byDistance(areas, centre).stream().filter(a -> !picked.contains(a)).limit(2 - picked.size())
				.forEach(picked::add);
		var ends = partial.stream().sorted(Comparator.comparingDouble(f -> f.endsFrom(box)))
				.map(f -> f.pace() + " " + f.end()).distinct().limit(SHOWN).toList();
		var why = (through.isEmpty()
				? "none of the " + areas.size() + " areas is reached through it, so the thief is sent to the nearest"
				: "reached through it: " + through) + "; reached otherwise: " + elsewhere
				+ "; the other searches end at, nearest the entrance first: " + ends;
		return new Aims(picked.get(0), picked.get(1), why);
	}

	private static List<Cell> byDistance(List<Cell> cells, Vector from) {
		return cells.stream()
				.sorted(Comparator
						.comparingDouble((Cell c) -> new Vector(c.x() + 0.5, c.y(), c.z() + 0.5).distanceSquared(from))
						.thenComparing(Cell::toString))
				.toList();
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

		/** The damage and teleports of the thief before it was inside. */
		private final List<String> mishaps = new ArrayList<>();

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
				mishaps.add(event.getCause() + " damage " + event.getFinalDamage() + " at "
						+ player.getLocation().toVector());
			}
		}

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onTeleport(PlayerTeleportEvent event) {
			if (event.getPlayer().equals(player) && move == null) {
				mishaps.add(event.getCause() + " teleport to " + event.getTo().toVector());
			}
		}
	}

	/** @return the first legs of a walk, and its last ones, for messages */
	private static String legs(List<Leg> legs) {
		int n = legs.size();
		return n + " legs, first " + legs.subList(0, Math.min(2, n)) + ", last "
				+ legs.subList(Math.max(Math.min(2, n), n - 2), n);
	}

	/** What an {@link Entering} saw, copied for the test thread. */
	private record Entry(@Nullable String move, @Nullable String by, List<String> mishaps, List<Cell> trail) {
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
				var aims = aims(stage, from, areas);
				log(spawn + " thief sent to " + aims.want() + ": " + aims.why());
				PaperServer.onMain(() -> {
					Bukkit.getPluginManager().registerEvents(entering, JavaPlugin.getPlugin(Vi6Main.class));
					return null;
				});
				try {
					roam(thief, aims.want(), aims.other(), entering::sample, walk -> {
						var seen = walk.await(_ -> entering.over(), Vi6PaceUpIT.WALK_TIMEOUT_TICKS);
						var entry = PaperServer.onMain(() -> new Entry(entering.move, entering.by,
								List.copyOf(entering.mishaps), List.copyOf(entering.trail)));
						var story = "sent to " + aims.want() + ", else " + aims.other() + "; last blocks "
								+ entry.trail() + "; " + legs(seen.legs()) + "; searches from " + from.toVector() + ": "
								+ aims.why();
						assertNotNull(entry.move(), () -> "the thief from " + spawn + " never got inside, its entrance "
								+ stage.box() + ": " + story);
						log(spawn + " thief inside by " + entry.by() + " on the move " + entry.move());
						assertEquals(spawn, entry.by(),
								() -> "the thief from " + spawn
										+ " got inside, but not by its own entrance, on the move " + entry.move() + ": "
										+ story);
						assertTrue(entry.mishaps().isEmpty(), () -> "the thief from " + spawn
								+ " did not just walk in: " + entry.mishaps() + ": " + story);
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
