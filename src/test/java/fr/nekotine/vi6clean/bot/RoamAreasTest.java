package fr.nekotine.vi6clean.bot;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Story 5.5: how {@link RoamAreas#pick} draws the next goal, with no server.
 * Story 7.7: which cell {@link RoamAreas#standableBelow} snaps a point to.
 */
class RoamAreasTest {

	private static final List<String> AREAS = List.of("a", "b", "c", "d");

	@Test
	void neverPicksTheCurrentGoalWithTwoAreasOrMore() {
		var random = new Random(1);
		for (var areas : List.of(List.of("a", "b"), AREAS)) {
			var seen = new HashSet<String>();
			String current = null;
			for (int i = 0; i < 1000; i++) {
				var next = RoamAreas.pick(areas, current, random);
				assertTrue(areas.contains(next), next + " is not an area");
				assertNotEquals(current, next, "picked the current goal again");
				seen.add(next);
				current = next;
			}
			assertEquals(new HashSet<>(areas), seen, "some areas were never picked");
		}
	}

	@Test
	void aGoalOutsideTheAreasMayGoAnywhere() {
		var random = new Random(3);
		var seen = new HashSet<String>();
		for (int i = 0; i < 1000; i++) {
			seen.add(RoamAreas.pick(AREAS, "entrance", random));
		}
		assertEquals(new HashSet<>(AREAS), seen);
	}

	@Test
	void theSameSeedGivesTheSameSequence() {
		assertEquals(sequence(42), sequence(42));
		assertNotEquals(sequence(42), sequence(7));
	}

	private static List<String> sequence(long seed) {
		var random = new Random(seed);
		var picks = new ArrayList<String>();
		String current = null;
		for (int i = 0; i < 50; i++) {
			current = RoamAreas.pick(AREAS, current, random);
			picks.add(current);
		}
		return picks;
	}

	@Test
	void oneAreaIsPickedAgain() {
		var random = new Random(5);
		assertEquals("a", RoamAreas.pick(List.of("a"), null, random));
		assertEquals("a", RoamAreas.pick(List.of("a"), "a", random));
	}

	@Test
	void noAreaGivesNull() {
		assertNull(RoamAreas.pick(List.<String>of(), null, new Random(5)));
		assertNull(RoamAreas.pick(List.<String>of(), "a", new Random(5)));
	}

	/** @return cells standable at exactly the given {x, y, z} */
	private static RoamAreas.Cells only(int[]... cells) {
		var set = new HashSet<List<Integer>>();
		for (var c : cells) {
			set.add(List.of(c[0], c[1], c[2]));
		}
		return (x, y, z) -> set.contains(List.of(x, y, z));
	}

	@Test
	void aPointMidAirSnapsToTheFloorBelowIt() {
		// Seen 2 blocks above standing height: feet at y 66, floor feet at y 64
		var cell = RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, only(new int[]{10, 64, 20}));
		assertArrayEquals(new int[]{10, 64, 20}, cell);
	}

	@Test
	void aStandablePointStaysInItsOwnBlock() {
		var cell = RoamAreas.standableBelow(10.5, 64.2, 20.5, 0.3, only(new int[]{10, 64, 20}, new int[]{10, 63, 20}));
		assertArrayEquals(new int[]{10, 64, 20}, cell);
	}

	@Test
	void aLedgeTheFootprintOverlapsSnapsToTheHighestBlock() {
		// The point's column has its floor 4 blocks down; the column at x + 1, which
		// the footprint overlaps, a ledge 1 block down
		var cell = RoamAreas.standableBelow(10.8, 66, 20.5, 0.3, only(new int[]{10, 62, 20}, new int[]{11, 65, 20}));
		assertArrayEquals(new int[]{11, 65, 20}, cell);
		// The point's own column has no floor within the depth at all
		cell = RoamAreas.standableBelow(10.8, 66, 20.5, 0.3, only(new int[]{11, 63, 20}));
		assertArrayEquals(new int[]{11, 63, 20}, cell);
	}

	@Test
	void theOwnColumnWinsATieThenXThenZ() {
		// Footprint over x 9..10 and z 19..20 from (9.8, 19.8)
		var all = only(new int[]{9, 64, 19}, new int[]{10, 64, 19}, new int[]{9, 64, 20}, new int[]{10, 64, 20});
		assertArrayEquals(new int[]{9, 64, 19}, RoamAreas.standableBelow(9.8, 65, 19.8, 0.3, all));
		var others = only(new int[]{10, 64, 19}, new int[]{9, 64, 20}, new int[]{10, 64, 20});
		assertArrayEquals(new int[]{9, 64, 20}, RoamAreas.standableBelow(9.8, 65, 19.8, 0.3, others));
		var lastTwo = only(new int[]{10, 64, 19}, new int[]{10, 64, 20});
		assertArrayEquals(new int[]{10, 64, 19}, RoamAreas.standableBelow(9.8, 65, 19.8, 0.3, lastTwo));
	}

	@Test
	void columnsTheFootprintDoesNotOverlapAreIgnored() {
		// From the block centre, a 0.3 footprint stays in its own column
		assertNull(RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, only(new int[]{11, 65, 20}, new int[]{9, 65, 20})));
		// A footprint edge exactly on a block face only touches the next column
		assertNull(RoamAreas.standableBelow(10.75, 66, 20.5, 0.25, only(new int[]{11, 65, 20})));
	}

	@Test
	void aFloorBetweenThePointAndALowerSpotHidesIt() {
		// A solid block at y 64 under the point, a standable cell below it at y 62
		RoamAreas.Cells cells = new RoamAreas.Cells() {
			@Override
			public boolean standable(int x, int y, int z) {
				return x == 10 && y == 62 && z == 20;
			}

			@Override
			public boolean passable(int x, int y, int z) {
				return !(x == 10 && y == 64 && z == 20);
			}
		};
		assertNull(RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, cells));
		// The column is closed, not the scan: a neighbour column the footprint
		// overlaps still counts
		RoamAreas.Cells beside = new RoamAreas.Cells() {
			@Override
			public boolean standable(int x, int y, int z) {
				return (x == 10 || x == 11) && y == 62 && z == 20;
			}

			@Override
			public boolean passable(int x, int y, int z) {
				return !(x == 10 && y == 64 && z == 20);
			}
		};
		assertArrayEquals(new int[]{11, 62, 20}, RoamAreas.standableBelow(10.8, 66, 20.5, 0.3, beside));
	}

	@Test
	void nothingWithinTheDepthGivesNull() {
		int depth = RoamAreas.SNAP_DEPTH;
		assertArrayEquals(new int[]{10, 66 - depth, 20},
				RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, only(new int[]{10, 66 - depth, 20})));
		assertNull(RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, only(new int[]{10, 65 - depth, 20})));
		assertNull(RoamAreas.standableBelow(10.5, 66, 20.5, 0.3, (x, y, z) -> false));
	}
}
