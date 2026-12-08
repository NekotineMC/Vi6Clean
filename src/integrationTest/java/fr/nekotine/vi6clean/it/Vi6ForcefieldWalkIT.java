package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.passable;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.GATE_MARGIN;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.cells;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.crosses;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.gateWithStandableSides;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.hold;
import static fr.nekotine.vi6clean.it.Vi6PathRulesIT.release;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.bot.BotTickEvent;
import fr.nekotine.core.ioc.Ioc;
import fr.nekotine.core.navigation.PathFinder;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.core.navigation.astar.AStarPathFinder;
import fr.nekotine.vi6clean.Vi6Main;
import fr.nekotine.vi6clean.bot.Vi6PathRules;
import fr.nekotine.vi6clean.tool.ToolHandlerContainer;
import fr.nekotine.vi6clean.tool.personal.forcefield.ForcefieldHandler;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;
import io.papermc.paper.event.player.PlayerFailMoveEvent;

/**
 * Story 7.7: a guard bot's walker, under {@link Vi6PathRules#guard}, walks
 * across a gate where a field was placed with
 * {@link ForcefieldHandler#placeField}: the field opens for it as for a human
 * guard, and the walker arrives on the far side.
 */
class Vi6ForcefieldWalkIT {

	/** Ticks the walk may take, path searches included. */
	private static final int WALK_TICKS = 600;

	/** How far out from each gate side the walk starts and ends, at most. */
	private static final int RUN_UP = 3;

	@BeforeEach
	@AfterEach
	void reset() throws Exception {
		Vi6TestHooks.reset();
	}

	/** Ticks a guard's walker from its tick event and records the walk. */
	private static final class Walk implements Listener {

		final Bot guard;
		final PathWalker walker;
		final List<Block> field;
		final Vector gateMin;
		final Vector gateMax;
		final ConcurrentLinkedQueue<String> statuses = new ConcurrentLinkedQueue<>();
		final ConcurrentLinkedQueue<String> fails = new ConcurrentLinkedQueue<>();
		volatile WalkStatus status = WalkStatus.IDLE;
		volatile boolean inGate;
		volatile boolean opened;
		volatile PathResult path;

		Walk(Bot guard, List<Block> field, Vector gateMin, Vector gateMax) {
			this.guard = guard;
			this.walker = new PathWalker(guard.body());
			this.field = field;
			this.gateMin = gateMin;
			this.gateMax = gateMax;
		}

		@EventHandler
		public void onTick(BotTickEvent event) {
			if (event.getBot() != guard) {
				return;
			}
			var next = walker.tick();
			if (next != status && statuses.size() < 20) {
				statuses.add(Bukkit.getCurrentTick() + ":" + next);
			}
			status = next;
			if (walker.getPath() != null) {
				path = walker.getPath();
			}
			var at = guard.player().getLocation().toVector();
			inGate |= at.isInAABB(gateMin, gateMax);
			opened |= field.stream().allMatch(cell -> cell.getType() == Material.AIR);
		}

		@EventHandler
		public void onFailMove(PlayerFailMoveEvent event) {
			if (event.getPlayer().equals(guard.player())) {
				fails.add(Bukkit.getCurrentTick() + ":" + event.getFailReason());
			}
		}
	}

	/**
	 * @return the standable feet spot farthest from {@code side}, up to
	 *         {@link #RUN_UP} blocks out along {@code away}, every block between
	 *         standable at the same height; {@code side} itself with none
	 */
	private static Location runUp(Location side, Vector away) {
		var best = side;
		for (int k = 1; k <= RUN_UP; k++) {
			var feet = side.clone().add(away.clone().multiply(k)).getBlock();
			if (!feet.getRelative(BlockFace.DOWN).getType().isSolid() || !passable(feet)
					|| !passable(feet.getRelative(BlockFace.UP))) {
				break;
			}
			best = feet.getLocation().add(0.5, 0, 0.5);
		}
		return best;
	}

	@Test
	void aGuardBotWalksThroughAPlacedForcefield() throws Exception {
		try (var capture = new LogCapture()) {
			var bots = Vi6TestHooks.spawnBots(2);
			var guard = bots.get(0);
			Vi6TestHooks.putOnTeams(List.of(guard.player()), List.of(bots.get(1).player()));
			Vi6TestHooks.forceKoths();
			var spawn = PaperServer.onMain(Vi6MapSpots::spawnWithEntranceAndExit);
			Vi6TestHooks.goToInfiltration(spawn);
			PaperServer.awaitTicks(Vi6MapSpots.SETTLE_TICKS);
			var gate = PaperServer.onMain(Vi6PathRulesIT::gateWithStandableSides);
			var cells = PaperServer.onMain(() -> cells(gate.box()));
			Map<Block, BlockData> saved = new HashMap<>();
			PaperServer.onMain(() -> {
				cells.forEach(cell -> saved.put(cell, cell.getBlockData()));
				return null;
			});
			var handler = PaperServer.onMain(() -> Ioc.resolve(ToolHandlerContainer.class).getHandlers().stream()
					.filter(ForcefieldHandler.class::isInstance).map(ForcefieldHandler.class::cast).findFirst()
					.orElseThrow(() -> new IllegalStateException("no forcefield handler")));
			var across = gate.sideB().toVector().subtract(gate.sideA().toVector()).normalize();
			var from = PaperServer.onMain(() -> runUp(gate.sideA(), across.clone().multiply(-1)));
			var to = PaperServer.onMain(() -> runUp(gate.sideB(), across));
			var held = PaperServer.onMain(() -> hold(from, to, GATE_MARGIN));
			Walk walk = null;
			try {
				Vi6TestHooks.place(guard.player(), from);
				PaperServer.onMain(() -> {
					handler.placeField(gate.name());
					return null;
				});
				PaperServer.awaitTicks(2);
				PaperServer.onMain(() -> {
					for (var cell : cells) {
						assertEquals(ForcefieldHandler.FIELD_MATERIAL, cell.getType(),
								"the placed field " + gate.name() + " is not closed at " + cell);
					}
					return null;
				});
				PathFinder finder = PaperServer.onMain(() -> new AStarPathFinder(JavaPlugin.getPlugin(Vi6Main.class),
						GATE_MARGIN, AStarPathFinder.DEFAULT_NODE_BUDGET));
				var gateBox = gate.box();
				walk = PaperServer.onMain(() -> {
					var w = new Walk(guard, cells, gateBox.getMin(), gateBox.getMax());
					Bukkit.getPluginManager().registerEvents(w, JavaPlugin.getPlugin(Vi6Main.class));
					w.walker.walkTo(to, finder, Vi6PathRules.guard(map()));
					w.status = WalkStatus.WALKING;
					return w;
				});
				var running = walk;
				PaperServer.awaitUntil(() -> running.status != WalkStatus.WALKING, WALK_TICKS);
				var at = PaperServer.onMain(() -> guard.player().getLocation());
				assertEquals(WalkStatus.ARRIVED, running.status,
						"the walk across " + gate.name() + " from " + from.toVector() + " to " + to.toVector()
								+ " ended " + running.statuses + " at " + at.toVector());
				assertNotNull(running.path, "the walker never had a path");
				assertTrue(crosses(running.path, gateBox), "the path went around the gate " + gate.name());
				assertTrue(running.inGate, "the guard never stood in the gate " + gate.name());
				assertTrue(running.opened, "the field never opened for the guard");
				assertTrue(Math.hypot(at.getX() - to.getX(), at.getZ() - to.getZ()) <= PathWalker.ARRIVAL_RADIUS + 0.1,
						"the guard is not on the far side: " + at.toVector() + ", goal " + to.toVector());
				assertEquals(List.of(), List.copyOf(running.fails), "PlayerFailMoveEvent fired for the guard");
			} finally {
				var w = walk;
				PaperServer.onMain(() -> {
					if (w != null) {
						HandlerList.unregisterAll(w);
						w.walker.stop();
					}
					handler.removeField(gate.name());
					saved.forEach((cell, data) -> cell.setBlockData(data, false));
					release(held);
					return null;
				});
			}
			assertCleanLog(capture);
		}
	}
}
