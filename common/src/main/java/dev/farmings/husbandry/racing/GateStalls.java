package dev.farmings.husbandry.racing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Which horse at the start gate takes which stall (docs/multiblocks/race-track.md). A stall is one block and a horse is wider, so a horse
 * in its own stall reaches into its neighbours' too: each horse is matched to its nearest free stall, the closest pairs first. Plain Java;
 * positions are world x and z in metres.
 */
public final class GateStalls {
	private GateStalls() {
	}

	/**
	 * Matches horses to stalls.
	 *
	 * @param stalls the stalls' middles, {x, z}; each is a block wide
	 * @param horses the horses' middles, {x, z}
	 * @param halfWidth half a horse's width
	 * @return for each horse the index of its stall, or -1 when it has none
	 */
	public static int[] match(List<double[]> stalls, List<double[]> horses, double halfWidth) {
		record Pair(int horse, int stall, double distance) {
		}
		List<Pair> pairs = new ArrayList<>();
		for (int h = 0; h < horses.size(); h++) {
			boolean linedUp = linedUp(stalls, horses.get(h));
			for (int s = 0; s < stalls.size(); s++) {
				double dx = horses.get(h)[0] - stalls.get(s)[0];
				double dz = horses.get(h)[1] - stalls.get(s)[1];
				if (linedUp || (Math.abs(dx) < 0.5 + halfWidth && Math.abs(dz) < 0.5 + halfWidth)) {
					pairs.add(new Pair(h, s, Math.hypot(dx, dz)));
				}
			}
		}
		// a lined-up horse goes before one that only reaches in from outside, whatever the distance
		pairs.sort(Comparator.comparing((Pair p) -> !linedUp(stalls, horses.get(p.horse)))
				.thenComparingDouble(Pair::distance).thenComparingInt(Pair::horse).thenComparingInt(Pair::stall));
		int[] out = new int[horses.size()];
		Arrays.fill(out, -1);
		boolean[] taken = new boolean[stalls.size()];
		for (Pair p : pairs) {
			if (out[p.horse] < 0 && !taken[p.stall]) {
				out[p.horse] = p.stall;
				taken[p.stall] = true;
			}
		}
		return out;
	}

	/** Whether the horse's middle is over one of the stalls. */
	public static boolean linedUp(List<double[]> stalls, double[] horse) {
		for (double[] s : stalls) {
			if (Math.abs(horse[0] - s[0]) <= 0.5 && Math.abs(horse[1] - s[1]) <= 0.5) {
				return true;
			}
		}
		return false;
	}
}
