package fr.nekotine.vi6clean.it;

import static fr.nekotine.vi6clean.it.InstantFinder.instantFinder;
import static fr.nekotine.vi6clean.it.Vi6Asserts.assertCleanLog;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.inMapWrapper;
import static fr.nekotine.vi6clean.it.Vi6MapSpots.map;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.FULL_FOOD;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.NO_GOAL;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.SPRINT_GOAL;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.START;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.TIRED_FOOD;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.WALK_GOAL;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.WALK_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.cell;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.exitSpots;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.food;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.guardAt;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.holding;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.inside;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.placeAt;
import static fr.nekotine.vi6clean.it.Vi6PaceUpIT.roam;
import static fr.nekotine.vi6clean.it.Vi6StealIT.LEAVE_TIMEOUT_TICKS;
import static fr.nekotine.vi6clean.it.Vi6StealIT.steal;
import static fr.nekotine.vi6clean.it.Vi6StealIT.stealWith;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.game;
import static fr.nekotine.vi6clean.it.Vi6TestHooks.vi6Bots;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.nekotine.core.bot.Bot;
import fr.nekotine.core.navigation.BlockView;
import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathRule;
import fr.nekotine.core.navigation.Passage;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.bot.ChaseBrain;
import fr.nekotine.vi6clean.bot.PhaseBrain;
import fr.nekotine.vi6clean.bot.RoamingBrain;
import fr.nekotine.vi6clean.it.Vi6MapSpots.Cell;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Leg;
import fr.nekotine.vi6clean.it.Vi6PaceUpIT.Seen;
import fr.xxgoldenbluexx.paperjunitserver.PaperServer;

/**
 * Story 8.3: a bot says in chat that it is blocked, or that exits are out of
 * its reach, and nothing of what it recovers from. On the real map, with the
 * real brain, walker and finder; the tests close cells to the searches to block
 * a bot ({@link #closing}).
 */
class Vi6BotReportIT {

	/** Ticks a lone thief may take to capture an artefact, then to be let out. */
	private static final int CAPTURE_TICKS = 300;

	/** How far a shut-in bot may walk from where it stands, in blocks. */
	private static final int CAGE = 2;

	/**
	 * The walker gives a search 40 ticks to answer, and a walk without an answer
	 * does not count: 40 ms at the harness's 1000 TPS, less than a slow search
	 * takes, 400 ms at this rate.
	 */
	private static final float TICK_RATE = 100;

	private static final int FINDER_MARGIN = 24;

	/** Ticks a thief may take to run to every exit in turn, and one more. */
	private static final int FLIGHTS_TICKS = 8000;

	private float harnessTickRate;

	@BeforeEach
	void slowDown() throws Exception {
		Vi6TestHooks.reset();
		harnessTickRate = PaperServer.onMain(() -> {
			var ticks = Bukkit.getServerTickManager();
			var rate = ticks.getTickRate();
			ticks.setTickRate(TICK_RATE);
			return rate;
		});
	}

	@AfterEach
	void reset() throws Exception {
		PaperServer.onMain(() -> {
			Bukkit.getServerTickManager().setTickRate(harnessTickRate);
			return null;
		});
		Vi6TestHooks.reset();
	}

	/** Closes the cells {@code closed} holds, or does not, to a rule. */
	private static PathRule closing(PathRule rule, BoundingBox box, boolean closedInside) {
		return new PathRule() {
			@Override
			public boolean allows(BlockView view, int x, int y, int z) {
				return box.contains(x + 0.5, y + 0.5, z + 0.5) != closedInside && rule.allows(view, x, y, z);
			}

			@Override
			public double cost(BlockView view, int x, int y, int z) {
				return rule.cost(view, x, y, z);
			}

			@Override
			public Passage passage(BlockView view, int x, int y, int z) {
				return rule.passage(view, x, y, z);
			}
		};
	}

	/** Shuts a bot in around {@code at}, from top to bottom of the world. */
	private static UnaryOperator<PathRule> cage(Cell at) {
		var box = new BoundingBox(at.x() - CAGE, -1000, at.z() - CAGE, at.x() + CAGE + 1, 1000, at.z() + CAGE + 1);
		return rule -> closing(rule, box, false);
	}

	/** The walks of {@code seen} that ended short of their goal, on a path. */
	private static List<Leg> failed(Seen seen) {
		return seen.legs().stream().filter(l -> l.status == WalkStatus.STUCK && l.pathAtEnd && seen.after(l) != null)
				.toList();
	}

	/** @return the lines the log got about {@code bot}'s troubles */
	private static List<String> reports(LogCapture log, Bot bot) {
		return log.messages().stream().filter(m -> m.startsWith(bot.name() + " : ")).toList();
	}

	/** Players learn no name of the map, and every other one reads the messages. */
	private static void assertRevealsNothing(ChatCapture chat, Player speaker, Player reader, List<String> names) {
		for (var message : chat.by(speaker)) {
			for (var name : names) {
				assertFalse(message.toLowerCase().contains(name.toLowerCase()), message + " names " + name);
			}
			assertFalse(message.matches(".*\\d.*"), "a number, a position maybe: " + message);
		}
		assertTrue(chat.allReadBy(reader), reader.getName() + " cannot read a message");
	}

	/** @return the names of what is on the map; main thread only */
	private static List<String> mapNames() {
		var names = new ArrayList<String>();
		names.addAll(map().getEntrances().keySet());
		names.addAll(map().getExits().keySet());
		names.addAll(map().getArtefacts().keySet());
		names.addAll(map().getKoths().keySet());
		map().getRoomCaptors().values().forEach(captor -> names.add(captor.getRoom()));
		return names;
	}

	@Test
	void aThiefThatCannotGetInSaysSoOnce() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var round = Vi6Fights.round(1, Vi6PaceUpIT::roamOnly);
			var thief = round.thieves().getFirst();
			var names = PaperServer.onMain(Vi6BotReportIT::mapNames);
			var spawn = PaperServer.onMain(() -> cell(thief.player().getLocation()));
			int[] failedAtReport = {-1};
			holding(List.of(spawn), () -> roam(thief, START, WALK_GOAL, walk -> {
				if (failedAtReport[0] < 0 && !reports(log, thief).isEmpty()) {
					failedAtReport[0] = failed(walk.live).size();
				}
			}, walk -> {
				// As many again: it stays blocked, and does not repeat itself
				var seen = walk.await(live -> failed(live).size() >= 2 * RoamingBrain.BLOCKED_WALKS,
						WALK_TIMEOUT_TICKS);
				assertTrue(failed(seen).size() >= 2 * RoamingBrain.BLOCKED_WALKS, () -> "too few walks: " + seen);
			}, cage(spawn)));
			assertEquals(RoamingBrain.BLOCKED_WALKS, failedAtReport[0], "failed walks when it said it");
			chat.await(thief.player(), 1);
			assertEquals(List.of(RoamingBrain.CANNOT_ENTER), chat.by(thief.player()), "chat messages");
			assertRevealsNothing(chat, thief.player(), round.guard().player(), names);
			var reports = reports(log, thief);
			assertEquals(1, reports.size(), "log lines: " + reports);
			assertTrue(reports.getFirst().contains("équipe: thief, phase: Vi6PhaseInfiltration"), reports.getFirst());
			assertCleanLog(log);
		}
	}

	@Test
	void aShutInGuardSaysSoEachTimeItGetsBlocked() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var guard = guardAt(START);
			var shut = new AtomicBoolean(true);
			UnaryOperator<PathRule> cage = cage(START);
			holding(List.of(START, WALK_GOAL, SPRINT_GOAL), () -> roam(guard, WALK_GOAL, SPRINT_GOAL, _ -> {
			}, walk -> {
				chat.await(guard.player(), 1);
				// As a fight it drops does: it has not moved, and does not repeat itself
				int halted = PaperServer.onMain(() -> {
					walk.brain.halt(guard);
					return failed(walk.live).size();
				});
				var still = walk.await(live -> failed(live).size() > halted + 2 * RoamingBrain.BLOCKED_WALKS,
						WALK_TIMEOUT_TICKS);
				assertTrue(failed(still).size() > halted + 2 * RoamingBrain.BLOCKED_WALKS,
						() -> "too few walks: " + still);
				assertEquals(1, reports(log, guard).size(), () -> "log lines: " + reports(log, guard));
				shut.set(false);
				var out = walk.await(live -> live.arrivedAt(WALK_GOAL) != null, WALK_TIMEOUT_TICKS);
				assertNotNull(out.arrivedAt(WALK_GOAL), () -> "the guard never walked again: " + out);
				shut.set(true);
				Vi6TestHooks.place(guard.player(), PaperServer.onMain(() -> START.feet(game().getWorld())));
				chat.await(guard.player(), 2);
			}, rule -> shut.get() ? cage.apply(rule) : rule));
			assertEquals(List.of(RoamingBrain.BLOCKED, RoamingBrain.BLOCKED), chat.by(guard.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	@Test
	void aThiefThatRecoversSaysNothing() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var thief = inside(START).thief();
			holding(List.of(START, NO_GOAL), () -> {
				food(thief.player(), FULL_FOOD);
				// Each walk toward the goal no pace reaches fails, the next one arrives
				roam(thief, NO_GOAL, START, _ -> {
				}, walk -> {
					var seen = walk.await(live -> failed(live).size() > RoamingBrain.BLOCKED_WALKS,
							2 * WALK_TIMEOUT_TICKS);
					assertTrue(failed(seen).size() > RoamingBrain.BLOCKED_WALKS, () -> "too few walks: " + seen);
				});
			});
			// The log line comes in the tick the bot speaks
			assertEquals(List.of(), reports(log, thief), "log lines");
			assertEquals(List.of(), chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	/** Notes the ticks where the thief gives up on an exit for the next one. */
	private static BukkitTask countFailedFlights(ChaseBrain chase, List<Integer> endedAt) throws Exception {
		var last = new Object[1];
		return Vi6Fights.watch(() -> {
			var goal = chase.thief().fleeGoal();
			if (last[0] != null && goal != null && !goal.equals(last[0])) {
				endedAt.add(Bukkit.getCurrentTick());
			}
			last[0] = goal;
		});
	}

	/**
	 * The thief's brain, over searches made at once, under a rule {@code closing}
	 * may close.
	 */
	private static ChaseBrain flee(Bot thief, UnaryOperator<PathRule> closing) throws Exception {
		var finder = instantFinder(FINDER_MARGIN);
		return PaperServer.onMain(() -> {
			// Never START, which a caged thief arrives at
			var aim = new Vi6PaceUpIT.Aim(Vi6PaceUpIT.areas(), SPRINT_GOAL, WALK_GOAL);
			var chase = new ChaseBrain(aim,
					(from, to, rule) -> finder.find(from, to, closing.apply(rule), Pace.FASTEST));
			aim.goal = chase.roaming()::goal;
			vi6Bots().setBrain(thief, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, chase));
			return chase;
		});
	}

	@Test
	void aFleeingThiefThatGetsNowhereSaysSoOnce() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var stage = inside(START);
			var thief = stage.thief();
			var guard = stage.guard();
			var names = PaperServer.onMain(Vi6BotReportIT::mapNames);
			var beside = PaperServer.onMain(() -> START.feet(game().getWorld()));
			var endedAt = Collections.synchronizedList(new ArrayList<Integer>());
			holding(List.of(START), () -> {
				var chase = flee(thief, cage(START));
				// It roams first, as every thief does on its way in
				PaperServer.awaitUntil(() -> chase.roaming().goalsPicked() > 0, WALK_TIMEOUT_TICKS);
				var counting = countFailedFlights(chase, endedAt);
				var saidAfter = new int[]{-1};
				var watching = Vi6Fights.watch(() -> {
					if (saidAfter[0] < 0 && !reports(log, thief).isEmpty()) {
						saidAfter[0] = endedAt.size();
					}
				});
				try {
					Vi6TestHooks.place(guard.player(), beside);
					PaperServer.awaitUntil(() -> endedAt.size() >= 2 * RoamingBrain.BLOCKED_WALKS + 1,
							WALK_TIMEOUT_TICKS);
					// Out of the guard's sight it roams, as shut in as before: it has said so
					int picked = PaperServer.onMain(() -> {
						guard.player().teleport(NO_GOAL.feet(game().getWorld()));
						return chase.roaming().goalsPicked();
					});
					PaperServer.awaitUntil(
							() -> chase.roaming().goalsPicked() > picked + RoamingBrain.BLOCKED_WALKS + 1,
							WALK_TIMEOUT_TICKS);
				} finally {
					PaperServer.onMain(() -> {
						vi6Bots().setBrain(thief, null);
						return null;
					});
					Vi6Fights.cancel(counting);
					Vi6Fights.cancel(watching);
				}
				assertEquals(RoamingBrain.BLOCKED_WALKS, saidAfter[0], "failed flights when it said it");
			});
			chat.await(thief.player(), 1);
			assertEquals(List.of(RoamingBrain.BLOCKED), chat.by(thief.player()), "chat messages");
			assertRevealsNothing(chat, thief.player(), guard.player(), names);
			var reports = reports(log, thief);
			assertEquals(1, reports.size(), "log lines: " + reports);
			assertTrue(reports.getFirst().contains("bloqué en fuyant, " + RoamingBrain.BLOCKED_WALKS + " trajets"),
					reports.getFirst());
			assertCleanLog(log);
		}
	}

	/** Every exit refuses it, so each of its flights ends short. */
	@Test
	void aFleeingThiefThatMayNotLeaveSaysNothingWhileItRuns() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var stage = inside(START);
			var thief = stage.thief();
			var endedAt = Collections.synchronizedList(new ArrayList<Integer>());
			var around = new ArrayList<>(PaperServer.onMain(Vi6PaceUpIT::exitSpots));
			around.add(START);
			holding(around, () -> {
				PaperServer.onMain(() -> {
					// Its searches answer at once: nothing here waits for them
					Bukkit.getServerTickManager().setTickRate(harnessTickRate);
					return null;
				});
				Vi6TestHooks.place(stage.guard().player(), PaperServer.onMain(() -> START.feet(game().getWorld())));
				var chase = flee(thief, UnaryOperator.identity());
				var counting = countFailedFlights(chase, endedAt);
				var trail = Vi6FleeIT.trail(thief.player(), stage.guard().player(),
						() -> thief.player().setFoodLevel(FULL_FOOD));
				try {
					PaperServer.awaitUntil(() -> endedAt.size() > RoamingBrain.BLOCKED_WALKS + 1, FLIGHTS_TICKS);
				} finally {
					Vi6Fights.cancel(trail);
					Vi6Fights.cancel(counting);
				}
			});
			assertEquals(List.of(), reports(log, thief), "log lines");
			assertEquals(List.of(), chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	/** A thief that has stolen and may leave, at {@code from}, with no brain. */
	private record Leaving(Bot guard, Bot thief, List<String> names) {
	}

	private static Leaving leaving(Cell from) throws Exception {
		var steal = steal(Duration.ofSeconds(1));
		var thief = steal.thief();
		var artefact = PaperServer.onMain(() -> map().getArtefacts().get(steal.artefact()));
		stealWith(steal, artefact);
		PaperServer.awaitUntil(artefact::isCaptured, CAPTURE_TICKS);
		PaperServer.onMain(() -> {
			vi6Bots().setBrain(thief, null);
			return null;
		});
		PaperServer.awaitUntil(() -> inMapWrapper(thief.player()).canLeaveMap(), CAPTURE_TICKS);
		placeAt(thief, from);
		food(thief.player(), FULL_FOOD);
		return new Leaving(steal.guard(), thief, PaperServer.onMain(Vi6BotReportIT::mapNames));
	}

	/** @return the exits' names, nearest spot to {@code from} first */
	private static List<String> exitsFrom(Cell from) throws Exception {
		return PaperServer.onMain(() -> {
			var world = game().getWorld();
			var spots = exitSpots();
			// exitSpots() goes by exit name
			var names = map().getExits().keySet().stream().sorted().toList();
			assertEquals(names.size(), spots.size(), "an exit has no spot: the map moved");
			return names.stream()
					.sorted(Comparator.comparingDouble(
							name -> spots.get(names.indexOf(name)).feet(world).distanceSquared(from.feet(world))))
					.toList();
		});
	}

	/** Has the thief walk out of the map from where it stands. */
	private static Seen walkOut(Bot thief, UnaryOperator<PathRule> closing) throws Exception {
		var around = new ArrayList<>(PaperServer.onMain(Vi6PaceUpIT::exitSpots));
		around.add(PaperServer.onMain(() -> cell(thief.player().getLocation())));
		var left = new AtomicBoolean();
		var walked = new Seen[1];
		holding(around, () -> roam(thief, START, WALK_GOAL, _ -> {
			// The wrapper goes with the round, soon after its only thief has left
			if (!left.get() && inMapWrapper(thief.player()).hasLeft()) {
				left.set(true);
			}
		}, walk -> {
			walked[0] = walk.await(_ -> left.get(), LEAVE_TIMEOUT_TICKS);
			assertTrue(left.get(), () -> "the thief did not leave: " + walked[0]);
		}, closing));
		return walked[0];
	}

	@Test
	void aThiefWhoseNearestExitIsClosedSaysItAndLeavesByAnother() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var leaving = leaving(START);
			var thief = leaving.thief();
			var closed = exitsFrom(START).stream().filter(Vi6StealIT.REACHABLE_EXITS::contains).findFirst()
					.orElseThrow();
			var box = PaperServer.onMain(() -> map().getExits().get(closed).clone().expand(CAGE));
			walkOut(thief, rule -> closing(rule, box, true));
			chat.await(thief.player(), 1);
			assertEquals(List.of(RoamingBrain.EXITS_UNREACHABLE), chat.by(thief.player()), "chat messages");
			assertRevealsNothing(chat, thief.player(), leaving.guard().player(), leaving.names());
			var reports = reports(log, thief);
			assertEquals(1, reports.size(), "log lines: " + reports);
			assertTrue(reports.getFirst().contains("aucun chemin vers la sortie " + closed + ","), reports.getFirst());
			assertCleanLog(log);
		}
	}

	@Test
	void aTiredThiefSaysNothingOfAnExit() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var thief = leaving(START).thief();
			Vi6TestHooks.noFoodRegeneration();
			food(thief.player(), TIRED_FOOD);
			var closed = exitsFrom(START).stream().filter(Vi6StealIT.REACHABLE_EXITS::contains).findFirst()
					.orElseThrow();
			var box = PaperServer.onMain(() -> map().getExits().get(closed).clone().expand(CAGE));
			var seen = walkOut(thief, rule -> closing(rule, box, true));
			assertFalse(failed(seen).isEmpty(), () -> "the thief tried no closed exit: " + seen);
			assertEquals(List.of(), reports(log, thief), "log lines");
			assertEquals(List.of(), chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	/**
	 * Shuts a thief that has stolen in at {@link #START}, lets it leave after
	 * {@code failedBefore} failed walks, and waits until it has tried every exit
	 * twice.
	 */
	private static void shutInThenLetOut(Bot thief, int failedBefore) throws Exception {
		int exits = PaperServer.onMain(() -> {
			inMapWrapper(thief.player()).setCanLeaveMap(false);
			return exitSpots().size();
		});
		int enough = failedBefore + 2 * exits;
		holding(List.of(START), () -> roam(thief, SPRINT_GOAL, WALK_GOAL, walk -> {
			if (failed(walk.live).size() == failedBefore) {
				inMapWrapper(thief.player()).setCanLeaveMap(true);
			}
		}, walk -> {
			var seen = walk.await(live -> failed(live).size() >= enough, WALK_TIMEOUT_TICKS);
			assertTrue(failed(seen).size() >= enough, () -> "too few walks: " + seen);
		}, cage(START)));
	}

	@Test
	void aThiefWithNoWayOutTriesEveryExitThenSaysItIsBlocked() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var thief = leaving(START).thief();
			int exits = PaperServer.onMain(() -> exitSpots().size());
			shutInThenLetOut(thief, RoamingBrain.BLOCKED_WALKS - 2);
			var reports = reports(log, thief);
			assertTrue(reports.getLast().contains("bloqué, " + exits + " trajets"), "log lines: " + reports);
			var unreachable = reports.subList(0, reports.size() - 1);
			for (var exit : Vi6StealIT.REACHABLE_EXITS) {
				assertEquals(1, reports.stream().filter(l -> l.contains("la sortie " + exit + ",")).count(),
						"lines on " + exit + ": " + reports);
			}
			assertTrue(unreachable.stream().noneMatch(l -> l.contains("Couloir")), "log lines: " + reports);
			chat.await(thief.player(), reports.size());
			var expected = new ArrayList<>(Collections.nCopies(unreachable.size(), RoamingBrain.EXITS_UNREACHABLE));
			expected.add(RoamingBrain.BLOCKED);
			assertEquals(expected, chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	@Test
	void aBlockedThiefThatMayLeaveDoesNotRepeatItself() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var thief = leaving(START).thief();
			shutInThenLetOut(thief, RoamingBrain.BLOCKED_WALKS + 1);
			assertEquals(1, reports(log, thief).size(), () -> "log lines: " + reports(log, thief));
			chat.await(thief.player(), 1);
			assertEquals(List.of(RoamingBrain.BLOCKED), chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	@Test
	void aBotWhoseSearchesAreTooSlowSaysNothing() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var guard = guardAt(START);
			var brain = PaperServer.onMain(() -> {
				var roaming = new RoamingBrain(new Random(1), (_, _, _) -> new CompletableFuture<>());
				vi6Bots().setBrain(guard, new PhaseBrain(PhaseBrain.IDLE, PhaseBrain.IDLE, roaming));
				return roaming;
			});
			PaperServer.awaitUntil(() -> brain.goalsPicked() > 2 * RoamingBrain.BLOCKED_WALKS, WALK_TIMEOUT_TICKS);
			assertEquals(List.of(), reports(log, guard), "log lines");
			assertEquals(List.of(), chat.by(guard.player()), "chat messages");
			assertCleanLog(log);
		}
	}

	/** Couloir is out of every bot's reach, by design of the map. */
	@Test
	void aThiefSaysNothingOfTheExitNoBotReaches() throws Exception {
		try (var log = new LogCapture(); var chat = new ChatCapture()) {
			var thief = leaving(START).thief();
			Cell nearCouloir = null;
			for (var area : PaperServer.onMain(Vi6PaceUpIT::areas)) {
				if (nearCouloir == null && !area.equals(NO_GOAL) && exitsFrom(area).getFirst().equals("Couloir")) {
					nearCouloir = area;
				}
			}
			assertNotNull(nearCouloir, "the map moved: Couloir is the nearest exit of no area");
			placeAt(thief, nearCouloir);
			int couloir = PaperServer
					.onMain(() -> map().getExits().keySet().stream().sorted().toList().indexOf("Couloir"));
			var spot = PaperServer.onMain(() -> exitSpots().get(couloir));
			var seen = walkOut(thief, UnaryOperator.identity());
			assertTrue(failed(seen).stream().anyMatch(l -> l.goal.equals(spot)),
					() -> "the thief did not try Couloir, at " + spot + ", then another exit: " + seen);
			assertEquals(List.of(), reports(log, thief), "log lines");
			assertEquals(List.of(), chat.by(thief.player()), "chat messages");
			assertCleanLog(log);
		}
	}
}
