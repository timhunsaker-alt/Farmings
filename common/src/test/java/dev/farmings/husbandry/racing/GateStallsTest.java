package dev.farmings.husbandry.racing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Horses to stalls, against docs/multiblocks/race-track.md. A horse is 1.4 wide and a stall one block. */
class GateStallsTest {
	private static final double HALF = 0.7;

	/** {@code n} stalls side by side along z, the first with its middle at (0.5, 0.5). */
	private static List<double[]> stalls(int n) {
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			out.add(new double[] {0.5, i + 0.5});
		}
		return out;
	}

	private static double[] at(double z) {
		return new double[] {0.5, z};
	}

	@Test
	void everyHorseKeepsTheStallItStandsIn() {
		// listed out of order and off the middles, as the world may hand them over
		assertArrayEquals(new int[] {2, 0, 3, 1}, GateStalls.match(stalls(4), List.of(at(2.8), at(0.7), at(3.4), at(1.2)), HALF));
	}

	@Test
	void aFullGateLeavesNoHorseOut() {
		Random r = new Random(1);
		for (int run = 0; run < 2000; run++) {
			int n = 3 + r.nextInt(8);
			List<double[]> horses = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				horses.add(new double[] {r.nextDouble(), r.nextDouble() * n});     // anywhere on the stall line, bunched or not
			}
			int[] got = GateStalls.match(stalls(n), horses, HALF);
			assertEquals(n, java.util.Arrays.stream(got).filter(s -> s >= 0).distinct().count(), "run " + run);
		}
	}

	@Test
	void twoHorsesInOneStallTakeTwoStalls() {
		int[] got = GateStalls.match(stalls(4), List.of(at(1.5), at(1.6)), HALF);
		assertArrayEquals(new int[] {1, 2}, got);
	}

	@Test
	void aHorseBesideTheRailTakesNoLinedUpHorsesStall() {
		// two horses crowd the first stall, so the second of them needs the stall next to it, 0.9 away. The horse outside reaches into that
		// stall and is nearer its middle (0.7), but it isn't lined up
		assertArrayEquals(new int[] {0, 1, -1}, GateStalls.match(stalls(2), List.of(at(0.5), at(0.6), at(2.2)), HALF));
		assertArrayEquals(new int[] {-1, 0, 1, 2}, GateStalls.match(stalls(3), List.of(at(-0.3), at(0.5), at(1.5), at(2.5)), HALF));
		// with that stall free it may have it, but not one it doesn't touch
		assertArrayEquals(new int[] {0}, GateStalls.match(stalls(3), List.of(at(-0.3)), HALF));
		assertArrayEquals(new int[] {-1}, GateStalls.match(stalls(3), List.of(at(-0.8)), HALF));
	}

	@Test
	void horsesBeyondTheStallsAreLeftOut() {
		int[] got = GateStalls.match(stalls(3), List.of(at(0.5), at(1.5), at(2.5), at(1.9)), HALF);
		assertArrayEquals(new int[] {0, 1, 2, -1}, got);
	}
}
