package fr.nekotine.vi6clean.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.map.artefact.Artefact;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;
import fr.nekotine.vi6clean.wrapper.InfiltrationPhasePlayerWrapper;

/**
 * The in-map brain of a roaming bot: it walks between the map's areas
 * ({@link RoamAreas#areas}) for the whole round, through its own
 * {@link PathWalker} over the bot's body.
 *
 * <ul>
 * <li>A guard roams under {@link Vi6PathRules#guard}.</li>
 * <li>A thief still {@link InMapState#ENTERING entering} roams the same areas
 * under {@link Vi6PathRules#thiefOutside}: every area is inside the map, so its
 * path goes through an entrance. Once {@link InMapState#INSIDE inside}, it
 * keeps its goal, searched again under {@link Vi6PathRules#thiefInside
 * thiefInside(map, false)}, and roams under that rule.</li>
 * </ul>
 *
 * <p>
 * An inside thief steals on the way: on any tick where it
 * {@link InMapPhasePlayerWrapper#canCaptureArtefact() may capture} and stands
 * in the {@link Artefact#getInsideCaptureZone() capture zone} of an uncaptured
 * artefact with no guard in it (first by name), it stops its walker and stays
 * until the artefact {@link Artefact#isCaptured() is captured}. It gives up
 * when a guard is in the zone, when it is no longer in the zone, when it may no
 * longer capture, or when another thief captured the artefact: it picks a new
 * goal, and skips that artefact until it has been out of its zone once. After
 * its first steal ({@link InfiltrationPhasePlayerWrapper#getStolenArtefacts()})
 * it steals no more and roams until it
 * {@link InMapPhasePlayerWrapper#canLeaveMap() may leave}, then walks to the
 * {@link RoamAreas#standableSpot standable spot} of the nearest exit by
 * straight distance (then by name), under {@link Vi6PathRules#thiefInside
 * thiefInside(map, true)}; on {@link WalkStatus#STUCK}, or on an arrival that
 * did not leave the map, it walks to the next exit in that order, cycling.
 * Exits with no standable spot are skipped; with none, it keeps roaming.
 *
 * <p>
 * A new goal is picked on the first tick of a role, and on the tick after the
 * walker reports {@link WalkStatus#ARRIVED} or {@link WalkStatus#STUCK} (after
 * {@link PathWalker#DEFAULT_STUCK_TICKS} ticks with no progress). Areas are
 * drawn with the shared random source, never the current goal again when there
 * are two or more. With no area, the bot idles.
 *
 * <p>
 * Areas and exit spots are computed once per round, a round being one
 * {@link InMapPhasePlayerWrapper} instance of the bot. A bot in spectator mode,
 * or that has left the map, stops its walker and idles; so does a bot with no
 * in-map wrapper or no team. {@link #halt} stops the walker. State is read only
 * through Vi6's public API, and the bot moves only through its walker.
 * Exceptions of the walker and the finder propagate. Its walker drives the body
 * of the first bot it ticks: one instance per bot, never shared.
 */
public class RoamingBrain implements BotBrain {

	private enum Mode {
		GUARD, ENTERING, INSIDE
	}

	private final RandomGenerator random;

	private final PathFinder finder;

	private @Nullable PathWalker walker;

	/** The in-map wrapper of the round being played, or {@code null}. */
	private @Nullable InMapPhasePlayerWrapper round;

	private @Nullable List<Location> areas;

	private @Nullable Location goal;

	private @Nullable Mode goalMode;

	private @Nullable WalkStatus status;

	private int goalsPicked;

	/** The artefact being stolen, the walker stopped, or {@code null}. */
	private @Nullable Artefact stealing;

	/** Artefacts given up on, skipped until the thief is out of their zone. */
	private final Set<Artefact> skipped = new HashSet<>();

	/** The exit spots of the round, by exit name; computed when first needed. */
	private @Nullable List<Location> exitSpots;

	/** The exit spots, nearest first, while walking out, or {@code null}. */
	private @Nullable List<Location> leaveOrder;

	private int exitIndex;

	/**
	 * @param random
	 *            the source of area picks, shared with the other bots so a seed
	 *            gives the same picks
	 * @param finder
	 *            the path finder, may be shared by every bot
	 */
	public RoamingBrain(RandomGenerator random, PathFinder finder) {
		this.random = Objects.requireNonNull(random, "random");
		this.finder = Objects.requireNonNull(finder, "finder");
	}

	/**
	 * @return the walker this brain drives {@code bot}'s body with, created on
	 *         first use: a brain wrapping this one (e.g. {@link ChaseBrain}) drives
	 *         the same walker, so the body has one
	 */
	public PathWalker walker(Bot bot) {
		if (walker == null) {
			walker = new PathWalker(bot.body());
		}
		return walker;
	}

	@Override
	public void tick(Bot bot) {
		var walker = walker(bot);
		var player = bot.player();
		var wrapper = Ioc.resolve(WrappingModule.class).getWrapperOptional(player, InMapPhasePlayerWrapper.class)
				.orElse(null);
		if (wrapper == null) {
			idle();
			return;
		}
		if (wrapper != round) {
			idle();
			round = wrapper;
			areas = null;
			exitSpots = null;
		}
		var game = Ioc.resolve(Vi6Game.class);
		var inMap = game.getPhaseMachine().getPhase(Vi6PhaseInMap.class);
		if (inMap == null || player.getGameMode() == GameMode.SPECTATOR || wrapper.hasLeft()) {
			idle();
			return;
		}
		Mode mode;
		if (game.getGuards().contains(player)) {
			mode = Mode.GUARD;
		} else if (game.getThiefs().contains(player) && wrapper.getState() == InMapState.ENTERING) {
			mode = Mode.ENTERING;
		} else if (game.getThiefs().contains(player) && wrapper.getState() == InMapState.INSIDE) {
			mode = Mode.INSIDE;
		} else {
			idle();
			return;
		}
		var map = inMap.getMap();
		var world = game.getWorld();
		if (!world.equals(player.getWorld())) {
			// Not in the map's world (yet): nothing to walk to
			idle();
			return;
		}
		if (goalMode != null && mode != goalMode) {
			// A new role: a fresh search under its own rule. A thief that just got
			// inside keeps walking to the area it was entering for.
			walker.stop();
			status = null;
			if (goal != null && goalMode == Mode.ENTERING && mode == Mode.INSIDE) {
				goalMode = mode;
				walker.walkTo(goal, finder, rule(mode, map));
			} else {
				goal = null;
			}
		}
		if (mode == Mode.INSIDE && thiefInside(walker, player, wrapper, map, world, game)) {
			return;
		}
		if (goal == null || status == WalkStatus.ARRIVED || status == WalkStatus.STUCK) {
			var next = pickArea(map, world);
			if (next == null) {
				idle();
				return;
			}
			goal = next;
			goalMode = mode;
			goalsPicked++;
			walker.walkTo(next, finder, rule(mode, map));
		}
		status = walker.tick();
	}

	/**
	 * Steals, gives up or walks out, for an inside thief.
	 *
	 * @return whether this tick is handled; {@code false} to roam
	 */
	private boolean thiefInside(PathWalker walker, Player player, InMapPhasePlayerWrapper wrapper, Vi6Map map,
			World world, Vi6Game game) {
		if (leaveOrder != null) {
			if (status == WalkStatus.STUCK || status == WalkStatus.ARRIVED) {
				// Arrived and still inside: that spot does not leave, try the next
				exitIndex = (exitIndex + 1) % leaveOrder.size();
				walkToExit(walker, map);
			}
			status = walker.tick();
			return true;
		}
		skipped.removeIf(a -> !a.getInsideCaptureZone().contains(player));
		if (stealing != null) {
			var artefact = stealing;
			if (artefact.isCaptured()) {
				stealing = null;
				resumeRoaming(artefact, world);
			} else if (!artefact.getInsideCaptureZone().contains(player) || !wrapper.canCaptureArtefact()
					|| guardIn(artefact, game)) {
				stealing = null;
				skipped.add(artefact);
				resumeRoaming(artefact, world);
			} else {
				return true;
			}
		}
		var infiltration = Ioc.resolve(WrappingModule.class)
				.getWrapperOptional(player, InfiltrationPhasePlayerWrapper.class).orElse(null);
		if (infiltration != null && !infiltration.getStolenArtefacts().isEmpty()) {
			if (wrapper.canLeaveMap() && startLeaving(walker, player, map, world)) {
				status = walker.tick();
				return true;
			}
			return false;
		}
		if (wrapper.canCaptureArtefact()) {
			var artefact = stealable(player, map, game);
			if (artefact != null) {
				stealing = artefact;
				walker.stop();
				status = null;
				return true;
			}
		}
		return false;
	}

	/**
	 * Has a new goal picked on this tick, as after an arrival at the artefact's
	 * area: never that area again when there are two or more.
	 */
	private void resumeRoaming(Artefact artefact, World world) {
		var box = artefact.getBoundingBox();
		var spot = box == null ? null : RoamAreas.standableSpot(world, box);
		if (spot != null) {
			goal = spot;
		}
		status = WalkStatus.ARRIVED;
	}

	private @Nullable Artefact stealable(Player player, Vi6Map map, Vi6Game game) {
		var artefacts = map.getArtefacts();
		if (artefacts == null) {
			return null;
		}
		return artefacts.entrySet().stream().filter(e -> e.getKey() != null && e.getValue() != null)
				.sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).filter(a -> !a.isCaptured()
						&& !skipped.contains(a) && a.getInsideCaptureZone().contains(player) && !guardIn(a, game))
				.findFirst().orElse(null);
	}

	private static boolean guardIn(Artefact artefact, Vi6Game game) {
		return artefact.getInsideCaptureZone().stream().anyMatch(game.getGuards()::contains);
	}

	/**
	 * Starts walking to the nearest exit spot.
	 *
	 * @return {@code false} when the map has no exit with a standable spot
	 */
	private boolean startLeaving(PathWalker walker, Player player, Vi6Map map, World world) {
		if (exitSpots == null) {
			var spots = new ArrayList<Location>();
			var exits = map.getExits();
			if (exits != null) {
				exits.entrySet().stream().filter(e -> e.getKey() != null && e.getValue() != null)
						.sorted(Map.Entry.comparingByKey()).forEach(e -> {
							var spot = RoamAreas.standableSpot(world, e.getValue());
							if (spot != null) {
								spots.add(spot);
							}
						});
			}
			exitSpots = List.copyOf(spots);
		}
		if (exitSpots.isEmpty()) {
			return false;
		}
		var from = player.getLocation();
		var order = new ArrayList<>(exitSpots);
		// Stable sort: equal distances keep the name order
		order.sort(Comparator.comparingDouble(spot -> spot.distanceSquared(from)));
		leaveOrder = order;
		exitIndex = 0;
		walkToExit(walker, map);
		return true;
	}

	private void walkToExit(PathWalker walker, Vi6Map map) {
		var spot = Objects.requireNonNull(leaveOrder).get(exitIndex);
		// A fresh walk: walkTo while walking would keep the roaming rule's search
		walker.stop();
		goal = spot;
		goalMode = Mode.INSIDE;
		goalsPicked++;
		status = null;
		walker.walkTo(spot, finder, Vi6PathRules.thiefInside(map, true));
	}

	private @Nullable Location pickArea(Vi6Map map, World world) {
		if (areas == null) {
			areas = RoamAreas.areas(map, world);
		}
		return RoamAreas.pick(areas, goal, random);
	}

	private static PathRule rule(Mode mode, Vi6Map map) {
		return switch (mode) {
			case GUARD -> Vi6PathRules.guard(map);
			case ENTERING -> Vi6PathRules.thiefOutside(map);
			case INSIDE -> Vi6PathRules.thiefInside(map, false);
		};
	}

	/**
	 * Stops the walker (neutral movement once if it was walking), the goal, any
	 * steal and any walk out.
	 */
	private void idle() {
		if (walker != null) {
			walker.stop();
		}
		goal = null;
		goalMode = null;
		status = null;
		stealing = null;
		skipped.clear();
		leaveOrder = null;
	}

	@Override
	public void halt(Bot bot) {
		idle();
	}

	/** @return a copy of the current goal, or {@code null} with none */
	public @Nullable Location goal() {
		return goal == null ? null : goal.clone();
	}

	/**
	 * @return how many goals this brain has picked since it was built, exit spots
	 *         included
	 */
	public int goalsPicked() {
		return goalsPicked;
	}

	/** @return the name of the artefact being stolen, or {@code null} */
	public @Nullable String stealing() {
		return stealing == null ? null : stealing.getName();
	}

	/** @return whether the thief is walking to an exit */
	public boolean leaving() {
		return leaveOrder != null;
	}
}
