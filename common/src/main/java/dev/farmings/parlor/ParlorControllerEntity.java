package dev.farmings.parlor;

import dev.farmings.FarmingsBlocks;
import dev.farmings.entity.CattleEntity;
import dev.farmings.husbandry.Stage;
import dev.farmings.husbandry.parlor.BulkTank;
import dev.farmings.husbandry.parlor.ParlorCheck;
import dev.wildcatter.multiblock.BigParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The parlor's controller (docs/multiblocks/parlor.md): checks the structure once a second and, while it is formed, the pump runs and the
 * tank has room and is cold enough, calls the lactating cows of its barn (the barn its cow lane reaches) along the lane to the holding pen,
 * sends each waiting cow to a free stall and milks her there into the bulk tank. Cows come in turns of one a stall: the turn walks home
 * together once every cow in it is milked, and the next turn is called only when the lane is clear, because one lane carries cows both
 * ways. A fault (NO LANE TO BARN, NO POWER, TANK FULL, TANK WARM) stops milking; the cows are not harmed and keep their milk.
 */
public class ParlorControllerEntity extends BlockEntity {
	public static final int CHECK_TICKS = 20;
	/** How far around the parlor its barn's cows are looked for: a 64-cell lane plus a 50-cell barn. */
	public static final int CALL_RADIUS = 128;
	private static final double AT_STAND_SQ = 0.6 * 0.6;

	private ParlorCheck check;
	private String fault = "";
	private dev.farmings.husbandry.lane.LanePath.Link link;

	public ParlorControllerEntity(BlockPos pos, BlockState state) {
		super(FarmingsBlocks.PARLOR_CONTROLLER_ENTITY, pos, state);
	}

	public void refresh(Level level) {
		check = ParlorWorld.check(level, worldPosition);
		link = check.formed() ? dev.farmings.husbandry.lane.LanePath.find(ParlorWorld.laneGrid(level), stallCells(), check.stalls()) : null;
	}

	/** The pen, lane and barn this parlor reaches, or null before it forms. */
	public dev.farmings.husbandry.lane.LanePath.Link link() {
		return link;
	}

	public boolean linked() {
		return link != null && link.linked();
	}

	/** The barn controller this parlor milks for, or null. */
	public BlockPos barn() {
		return linked() ? pos(link.barnController()) : null;
	}

	private List<dev.farmings.husbandry.lane.LanePath.Pos> stallCells() {
		List<dev.farmings.husbandry.lane.LanePath.Pos> out = new ArrayList<>();
		for (int i = 0; i < check.stalls(); i++) {
			if (check.sheepStall(i)) {
				continue;      // a sheep stall is not on a cow's lane
			}
			for (int az = 1; az <= 2; az++) {
				BlockPos p = at(check.pumpX() + 1 + i, floorY(), az);
				out.add(new dev.farmings.husbandry.lane.LanePath.Pos(p.getX(), p.getY(), p.getZ()));
			}
		}
		return out;
	}

	private static BlockPos pos(dev.farmings.husbandry.lane.LanePath.Pos p) {
		return new BlockPos(p.x(), p.y(), p.z());
	}

	/** The lane from the barn's alley to the pen, as block positions; reversed, the way home. */
	private List<BlockPos> route(boolean home) {
		List<BlockPos> out = new ArrayList<>();
		for (dev.farmings.husbandry.lane.LanePath.Pos p : link.route()) {
			out.add(pos(p));
		}
		if (home) {
			java.util.Collections.reverse(out);
		}
		return out;
	}

	/**
	 * Sends her home: back along the lane and on to her own barn stall, so she counts as walking home through the barn alley too and the
	 * next turn is not called into the alley she is still walking (2026-12-02).
	 */
	private void sendHome(CattleEntity c) {
		List<BlockPos> way = route(true);
		BlockPos stall = c.stallStand();
		if (stall != null && (way.isEmpty() || !way.get(way.size() - 1).equals(stall))) {
			way.add(stall);
		}
		c.walkRoute(way, null, true);
	}

	/** Whether she stands in the holding pen: within a block of a pen cell's centre (the pathfinder stops short of centres for a cow). */
	private boolean inPen(CattleEntity c) {
		for (dev.farmings.husbandry.lane.LanePath.Pos p : link.pen()) {
			double dx = c.getX() - (p.x() + 0.5);
			double dz = c.getZ() - (p.z() + 0.5);
			if (dx * dx + dz * dz < 1.0 && Math.abs(c.getY() - p.y()) <= 1.5) {
				return true;
			}
		}
		return false;
	}

	public ParlorCheck check() {
		return check;
	}

	public boolean formed() {
		return check != null && check.formed();
	}

	public String fault() {
		return fault;
	}

	// ---- animal health at milking (docs/animal-health.md): teat dip, the waste milk can, contagious mastitis ----

	/** Cows the loaded teat dip will still dip. */
	private int teatDips;
	/** Per stall: the last animal milked there had clinical or chronic mastitis (not saved). */
	private boolean[] lastMastitis = new boolean[0];

	public int teatDips() {
		return teatDips;
	}

	public void addTeatDip(int n) {
		teatDips += n;
		setChanged();
	}

	/** The waste milk can within 4 blocks of the controller, or null. */
	public dev.farmings.health.HealthBlocks.@org.jspecify.annotations.Nullable WasteCanEntity wasteCan(Level level) {
		for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-4, -2, -4), worldPosition.offset(4, 2, 4))) {
			if (level.getBlockEntity(p) instanceof dev.farmings.health.HealthBlocks.WasteCanEntity can) {
				return can;
			}
		}
		return null;
	}

	/** A withheld animal can be milked only into a waste can with room. */
	private boolean canMilk(Level level, dev.farmings.husbandry.health.HealthRecord r, double litres) {
		if (!r.milkHeld(level.getGameTime())) {
			return true;
		}
		var can = wasteCan(level);
		return can != null && can.room() >= litres;
	}

	/**
	 * Health at the stall: contagious mastitis from the unit's last cow, the post-milking dip, and where the milk goes. Returns true if her
	 * milk went to the tank, false if to the waste can (it has been taken either way).
	 */
	private boolean healthAtMilking(Level level, int stall, dev.farmings.husbandry.health.HealthRecord r, dev.farmings.genetics.Species sp, double litres) {
		long now = level.getGameTime();
		if (lastMastitis.length != check.stalls()) {
			lastMastitis = new boolean[check.stalls()];
		}
		var rules = level instanceof net.minecraft.server.level.ServerLevel sl ? dev.farmings.health.FarmingsRules.model(sl.getServer())
				: new dev.farmings.husbandry.health.HealthModel.Rules(false, false, false);
		if (stall >= 0 && stall < lastMastitis.length && lastMastitis[stall]) {
			double roll = new java.util.SplittableRandom(level.getGameTime() * 31 + stall + r.encode().length()).nextDouble();
			dev.farmings.husbandry.health.HealthModel.parlorExposure(r, now, teatDips > 0, roll, rules, sp);
		}
		boolean held = r.milkHeld(now);
		if (teatDips > 0) {
			teatDips--;
			r.dipTeats(now);
		}
		if (stall >= 0 && stall < lastMastitis.length) {
			lastMastitis[stall] = r.has(dev.farmings.husbandry.health.Disease.MASTITIS, dev.farmings.husbandry.health.HealthRecord.Stage.SICK)
					|| r.has(dev.farmings.husbandry.health.Disease.MASTITIS, dev.farmings.husbandry.health.HealthRecord.Stage.CHRONIC);
		}
		if (held) {
			var can = wasteCan(level);
			if (can != null) {
				can.add(litres);
			}
			return false;
		}
		return true;
	}

	@Override
	protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput out) {
		super.saveAdditional(out);
		out.putInt("TeatDips", teatDips);
	}

	@Override
	protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
		super.loadAdditional(in);
		teatDips = in.getIntOr("TeatDips", 0);
	}

	// ---- positions: drawn with the controller at 0, the tank towards +x, the stalls towards +z ----

	private BlockPos at(int ax, int y, int az) {
		int[] w = check.orientation().world(ax, az);
		return new BlockPos(worldPosition.getX() + w[0], y, worldPosition.getZ() + w[1]);
	}

	private int floorY() {
		return worldPosition.getY() - 1;
	}

	public PumpEntity pump(Level level) {
		return BigParts.entity(level, at(check.pumpX(), floorY(), 0)) instanceof PumpEntity p ? p : null;
	}

	public TankEntity tank(Level level) {
		return BigParts.entity(level, at(1, floorY(), 0)) instanceof TankEntity t ? t : null;
	}

	/** Where a cow stands in stall {@code i} (0-based): the stall's first cell, on its low top. */
	public BlockPos standPos(int i) {
		return at(check.pumpX() + 1 + i, floorY(), 1);
	}

	// ---- running ----

	public void serverTick(Level level) {
		long t = level.getGameTime() + worldPosition.hashCode();
		if (check == null || Math.floorMod(t, (long) CHECK_TICKS) == 0) {
			refresh(level);
		}
		if (!formed() || Math.floorMod(t, (long) CHECK_TICKS) != 1) {
			return;
		}
		milk(level, CHECK_TICKS);
	}

	/** One round of milking for {@code ticks} of time. Run once a second; tests call it directly. */
	public void milk(Level level, int ticks) {
		if (!formed()) {
			return;
		}
		PumpEntity pump = pump(level);
		TankEntity tankEntity = tank(level);
		if (pump == null || tankEntity == null) {
			fault = "NO PUMP OR TANK";
			return;
		}
		BulkTank tank = tankEntity.tank();
		tankEntity.step(ticks);
		boolean sheepStalls = check.sheep().contains(Boolean.TRUE);
		boolean cowStalls = check.sheep().contains(Boolean.FALSE) || check.sheep().isEmpty();
		BlockPos shed = sheepStalls ? sheepShed(level) : null;
		if (sheepStalls) {
			milkEwes(level, pump, tankEntity, shed);
		}
		if (!cowStalls) {
			return;
		}
		if (!linked()) {
			if (!sheepStalls || shed == null) {
				fault = (sheepStalls ? "NO SHEEP SHED AND " : "") + "NO LANE TO BARN" + (link == null ? "" : ": " + link.problem());
			}
			if (!sheepStalls) {
				pump.setDemand(false);
			}
			return;
		}
		List<CattleEntity> herd = herd(level);
		boolean work = false;
		for (CattleEntity c : herd) {
			work |= c.milkKg() > 0 || standIndex(c) >= 0;
		}
		pump.setDemand(work || ewesWorking);
		fault = !pump.powered() ? (work ? "NO POWER" : "") : tank.room() <= 0 ? "TANK FULL" : tank.blocksMilking() ? "TANK WARM"
				: !tank.accepts(dev.farmings.husbandry.parlor.MilkKind.COW) ? tank.kind().holdsFault() : "";
		boolean ready = pump.powered() && tank.room() > 0 && !tank.blocksMilking() && tank.accepts(dev.farmings.husbandry.parlor.MilkKind.COW);
		int n = check.stalls();
		boolean[] taken = new boolean[n];
		for (CattleEntity c : herd) {
			int i = standIndex(c);
			if (i < 0) {
				continue;
			}
			if (!ready) {
				c.setMilkingStand(null);
				sendHome(c);
				continue;
			}
			taken[i] = true;
			if (c.milkKg() <= 0) {
				continue;      // done: she waits in her stall for the rest of her turn
			}
			BlockPos p = standPos(i);
			double dx = c.getX() - (p.getX() + 0.5);
			double dz = c.getZ() - (p.getZ() + 0.5);
			if (dx * dx + dz * dz <= AT_STAND_SQ) {
				double litres = c.milkKg() / BulkTank.KG_PER_L;
				if (!canMilk(level, c.health(), litres)) {
					fault = wasteCan(level) == null ? "NO WASTE MILK CAN" : "WASTE CAN FULL";
					c.setMilkingStand(null);
					sendHome(c);
				} else if (tank.room() >= litres) {
					double fat = c.milkFatPct();
					double protein = c.milkProteinPct();
					c.takeMilk();
					if (healthAtMilking(level, i, c.health(), dev.farmings.genetics.Species.CATTLE, litres)) {
						tank.mixScc(litres, c.health().scc());
						tank.add(litres, BulkTank.MILK_IN_C, fat, protein, dev.farmings.husbandry.parlor.MilkKind.COW);
					}
					tankEntity.setChanged();
				}
			}
		}
		if (!ready) {
			// nothing to wait for: the cows called to the pen go home
			for (CattleEntity c : herd) {
				if (c.penSpot() != null) {
					sendHome(c);
				}
			}
			return;
		}
		// cows are milked in turns, because one lane carries cows both ways: when every cow in the stalls is done and nobody is still
		// walking in, the whole turn walks home together
		boolean inStalls = false;
		boolean allDone = true;
		boolean walkingIn = false;
		for (CattleEntity c : herd) {
			if (standIndex(c) >= 0) {
				inStalls = true;
				allDone &= c.milkKg() <= 0;
			} else if (c.penSpot() != null) {
				walkingIn = true;
			}
		}
		if (inStalls && allDone && !walkingIn) {
			for (CattleEntity c : herd) {
				if (standIndex(c) >= 0) {
					c.setMilkingStand(null);
					sendHome(c);
				}
			}
			inStalls = false;
		}
		// the next turn is called only when the parlor and lane are clear: one cow a cow stall, each to her own pen cell, no more than
		// the pen holds at 15 sq ft a cow
		boolean clear = !inStalls && !walkingIn;
		for (CattleEntity c : herd) {
			clear &= !c.walkingHome();
		}
		if (clear) {
			List<dev.farmings.husbandry.lane.LanePath.Pos> pen = link.pen();
			int cowStallCount = 0;
			for (int i = 0; i < n; i++) {
				if (!check.sheepStall(i)) {
					cowStallCount++;
				}
			}
			int turn = Math.min(cowStallCount, link.penCapacity());
			int called = 0;
			for (CattleEntity c : herd) {
				if (called >= turn) {
					break;
				}
				if (c.stage() == Stage.LACTATING_COW && c.milkKg() > 0 && canMilk(level, c.health(), c.milkKg() / BulkTank.KG_PER_L)) {
					c.walkRoute(route(false), pos(pen.get(called)), false);
					called++;
				}
			}
		}
		// a free stall takes the nearest cow that has reached the pen
		List<CattleEntity> waiting = new ArrayList<>();
		for (CattleEntity c : herd) {
			if (standIndex(c) < 0 && c.penSpot() != null && inPen(c)) {
				waiting.add(c);
			}
		}
		for (int i = 0; i < n && !waiting.isEmpty(); i++) {
			if (taken[i] || check.sheepStall(i)) {
				continue;
			}
			BlockPos p = standPos(i);
			CattleEntity best = null;
			double bestD = Double.MAX_VALUE;
			for (CattleEntity c : waiting) {
				double d = c.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
				if (d < bestD) {
					bestD = d;
					best = c;
				}
			}
			best.setMilkingStand(p);
			waiting.remove(best);
		}
		setChanged();
	}

	// ---- sheep stalls (docs/multiblocks/parlor.md, "Sheep stalls") ----

	private boolean ewesWorking;

	/** The sheep shed whose pen touches the entry end of a sheep stall, or null. */
	public BlockPos sheepShed(Level level) {
		for (int i = 0; i < check.stalls(); i++) {
			if (!check.sheepStall(i)) {
				continue;
			}
			BlockPos entry = at(check.pumpX() + 1 + i, floorY(), 2);
			if (dev.farmings.shed.ShedWorld.penFloor(level, entry)) {
				BlockPos c = dev.farmings.shed.ShedWorld.findShed(level, entry);
				if (c != null) {
					return c;
				}
			}
		}
		return null;
	}

	/**
	 * Milks the dairy ewes and does of the linked sheep shed: each free small stall calls one with milk in her udder; she walks up from the
	 * shed's pen, is milked into the tank, and goes home. The tank holds one milk kind (parlor.md): while it holds milk only that kind is
	 * called, and an empty tank calls whichever kind has the most milk waiting.
	 */
	private void milkEwes(Level level, PumpEntity pump, TankEntity tankEntity, BlockPos shed) {
		ewesWorking = false;
		if (shed == null || !(level.getBlockEntity(shed) instanceof dev.farmings.shed.ShedControllerEntity sc) || !(level instanceof net.minecraft.server.level.ServerLevel server)) {
			fault = "NO SHEEP SHED BESIDE THE SHEEP STALLS";
			return;
		}
		BulkTank tank = tankEntity.tank();
		List<dev.farmings.entity.SmallRuminant> flock = sc.members(server);
		java.util.Map<dev.farmings.husbandry.parlor.MilkKind, Double> waiting = new java.util.EnumMap<>(dev.farmings.husbandry.parlor.MilkKind.class);
		for (dev.farmings.entity.SmallRuminant s : flock) {
			if (s.dairy() && s.milkKg() > 0) {
				waiting.merge(s.milkKind(), s.milkKg(), Double::sum);
			}
		}
		boolean any = !waiting.isEmpty();
		ewesWorking = any;
		pump.setDemand(any);
		dev.farmings.husbandry.parlor.MilkKind want = null;
		if (tank.litres() > 1e-6) {
			want = tank.kind();
		} else {
			for (var e : waiting.entrySet()) {
				if (want == null || e.getValue() > waiting.get(want)) {
					want = e.getKey();
				}
			}
		}
		// one already on her way or on the stall keeps her kind until she is done
		for (dev.farmings.entity.SmallRuminant s : flock) {
			if (worldPosition.equals(s.reservedBy())) {
				want = s.milkKind();
				break;
			}
		}
		boolean blocked = want != null && !tank.accepts(want);
		if (any && want != null && !waiting.containsKey(want) && tank.litres() > 1e-6) {
			blocked = true;     // milk waits, but not of the kind the tank holds
		}
		boolean ready = pump.powered() && tank.room() > 0 && !tank.blocksMilking() && want != null && !blocked;
		fault = !pump.powered() ? (any ? "NO POWER" : "") : blocked ? tank.kind().holdsFault() : tank.room() <= 0 ? "TANK FULL" : tank.blocksMilking() ? "TANK WARM" : "";
		for (int i = 0; i < check.stalls(); i++) {
			if (!check.sheepStall(i)) {
				continue;
			}
			BlockPos p = standPos(i);
			dev.farmings.entity.SmallRuminant here = null;
			for (dev.farmings.entity.SmallRuminant s : flock) {
				if (worldPosition.equals(s.reservedBy()) && p.equals(s.sentTo())) {
					here = s;
				}
			}
			if (here == null) {
				if (!ready) {
					continue;
				}
				for (dev.farmings.entity.SmallRuminant s : flock) {
					if (s.reservedBy() == null && s.dairy() && s.milkKg() > 0 && s.milkKind() == want
							&& canMilk(level, ((dev.farmings.health.HealthHost) s.animal()).health(), s.milkKg() / BulkTank.KG_PER_L)) {
						s.reserve(worldPosition);
						s.sendTo(p);
						break;
					}
				}
				continue;
			}
			if (!ready || here.milkKg() <= 0) {
				here.reserve(null);
				here.sendTo(null);
				continue;
			}
			net.minecraft.world.entity.animal.Animal a = here.animal();
			double d2 = a.distanceToSqr(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
			if (d2 < 4.0) {
				// within reach of the stall she is stepped up onto it, as dairy ewes and does are led into a raised parlor
				a.snapTo(p.getX() + 0.5, p.getY() + 0.2, p.getZ() + 0.5, a.getYRot(), a.getXRot());
				double litres = here.milkKg() / BulkTank.KG_PER_L;
				dev.farmings.health.HealthHost hh = (dev.farmings.health.HealthHost) a;
				if (canMilk(level, hh.health(), litres) && tank.room() >= litres) {
					double fat = here.milkFatPct();
					double protein = here.milkProteinPct();
					here.takeMilk();
					if (healthAtMilking(level, i, hh.health(), hh.species(), litres)) {
						tank.mixScc(litres, hh.health().scc());
						tank.add(litres, BulkTank.MILK_IN_C, fat, protein, here.milkKind());
					}
					tankEntity.setChanged();
				}
				here.reserve(null);
				here.sendTo(null);
			}
		}
	}

	/** Which of this parlor's stalls the cow has been sent to, or -1. */
	private int standIndex(CattleEntity c) {
		BlockPos s = c.milkingStand();
		if (s == null) {
			return -1;
		}
		for (int i = 0; i < check.stalls(); i++) {
			if (standPos(i).equals(s)) {
				return i;
			}
		}
		return -1;
	}

	/** The cows housed in the barn this parlor's lane reaches. */
	private List<CattleEntity> herd(Level level) {
		BlockPos barn = barn();
		AABB box = new AABB(worldPosition).inflate(CALL_RADIUS, 8, CALL_RADIUS);
		return level.getEntitiesOfClass(CattleEntity.class, box, c -> !c.isBaby() && c.isAlive() && barn.equals(c.stallController()));
	}

	public String readout(Level level) {
		if (check == null) {
			return "Parlor: not checked yet";
		}
		if (!check.formed()) {
			return "Parlor: " + check.status();
		}
		TankEntity tank = tank(level);
		String milk = tank == null ? "" : String.format(", tank %.0f L at %.1f C", tank.tank().litres(), tank.tank().tempC());
		String lane = linked() ? ", linked to the barn at " + barn().toShortString() + " (pen holds " + link.penCapacity() + ")" : "";
		BlockPos shed = check.sheep().contains(Boolean.TRUE) ? sheepShed(level) : null;
		if (shed != null) {
			lane += ", sheep stalls fed from the shed at " + shed.toShortString();
		}
		if (tank != null && tank.tank().kind() != dev.farmings.husbandry.parlor.MilkKind.COW) {
			milk += " (" + tank.tank().kind().label() + " milk)";
		}
		if (tank != null && tank.tank().litres() > 1e-6) {
			milk += String.format(java.util.Locale.ROOT, ", tank SCC %,.0f/mL", tank.tank().scc()) + (tank.tank().highScc() ? " HIGH SCC" : "");
		}
		var can = wasteCan(level);
		String health = (teatDips > 0 ? ", teat dip for " + teatDips + " cows" : ", NO TEAT DIP")
				+ (can == null ? ", no waste milk can" : String.format(java.util.Locale.ROOT, ", waste can %.0f L", can.litres()));
		return "Parlor: FORMED, " + check.stalls() + " stalls" + milk + lane + health + (fault.isEmpty() ? ", ready" : ", " + fault);
	}
}
