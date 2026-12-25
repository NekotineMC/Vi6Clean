package fr.nekotine.vi6clean.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.WalkStatus;
import fr.nekotine.vi6clean.bot.PaceUp.Step;

/**
 * Story 7.21: when a roaming thief paces up, with no server. Each test plays
 * the walker's ticks as the brain passes them on: its status, its path and its
 * pace.
 */
class PaceUpTest {

	/** A path that only says whether it reaches its goal. */
	private static final class FakePath implements PathResult {

		private final boolean reaches;

		FakePath(boolean reaches) {
			this.reaches = reaches;
		}

		@Override
		public List<Location> getPoints() {
			return List.of();
		}

		@Override
		public int getNextPointIndex() {
			return 0;
		}

		@Override
		public @Nullable Location getNextPoint() {
			return null;
		}

		@Override
		public @Nullable Location getFinalPoint() {
			return null;
		}

		@Override
		public boolean canReachFinalPoint() {
			return reaches;
		}
	}

	/** The path walking finds, short of the goal. */
	private final PathResult partial = new FakePath(false);

	private final PathResult reaching = new FakePath(true);

	/** The searches at FASTEST asked for, in order. */
	private final List<CompletableFuture<PathResult>> searches = new ArrayList<>();

	private final PaceUp paceUp = new PaceUp();

	private boolean canSprint = true;

	private Step tick(WalkStatus status, @Nullable PathResult path, Pace pace) {
		return paceUp.next(status, path, pace, canSprint, () -> {
			var search = new CompletableFuture<PathResult>();
			searches.add(search);
			return search;
		});
	}

	private Step walking(@Nullable PathResult path) {
		return tick(WalkStatus.WALKING, path, Pace.WALK);
	}

	private Step stuck(@Nullable PathResult path) {
		return tick(WalkStatus.STUCK, path, Pace.WALK);
	}

	private void assertSearches(int count) {
		assertEquals(count, searches.size(), "searches at FASTEST");
	}

	/** Follows a partial path until the answer, which reaches, paces it up. */
	private void pacesUp() {
		assertEquals(Step.FOLLOW, walking(partial));
		searches.getLast().complete(reaching);
		assertEquals(Step.PACE_UP, walking(partial));
	}

	@Test
	void aGoalReachedAtAWalkAsksForNothing() {
		assertEquals(Step.FOLLOW, walking(null));
		assertEquals(Step.FOLLOW, walking(reaching));
		assertEquals(Step.END, tick(WalkStatus.ARRIVED, reaching, Pace.WALK));
		assertSearches(0);
	}

	@Test
	void aBodyStuckOnAPathThatReachesEndsItsLeg() {
		assertEquals(Step.END, stuck(reaching));
		assertSearches(0);
	}

	@Test
	void aGoalOnlyFastestReachesPacesUpOnceAnswered() {
		assertEquals(Step.FOLLOW, walking(null));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.FOLLOW, walking(partial));
		assertSearches(1);
		searches.getFirst().complete(reaching);
		assertEquals(Step.PACE_UP, walking(partial));
		// The old path until the walker's own search lands
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, partial, Pace.FASTEST));
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, reaching, Pace.FASTEST));
		assertEquals(Step.END, tick(WalkStatus.ARRIVED, reaching, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void aGoalNoPaceReachesIsWalkedTowardThenEnds() {
		assertEquals(Step.FOLLOW, walking(partial));
		assertFalse(paceUp.noWay(), "no way, before the answer");
		searches.getFirst().complete(new FakePath(false));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
		assertTrue(paceUp.noWay(), "a way, though no pace has one");
		paceUp.reset();
		assertFalse(paceUp.noWay(), "no way, for a new walk");
		assertSearches(1);
	}

	@Test
	void aWayTheWalkerFindsLaterIsAWay() {
		assertEquals(Step.FOLLOW, walking(partial));
		searches.getFirst().complete(new FakePath(false));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(reaching));
		assertFalse(paceUp.noWay(), "no way, though the last path reaches");
	}

	@Test
	void aFailedSearchIsNoWay() {
		assertEquals(Step.FOLLOW, walking(partial));
		searches.getFirst().completeExceptionally(new IllegalStateException("search test failure"));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
		assertFalse(paceUp.noWay(), "a failed search says nothing of the way");
		assertSearches(1);
	}

	@Test
	void aBodyThatCannotSprintAsksForNothing() {
		canSprint = false;
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
		assertSearches(0);
		assertFalse(paceUp.noWay(), "no way, though it never asked");
	}

	@Test
	void staminaBackLaterInTheWalkAsksForNothing() {
		canSprint = false;
		assertEquals(Step.FOLLOW, walking(partial));
		canSprint = true;
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
		assertSearches(0);
		assertFalse(paceUp.noWay(), "no way, though it never asked");
	}

	@Test
	void staminaGoneBeforeTheAnswerDoesNotPaceUp() {
		assertEquals(Step.FOLLOW, walking(partial));
		canSprint = false;
		searches.getFirst().complete(reaching);
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
	}

	@Test
	void stuckWithNoPathAtAllEndsTheLeg() {
		assertEquals(Step.END, stuck(null));
		assertSearches(0);
	}

	@Test
	void stuckBeforeTheAnswerWaitsThenRestarts() {
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.FOLLOW, stuck(partial));
		assertEquals(Step.FOLLOW, stuck(partial));
		searches.getFirst().complete(reaching);
		assertEquals(Step.RESTART, stuck(partial));
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, null, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void stuckBeforeAnAnswerThatDoesNotReachEndsTheLeg() {
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.FOLLOW, stuck(partial));
		searches.getFirst().complete(new FakePath(false));
		assertEquals(Step.END, stuck(partial));
	}

	@Test
	void aPartialPathThatEndsOnItsFirstTickAsksToo() {
		// The thief already stands where walking ends
		assertEquals(Step.FOLLOW, stuck(partial));
		assertSearches(1);
	}

	@Test
	void stuckOnTheOldPathAfterPacingUpRestartsOnce() {
		pacesUp();
		assertEquals(Step.RESTART, tick(WalkStatus.STUCK, partial, Pace.FASTEST));
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, null, Pace.FASTEST));
		// Even a finder that gives the same path again does not loop
		assertEquals(Step.END, tick(WalkStatus.STUCK, partial, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void aRestartThatFindsNoPathEndsTheLeg() {
		pacesUp();
		assertEquals(Step.RESTART, tick(WalkStatus.STUCK, partial, Pace.FASTEST));
		assertEquals(Step.END, tick(WalkStatus.STUCK, null, Pace.FASTEST));
	}

	@Test
	void aPartialPathFoundAtFastestEndsTheLeg() {
		pacesUp();
		var fastestPartial = new FakePath(false);
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, fastestPartial, Pace.FASTEST));
		assertEquals(Step.END, tick(WalkStatus.STUCK, fastestPartial, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void outOfStaminaOnTheFastestPathEndsTheLeg() {
		pacesUp();
		canSprint = false;
		assertEquals(Step.END, tick(WalkStatus.STUCK, reaching, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void anAnswerIsDroppedOnceTheWalkersOwnPathReaches() {
		// The walker searched again by itself, off its path
		assertEquals(Step.FOLLOW, walking(partial));
		searches.getFirst().complete(reaching);
		assertEquals(Step.FOLLOW, walking(reaching));
		assertEquals(Step.FOLLOW, walking(partial));
		assertEquals(Step.END, stuck(partial));
	}

	@Test
	void aLateAnswerDoesNotRestartAWalkThatAsksForNothing() {
		assertEquals(Step.FOLLOW, walking(partial));
		paceUp.reset();
		searches.getFirst().complete(reaching);
		// Entered at FASTEST: nothing of its own to ask, and nothing left over
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, partial, Pace.FASTEST));
		assertEquals(Step.END, tick(WalkStatus.STUCK, partial, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void aLateAnswerDoesNotTouchTheNextWalk() {
		assertEquals(Step.FOLLOW, walking(partial));
		paceUp.reset();
		searches.getFirst().complete(reaching);
		assertEquals(Step.FOLLOW, walking(null));
		assertEquals(Step.FOLLOW, walking(new FakePath(false)));
		// It waits for its own answer
		assertSearches(2);
		searches.getLast().complete(new FakePath(false));
		assertEquals(Step.END, stuck(new FakePath(false)));
	}

	@Test
	void eachWalkAsksOnce() {
		assertEquals(Step.FOLLOW, walking(partial));
		searches.getLast().complete(new FakePath(false));
		assertEquals(Step.FOLLOW, walking(partial));
		// Another partial path of the same walk
		assertEquals(Step.FOLLOW, walking(new FakePath(false)));
		assertSearches(1);
		paceUp.reset();
		assertEquals(Step.FOLLOW, walking(partial));
		assertSearches(2);
	}

	@Test
	void aPacedUpWalkPastTheEntranceNeitherAsksNorRestarts() {
		pacesUp();
		// The brain walks to the same goal under the inside rule, at the same pace
		paceUp.reset();
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, null, Pace.FASTEST));
		assertEquals(Step.FOLLOW, tick(WalkStatus.WALKING, partial, Pace.FASTEST));
		assertEquals(Step.END, tick(WalkStatus.STUCK, partial, Pace.FASTEST));
		assertSearches(1);
	}

	@Test
	void aWalkPastTheEntranceBeforeTheAnswerAsksItself() {
		assertEquals(Step.FOLLOW, walking(partial));
		paceUp.reset();
		searches.getFirst().complete(reaching);
		assertEquals(Step.FOLLOW, walking(partial));
		assertSearches(2);
		searches.getLast().complete(reaching);
		assertEquals(Step.PACE_UP, walking(partial));
	}
}
