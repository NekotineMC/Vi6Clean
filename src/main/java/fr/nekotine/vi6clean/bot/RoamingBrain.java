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
import fr.nekotine.core.navigation.MovementKeys;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.util.MathUtil;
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
 * nothing of a walk that a new goal makes up for. While the bot flees,
 * {@link ThiefBrain} counts its walks.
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

	/** What the bot is doing. A guard and an entering thief only roam. */
	private sealed interface Activity {
	}

	private record Roaming() implements Activity {
	}

	/**
	 * Standing in the artefact's zone, the walker stopped, until it is captured.
	 */
	private record Stealing(Artefact artefact) implements Activity {
	}

	/**
	 * Walking to an exit.
	 *
	 * @param order
	 *            the exit spots, nearest first from where the thief set off
	 */
	private record Leaving(List<RoamAreas.ExitSpot> order, int index) implements Activity {

		RoamAreas.ExitSpot spot() {
			return order.get(index);
		}

		/** @return the walk to the exit after this one, cycling */
		Leaving next() {
			return new Leaving(order, (index + 1) % order.size());
		}
	}

	/**
	 * Walking on from a fallback spot through its box's face, forward held, the
	 * walker stopped.
	 */
	private record Pushing(Leaving leaving, int ticksLeft) implements Activity {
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

	private Activity activity = new Roaming();

	/**
	 * Where the current walk, or the last one, goes. Kept while stealing: the thief
	 * was on its way there.
	 */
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

	/**
	 * What the bot said of being blocked, if it got nowhere since, or {@code null}.
	 */
	private @Nullable String blockedMessage;

	/** Artefacts given up on, skipped until the thief is out of their zone. */
	private final Set<Artefact> skipped = new HashSet<>();

	/** The exit spots of the round, by exit name; computed when first needed. */
	private @Nullable List<RoamAreas.ExitSpot> exitSpots;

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
		var walkOut = walkOut();
		var message = mode == Mode.ENTERING ? CANNOT_ENTER : BLOCKED;
		if (status == WalkStatus.ARRIVED && walkOut == null) {
			forgetFailures();
		} else if (status == WalkStatus.STUCK && walker.getPath() != null && !message.equals(blockedMessage)) {
			// A walk with no path does not count: its search was too slow, or failed and
			// was logged by the finder
			failedWalks++;
			var exit = walkOut == null ? null : walkOut.spot();
			int limit = walkOut == null ? BLOCKED_WALKS : Math.max(BLOCKED_WALKS, walkOut.order().size());
			var walk = "vers " + (exit == null ? goal.toVector() : "la sortie " + exit.exit()) + ", arrêté en "
					+ player.getLocation().toVector();
			if (failedWalks >= limit) {
				sayBlocked(bot, message,
						"bloqué, " + failedWalks + " trajets de suite sans arriver, le dernier " + walk);
			} else if (exit != null && exit.through() == null && paceUp.noWay()) {
				// An exit with no spot in its box is out of every bot's reach by the map's
				// design (Couloir on Solar Industries): not worth a word each round
				Ioc.resolve(ModuleManager.class).get(Vi6Bots.class).report(bot, EXITS_UNREACHABLE,
						"aucun chemin " + walk + ", essaie la suivante");
			}
		}
		if (mode != Mode.INSIDE) {
			// Whatever the activity: a thief made a guard in mid-round keeps it. Made a
			// thief once more, it stands still if it was walking out: goalMode stays GUARD
			roam(bot, mode, wrapper, map, game);
			return;
		}
		// Before the activity, which may skip one more: that one stays skipped until a
		// later tick finds the thief out of its zone
		skipped.removeIf(a -> !a.getInsideCaptureZone().contains(player));
		switch (activity) {
			case Roaming _ -> roam(bot, mode, wrapper, map, game);
			case Stealing(var artefact) -> steal(bot, artefact, wrapper, map, game);
			case Leaving leaving -> leave(bot, leaving, map);
			case Pushing pushing -> push(bot, pushing, map);
		}
	}

	/**
	 * Walks between the areas. A thief inside first steals the artefact it stands
	 * by, or sets off for an exit once it has stolen and may leave.
	 */
	private void roam(Bot bot, Mode mode, InMapPhasePlayerWrapper wrapper, Vi6Map map, Vi6Game game) {
		var walker = walker(bot);
		var player = bot.player();
		var world = game.getWorld();
		if (mode == Mode.INSIDE) {
			var infiltration = Ioc.resolve(WrappingModule.class)
					.getWrapperOptional(player, InfiltrationPhasePlayerWrapper.class).orElse(null);
			boolean hasStolen = infiltration != null && !infiltration.getStolenArtefacts().isEmpty();
			if (hasStolen && wrapper.canLeaveMap()) {
				if (exitSpots == null) {
					exitSpots = RoamAreas.exitSpots(map, world);
				}
				if (!exitSpots.isEmpty()) {
					var from = player.getLocation();
					var order = new ArrayList<>(exitSpots);
					// Stable sort: equal distances keep the name order
					order.sort(Comparator.comparingDouble(spot -> spot.location().distanceSquared(from)));
					failedWalks = 0;
					walkToExit(walker, new Leaving(order, 0), map);
					status = tickThief(bot, walker);
					return;
				}
			} else if (!hasStolen && wrapper.canCaptureArtefact()) {
				var artefact = stealable(player, map, game);
				if (artefact != null) {
					activity = new Stealing(artefact);
					stopWalk(walker);
					status = null;
					return;
				}
			}
		}
		if (goal == null || status == WalkStatus.ARRIVED || status == WalkStatus.STUCK) {
			if (areas == null) {
				areas = RoamAreas.areas(map, world);
			}
			var next = RoamAreas.pick(areas, goal, random);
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

	/** Stays until the artefact is captured, or gives it up; then roams. */
	private void steal(Bot bot, Artefact artefact, InMapPhasePlayerWrapper wrapper, Vi6Map map, Vi6Game game) {
		if (artefact.isCaptured()) {
			forgetFailures();
		} else if (!artefact.getInsideCaptureZone().contains(bot.player()) || !wrapper.canCaptureArtefact()
				|| guardIn(artefact, game)) {
			skipped.add(artefact);
		} else {
			return;
		}
		activity = new Roaming();
		// As after an arrival at the artefact's area: roaming picks a new goal on this
		// tick, never that area again when there are two or more
		var box = artefact.getBoundingBox();
		var spot = box == null ? null : RoamAreas.standableSpot(game.getWorld(), box);
		if (spot != null) {
			goal = spot;
		}
		status = WalkStatus.ARRIVED;
		roam(bot, Mode.INSIDE, wrapper, map, game);
	}

	/** Walks to the exit, then on through it, or to the next one. */
	private void leave(Bot bot, Leaving leaving, Vi6Map map) {
		var walker = walker(bot);
		var spot = leaving.spot();
		if (status == WalkStatus.ARRIVED && spot.through() != null) {
			// A fallback spot outside the box: walk on through the face it shares with the
			// box, real keys only
			stopWalk(walker);
			bot.setMovement(
					MovementKeys.NONE.withHeading(MathUtil.yaw(spot.through().getBlockX() - spot.location().getBlockX(),
							spot.through().getBlockZ() - spot.location().getBlockZ())).withForward(true));
			activity = new Pushing(leaving, PUSH_THROUGH_TICKS);
			status = null;
			return;
		}
		if (status == WalkStatus.STUCK || status == WalkStatus.ARRIVED) {
			// Arrived and still inside: that spot does not leave, try the next
			walkToExit(walker, leaving.next(), map);
		}
		status = tickThief(bot, walker);
	}

	/**
	 * Holds the keys: the game's move check ends the leave on the step into the
	 * box, and the idle at the brain's next tick releases them. Out of ticks, walks
	 * to the next exit.
	 */
	private void push(Bot bot, Pushing pushing, Vi6Map map) {
		if (pushing.ticksLeft() > 1) {
			activity = new Pushing(pushing.leaving(), pushing.ticksLeft() - 1);
			return;
		}
		bot.setMovement(MovementKeys.NONE);
		walkToExit(walker(bot), pushing.leaving().next(), map);
	}

	/** Says that the bot is blocked, unless it did and got nowhere since. */
	void sayBlocked(Bot bot, String message, String details) {
		if (message.equals(blockedMessage)) {
			return;
		}
		blockedMessage = message;
		failedWalks = 0;
		Ioc.resolve(ModuleManager.class).get(Vi6Bots.class).report(bot, message, details);
	}

	private void forgetFailures() {
		failedWalks = 0;
		blockedMessage = null;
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

	/** Starts, or goes on to the next exit of, the walk out. */
	private void walkToExit(PathWalker walker, Leaving leaving, Vi6Map map) {
		activity = leaving;
		var spot = leaving.spot().location();
		// A fresh walk: walkTo while walking would keep the roaming rule's search
		stopWalk(walker);
		goal = spot;
		goalMode = Mode.INSIDE;
		goalsPicked++;
		status = null;
		walkTo(walker, spot, Vi6PathRules.thiefInside(map, true));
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
		if (activity instanceof Pushing) {
			bot.setMovement(MovementKeys.NONE);
		}
		if (walker != null) {
			stopWalk(walker);
		}
		goal = null;
		goalMode = null;
		status = null;
		activity = new Roaming();
		skipped.clear();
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
		return activity instanceof Stealing(var artefact) ? artefact.getName() : null;
	}

	/** @return whether the thief is walking to an exit, or on through its face */
	public boolean leaving() {
		return walkOut() != null;
	}

	/** @return the walk out, also while pushing, or {@code null} */
	private @Nullable Leaving walkOut() {
		return switch (activity) {
			case Leaving leaving -> leaving;
			case Pushing pushing -> pushing.leaving();
			case Roaming _,Stealing _ -> null;
		};
	}
}
