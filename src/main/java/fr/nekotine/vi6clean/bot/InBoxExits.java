package fr.nekotine.vi6clean.bot;

import java.util.List;

import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import fr.nekotine.vi6clean.map.Vi6Map;

/**
 * The exit spots a chasing guard and a fleeing thief both use, so that the
 * guard cuts toward the spots a thief walks to: the {@link RoamAreas#exitSpots
 * exit spots} in an exit box's own cell. Exits with only a fallback spot are
 * left out, as exits with no spot are. Read once per map, when first needed.
 */
public final class InBoxExits {

	/** The map whose spots are kept, or {@code null}. */
	private @Nullable Vi6Map map;

	private List<RoamAreas.ExitSpot> spots = List.of();

	/** @return the in-box exit spots of {@code map}, by exit name */
	public List<RoamAreas.ExitSpot> spots(Vi6Map map, World world) {
		if (this.map != map) {
			spots = inBoxSpots(RoamAreas.exitSpots(map, world));
			this.map = map;
		}
		return spots;
	}

	/**
	 * A fallback spot lies outside its box, and has a
	 * {@link RoamAreas.ExitSpot#through() walk-on} cell: {@link RoamingBrain} holds
	 * the forward key through the box's face from there. A fleeing thief and a
	 * chasing guard only walk to a spot and stop. A thief would spend a walk that
	 * gets stuck against Couloir's spot, on top of a wall no path climbs, and a
	 * guard would cut its retreat toward a spot no fleeing thief walks to.
	 *
	 * @return {@code spots} without the fallbacks, in their order
	 */
	static List<RoamAreas.ExitSpot> inBoxSpots(List<RoamAreas.ExitSpot> spots) {
		return spots.stream().filter(spot -> spot.through() == null).toList();
	}
}
