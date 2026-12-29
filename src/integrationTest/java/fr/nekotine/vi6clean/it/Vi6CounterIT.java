package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.InstantFinder.instantFinder;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.holding;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 8.7: a thief gets off the counter of the Specimen room, closed
 * trapdoors with open ones in front of them, where one stayed stuck on
 * 2026-12-28.
 */
class Vi6CounterIT {

	private static final Cell COUNTER = new Cell(146, 10, 156);

	/** The top of a closed trapdoor. */
	private static final double COUNTER_Y = 10.1875;

	private static final Cell GOAL = new Cell(126, 16, 105);

	private static final int WALK_TICKS = 1500;

	private static final int MARGIN = 24;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	public static final class Walk extends BotDriver {
		private final Bot bot;
		private final PathWalker walker;
		private final List<String> locations = new ArrayList<>();

		private Walk(Bot bot) {
			this.bot = bot;
			walker = new PathWalker(bot.body());
		}

		@Override
		protected void tick(Bot ticked) {
			if (ticked != bot || walker.getStatus() != WalkStatus.WALKING) {
				return;
			}
			var at = bot.player().getLocation();
			if (locations.size() < 60) {
				locations.add(String.format("%.2f %.2f %.2f", at.getX(), at.getY(), at.getZ()));
			}
			walker.tick();
		}
	}

	@Test
	void aThiefGetsOffTheCounterFromEverywhereOnIt() throws Exception {
		var thief = Vi6PaceUpIT.inside(Vi6PaceUpIT.START).thief();
		var finder = instantFinder(MARGIN);
		var failures = new ArrayList<String>();
		holding(List.of(COUNTER, GOAL), () -> {
			for (var pace : List.of(Pace.WALK, Pace.FASTEST)) {
				for (double x : new double[]{144.5, 146.3, 146.5, 146.7}) {
					for (double z : new double[]{156.1, 156.3, 156.5, 156.7}) {
						Vi6TestHooks.place(thief.player(),
								PaperServer.onMain(() -> new Location(game().getWorld(), x, COUNTER_Y, z)));
						PaperServer.awaitTicks(10);
						var walk = PaperServer.onMain(() -> {
							thief.player().setFoodLevel(20);
							assertEquals(COUNTER_Y, thief.player().getLocation().getY(), 1e-3,
									"not on the counter: the map moved");
							var started = new Walk(thief);
							started.walker.setPace(pace);
							started.walker.walkTo(GOAL.feet(game().getWorld()), finder,
									Vi6PathRules.thiefInside(map(), false));
							Bukkit.getPluginManager().registerEvents(started, JavaPlugin.getPlugin(Vi6Main.class));
							return started;
						});
						try {
							PaperServer.awaitUntil(() -> walk.failed() || walk.walker.getStatus() != WalkStatus.WALKING,
									WALK_TICKS);
						} finally {
							BotDriver.stop(List.of(walk));
						}
						if (walk.walker.getStatus() != WalkStatus.ARRIVED) {
							failures.add(pace + " from " + x + " " + z + ": " + walk.walker.getStatus() + " after "
									+ walk.locations);
						}
					}
				}
			}
		});
		assertEquals("", String.join("\n", failures));
	}
}
