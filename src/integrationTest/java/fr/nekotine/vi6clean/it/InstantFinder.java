package fr.nekotine.vi6clean.it;

import java.lang.reflect.Proxy;
import java.util.function.Function;

import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;

import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * The real finder, its search run at once on the main thread: the plugin it is
 * given schedules nothing, so the answer is there before {@code find} returns.
 * For tests that are not about searching: a walker gives up after
 * {@link PathWalker#DEFAULT_STUCK_TICKS} ticks without a path, and at 1000
 * ticks a second a slow search takes longer.
 */
final class InstantFinder {

	private InstantFinder() {
	}

	static PathFinder instantFinder(int margin) {
		var plugin = PaperServer.plugin();
		var scheduler = instead(BukkitScheduler.class, plugin.getServer().getScheduler(), "runTask", args -> {
			((Runnable) args[1]).run();
			return null;
		});
		var server = instead(Server.class, plugin.getServer(), "getScheduler", args -> scheduler);
		return new AStarPathFinder(instead(Plugin.class, plugin, "getServer", args -> server), margin,
				AStarPathFinder.DEFAULT_NODE_BUDGET);
	}

	/** @return {@code real}, but for the methods whose name begins as given */
	private static <T> T instead(Class<T> type, T real, String method, Function<Object[], Object> answer) {
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, called,
				args) -> called.getName().startsWith(method) ? answer.apply(args) : called.invoke(real, args)));
	}
}
