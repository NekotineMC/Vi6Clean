package fr.nekotine.vi6clean.bot;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;

import fr.nekotine.core.navigation.Pace;
import fr.nekotine.core.navigation.PathWalker;
import fr.nekotine.core.navigation.WalkStatus;

/**
 * Decides when a roaming thief paces up (Story 7.21): when the path its walker
 * found at {@link Pace#WALK} does not reach the goal, it asks once per walk for
 * a search at {@link Pace#FASTEST}, and paces up only if that one does. A body
 * that cannot sprint when that path is found asks for none during that walk.
 *
 * <p>
 * It only decides: the brain calls {@link #next} right after each tick of its
 * walker and does what the {@link Step} says, and calls {@link #reset} when it
 * starts or drops a walk. Main thread only; the search's answer is polled,
 * never waited for.
 */
final class PaceUp {

	/** What the brain does after a tick of its walker. */
	enum Step {
		/**
		 * Nothing: the leg goes on. The walker may already be {@link WalkStatus#STUCK},
		 * at the end of its partial path, while the search runs.
		 */
		FOLLOW,
		/** Set {@link Pace#FASTEST}: the walker then searches again by itself. */
		PACE_UP,
		/**
		 * Set {@link Pace#FASTEST} and walk to the same goal again: the walker stopped
		 * at the end of its partial path before it could search by itself.
		 */
		RESTART,
		/** The leg is over, as the walker reports: back to {@link Pace#WALK}. */
		END
	}

	/** Whether this walk has asked for its search, or could not. */
	private boolean asked;

	/** The search asked for and not answered yet, or {@code null}. */
	private @Nullable CompletableFuture<PathResult> answer;

	/**
	 * The partial path the walker followed when told to pace up, which it keeps
	 * until its own search lands, or {@code null}.
	 */
	private @Nullable PathResult outdated;

	/** Whether the search asked for found no way to the goal either. */
	private boolean noWay;

	/** Starts afresh, for a new walk or none: a pending answer is dropped. */
	void reset() {
		noWay = false;
		asked = false;
		answer = null;
		outdated = null;
	}

	/**
	 * @param status
	 *            what the walker's tick returned
	 * @param path
	 *            the walker's {@link PathWalker#getPath() path} after that tick
	 * @param pace
	 *            the walker's pace
	 * @param canSprint
	 *            whether the body can sprint
	 * @param fastestSearch
	 *            starts a search of the same walk at {@link Pace#FASTEST}
	 */
	Step next(WalkStatus status, @Nullable PathResult path, Pace pace, boolean canSprint,
			Supplier<CompletableFuture<PathResult>> fastestSearch) {
		boolean stuck = status == WalkStatus.STUCK;
		if (path == null || path.canReachFinalPoint()) {
			// No path is no answer, and a goal the walker's path reaches needs no other
			answer = null;
			noWay = false;
			return stuck || status == WalkStatus.ARRIVED ? Step.END : Step.FOLLOW;
		}
		if (!asked && pace == Pace.WALK) {
			// Settled once: a body whose stamina comes back later in the walk does not
			// ask then
			asked = true;
			if (canSprint) {
				answer = fastestSearch.get();
			}
		}
		if (answer != null) {
			if (!answer.isDone()) {
				return Step.FOLLOW;
			}
			boolean found = reaches(answer);
			noWay = !found && !answer.isCompletedExceptionally();
			// Out of stamina since: the walker would search at WALK again
			boolean reaches = canSprint && found;
			answer = null;
			if (reaches && stuck) {
				return Step.RESTART;
			}
			if (reaches) {
				outdated = path;
				return Step.PACE_UP;
			}
		} else if (stuck && path == outdated) {
			// Only the path from before the pace-up: a partial one found at FASTEST ends
			// the leg
			outdated = null;
			return Step.RESTART;
		}
		return stuck ? Step.END : Step.FOLLOW;
	}

	/**
	 * @return whether neither pace has a way to this walk's goal; {@code false}
	 *         while that is not known: no answer yet, a failed search, or a body
	 *         that could not sprint when it was to ask
	 */
	boolean noWay() {
		return noWay;
	}

	private static boolean reaches(CompletableFuture<PathResult> done) {
		if (done.isCompletedExceptionally()) {
			return false;
		}
		var path = done.join();
		return path != null && path.canReachFinalPoint();
	}
}
