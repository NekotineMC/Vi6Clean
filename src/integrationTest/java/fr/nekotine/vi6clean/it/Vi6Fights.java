package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Nullable;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.GuardBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.configuration.ConfigManager;
import fr.nekotine.vi6clean.configuration.InfiltrationPhaseConfig;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Fight support for the Vi6 bot ITs: a round set-up with a guard and thieves,
 * spots and placements around the guard, the exits' standable spots, chase
 * brain installs, a damage recorder and per-tick watchers. Call the
 * {@code throws Exception} helpers from the test thread; the others on the main
 * thread, as their Javadoc says.
 */
final class Vi6Fights {

	/** How far from the guard a thief is placed in sight, in blocks. */
	static final double NEAR = 8;

	private Vi6Fights() {
	}

	/** A guard and thieves in infiltration, the thieves at their spawn. */
	record Round(Bot guard, List<Bot> thieves, String spawn) {
	}

	/** As {@link #round(int, Consumer)}, with no more configuration. */
	static Round round(int thieves) throws Exception {
		return round(thieves, _ -> {
		});
	}

	/**
	 * Spawns a guard bot and {@code thieves} thief bots, forces the KoTHs, sets a
	 * 300 s lost timer and a 500 ms end spectator time, then runs {@code configure}
	 * on the infiltration config (on the main thread, before the round: the in-map
	 * wrappers read it as they are built), and goes to infiltration at a spawn with
	 * an entrance and an exit, waiting {@link Vi6MapSpots#SETTLE_TICKS} ticks.
	 */
	static Round round(int thieves, Consumer<InfiltrationPhaseConfig> configure) throws Exception {
		return round(thieves, null, configure);
	}

	/**
	 * As {@link #round(int, Consumer)}, the thieves entering at the thief spawn
	 * {@code spawn}, or at one with an entrance and an exit for {@code null}.
	 */
	static Round round(int thieves, @Nullable String spawn, Consumer<InfiltrationPhaseConfig> configure)
			throws Exception {
		var bots = Vi6TestHooks.spawnBots(1 + thieves);
		var guard = bots.getFirst();
		var thiefBots = bots.subList(1, bots.size());
		Vi6TestHooks.putOnTeams(List.of(guard.player()), thiefBots.stream().map(Bot::player).toList());
		Vi6TestHooks.forceKoths();
		PaperServer.onMain(() -> {
			var config = Ioc.resolve(ConfigManager.class).getConfig().game().infiltration();
			config.lostDuration(Duration.ofSeconds(300));
			config.endSpectatorTime(Duration.ofMillis(500));
			configure.accept(config);
			return null;
		});
		var at = spawn != null ? spawn : PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit);
		Vi6TestHooks.goToInfiltration(at);
		PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
		return new Round(guard, List.copyOf(thiefBots), at);
	}

	/**
	 * @return standable feet spots, at block centres, {@code min} to {@code max}
	 *         blocks horizontally from {@code anchor}, out of every exit and
	 *         entrance box (by a block), nearest {@link #NEAR} first; main thread
	 *         only
	 */
	static List<Location> spots(Location anchor, double min, double max) {
		var map = map();
		var avoid = new ArrayList<BoundingBox>();
		map.getExits().values().stream().filter(Objects::nonNull).forEach(b -> avoid.add(b.clone().expand(1)));
		map.getEntrances().values().stream().filter(Objects::nonNull).forEach(e -> {
			avoid.add(e.getEntranceTriggerBox().clone().expand(1));
			avoid.add(e.getBlockingBox().clone().expand(1));
		});
		var origin = anchor.getBlock();
		int radius = (int) Math.ceil(max);
		var found = new ArrayList<Location>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int dy = -3; dy <= 3; dy++) {
					var feet = origin.getRelative(dx, dy, dz);
					var spot = feet.getLocation().add(0.5, 0, 0.5);
					double d = Math.hypot(spot.getX() - anchor.getX(), spot.getZ() - anchor.getZ());
					if (d < min || d > max || !Vi6MapSpots.passable(feet)
							|| !Vi6MapSpots.passable(feet.getRelative(BlockFace.UP))
							|| !feet.getRelative(BlockFace.DOWN).getType().isSolid()) {
						continue;
					}
					var head = spot.clone().add(0, 1, 0).toVector();
					if (avoid.stream().anyMatch(b -> b.contains(spot.toVector()) || b.contains(head))) {
						continue;
					}
					found.add(spot);
				}
			}
		}
		found.sort(Comparator
				.comparingDouble(
						(Location l) -> Math.abs(Math.hypot(l.getX() - anchor.getX(), l.getZ() - anchor.getZ()) - NEAR))
				.thenComparingDouble(Location::getX).thenComparingDouble(Location::getY)
				.thenComparingDouble(Location::getZ));
		return found;
	}

	/**
	 * @return whether blocks hide a player's eye at {@code spot} from {@code eye}
	 */
	static boolean blocked(Location eye, Location spot) {
		var to = spot.clone().add(0, 1.62, 0).toVector();
		var direction = to.clone().subtract(eye.toVector());
		double distance = direction.length();
		var hit = eye.getWorld().rayTraceBlocks(eye, direction.normalize(), distance, FluidCollisionMode.NEVER, true);
		return hit != null;
	}

	/**
	 * Places {@code thief} on the first of {@code candidates}, at least 1.5 blocks
	 * from {@code others}, from where the guard sees it, or does not.
	 *
	 * @return where it was placed
	 */
	static Location placeThief(Bot guard, Bot thief, List<Location> candidates, boolean sight, List<Location> others)
			throws Exception {
		var eye = PaperServer.onMain(() -> guard.player().getEyeLocation());
		var misses = new ArrayList<String>();
		int tries = 0;
		for (var candidate : candidates) {
			if (others.stream().anyMatch(o -> o.distance(candidate) < 1.5)) {
				continue;
			}
			if (PaperServer.onMain(() -> blocked(eye, candidate)) == sight) {
				continue;
			}
			if (++tries > 40) {
				break;
			}
			Vi6TestHooks.place(thief.player(), candidate);
			var seen = PaperServer.onMain(() -> guard.player().hasLineOfSight(thief.player()));
			var at = PaperServer.onMain(() -> thief.player().getLocation());
			if (seen == sight && at.distance(candidate) < 0.5) {
				return candidate;
			}
			misses.add(candidate.toVector() + " seen " + seen + " at " + at.toVector());
		}
		throw new IllegalStateException("no spot for " + thief.name() + (sight ? " in" : " out of")
				+ " the guard's sight among " + candidates.size() + ", guard eye " + eye.toVector() + ", tried "
				+ misses.subList(0, Math.min(5, misses.size())));
	}

	static Location guardAnchor(Round round) throws Exception {
		return PaperServer.onMain(() -> round.guard().player().getLocation());
	}

	/** Gives the bot a new chase brain; main thread only. */
	static ChaseBrain install(Bot bot) {
		var chase = vi6Bots().chaseBrain();
		vi6Bots().setBrain(bot, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, chase));
		return chase;
	}

	/** Records every entity damage: damager and victim names. */
	static final class Hits implements Listener {

		final ConcurrentLinkedQueue<String> hits = new ConcurrentLinkedQueue<>();

		@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
		public void onDamage(EntityDamageByEntityEvent event) {
			hits.add(Bukkit.getCurrentTick() + ":" + event.getDamager().getName() + ">" + event.getEntity().getName());
		}

		long count(Player from, Player to) {
			return hits.stream().filter(h -> h.endsWith(":" + from.getName() + ">" + to.getName())).count();
		}
	}

	/**
	 * @return the standable spot of {@code box}, as {@code RoamAreas.standableSpot}
	 *         finds it, or {@code null} without one; main thread only
	 */
	static @Nullable Location exitSpot(World world, BoundingBox box) {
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
				.comparingDouble(
						(int[] c) -> Math.pow(c[0] + 0.5 - centre.getX(), 2) + Math.pow(c[1] + 0.5 - centre.getZ(), 2))
				.thenComparingInt(c -> c[0]).thenComparingInt(c -> c[1]));
		for (var column : columns) {
			for (int y = (int) Math.ceil(box.getMinY()); y < box.getMaxY(); y++) {
				var feet = world.getBlockAt(column[0], y, column[1]);
				if (feet.getRelative(BlockFace.DOWN).getType().isSolid() && Vi6MapSpots.passable(feet)
						&& Vi6MapSpots.passable(feet.getRelative(BlockFace.UP))) {
					return new Location(world, column[0] + 0.5, y, column[1] + 0.5);
				}
			}
		}
		return null;
	}

	/**
	 * @return the name of the exit whose spot is nearest {@code from}, ties by
	 *         name, among the exits with a spot; main thread only
	 */
	static String nearestExit(Location from) {
		var world = game().getWorld();
		String nearest = null;
		double best = Double.POSITIVE_INFINITY;
		var names = new ArrayList<>(map().getExits().keySet());
		names.sort(Comparator.naturalOrder());
		for (var name : names) {
			var spot = exitSpot(world, map().getExits().get(name));
			if (spot == null) {
				continue;
			}
			double d = spot.distanceSquared(from);
			if (d < best) {
				best = d;
				nearest = name;
			}
		}
		return Objects.requireNonNull(nearest, "the map has no exit");
	}

	/** @return the standable spot of the exit {@code exit}; main thread only */
	static Location spotOf(String exit) {
		return Objects.requireNonNull(exitSpot(game().getWorld(), map().getExits().get(exit)), "no spot in " + exit);
	}

	/**
	 * Places the guard, then the thief in its sight beyond range: from the guard's
	 * spawn, else from another guard spawn or an artefact spot, the first with a
	 * long enough view.
	 */
	static void placeBeyondRange(Bot guard, Bot thief) throws Exception {
		var anchors = PaperServer.onMain(() -> {
			var list = new ArrayList<Location>();
			list.add(guard.player().getLocation());
			list.addAll(Vi6TestHooks.guardSpawns());
			map().getArtefacts().entrySet().stream().sorted(Map.Entry.comparingByKey())
					.forEach(e -> list.add(Vi6MapSpots.standableSpot(e.getValue().getBoundingBox(), null)));
			return list;
		});
		var failures = new ArrayList<String>();
		for (var anchor : anchors) {
			Vi6TestHooks.place(guard.player(), anchor);
			try {
				placeThief(guard, thief,
						PaperServer
								.onMain(() -> spots(anchor, GuardBrain.ENGAGE_RANGE + 2, GuardBrain.ENGAGE_RANGE + 6)),
						true, List.of());
				return;
			} catch (IllegalStateException e) {
				failures.add(e.getMessage());
			}
		}
		throw new IllegalStateException("no view beyond range: " + failures);
	}

	/** Runs {@code sample} on the main thread each tick, from this one. */
	static BukkitTask watch(Runnable sample) throws Exception {
		return PaperServer
				.onMain(() -> Bukkit.getScheduler().runTaskTimer(JavaPlugin.getPlugin(Vi6Main.class), sample, 0, 1));
	}

	static void cancel(BukkitTask task) throws Exception {
		PaperServer.onMain(() -> {
			task.cancel();
			return null;
		});
	}
}
