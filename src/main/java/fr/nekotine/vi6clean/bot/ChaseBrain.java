package fr.nekotine.vi6clean.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.combat.MeleeController;
import fr.nekotine.core.combat.MeleePositioning;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.ControlPriority;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;

/**
 * The in-map brain of a bot that fights: it roams with its own
 * {@link RoamingBrain}, a guard chases the thieves it meets and a thief flees
 * the guards it meets.
 *
 * <p>
 * A guard in play (on the guard team, not in spectator mode, in the game's
 * world, during a map phase) that is not fighting looks, each tick, for thieves
 * that are {@link InMapState#INSIDE inside}, not in spectator mode, have not
 * {@link InMapPhasePlayerWrapper#hasLeft() left}, are in its world, within
 * {@link #ENGAGE_RANGE} blocks, not hidden from it ({@link Player#canSee}, e.g.
 * invisible) and in its line of sight. With one or more, it draws one (sorted
 * by name) from the roaming random source, halts its roaming brain, selects
 * hotbar slot {@value #WEAPON_SLOT} (the guard kit's sword) at
 * {@link ControlPriority#BRAIN} priority and engages a {@link MeleeController}
 * on it, under {@link Vi6PathRules#guard}, standoff 0 and
 * {@link MeleePositioning#cutRetreat cut retreat}. From that tick until it
 * disengages, searching included, the walker moves at {@link Pace#FASTEST}
 * (sprinting, and sprint-jumping where it pays, while the body can sprint); the
 * controller's and the search's walks use that pace. The retreat point is the
 * {@link RoamAreas#exitSpots exit spot} of the exit nearest the thief by
 * straight distance, then by name, among the {@link #inBoxSpots in-box} ones
 * only: an exit with no in-box spot is skipped, fallback spots included, as for
 * a fleeing thief (Story 7.16 review T15). It is re-picked each tick; the
 * positioning is replaced only when that spot changes. A map with no such spot
 * falls back to {@link MeleePositioning#closeIn() close in}.
 *
 * <p>
 * While the target is out of range or sight, the guard searches: the
 * controller, which aims and positions on the live target, is not ticked, and
 * the guard keeps walking to the goal the controller gave from where it last
 * saw the target, then, once its walker stops, to that point under
 * {@link Vi6PathRules#guard}: to the {@link RoamAreas#standableBelow standable
 * feet block below it} (within {@value RoamAreas#SNAP_DEPTH} blocks, the
 * point's column first, then the columns a player's box there overlaps), or to
 * the point itself with none, so a thief lost mid-air is searched on the floor
 * below; it looks at the point itself ({@value #BOX_CENTRE} block above the
 * feet) at {@link ControlPriority#BRAIN} priority. Seen again, the controller
 * fights it again with the same positioning. It disengages, and roams again
 * with a fresh goal from the same tick, when the target dies, turns spectator,
 * has left, quits or is no longer a thief, when it stays out of range or sight
 * for {@link #LOSE_TICKS} ticks in a row, when the guard is no longer in play,
 * and when the brain is {@link #halt halted} (e.g. the phase ends). It roams at
 * {@link Pace#FASTEST} too ({@link RoamingBrain}); halted, its walker is back
 * at {@link Pace#WALK}. A bot out of play only delegates to its roaming brain.
 *
 * <p>
 * A guard that sees its target but cannot reach it (on top of a pillar, say)
 * drops it: after {@link #UNREACHABLE_TICKS} fight ticks in a row with the
 * target in range and sight, the body unable to hit it (by the
 * {@link MeleeController}'s rule: the target's box farther than the body's
 * entity reach minus {@value MeleeController#REACH_MARGIN} block from its eye,
 * or out of its line of sight) and the walker status, after its tick,
 * {@link WalkStatus#STUCK}, it disengages as above and does not pick that thief
 * for the {@link #IGNORE_TICKS} ticks after the drop, while it roams; it may
 * pick another. The count holds, neither growing nor reset, on a tick where the
 * body cannot hit and the walker waits for a path ({@link WalkStatus#WALKING}
 * with no path yet, as the controller restarts a stuck walker every
 * {@value MeleeController#RETRY_TICKS} ticks), and starts again on any other
 * tick: one where the body can hit, and one out of sight, as a target lost from
 * sight is given up only after {@link #LOSE_TICKS}. {@link #halt} forgets the
 * ignored thief.
 *
 * <p>
 * A thief in play (on the thief team, not in spectator mode, in the game's
 * world, {@link InMapState#INSIDE inside} and not
 * {@link InMapPhasePlayerWrapper#hasLeft() left}, during a map phase) that is
 * not fleeing, and whose roaming brain is not {@link RoamingBrain#leaving()
 * leaving}, starts fleeing on a tick where a guard is online, not in spectator
 * mode, in its world, within {@link #FLEE_RANGE} blocks, not hidden from it and
 * in its line of sight. It halts its roaming brain once (any steal ends) and
 * walks, with the roaming brain's walker, to the map's {@link #inBoxSpots
 * in-box exit spots} (an exit with only a fallback spot outside its box is
 * skipped with the exits that have no spot at all: this brain stops where it
 * walks, and never walks a fallback on through the box's face the way
 * {@link RoamingBrain} pushes it, Story 7.16 review T15), ordered by straight
 * distance from it at flee start (then by exit name), under
 * {@link Vi6PathRules#thiefInside thiefInside(map, canLeaveMap())}: to the
 * first, then, on {@link WalkStatus#STUCK} or {@link WalkStatus#ARRIVED} while
 * still fleeing, to the next, cycling. When
 * {@link InMapPhasePlayerWrapper#canLeaveMap()} changes, the current spot is
 * walked to again under the new rule: a thief that may leave escapes through
 * that exit. With no exit spot, it keeps roaming. It stops fleeing after
 * {@link #CLEAR_TICKS} ticks in a row with no guard in range and sight, when it
 * is no longer in play, and when the brain is {@link #halt halted}: the walker
 * stops, back at {@link Pace#WALK}, and the roaming brain is halted, so it
 * picks a fresh goal the same tick. While it flees, its walker moves at
 * {@link Pace#FASTEST}, set before the first flee walk; a body that cannot
 * sprint (an asthmatic thief out of food) walks, as the walker falls back. A
 * thief that only roams, a leaving one included, walks, unless its goal is
 * reached only at {@link Pace#FASTEST} ({@link RoamingBrain}). A thief never
 * attacks and never writes hands; an {@link InMapState#ENTERING entering} thief
 * only roams.
 *
 * <p>
 * State is read only through Vi6's public API; the bot acts only through the
 * roaming brain's walker, the melee controller and its
 * {@link ControlPriority#BRAIN} controls. Exceptions propagate. One instance
 * per bot, never shared.
 */
public class ChaseBrain implements BotBrain {

	/** How far a guard sees a thief to engage it, and keeps it, in blocks. */
	public static final double ENGAGE_RANGE = 12;

	/** Ticks in a row out of range or sight before a guard gives up its target. */
	public static final int LOSE_TICKS = 60;

	/** The hotbar slot a guard fights with: the guard kit's sword. */
	public static final int WEAPON_SLOT = 0;

	/** How far a thief sees a guard to flee it, in blocks. */
	public static final double FLEE_RANGE = 12;

	/**
	 * Ticks in a row with no guard in range and sight before a thief stops fleeing.
	 */
	public static final int CLEAR_TICKS = 60;

	/**
	 * Fight ticks in a row a guard sees its target while its walker is stuck before
	 * it drops that target.
	 */
	public static final int UNREACHABLE_TICKS = 100;

	/** Ticks a guard does not pick a thief it dropped as unreachable. */
	public static final int IGNORE_TICKS = 200;

	/**
	 * Half the width of a player's box, in blocks: the footprint a searching guard
	 * snaps the last seen point's floor by.
	 */
	private static final double HALF_WIDTH = 0.3;

	/**
	 * How high above the feet a searching guard looks: the centre of a standing
	 * player's box, in blocks.
	 */
	public static final double BOX_CENTRE = 0.9;

	private final RandomGenerator random;

	private final PathFinder finder;

	private final RoamingBrain roaming;

	/** The controller of the current fight, or {@code null} when not fighting. */
	private @Nullable MeleeController melee;

	private @Nullable Player target;

	/** The retreat point the positioning cuts, or {@code null}. */
	private @Nullable Location retreat;

	/** Where the guard last saw its target, or {@code null} when not fighting. */
	private @Nullable Location lastSeen;

	private int lostTicks;

	/** Whether the guard searches its target, out of its sight. */
	private boolean searching;

	/** Whether the searching guard was sent to {@link #lastSeen} itself. */
	private boolean walkedToSeen;

	/**
	 * In-sight fight ticks in a row the walker was stuck and the body could not
	 * hit.
	 */
	private int unreachableTicks;

	/** The thief dropped as unreachable, not picked, or {@code null}. */
	private @Nullable Player ignored;

	/** Ticks this brain has run, the current one included. */
	private long ticks;

	/** The last tick on which {@link #ignored} is not picked. */
	private long ignoredUntil;

	/** The map whose exit spots are cached, or {@code null}. */
	private @Nullable Vi6Map exitsOf;

	/**
	 * The {@link #inBoxSpots in-box} exit spots of {@link #exitsOf}, by exit name.
	 */
	private List<RoamAreas.ExitSpot> exitSpots = List.of();

	/**
	 * The {@link #inBoxSpots in-box} exit spots a thief flees to, nearest first, or
	 * {@code null} when not fleeing.
	 */
	private @Nullable List<RoamAreas.ExitSpot> fleeOrder;

	private int fleeIndex;

	/** The {@code canLeaveMap()} the current flee walk was searched under. */
	private boolean fleeCanLeave;

	/** The walker's status at the last flee tick, or {@code null}. */
	private @Nullable WalkStatus fleeStatus;

	private int clearTicks;

	/**
	 * @param random
	 *            the roaming random source, shared with the other bots: area and
	 *            target picks
	 * @param finder
	 *            the path finder, may be shared by every bot
	 */
	public ChaseBrain(RandomGenerator random, PathFinder finder) {
		this.random = Objects.requireNonNull(random, "random");
		this.finder = Objects.requireNonNull(finder, "finder");
		this.roaming = new RoamingBrain(random, finder);
	}

	@Override
	public void tick(Bot bot) {
		ticks++;
		var player = bot.player();
		var game = Ioc.resolve(Vi6Game.class);
		var inMap = game.getPhaseMachine().getPhase(Vi6PhaseInMap.class);
		var world = game.getWorld();
		if (inMap != null && game.getThiefs().contains(player) && player.getGameMode() != GameMode.SPECTATOR
				&& world.equals(player.getWorld())) {
			disengage(bot);
			thief(bot, game, inMap.getMap(), world);
			return;
		}
		endFlee(bot);
		if (inMap == null || !game.getGuards().contains(player) || player.getGameMode() == GameMode.SPECTATOR
				|| !world.equals(player.getWorld())) {
			disengage(bot);
			roaming.tick(bot);
			return;
		}
		var map = inMap.getMap();
		if (target != null) {
			var current = target;
			if (!chaseable(current, game, world)) {
				disengage(bot);
			} else if (inSight(bot, current)) {
				lostTicks = 0;
				lastSeen = current.getLocation();
			} else if (++lostTicks >= LOSE_TICKS) {
				disengage(bot);
			}
		}
		if (target == null) {
			var picked = pick(bot, game, world);
			if (picked != null) {
				engage(bot, picked, map);
			}
		}
		var controller = melee;
		var current = target;
		if (controller != null && current != null) {
			if (lostTicks > 0) {
				search(bot, map);
				return;
			}
			if (searching) {
				// Seen again: the controller gives the walker a goal from this tick
				searching = false;
				walkedToSeen = false;
				controller.engage(current);
			}
			updateRetreat(controller, current, map, world);
			controller.tick();
			if (controller.isEngaged()) {
				var walker = roaming.walker(bot);
				var status = walker.tick();
				if (canHit(bot, current)) {
					unreachableTicks = 0;
				} else if (status == WalkStatus.STUCK) {
					unreachableTicks++;
				} else if (status != WalkStatus.WALKING || walker.getPath() != null) {
					unreachableTicks = 0;
				}
				if (unreachableTicks < UNREACHABLE_TICKS) {
					return;
				}
				// Seen but out of reach: drop it, and do not pick it again at once
				ignored = current;
				ignoredUntil = ticks + IGNORE_TICKS;
				disengage(bot);
				roaming.tick(bot);
				return;
			}
			// The controller dropped a dead or invalid target
			disengage(bot);
		}
		roaming.tick(bot);
	}

	/**
	 * A tick with the target out of sight: the controller, which aims and positions
	 * on the live target, is not ticked. A walking guard keeps the goal the
	 * controller gave it from where it last saw the target; once its walker stops,
	 * it walks to the standable block below that point (or the point itself), once
	 * per loss. It looks at the point.
	 */
	private void search(Bot bot, Vi6Map map) {
		var seen = Objects.requireNonNull(lastSeen, "lastSeen");
		var walker = roaming.walker(bot);
		searching = true;
		unreachableTicks = 0;
		// Re-goaling a walking guard on every sight flicker loses ground in a chase
		if (!walkedToSeen && walker.getStatus() != WalkStatus.WALKING) {
			walkedToSeen = true;
			// A thief seen mid-air: search the floor below, not a point no path reaches
			var floor = RoamAreas.standableBelow(seen, HALF_WIDTH);
			walker.walkTo(floor != null ? floor : seen, finder, Vi6PathRules.guard(map));
		}
		look(bot, seen);
		walker.tick();
	}

	/**
	 * Looks, at {@link ControlPriority#BRAIN} priority, at the centre of a standing
	 * player's box at {@code feet}.
	 */
	private static void look(Bot bot, Location feet) {
		var eye = bot.player().getEyeLocation();
		double dx = feet.getX() - eye.getX();
		double dy = feet.getY() + BOX_CENTRE - eye.getY();
		double dz = feet.getZ() - eye.getZ();
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		if (horizontal < 1e-6) {
			return;
		}
		// + 0f turns -0.0 into 0.0
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)) + 0f;
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal)) + 0f;
		bot.body().controls(ControlPriority.BRAIN).setLook(yaw, Math.clamp(pitch, -90f, 90f));
	}

	/** Flees, or roams, for a bot on the thief team, in the map's world. */
	private void thief(Bot bot, Vi6Game game, Vi6Map map, World world) {
		var wrapper = Ioc.resolve(WrappingModule.class).getWrapperOptional(bot.player(), InMapPhasePlayerWrapper.class)
				.orElse(null);
		if (wrapper == null || wrapper.getState() != InMapState.INSIDE || wrapper.hasLeft()) {
			endFlee(bot);
			roaming.tick(bot);
			return;
		}
		boolean seen = guardInSight(bot, game, world);
		if (fleeOrder != null) {
			if (seen) {
				clearTicks = 0;
			} else if (++clearTicks >= CLEAR_TICKS) {
				endFlee(bot);
			}
		} else if (seen && !roaming.leaving()) {
			startFlee(bot, map, world, wrapper.canLeaveMap());
		}
		var order = fleeOrder;
		if (order == null) {
			roaming.tick(bot);
			return;
		}
		boolean canLeave = wrapper.canLeaveMap();
		if (fleeStatus == WalkStatus.STUCK || fleeStatus == WalkStatus.ARRIVED) {
			// Arrived and still inside, or no way there: the next exit
			fleeIndex = (fleeIndex + 1) % order.size();
			walkFlee(bot, map, canLeave);
		} else if (canLeave != fleeCanLeave) {
			walkFlee(bot, map, canLeave);
		}
		fleeStatus = roaming.walker(bot).tick();
	}

	/**
	 * @return whether a guard in play is within {@link #FLEE_RANGE} blocks of the
	 *         bot and in its line of sight
	 */
	private static boolean guardInSight(Bot bot, Vi6Game game, World world) {
		var player = bot.player();
		var from = player.getLocation();
		for (var guard : game.getGuards()) {
			if (guard.isOnline() && guard.getGameMode() != GameMode.SPECTATOR && world.equals(guard.getWorld())
					&& from.distanceSquared(guard.getLocation()) <= FLEE_RANGE * FLEE_RANGE && player.canSee(guard)
					&& bot.body().hasLineOfSight(guard)) {
				return true;
			}
		}
		return false;
	}

	/** Starts fleeing to the nearest exit spot, if the map has one. */
	private void startFlee(Bot bot, Vi6Map map, World world, boolean canLeave) {
		var spots = exitSpots(map, world);
		if (spots.isEmpty()) {
			return;
		}
		var from = bot.player().getLocation();
		var order = new ArrayList<>(spots);
		// Stable sort: equal distances keep the name order
		order.sort(Comparator.comparingDouble(spot -> spot.location().distanceSquared(from)));
		roaming.halt(bot);
		fleeOrder = List.copyOf(order);
		fleeIndex = 0;
		clearTicks = 0;
		// Before the first flee walk: its search is already fastest
		roaming.walker(bot).setPace(Pace.FASTEST);
		walkFlee(bot, map, canLeave);
	}

	/** Walks to the current flee spot, under {@code canLeave}'s rule. */
	private void walkFlee(Bot bot, Vi6Map map, boolean canLeave) {
		var spot = Objects.requireNonNull(fleeOrder).get(fleeIndex).location();
		// A fresh walk: walkTo while walking would keep the old rule's search
		var walker = roaming.walker(bot);
		walker.stop();
		fleeCanLeave = canLeave;
		fleeStatus = null;
		walker.walkTo(spot, finder, Vi6PathRules.thiefInside(map, canLeave));
	}

	/**
	 * Stops fleeing, if fleeing: the walker stops, roaming picks a new goal at its
	 * next tick.
	 */
	private void endFlee(Bot bot) {
		if (fleeOrder == null) {
			return;
		}
		fleeOrder = null;
		fleeIndex = 0;
		fleeStatus = null;
		clearTicks = 0;
		var walker = roaming.walker(bot);
		walker.stop();
		walker.setPace(Pace.WALK);
		roaming.halt(bot);
	}

	/** @return whether {@code thief} may still be chased */
	private static boolean chaseable(Player thief, Vi6Game game, World world) {
		if (!thief.isOnline() || !game.getThiefs().contains(thief) || thief.getGameMode() == GameMode.SPECTATOR
				|| !world.equals(thief.getWorld())) {
			return false;
		}
		var wrapper = Ioc.resolve(WrappingModule.class).getWrapperOptional(thief, InMapPhasePlayerWrapper.class)
				.orElse(null);
		return wrapper != null && wrapper.getState() == InMapState.INSIDE && !wrapper.hasLeft();
	}

	private static boolean inSight(Bot bot, Player thief) {
		var player = bot.player();
		return player.getLocation().distanceSquared(thief.getLocation()) <= ENGAGE_RANGE * ENGAGE_RANGE
				&& player.canSee(thief) && bot.body().hasLineOfSight(thief);
	}

	/**
	 * @return whether the body could hit {@code thief} now, by the
	 *         {@link MeleeController}'s rule: its box within the body's entity
	 *         reach minus {@value MeleeController#REACH_MARGIN} block of the eye,
	 *         and in the body's line of sight
	 */
	private static boolean canHit(Bot bot, Player thief) {
		var body = bot.body();
		var eye = body.getEyeLocation();
		var box = thief.getBoundingBox();
		double dx = Math.max(Math.max(box.getMinX() - eye.getX(), 0), eye.getX() - box.getMaxX());
		double dy = Math.max(Math.max(box.getMinY() - eye.getY(), 0), eye.getY() - box.getMaxY());
		double dz = Math.max(Math.max(box.getMinZ() - eye.getZ(), 0), eye.getZ() - box.getMaxZ());
		return Math.sqrt(dx * dx + dy * dy + dz * dz) <= body.getEntityReach() - MeleeController.REACH_MARGIN
				&& body.hasLineOfSight(thief);
	}

	/**
	 * @return a thief drawn among the chaseable ones in sight, but the ignored one,
	 *         or {@code null}
	 */
	private @Nullable Player pick(Bot bot, Vi6Game game, World world) {
		var candidates = new ArrayList<Player>();
		for (var thief : game.getThiefs()) {
			if ((ticks > ignoredUntil || !thief.equals(ignored)) && chaseable(thief, game, world)
					&& inSight(bot, thief)) {
				candidates.add(thief);
			}
		}
		if (candidates.isEmpty()) {
			return null;
		}
		candidates.sort(Comparator.comparing(Player::getName));
		return candidates.get(random.nextInt(candidates.size()));
	}

	private void engage(Bot bot, Player thief, Vi6Map map) {
		roaming.halt(bot);
		bot.body().controls(ControlPriority.BRAIN).setSlot(WEAPON_SLOT);
		var walker = roaming.walker(bot);
		// Before the controller's first goal: its first search is already fastest
		walker.setPace(Pace.FASTEST);
		var controller = new MeleeController(bot.body(), walker, finder, Vi6PathRules.guard(map));
		controller.setStandoff(0);
		controller.engage(thief);
		melee = controller;
		target = thief;
		retreat = null;
		lastSeen = thief.getLocation();
		lostTicks = 0;
		searching = false;
		walkedToSeen = false;
		unreachableTicks = 0;
	}

	/** Cuts the retreat to the exit nearest the target, if it changed. */
	private void updateRetreat(MeleeController controller, Player thief, Vi6Map map, World world) {
		var spot = nearestExitSpot(thief.getLocation(), map, world);
		if (spot == null) {
			// No exit: the controller closes in, its default
			if (retreat != null) {
				retreat = null;
				controller.setPositioning(MeleePositioning.closeIn());
			}
			return;
		}
		if (!spot.equals(retreat)) {
			retreat = spot;
			controller.setPositioning(MeleePositioning.cutRetreat(spot));
		}
	}

	/**
	 * @return the {@link #inBoxSpots in-box} {@link RoamAreas#exitSpots exit spots}
	 *         of {@code map}, by exit name, cached per map: the guard cuts toward
	 *         the spots a fleeing thief walks to
	 */
	private List<RoamAreas.ExitSpot> exitSpots(Vi6Map map, World world) {
		if (exitsOf != map) {
			exitSpots = inBoxSpots(RoamAreas.exitSpots(map, world));
			exitsOf = map;
		}
		return exitSpots;
	}

	/**
	 * The {@code spots} a chase bot may walk to and stop on: those in an exit box's
	 * own cell, with no {@link RoamAreas.ExitSpot#through() walk-on} cell. A
	 * fallback spot lies outside the box, and this brain only walks to its spots
	 * and stops: it never holds the forward key through the box's face the way
	 * {@link RoamingBrain} pushes over one. A fleeing thief would spend a STUCK
	 * walk against Couloir's wall-top spot, where no path climbs, and a guard would
	 * cut its retreat toward a spot no fleeing thief walks to; skipping the
	 * fallbacks restores the pre-C1 behaviour, where Couloir had no spot at all
	 * (Story 7.16 review T15).
	 *
	 * @return {@code spots} without the fallbacks, in their order
	 */
	static List<RoamAreas.ExitSpot> inBoxSpots(List<RoamAreas.ExitSpot> spots) {
		return spots.stream().filter(spot -> spot.through() == null).toList();
	}

	private @Nullable Location nearestExitSpot(Location from, Vi6Map map, World world) {
		Location nearest = null;
		double best = Double.POSITIVE_INFINITY;
		// Strictly closer only: equal distances keep the name order
		for (var spot : exitSpots(map, world)) {
			var location = spot.location();
			double d = location.distanceSquared(from);
			if (d < best) {
				best = d;
				nearest = location;
			}
		}
		return nearest;
	}

	/**
	 * Stops fighting, if fighting: the walker stops, roaming picks a new goal and
	 * sets its pace.
	 */
	private void disengage(Bot bot) {
		if (melee != null) {
			melee.disengage();
			// For a guard turned thief in a fight: a thief's walks start at this pace
			roaming.walker(bot).setPace(Pace.WALK);
		}
		melee = null;
		target = null;
		retreat = null;
		lastSeen = null;
		lostTicks = 0;
		searching = false;
		walkedToSeen = false;
		unreachableTicks = 0;
	}

	@Override
	public void halt(Bot bot) {
		ignored = null;
		disengage(bot);
		endFlee(bot);
		roaming.halt(bot);
	}

	/** @return whether the thief is fleeing a guard */
	public boolean fleeing() {
		return fleeOrder != null;
	}

	/**
	 * @return a copy of the exit spot the fleeing thief walks to, or {@code null}
	 *         when not fleeing
	 */
	public @Nullable Location fleeGoal() {
		var order = fleeOrder;
		return order == null ? null : order.get(fleeIndex).location().clone();
	}

	/** @return the roaming brain this brain wraps */
	public RoamingBrain roaming() {
		return roaming;
	}

	/** @return the thief being chased, or {@code null} */
	public @Nullable Player target() {
		return target;
	}

	/**
	 * @return a copy of the retreat point the guard cuts, or {@code null} when not
	 *         fighting or closing in
	 */
	public @Nullable Location retreat() {
		return retreat == null ? null : retreat.clone();
	}

	/**
	 * @return a copy of where the guard last saw its target, or {@code null} when
	 *         not fighting
	 */
	public @Nullable Location lastSeen() {
		return lastSeen == null ? null : lastSeen.clone();
	}

	/**
	 * @return whether the guard's target is out of its sight, so that it searches
	 *         the {@link #lastSeen() last seen point}
	 */
	public boolean targetLost() {
		return target != null && lostTicks > 0;
	}
}
