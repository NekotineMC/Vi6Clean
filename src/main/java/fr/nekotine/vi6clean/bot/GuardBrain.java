package fr.nekotine.vi6clean.bot;

import java.util.ArrayList;
import java.util.Comparator;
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
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;

/**
 * The guard's side of a {@link ChaseBrain}: it chases, fights and searches the
 * thieves it sees, and roams when there is none.
 *
 * <p>
 * A guard that is not fighting looks, each tick, for thieves that are
 * {@link InMapState#INSIDE inside}, not in spectator mode, have not
 * {@link InMapPhasePlayerWrapper#hasLeft() left}, are in its world, within
 * {@link #ENGAGE_RANGE} blocks, not hidden from it ({@link Player#canSee}, e.g.
 * invisible) and in its line of sight. With one or more, it draws one (sorted
 * by name) from the roaming random source, halts the roaming brain, selects
 * hotbar slot {@value #WEAPON_SLOT} (the guard kit's sword) at
 * {@link ControlPriority#BRAIN} priority and engages a {@link MeleeController}
 * on it, under {@link Vi6PathRules#guard}, standoff 0 and
 * {@link MeleePositioning#cutRetreat cut retreat}. From that tick until it
 * disengages, searching included, the walker moves at {@link Pace#FASTEST}
 * (sprinting, and sprint-jumping where it pays, while the body can sprint); the
 * controller's and the search's walks use that pace. The retreat point is the
 * {@link InBoxExits exit spot} nearest the thief by straight distance, then by
 * name: one a fleeing thief may walk to. It is re-picked each tick; the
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
 * has left, quits or is no longer a thief, and when it stays out of range or
 * sight for {@link #LOSE_TICKS} ticks in a row. It also disengages when its
 * {@link ChaseBrain} ends it: no longer a guard in play, or halted. It roams at
 * {@link Pace#FASTEST} too ({@link RoamingBrain}).
 *
 * <p>
 * A guard that sees its target but cannot reach it (on top of a pillar, say)
 * drops it: after {@link #UNREACHABLE_TICKS} fight ticks with the target in
 * range and sight, the body unable to hit it (by the {@link MeleeController}'s
 * rule: the target's box farther than the body's entity reach minus
 * {@value MeleeController#REACH_MARGIN} block from its eye, or out of its line
 * of sight) and no way to it (the walker {@link WalkStatus#STUCK}, or walking a
 * path that ends short of its goal), it disengages as above and does not pick
 * that thief for the {@link #IGNORE_TICKS} ticks after the drop, while it
 * roams; it may pick another. The count starts again on a tick where the body
 * can hit or walks a path that gets there. It holds, neither growing nor reset,
 * while the walker waits for a path and while the target is out of range or
 * sight, so a thief that paces on a roof or steps in and out of sight is
 * dropped too. {@link #halt} forgets the ignored thief.
 */
public final class GuardBrain {

	/** How far a guard sees a thief to engage it, and keeps it, in blocks. */
	public static final double ENGAGE_RANGE = 12;

	/** Ticks in a row out of range or sight before a guard gives up its target. */
	public static final int LOSE_TICKS = 60;

	/** The hotbar slot a guard fights with: the guard kit's sword. */
	public static final int WEAPON_SLOT = 0;

	/** Fight ticks a guard sees its target with no way to it before it drops it. */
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

	private final InBoxExits exits;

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

	/** In-sight fight ticks since the body could last hit or had a way there. */
	private int unreachableTicks;

	/** The thief dropped as unreachable, not picked, or {@code null}. */
	private @Nullable Player ignored;

	/** The last tick on which {@link #ignored} is not picked. */
	private long ignoredUntil;

	GuardBrain(RandomGenerator random, PathFinder finder, RoamingBrain roaming, InBoxExits exits) {
		this.random = random;
		this.finder = finder;
		this.roaming = roaming;
		this.exits = exits;
	}

	/**
	 * Chases, or roams, for a guard in play.
	 *
	 * @param now
	 *            the ticks its {@link ChaseBrain} has run, those where the bot is
	 *            no guard included
	 */
	void tick(Bot bot, Vi6Game game, Vi6Map map, World world, long now) {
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
			var picked = pick(bot, game, world, now);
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
				var path = walker.getPath();
				boolean onItsWay = status != WalkStatus.STUCK && path != null && path.canReachFinalPoint();
				if (canHit(bot, current) || onItsWay) {
					unreachableTicks = 0;
				} else if (status == WalkStatus.STUCK || path != null) {
					unreachableTicks++;
				}
				if (unreachableTicks < UNREACHABLE_TICKS) {
					return;
				}
				// Seen but out of reach: drop it, and do not pick it again at once
				ignored = current;
				ignoredUntil = now + IGNORE_TICKS;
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
	private @Nullable Player pick(Bot bot, Vi6Game game, World world, long now) {
		var candidates = new ArrayList<Player>();
		for (var thief : game.getThiefs()) {
			if ((now > ignoredUntil || !thief.equals(ignored)) && chaseable(thief, game, world)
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

	private @Nullable Location nearestExitSpot(Location from, Vi6Map map, World world) {
		Location nearest = null;
		double best = Double.POSITIVE_INFINITY;
		// Strictly closer only: equal distances keep the name order
		for (var spot : exits.spots(map, world)) {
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
	void disengage(Bot bot) {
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

	/** Stops fighting, and forgets the thief dropped as unreachable. */
	void halt(Bot bot) {
		ignored = null;
		disengage(bot);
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
