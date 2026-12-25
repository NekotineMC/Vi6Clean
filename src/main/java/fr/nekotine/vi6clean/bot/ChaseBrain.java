package fr.nekotine.vi6clean.bot;

import java.util.Objects;
import java.util.random.RandomGenerator;

import org.bukkit.GameMode;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.ControlPriority;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.vi6clean.game.Vi6Game;
import fr.nekotine.vi6clean.game.phase.Vi6PhaseInMap;

/**
 * The in-map brain of a bot that fights: a {@link GuardBrain} chases the
 * thieves it meets, a {@link ThiefBrain} flees the guards it meets, and both
 * roam with the one {@link RoamingBrain} it owns.
 *
 * <p>
 * Teams swap between rounds, so it chooses by the bot's team on each tick, and
 * the side that stops is ended before anything else acts. A bot out of play
 * (off both teams, in spectator mode, out of the game's world or of the map
 * phases) only ticks the roaming brain, which idles. {@link #halt Halted} (e.g.
 * the phase ends), its walker is stopped, back at {@link Pace#WALK}.
 *
 * <p>
 * State is read only through Vi6's public API; the bot acts only through the
 * roaming brain's walker, the guard's melee controller and its
 * {@link ControlPriority#BRAIN} controls. Exceptions propagate. One instance
 * per bot, never shared.
 */
public class ChaseBrain implements BotBrain {

	private final RoamingBrain roaming;

	private final GuardBrain guard;

	private final ThiefBrain thief;

	/** Ticks this brain has run, the current one included. */
	private long ticks;

	/**
	 * @param random
	 *            the roaming random source, shared with the other bots: area and
	 *            target picks
	 * @param finder
	 *            the path finder, may be shared by every bot
	 */
	public ChaseBrain(RandomGenerator random, PathFinder finder) {
		Objects.requireNonNull(random, "random");
		Objects.requireNonNull(finder, "finder");
		roaming = new RoamingBrain(random, finder);
		var exits = new InBoxExits();
		guard = new GuardBrain(random, finder, roaming, exits);
		thief = new ThiefBrain(finder, roaming, exits);
	}

	@Override
	public void tick(Bot bot) {
		ticks++;
		var player = bot.player();
		var game = Ioc.resolve(Vi6Game.class);
		var inMap = game.getPhaseMachine().getPhase(Vi6PhaseInMap.class);
		var world = game.getWorld();
		boolean inPlay = inMap != null && player.getGameMode() != GameMode.SPECTATOR && world.equals(player.getWorld());
		if (inPlay && game.getThiefs().contains(player)) {
			// Not halt: the thief it dropped as unreachable stays ignored for its time
			guard.disengage(bot);
			thief.tick(bot, game, inMap.getMap(), world);
			return;
		}
		thief.halt(bot);
		if (inPlay && game.getGuards().contains(player)) {
			guard.tick(bot, game, inMap.getMap(), world, ticks);
			return;
		}
		guard.disengage(bot);
		roaming.tick(bot);
	}

	@Override
	public void halt(Bot bot) {
		guard.halt(bot);
		thief.halt(bot);
		roaming.halt(bot);
	}

	public GuardBrain guard() {
		return guard;
	}

	public ThiefBrain thief() {
		return thief;
	}

	/** @return the roaming brain both sides roam with */
	public RoamingBrain roaming() {
		return roaming;
	}
}
