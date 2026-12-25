package fr.nekotine.vi6clean.it;

import java.util.List;

import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotTickEvent;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * What a test runs from the bots' tick event. The server only logs what a
 * listener throws, and calls it again on the next tick: here the first error
 * ends the ticks, and {@link #stop} throws it.
 */
public abstract class BotDriver implements Listener {

	private Throwable error;

	@EventHandler
	public void onTick(BotTickEvent event) {
		if (error != null) {
			return;
		}
		try {
			tick(event.getBot());
		} catch (Throwable t) {
			error = t;
		}
	}

	/** Called for every bot, on each of its ticks. */
	protected abstract void tick(Bot bot);

	/** Main thread only. */
	final boolean failed() {
		return error != null;
	}

	/**
	 * Ends the ticks of the drivers.
	 *
	 * @throws AssertionError
	 *             caused by the first error a tick threw, if any did
	 */
	static void stop(List<? extends BotDriver> drivers) throws Exception {
		PaperServer.onMain(() -> {
			drivers.forEach(HandlerList::unregisterAll);
			for (var driver : drivers) {
				if (driver.error != null) {
					throw new AssertionError("a tick threw " + driver.error, driver.error);
				}
			}
			return null;
		});
	}
}
