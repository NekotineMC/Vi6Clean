package fr.nekotine.vi6clean.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;

/**
 * The thief's side of a {@link ChaseBrain}: it flees the guards it sees toward
 * an exit, and roams when there is none. It never attacks and never writes
 * hands.
 *
 * <p>
 * A thief that is {@link InMapState#INSIDE inside}, has not
 * {@link InMapPhasePlayerWrapper#hasLeft() left}, is not fleeing, and whose
 * roaming brain is not {@link RoamingBrain#leaving() leaving}, starts fleeing
 * on a tick where a guard is online, not in spectator mode, in its world,
 * within {@link #FLEE_RANGE} blocks, not hidden from it and in its line of
 * sight. It halts the roaming brain once (any steal ends) and walks, with the
 * roaming brain's walker, to the map's {@link InBoxExits exit spots}, ordered
 * by straight distance from it at flee start (then by exit name), under
 * {@link Vi6PathRules#thiefInside thiefInside(map, canLeaveMap())}: to the
 * first, then, on {@link WalkStatus#STUCK} or {@link WalkStatus#ARRIVED} while
 * still fleeing, to the next, cycling. When
 * {@link InMapPhasePlayerWrapper#canLeaveMap()} changes, the current spot is
 * walked to again under the new rule: a thief that may leave escapes through
 * that exit. With no exit spot, it keeps roaming.
 *
 * <p>
 * It stops fleeing after {@link #CLEAR_TICKS} ticks in a row with no guard in
 * range and sight, when it is no longer inside, and when it is {@link #halt
 * halted}: the walker stops, back at {@link Pace#WALK}, and the roaming brain
 * is halted, so it picks a fresh goal the same tick. While it flees, its walker
 * moves at {@link Pace#FASTEST}, set before the first flee walk; a body that
 * cannot sprint (an asthmatic thief out of food) walks, as the walker falls
 * back. A thief that only roams, a leaving one included, walks, unless its goal
 * is reached only at {@link Pace#FASTEST} ({@link RoamingBrain}). An
 * {@link InMapState#ENTERING entering} thief only roams.
 *
 * <p>
 * It says that it is blocked, as a roaming bot does ({@link RoamingBrain}),
 * when its flights get it nowhere: as many walks in a row as there are exits,
 * {@link RoamingBrain#BLOCKED_WALKS} at least, ended short of theirs and it is
 * still within {@link #STUCK_RANGE} blocks of where the first one ended. The
 * walks alone say nothing: every exit is refused to a thief that may not leave.
 */
public final class ThiefBrain {

	/** How far a thief sees a guard to flee it, in blocks. */
	public static final double FLEE_RANGE = 12;

	/**
	 * Ticks in a row with no guard in range and sight before a thief stops fleeing.
	 */
	public static final int CLEAR_TICKS = 60;

	/**
	 * How far from where its first failed flight ended a thief still counts as
	 * getting nowhere, in blocks. On Solar Industries, in the three pockets no
	 * exit's way starts from, the flights to the five exits end within 5 blocks of
	 * each other; from the 100 other areas they end over 100 blocks apart.
	 */
	private static final double STUCK_RANGE = 6;

	private final PathFinder finder;

	private final RoamingBrain roaming;

	private final InBoxExits exits;

	/**
	 * The {@link InBoxExits exit spots} the thief flees to, nearest first, or
	 * {@code null} when not fleeing.
	 */
	private @Nullable List<RoamAreas.ExitSpot> fleeOrder;

	private int fleeIndex;

	/** The {@code canLeaveMap()} the current flee walk was searched under. */
	private boolean fleeCanLeave;

	/** The walker's status at the last flee tick, or {@code null}. */
	private @Nullable WalkStatus fleeStatus;

	private int clearTicks;

	/** Where the first of the {@link #stuckWalks} ended, or {@code null}. */
	private @Nullable Vector stuckAt;

	/** Flights ended short of their exit since the thief got to where it is. */
	private int stuckWalks;

	ThiefBrain(PathFinder finder, RoamingBrain roaming, InBoxExits exits) {
		this.finder = finder;
		this.roaming = roaming;
		this.exits = exits;
	}

	/** Flees, or roams, for a thief in the map's world. */
	void tick(Bot bot, Vi6Game game, Vi6Map map, World world) {
		var wrapper = Ioc.resolve(WrappingModule.class).getWrapperOptional(bot.player(), InMapPhasePlayerWrapper.class)
				.orElse(null);
		var at = bot.player().getLocation().toVector();
		boolean inside = wrapper != null && wrapper.getState() == InMapState.INSIDE && !wrapper.hasLeft();
		if (!inside || stuckAt != null && stuckAt.distance(at) > STUCK_RANGE) {
			stuckAt = null;
			stuckWalks = 0;
		}
		if (!inside) {
			halt(bot);
			roaming.tick(bot);
			return;
		}
		boolean seen = guardInSight(bot, game, world);
		if (fleeOrder != null) {
			if (seen) {
				clearTicks = 0;
			} else if (++clearTicks >= CLEAR_TICKS) {
				halt(bot);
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
		if (fleeStatus == WalkStatus.STUCK && roaming.walker(bot).getPath() != null) {
			// A walk with no path does not count: its search was too slow
			if (stuckAt == null) {
				stuckAt = at;
			}
			stuckWalks++;
			if (stuckWalks >= Math.max(RoamingBrain.BLOCKED_WALKS, order.size())) {
				roaming.sayBlocked(bot, RoamingBrain.BLOCKED,
						"bloqué en fuyant, " + stuckWalks + " trajets de suite sans avancer, le dernier vers la sortie "
								+ order.get(fleeIndex).exit() + ", arrêté en " + at);
				stuckAt = null;
				stuckWalks = 0;
			}
		}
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
		var spots = exits.spots(map, world);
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
	void halt(Bot bot) {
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
}
