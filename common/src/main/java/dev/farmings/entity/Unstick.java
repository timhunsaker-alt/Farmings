package dev.farmings.entity;

import net.minecraft.world.entity.PathfinderMob;

/**
 * An animal walking somewhere that makes no headway, snagged on a gate post or jostled to a spot its path ends at: two checks a second
 * apart with almost no movement give it a small push toward where it is going, as a snagged animal slides off a post corner, and a fresh
 * path. The sheep's place goal and the cow's milking goal both use it; the goal calling it must tick every tick, as it counts by the
 * animal's own tick.
 */
final class Unstick {
	private double lastX = Double.NaN;
	private double lastZ = Double.NaN;
	private int still;

	/** Called each tick while the animal is heading for (x, z). */
	void tick(PathfinderMob mob, double x, double z) {
		double moved = Double.isNaN(lastX) ? 1 : Math.abs(mob.getX() - lastX) + Math.abs(mob.getZ() - lastZ);
		if (mob.tickCount % 20 != 0) {
			return;
		}
		lastX = mob.getX();
		lastZ = mob.getZ();
		still = moved < 0.15 ? still + 1 : 0;
		if (still >= 2) {
			double dx = x - mob.getX();
			double dz = z - mob.getZ();
			double d = Math.sqrt(dx * dx + dz * dz);
			if (d > 0.01) {
				mob.push(dx / d * 0.25, 0.0, dz / d * 0.25);
			}
			mob.getNavigation().stop();
			still = 0;
		}
	}

	/** It has arrived: the count starts again. */
	void reset() {
		still = 0;
	}
}
