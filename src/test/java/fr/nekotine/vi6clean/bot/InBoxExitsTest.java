package fr.nekotine.vi6clean.bot;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

/**
 * Which {@link RoamAreas.ExitSpot exit spots} a chasing guard and a fleeing
 * thief may walk to, with no server: sent to any other, a thief would run
 * against a wall. The coordinates follow the test bundle: Couloir's fallback
 * stands at {@code 107 13 197}, on top of the outer wall, walked on through the
 * box's face at {@code 107 13 198}.
 */
class InBoxExitsTest {

	/** The spot of an exit box's own cell: a thief leaves on the step into it. */
	private static RoamAreas.ExitSpot inBox(double x, double y, double z) {
		return new RoamAreas.ExitSpot("exit", loc(x, y, z), null);
	}

	/** A fallback spot outside the box, walked on through {@code through}. */
	private static RoamAreas.ExitSpot fallback(double x, double y, double z, double throughX, double throughY,
			double throughZ) {
		return new RoamAreas.ExitSpot("exit", loc(x, y, z), loc(throughX, throughY, throughZ));
	}

	private static Location loc(double x, double y, double z) {
		// The brains never read the world of a spot, only its coordinates
		return new Location(null, x, y, z);
	}

	@Test
	void fallbackSpotsAreSkippedAndTheOrderOfTheRestKept() {
		var jardin = inBox(189.5, 10, 99.5);
		var couloir = fallback(107.5, 13, 197.5, 107.5, 13, 198.5);
		var secretariat = inBox(200.5, 13, 146.5);
		var kept = InBoxExits.inBoxSpots(List.of(jardin, couloir, secretariat));
		assertEquals(List.of(jardin, secretariat), kept);
	}

	@Test
	void inBoxSpotsAreAllKept() {
		var hangar = inBox(108.5, 9, 99.5);
		var camion = inBox(102.5, 16, 142.5);
		assertEquals(List.of(hangar, camion), InBoxExits.inBoxSpots(List.of(hangar, camion)));
	}

	@Test
	void aMapWithOnlyFallbackSpotsLeavesNoneToWalkTo() {
		// Couloir alone: the thief keeps roaming and the guard closes in, as
		// on a map whose exits have no spot at all
		var couloir = fallback(107.5, 13, 197.5, 107.5, 13, 198.5);
		assertEquals(List.of(), InBoxExits.inBoxSpots(List.of(couloir)));
	}

	@Test
	void noSpotsStayNone() {
		assertEquals(List.of(), InBoxExits.inBoxSpots(List.of()));
	}
}
