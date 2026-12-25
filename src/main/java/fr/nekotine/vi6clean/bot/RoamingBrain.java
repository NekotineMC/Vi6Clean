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
import fr.nekotine.core.module.ModuleManager;
import fr.nekotine.core.navigation.Pace;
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
 * {@link RoamAreas#exitSpots exit spot} of the nearest exit by straight
 * distance (then by name), under {@link Vi6PathRules#thiefInside
 * thiefInside(map, true)}: a spot inside the box leaves the walk on the step
 * into it; a fallback spot, outside the box, is walked on through the box's
 * face, the walker stopped and the forward key held toward that cell for up to
 * {@value #PUSH_THROUGH_TICKS} ticks. On {@link WalkStatus#STUCK}, on a walk-on
 * that did not leave the map, or on an arrival that did not either, it walks to
 * the next exit in that order, cycling. Exits with no spot at all are skipped;
 * with none, it keeps roaming.
 *
 * <p>
 * A new goal is picked on the first tick of a role, and on the tick after the
 * walker reports {@link WalkStatus#ARRIVED} or {@link WalkStatus#STUCK} (after
 * {@link PathWalker#DEFAULT_STUCK_TICKS} ticks with no progress). Areas are
 * drawn with the shared random source, never the current goal again when there
 * are two or more. With no area, the bot idles.
 *
 * <p>
 * A guard walks and searches at {@link Pace#FASTEST}. Every walk of a thief
 * starts at {@link Pace#WALK}. When its path, going in, roaming or leaving,
 * does not reach its goal and its body can sprint, the brain searches the same
 * goal once more, at {@link Pace#FASTEST} ({@link PaceUp}). The thief follows
 * its partial path meanwhile, and waits at its end for the answer. If that
 * search reaches the goal, the thief goes there at {@link Pace#FASTEST}, also
 * past the entrance it gets in by, and is back at {@link Pace#WALK} when that
 * walk ends, whatever ends it. Otherwise it picks a new goal (or the next exit)
 * at the end of its partial path.
 *
 * <p>
 * It says in chat what a player should know of it, and logs the details
 * ({@link Vi6Bots#report}): that it is blocked, when {@value #BLOCKED_WALKS}
 * walks in a row end short of their goal (every exit once, if there are more,
 * for a leaving thief), and that some exits are out of its reach, each time a
 * leaving thief finds no way at any pace to one it could walk into. Blocked, it
 * says no more until it gets somewhere, whatever halts it meanwhile. It says
 * nothing of a walk that a new goal makes up for.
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

	/**
	 * Ticks the body keeps walking on, forward held, from a fallback exit spot
	 * through the exit box's face before the brain gives up and cycles to the next
	 * exit.
	 */
	private static final int PUSH_THROUGH_TICKS = 40;

	/**
	 * Walks in a row that end short of their goal before the bot counts as blocked.
	 * On Solar Industries about one goal in 11 has no way to it, so a bot that can
	 * move draws this many in a row about once in 160 000 picks.
	 */
	public static final int BLOCKED_WALKS = 5;

	/** What a thief that finds no way into the map says. */
	public static final String CANNOT_ENTER = "Je n'arrive pas à entrer dans la carte, je ne peux pas jouer.";

	/** What a bot that finds no way to anywhere says. */
	public static final String BLOCKED = "Je ne trouve plus de chemin, je suis bloqué et je ne peux plus jouer.";

	/** What a leaving thief says when an exit is out of its reach. */
	public static final String EXITS_UNREACHABLE = "Certaines sorties me sont inaccessibles, je risque de moins bien jouer.";

	private final RandomGenerator random;

	private final PathFinder finder;

	private @Nullable PathWalker walker;

	/** The in-map wrapper of the round being played, or {@code null}. */
	private @Nullable InMapPhasePlayerWrapper round;

	private @Nullable List<Location> areas;

	private @Nullable Location goal;

	private @Nullable Mode goalMode;

	/** The rule of the current walk, or of the last one. */
	private @Nullable PathRule walkRule;

	private final PaceUp paceUp = new PaceUp();

	/**
	 * How the current walk goes, {@link WalkStatus#WALKING} also while a thief
	 * stands at the end of a partial path, waiting for a faster one.
	 */
	private @Nullable WalkStatus status;

	private int goalsPicked;

	/** Walks ended short of their goal since the bot last got to one. */
	private int failedWalks;

	/** Whether the bot said that it is blocked, and got nowhere since. */
	private boolean blocked;

	/** The artefact being stolen, the walker stopped, or {@code null}. */
	private @Nullable Artefact stealing;

	/** Artefacts given up on, skipped until the thief is out of their zone. */
	private final Set<Artefact> skipped = new HashSet<>();

	/** The exit spots of the round, by exit name; computed when first needed. */
	private @Nullable List<RoamAreas.ExitSpot> exitSpots;

	/** The exit spots, nearest first, while walking out, or {@code null}. */
	private @Nullable List<RoamAreas.ExitSpot> leaveOrder;

	private int exitIndex;

	/**
	 * Ticks left of walking on through a fallback spot's box face, 0 when not
	 * walking on.
	 */
	private int pushTicks;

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
			idle(bot);
			return;
		}
		if (wrapper != round) {
			idle(bot);
			round = wrapper;
			forgetFailures();
			areas = null;
			exitSpots = null;
		}
		var game = Ioc.resolve(Vi6Game.class);
		var inMap = game.getPhaseMachine().getPhase(Vi6PhaseInMap.class);
		if (inMap == null || player.getGameMode() == GameMode.SPECTATOR || wrapper.hasLeft()) {
			idle(bot);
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
			idle(bot);
			return;
		}
		var map = inMap.getMap();
		var world = game.getWorld();
		if (!world.equals(player.getWorld())) {
			// Not in the map's world (yet): nothing to walk to
			idle(bot);
			return;
		}
		if (goalMode != null && mode != goalMode) {
			// A new role: a fresh search under its own rule. A thief that just got
			// inside keeps walking to the area it was entering for.
			status = null;
			forgetFailures();
			if (goal != null && goalMode == Mode.ENTERING && mode == Mode.INSIDE) {
				// The same leg: a thief that paced up to get in keeps its pace, and one in
				// the middle of a jump or a fall keeps its keys
				goalMode = mode;
				paceUp.reset();
				walkRule = rule(mode, map);
				walker.rewalkTo(goal, finder, walkRule);
			} else {
				stopWalk(walker);
				goal = null;
			}
		}
		// SECTION: the walk that ended last tick, if any
		if (status == WalkStatus.ARRIVED && leaveOrder == null) {
			forgetFailures();
		} else if (status == WalkStatus.STUCK && walker.getPath() != null && !blocked) {
			// A walk with no path does not count: its search was too slow, or failed and
			// was logged by the finder
			failedWalks++;
			var exit = leaveOrder == null ? null : leaveOrder.get(exitIndex);
			int limit = exit == null ? BLOCKED_WALKS : Math.max(BLOCKED_WALKS, leaveOrder.size());
			var vi6Bots = Ioc.resolve(ModuleManager.class).get(Vi6Bots.class);
			var walk = "vers " + (exit == null ? goal.toVector() : "la sortie " + exit.exit()) + ", arrêté en "
					+ player.getLocation().toVector();
			if (failedWalks >= limit) {
				blocked = true;
				vi6Bots.report(bot, mode == Mode.ENTERING ? CANNOT_ENTER : BLOCKED,
						"bloqué, " + failedWalks + " trajets de suite sans arriver, le dernier " + walk);
			} else if (exit != null && exit.through() == null && paceUp.noWay()) {
				// An exit with no spot in its box is out of every bot's reach by the map's
				// design (Couloir on Solar Industries): not worth a word each round
				vi6Bots.report(bot, EXITS_UNREACHABLE, "aucun chemin " + walk + ", essaie la suivante");
			}
		}
		if (mode == Mode.INSIDE && thiefInside(bot, walker, player, wrapper, map, world, game)) {
			return;
		}
		if (goal == null || status == WalkStatus.ARRIVED || status == WalkStatus.STUCK) {
			var next = pickArea(map, world);
			if (next == null) {
				idle(bot);
				return;
			}
			goal = next;
			goalMode = mode;
			goalsPicked++;
			if (mode == Mode.GUARD) {
				walker.setPace(Pace.FASTEST);
			}
			walkTo(walker, next, rule(mode, map));
		}
		status = mode == Mode.GUARD ? walker.tick() : tickThief(bot, walker);
	}

	private void forgetFailures() {
		failedWalks = 0;
		blocked = false;
	}

	/** Starts a walk, at the walker's pace. */
	private void walkTo(PathWalker walker, Location to, PathRule rule) {
		paceUp.reset();
		walkRule = rule;
		walker.walkTo(to, finder, rule);
	}

	/** Stops the walker, back at {@link Pace#WALK}. */
	private void stopWalk(PathWalker walker) {
		paceUp.reset();
		// Stopped first: a pace changed while walking to a goal starts a search
		walker.stop();
		walker.setPace(Pace.WALK);
	}

	/**
	 * Ticks a thief's walker, pacing it up when only that reaches the goal.
	 *
	 * @return how the walk goes, see {@link #status}
	 */
	private WalkStatus tickThief(Bot bot, PathWalker walker) {
		var body = bot.body();
		var ticked = walker.tick();
		var step = paceUp.next(ticked, walker.getPath(), walker.getPace(), body.canSprint(),
				() -> finder.find(body.getLocation(), Objects.requireNonNull(goal).clone(),
						Objects.requireNonNull(walkRule), Pace.FASTEST, body.getStepHeight()));
		switch (step) {
			case FOLLOW -> {
				// The walker, or the wait for the answer, goes on
			}
			case PACE_UP -> walker.setPace(Pace.FASTEST);
			case RESTART -> {
				walker.setPace(Pace.FASTEST);
				walker.walkTo(Objects.requireNonNull(goal), finder, Objects.requireNonNull(walkRule));
			}
			case END -> {
				// The walker has stopped: this starts no search
				walker.setPace(Pace.WALK);
				return ticked;
			}
		}
		return WalkStatus.WALKING;
	}

	/**
	 * Steals, gives up or walks out, for an inside thief.
	 *
	 * @return whether this tick is handled; {@code false} to roam
	 */
	private boolean thiefInside(Bot bot, PathWalker walker, Player player, InMapPhasePlayerWrapper wrapper, Vi6Map map,
			World world, Vi6Game game) {
		if (leaveOrder != null) {
			if (pushTicks > 0) {
				// Walking on through a fallback spot's box face, forward held: the
				// game's move check ends the leave on the step into the box, and the
				// idle at the brain's next tick releases the keys.
				if (--pushTicks == 0) {
					releasePush(bot);
					nextExit(walker, map);
				}
				return true;
			}
			if (status == WalkStatus.STUCK || status == WalkStatus.ARRIVED) {
				var spot = leaveOrder.get(exitIndex);
				if (status == WalkStatus.ARRIVED && spot.through() != null) {
					// A fallback spot outside the box: walk on through the face it
					// shares with the box, real keys only (Story 7.16 C1)
					stopWalk(walker);
					bot.setHeading(headingTo(spot.location(), spot.through()));
					bot.setForward(true);
					pushTicks = PUSH_THROUGH_TICKS;
					status = null;
					return true;
				}
				// Arrived and still inside: that spot does not leave, try the next
				nextExit(walker, map);
			}
			status = tickThief(bot, walker);
			return true;
		}
		skipped.removeIf(a -> !a.getInsideCaptureZone().contains(player));
		if (stealing != null) {
			var artefact = stealing;
			if (artefact.isCaptured()) {
				stealing = null;
				forgetFailures();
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
				status = tickThief(bot, walker);
				return true;
			}
			return false;
		}
		if (wrapper.canCaptureArtefact()) {
			var artefact = stealable(player, map, game);
			if (artefact != null) {
				stealing = artefact;
				stopWalk(walker);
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
			exitSpots = RoamAreas.exitSpots(map, world);
		}
		if (exitSpots.isEmpty()) {
			return false;
		}
		var from = player.getLocation();
		var order = new ArrayList<>(exitSpots);
		// Stable sort: equal distances keep the name order
		order.sort(Comparator.comparingDouble(spot -> spot.location().distanceSquared(from)));
		leaveOrder = order;
		exitIndex = 0;
		failedWalks = 0;
		walkToExit(walker, map);
		return true;
	}

	private void walkToExit(PathWalker walker, Vi6Map map) {
		var spot = Objects.requireNonNull(leaveOrder).get(exitIndex).location();
		// A fresh walk: walkTo while walking would keep the roaming rule's search
		stopWalk(walker);
		goal = spot;
		goalMode = Mode.INSIDE;
		goalsPicked++;
		status = null;
		walkTo(walker, spot, Vi6PathRules.thiefInside(map, true));
	}

	/** Cycles to the next exit spot and starts walking to it. */
	private void nextExit(PathWalker walker, Vi6Map map) {
		exitIndex = (exitIndex + 1) % Objects.requireNonNull(leaveOrder).size();
		walkToExit(walker, map);
	}

	/** Releases the keys a walk-on through a fallback spot's face holds. */
	private void releasePush(Bot bot) {
		pushTicks = 0;
		bot.setForward(false);
		bot.setHeading(null);
	}

	/**
	 * @return the movement yaw, in degrees (Minecraft convention), that walks from
	 *         {@code from}'s block column to {@code to}'s
	 */
	private static float headingTo(Location from, Location to) {
		var dx = to.getBlockX() - from.getBlockX();
		var dz = to.getBlockZ() - from.getBlockZ();
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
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
	 * Stops the walker (neutral movement once if it was walking), back at
	 * {@link Pace#WALK}, any walk-on, the goal, any steal and any walk out.
	 */
	private void idle(Bot bot) {
		if (pushTicks > 0) {
			releasePush(bot);
		}
		if (walker != null) {
			stopWalk(walker);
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
		idle(bot);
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
