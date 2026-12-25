package fr.nekotine.vi6clean.it;

import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import fr.nekotine.vi6clean.Vi6Main;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** What players say in chat while open. */
public final class ChatCapture implements Listener, AutoCloseable {

	/** Ticks a message may take: the server handles chat off the main thread. */
	private static final int CHAT_TIMEOUT_TICKS = 2000;

	/** A message, who said it and the names of the players it is shown to. */
	private record Said(String player, String message, Set<String> readers) {
	}

	private final Queue<Said> said = new ConcurrentLinkedQueue<>();

	ChatCapture() throws Exception {
		PaperServer.onMain(() -> {
			Bukkit.getPluginManager().registerEvents(this, JavaPlugin.getPlugin(Vi6Main.class));
			return null;
		});
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onChat(AsyncChatEvent event) {
		said.add(new Said(event.getPlayer().getName(),
				PlainTextComponentSerializer.plainText().serialize(event.message()),
				event.viewers().stream().filter(Player.class::isInstance).map(v -> ((Player) v).getName())
						.collect(Collectors.toUnmodifiableSet())));
	}

	/** @return what {@code player} said, in order */
	List<String> by(Player player) {
		return said.stream().filter(s -> s.player().equals(player.getName())).map(Said::message).toList();
	}

	/** @return whether every message of the players was shown to {@code reader} */
	boolean allReadBy(Player reader) {
		return said.stream().allMatch(s -> s.readers().contains(reader.getName()));
	}

	/** Waits until {@code player} has said {@code count} messages. */
	void await(Player player, int count) throws Exception {
		PaperServer.awaitUntil(() -> by(player).size() >= count, CHAT_TIMEOUT_TICKS);
	}

	@Override
	public void close() throws Exception {
		PaperServer.onMain(() -> {
			HandlerList.unregisterAll(this);
			return null;
		});
	}
}
