package fr.nekotine.vi6clean.bot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.wrapper.WrappingModule;
import fr.nekotine.vi6clean.constant.InMapState;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;
import fr.nekotine.vi6clean.map.Vi6Map;
import fr.nekotine.vi6clean.wrapper.InMapPhasePlayerWrapper;

/**
 * The in-map brain of a bot that fights: it roams with its own
 * {@link RoamingBrain}, and a guard chases the thieves it meets.
 *
 * <p>
 * A guard in play (on the guard team, not in spectator mode, in the game's
 * world, during a map phase) that is not fighting looks, each tick, for thieves
 * that are {@link InMapState#INSIDE inside}, not in spectator mode, have not
 * {@link InMapPhasePlayerWrapper#hasLeft() left}, are in its world, within
 * {@link #ENGAGE_RANGE} blocks and in its line of sight. With one or more, it
 * draws one (sorted by name) from the roaming random source, halts its roaming
 * brain, selects hotbar slot {@value #WEAPON_SLOT} (the guard kit's sword) at
 * {@link ControlPriority#BRAIN} priority and engages a {@link MeleeController}
 * on it, under {@link Vi6PathRules#guard}, standoff 0 and
 * {@link MeleePositioning#cutRetreat cut retreat}. The retreat point is the
 * {@link RoamAreas#standableSpot standable spot} (the box centre without one)
 * of the exit nearest the thief by straight distance, then by name, re-picked
 * each tick; the positioning is replaced only when that spot changes. A map
 * with no exit falls back to {@link MeleePositioning#closeIn() close in}.
 *
 * <p>
 * It disengages, and roams again with a fresh goal from the same tick, when the
 * target dies, turns spectator, has left, quits or is no longer a thief, when
 * it stays out of range or sight for {@link #LOSE_TICKS} ticks in a row, when
 * the guard is no longer in play, and when the brain is {@link #halt halted}
 * (e.g. the phase ends). A thief, or a bot out of play, only delegates to its
 * roaming brain.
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

	private final RandomGenerator random;

	private final PathFinder finder;

	private final RoamingBrain roaming;

	/** The controller of the current fight, or {@code null} when not fighting. */
	private @Nullable MeleeController melee;

	private @Nullable Player target;

	/** The retreat point the positioning cuts, or {@code null}. */
	private @Nullable Location retreat;

	private int lostTicks;

	/** The map whose exit spots are cached, or {@code null}. */
	private @Nullable Vi6Map exitsOf;

	/** The exit spots of {@link #exitsOf}, sorted by exit name. */
	private List<Location> exitSpots = List.of();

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
		var player = bot.player();
		var game = Ioc.resolve(Vi6Game.class);
		var inMap = game.getPhaseMachine().getPhase(Vi6PhaseInMap.class);
		var world = game.getWorld();
		if (inMap == null || !game.getGuards().contains(player) || player.getGameMode() == GameMode.SPECTATOR
				|| !world.equals(player.getWorld())) {
			disengage();
			roaming.tick(bot);
			return;
		}
		var map = inMap.getMap();
		if (target != null) {
			var current = target;
			if (!chaseable(current, game, world)) {
				disengage();
			} else if (inSight(bot, current)) {
				lostTicks = 0;
			} else if (++lostTicks >= LOSE_TICKS) {
				disengage();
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
			updateRetreat(controller, current, map, world);
			controller.tick();
			if (controller.isEngaged()) {
				roaming.walker(bot).tick();
				return;
			}
			// The controller dropped a dead or invalid target
			disengage();
		}
		roaming.tick(bot);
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
		return bot.player().getLocation().distanceSquared(thief.getLocation()) <= ENGAGE_RANGE * ENGAGE_RANGE
				&& bot.body().hasLineOfSight(thief);
	}

	/** @return a thief drawn among the chaseable ones in sight, or {@code null} */
	private @Nullable Player pick(Bot bot, Vi6Game game, World world) {
		var candidates = new ArrayList<Player>();
		for (var thief : game.getThiefs()) {
			if (chaseable(thief, game, world) && inSight(bot, thief)) {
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
		var controller = new MeleeController(bot.body(), roaming.walker(bot), finder, Vi6PathRules.guard(map));
		controller.setStandoff(0);
		controller.engage(thief);
		melee = controller;
		target = thief;
		retreat = null;
		lostTicks = 0;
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
		if (exitsOf != map) {
			var spots = new ArrayList<Location>();
			var exits = map.getExits();
			if (exits != null) {
				exits.entrySet().stream().filter(e -> e.getKey() != null && e.getValue() != null)
						.sorted(Map.Entry.comparingByKey()).forEach(e -> {
							var spot = RoamAreas.standableSpot(world, e.getValue());
							spots.add(spot != null ? spot : e.getValue().getCenter().toLocation(world));
						});
			}
			exitSpots = List.copyOf(spots);
			exitsOf = map;
		}
		Location nearest = null;
		double best = Double.POSITIVE_INFINITY;
		// Strictly closer only: equal distances keep the name order
		for (var spot : exitSpots) {
			double d = spot.distanceSquared(from);
			if (d < best) {
				best = d;
				nearest = spot;
			}
		}
		return nearest;
	}

	/** Stops fighting, if fighting: the walker stops, roaming picks a new goal. */
	private void disengage() {
		if (melee != null) {
			melee.disengage();
		}
		melee = null;
		target = null;
		retreat = null;
		lostTicks = 0;
	}

	@Override
	public void halt(Bot bot) {
		disengage();
		roaming.halt(bot);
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
}
