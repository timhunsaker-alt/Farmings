package dev.farmings.shed;

import dev.farmings.barn.BarnPartBlock;
import dev.farmings.barn.BarnParts;
import dev.farmings.barn.FeederEntity;
import dev.farmings.barn.TroughEntity;
import dev.farmings.entity.SheepEntity;
import dev.farmings.entity.SmallRuminant;
import dev.farmings.genetics.Species;
import dev.farmings.husbandry.Flock;
import dev.farmings.husbandry.SheepStage;
import dev.farmings.husbandry.TimeScale;
import dev.farmings.husbandry.shed.PastureLayout;
import dev.farmings.husbandry.shed.ShedLayout;
import dev.wildcatter.multiblock.BigParts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Runs a sheep shed (docs/multiblocks/sheep-shed.md): checks the layout, takes in sheep up to the pen's room, gives each a home cell
 * (a lambing pen for a ewe about to lamb), sends the flock out to pasture by day and home at dusk or in rain, and feeds and waters it:
 * grass on pasture, hay from the racks in the shed, water from the troughs. The layout itself is plain Java ({@link ShedLayout},
 * {@link PastureLayout}).
 */
public class ShedControllerEntity extends BlockEntity implements net.minecraft.world.WorldlyContainer {
	/** How far the shed takes in sheep that have no shed *(proposed)*. */
	public static final double TAKE_IN_RADIUS = 48;
	/** A ewe due within this many real days goes to a lambing pen *(proposed)*. */
	public static final double JUG_BEFORE_DAYS = 3;
	/** She stays in the jug this long after lambing *(proposed)*. */
	public static final double JUG_AFTER_DAYS = 2;     // NMSU CR703 (sourcing pass 2026-11-12)
	/** Lambs younger than this stay in with their dams *(proposed)*. */
	public static final double LAMBS_STAY_IN_DAYS = 14;
	/** A grazing sheep picks a new spot this often, in ticks *(proposed: 30 seconds)*. */
	public static final int REPICK_TICKS = 600;
	/** Fed and watered shares are running averages: each step moves them this far toward the step's share. */
	private static final double SMOOTHING = 0.05;

	private ShedLayout.@Nullable Check check;
	private PastureLayout.@Nullable Pasture pasture;
	private final Set<Long> pastureCells = new HashSet<>();
	private final List<BlockPos> racks = new ArrayList<>();
	private final List<BlockPos> troughs = new ArrayList<>();
	private final Map<UUID, Double> grazeCredit = new HashMap<>();
	private final Map<UUID, Long> lastPick = new HashMap<>();
	private boolean out;
	private int flock;
	private double grazedBlocks;
	/** Soiled bedding and the clean straw for it (sheep-shed.md, "bedding and manure"). */
	private final dev.farmings.husbandry.shed.ShedBedding bedding = new dev.farmings.husbandry.shed.ShedBedding();
	private boolean dirty;
	private static final int[] SLOTS = {0, 1};

	public ShedControllerEntity(BlockPos pos, BlockState state) {
		super(ShedBlocks.SHED_CONTROLLER_ENTITY, pos, state);
	}

	public ShedLayout.@Nullable Check check() {
		return check;
	}

	public PastureLayout.@Nullable Pasture pasture() {
		return pasture;
	}

	/** Game tests: fix a dry day (true) or night (false) instead of reading the clock and weather; null reads them. Not saved. */
	private @Nullable Boolean forcedDay;

	public void forceDayForTest(@Nullable Boolean day) {
		this.forcedDay = day;
	}

	public boolean flockOut() {
		return out;
	}

	// ---- the layout ----

	private static ShedLayout.Cell cell(ServerLevel level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		Block b = s.getBlock();
		if (b == ShedBlocks.SHEEP_PEN) {
			return ShedLayout.Cell.PEN;
		}
		if (b == ShedBlocks.LAMBING_PEN) {
			return ShedLayout.Cell.LAMBING_PEN;
		}
		if (b == ShedBlocks.PASTURE_GATE) {
			return ShedLayout.Cell.GATE;
		}
		if (b == ShedBlocks.SHED_CONTROLLER) {
			return ShedLayout.Cell.CONTROLLER;
		}
		if (b instanceof BarnPartBlock part) {
			if (part.kind() == BarnParts.HAY_FEEDER) {
				return ShedLayout.Cell.HAY_RACK;
			}
			if (part.kind() == BarnParts.WATER_TROUGH) {
				return ShedLayout.Cell.TROUGH;
			}
		}
		return ShedLayout.Cell.OTHER;
	}

	private static BlockPos pos(ShedLayout.Pos p) {
		return new BlockPos(p.x(), p.y(), p.z());
	}

	/** Checks the shed and its pasture again. */
	public void refresh(ServerLevel level) {
		check = ShedLayout.check((x, y, z) -> cell(level, new BlockPos(x, y, z)), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
		racks.clear();
		troughs.clear();
		for (ShedLayout.Pos p : check.racks()) {
			BlockPos o = BigParts.owner(level, pos(p));
			if (!racks.contains(o)) {
				racks.add(o);
			}
		}
		for (ShedLayout.Pos p : check.troughs()) {
			BlockPos o = BigParts.owner(level, pos(p));
			if (!troughs.contains(o)) {
				troughs.add(o);
			}
		}
		pasture = null;
		pastureCells.clear();
		if (check.formed() && !check.gates().isEmpty()) {
			ShedLayout.Pos g = check.gates().get(0);
			pasture = PastureLayout.find(ground(level), g.x(), g.y(), g.z());
			if (pasture.found()) {
				for (PastureLayout.Spot s : pasture.spots()) {
					pastureCells.add(BlockPos.asLong(s.x(), s.y(), s.z()));
				}
			}
		}
	}

	/** Where a sheep can stand: the feet and head cells clear, the ground under them solid on top, no water. */
	private PastureLayout.Ground ground(ServerLevel level) {
		return new PastureLayout.Ground() {
			@Override
			public PastureLayout.@Nullable Spot at(int x, int z, int nearY) {
				for (int dy : new int[] {0, 1, -1}) {
					BlockPos feet = new BlockPos(x, nearY + dy, z);
					if (standable(level, feet)) {
						return new PastureLayout.Spot(x, feet.getY(), z, level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK));
					}
				}
				return null;
			}

			@Override
			public boolean shed(int x, int y, int z) {
				BlockPos p = new BlockPos(x, y, z);
				return level.getBlockState(p).getBlock() instanceof ShedFloorBlock || level.getBlockState(p).getBlock() == ShedBlocks.SHED_CONTROLLER;
			}
		};
	}

	private static boolean standable(ServerLevel level, BlockPos feet) {
		BlockState f = level.getBlockState(feet);
		BlockState h = level.getBlockState(feet.above());
		BlockState g = level.getBlockState(feet.below());
		if (!f.getFluidState().isEmpty() || !h.getFluidState().isEmpty() || !g.getFluidState().isEmpty()) {
			return false;
		}
		return f.getCollisionShape(level, feet).isEmpty() && h.getCollisionShape(level, feet.above()).isEmpty() && g.isFaceSturdy(level, feet.below(), Direction.UP);
	}

	// ---- the flock ----

	/** The sheep and goats this shed houses. */
	public List<SmallRuminant> members(ServerLevel level) {
		return SmallRuminant.in(level, new AABB(worldPosition).inflate(TAKE_IN_RADIUS), s -> worldPosition.equals(s.shedController()));
	}

	/** The sheep this shed houses (the shearing stand works only sheep). */
	public List<SheepEntity> sheep(ServerLevel level) {
		return level.getEntitiesOfClass(SheepEntity.class, new AABB(worldPosition).inflate(TAKE_IN_RADIUS), s -> worldPosition.equals(s.shedController()));
	}

	public void serverTick(ServerLevel level) {
		long now = level.getGameTime();
		if (check == null || now % 100 == 0) {
			refresh(level);
		}
		if (now % 20 != 0 || check == null || !check.formed()) {
			return;
		}
		takeIn(level);
		List<SmallRuminant> members = members(level);
		flock = members.size();
		homes(members);
		long day = Math.floorMod(level.getOverworldClockTime(), TimeScale.TICKS_PER_GAME_DAY);
		boolean fine = forcedDay != null ? forcedDay : day < 12_000 && !level.isRaining();     // a test's forced day is a dry one
		out = pasture != null && pasture.found() && fine;
		pasture(level, members, now);
		tend(level, members, 20.0 / TimeScale.TICKS_PER_GAME_DAY);
	}

	/**
	 * Takes in tame, unhoused sheep and goats while there is floor for them: a sheep takes 1.5 pen blocks and a goat 2, against the pen's
	 * room (lambing pens hold their dam on top), and a species needs a pen run that is free or already its own.
	 */
	private void takeIn(ServerLevel level) {
		double room = (check.capacity() + check.lambing().size()) * Flock.PEN_M2_PER_SHEEP;
		List<SmallRuminant> members = members(level);
		double used = 0;
		for (SmallRuminant s : members) {
			if (!s.young()) {
				used += s.penBlocks();
			}
		}
		Map<Integer, Species> claim = claims(members);
		int runs = runCount();
		for (SmallRuminant s : SmallRuminant.in(level, new AABB(worldPosition).inflate(TAKE_IN_RADIUS), s -> s.shedController() == null && !s.isWild() && dev.farmings.health.Health.mayHouse(level, s.animal()))) {
			boolean runFree = claim.size() < runs || claim.containsValue(s.species());
			if (s.young() || (runFree && used + s.penBlocks() <= room + 1e-9)) {
				s.assignShed(worldPosition, null);
				if (!s.young()) {
					used += s.penBlocks();
					if (!claim.containsValue(s.species())) {
						claim.put(firstFreeRun(claim), s.species());
					}
				}
			}
		}
	}

	private int[] runs() {
		return dev.farmings.husbandry.shed.PenRuns.of(check.pen());
	}

	private int runCount() {
		int max = -1;
		for (int r : runs()) {
			max = Math.max(max, r);
		}
		return max + 1;
	}

	private int firstFreeRun(Map<Integer, Species> claim) {
		for (int r = 0; ; r++) {
			if (!claim.containsKey(r)) {
				return r;
			}
		}
	}

	/** Which species each pen run holds: the first grown member (in member order) homed in it sets it. */
	private Map<Integer, Species> claims(List<SmallRuminant> members) {
		int[] run = runs();
		Map<BlockPos, Integer> runOf = new HashMap<>();
		for (int k = 0; k < check.pen().size(); k++) {
			runOf.put(pos(check.pen().get(k)), run[k]);
		}
		Map<Integer, Species> claim = new HashMap<>();
		for (SmallRuminant s : members) {
			Integer r = s.young() || s.home() == null ? null : runOf.get(s.home());
			if (r != null) {
				claim.putIfAbsent(r, s.species());
			}
		}
		return claim;
	}

	/** The species a pen run holds, by a pen cell in it; null if the cell is not a pen cell or its run is empty. Readouts and tests. */
	public @Nullable Species runSpecies(ServerLevel level, BlockPos cell) {
		int[] run = runs();
		for (int k = 0; k < check.pen().size(); k++) {
			if (pos(check.pen().get(k)).equals(cell)) {
				return claims(members(level)).get(run[k]);
			}
		}
		return null;
	}

	private boolean needsJug(SmallRuminant s) {
		double due = s.daysToBirth();
		if (due >= 0 && due <= JUG_BEFORE_DAYS) {
			return true;
		}
		return s.youngNursing() > 0 && s.daysSinceBirth() < JUG_AFTER_DAYS;
	}

	/**
	 * Gives every member a home cell: a lambing (kidding) pen for a dam about to give birth or just after, else a pen cell in a run of its
	 * own species; young go with their dams, and orphans to a run of their own species.
	 */
	private void homes(List<SmallRuminant> members) {
		List<BlockPos> pen = new ArrayList<>();
		for (ShedLayout.Pos p : check.pen()) {
			pen.add(pos(p));
		}
		int[] run = runs();
		Map<BlockPos, Integer> runOf = new HashMap<>();
		for (int k = 0; k < pen.size(); k++) {
			runOf.put(pen.get(k), run[k]);
		}
		Set<BlockPos> jugs = new HashSet<>();
		for (ShedLayout.Pos p : check.lambing()) {
			jugs.add(pos(p));
		}
		Set<BlockPos> jugTaken = new HashSet<>();
		for (SmallRuminant s : members) {
			if (s.home() != null && jugs.contains(s.home()) && needsJug(s)) {
				jugTaken.add(s.home());
			}
		}
		Map<Integer, Species> claim = claims(members);
		Map<String, SmallRuminant> dams = new HashMap<>();
		int i = 0;
		for (SmallRuminant s : members) {
			if (s.young()) {
				continue;
			}
			dams.put(s.herdId(), s);
			BlockPos home = s.home();
			if (needsJug(s)) {
				if (home == null || !jugs.contains(home)) {
					for (BlockPos j : jugs) {
						if (jugTaken.add(j)) {
							s.assignShed(worldPosition, j);
							break;
						}
					}
				}
			} else if (home == null || !pen.contains(home) || claim.get(runOf.get(home)) != s.species()) {
				List<BlockPos> allowed = new ArrayList<>();
				for (BlockPos c : pen) {
					Species owner = claim.get(runOf.get(c));
					if (owner == null || owner == s.species()) {
						allowed.add(c);
					}
				}
				if (allowed.isEmpty()) {
					s.assignShed(worldPosition, null);     // every run holds the other species: it waits unhomed
				} else {
					BlockPos c = allowed.get(i % allowed.size());
					claim.putIfAbsent(runOf.get(c), s.species());
					s.assignShed(worldPosition, c);
				}
			}
			i++;
		}
		List<SmallRuminant> orphans = new ArrayList<>();
		for (SmallRuminant young : members) {
			if (!young.young()) {
				continue;
			}
			SmallRuminant dam = dams.get(young.damId());
			if (dam != null) {
				young.assignShed(worldPosition, dam.home());
				continue;
			}
			orphans.add(young);
			Integer r = runOf.get(young.home());
			if (r != null) {
				claim.putIfAbsent(r, young.species());     // a run with no grown animals is its own while it lives there
			}
		}
		for (SmallRuminant orphan : orphans) {
			if (claim.get(runOf.get(orphan.home())) != orphan.species()) {
				orphan.assignShed(worldPosition, nearestOwnCell(orphan, pen, runOf, claim));
			}
		}
	}

	/** The pen cell nearest this animal in a run its species holds; null if there is none, so it is never sent among the other species. */
	private static @Nullable BlockPos nearestOwnCell(SmallRuminant s, List<BlockPos> pen, Map<BlockPos, Integer> runOf, Map<Integer, Species> claim) {
		BlockPos at = s.animal().blockPosition();
		BlockPos best = null;
		for (BlockPos c : pen) {
			if (claim.get(runOf.get(c)) == s.species() && (best == null || c.distSqr(at) < best.distSqr(at))) {
				best = c;
			}
		}
		return best;
	}

	/** Out by day: each sheep goes to a pasture spot and picks another every 30 seconds; home at dusk or in rain. */
	private void pasture(ServerLevel level, List<SmallRuminant> members, long now) {
		List<PastureLayout.Spot> spots = pasture != null && pasture.found() ? pasture.spots() : List.of();
		for (SmallRuminant s : members) {
			if (s.reservedBy() != null) {
				continue;     // called in to be shorn
			}
			boolean stays = needsJug(s) || (s.young() && s.ageRealDays() < LAMBS_STAY_IN_DAYS);
			if (!out || stays || spots.isEmpty()) {
				if (s.sentTo() != null) {
					s.sendTo(null);
				}
				continue;
			}
			Long last = lastPick.get(s.animal().getUUID());
			if (s.sentTo() == null || last == null || now - last >= REPICK_TICKS) {
				PastureLayout.Spot spot = spots.get(level.getRandom().nextInt(spots.size()));
				s.sendTo(new BlockPos(spot.x(), spot.y(), spot.z()));
				lastPick.put(s.animal().getUUID(), now);
			}
		}
	}

	/** How dirty this animal's bedding is for animal health's dirt factor (docs/animal-health.md, "Risk factors"): 0 on pasture, the soiled share of
	 * the store, 1 when the shed reads DIRTY. */
	public double dirtFor(SmallRuminant s) {
		if (onPasture(s)) {
			return 0;
		}
		return dirty ? 1 : Math.min(1, bedding.soiledKg() / dev.farmings.husbandry.shed.ShedBedding.MAX_SOILED_KG);
	}

	private boolean onPasture(SmallRuminant s) {
		BlockPos p = s.animal().blockPosition();
		return pastureCells.contains(p.asLong()) || pastureCells.contains(p.above().asLong()) || pastureCells.contains(p.below().asLong());
	}

	/**
	 * One step of feeding and water, {@code dayShare} of a game day: each sheep needs that share of one real day's intake. On pasture it
	 * grazes (a grass block it stands by turns to dirt for 1.5 kg of dry matter), in the shed it eats from the racks; water comes from
	 * the troughs. The shares met move its fed and watered averages.
	 */
	public void tend(ServerLevel level, List<SmallRuminant> members, double dayShare) {
		List<SmallRuminant> housed = new ArrayList<>();
		for (SmallRuminant s : members) {
			if (!onPasture(s)) {
				housed.add(s);
				bedding.housedKg(s.manureKgPerDay(), dayShare);
			}
		}
		dirty = bedding.dirty(!housed.isEmpty());
		if (dirty) {
			// wet, warm bedding (NADIS: scald): the barn's dirty-stall rule, -1 health a day, never below 2 (proposed, as cattle)
			for (SmallRuminant r : housed) {
				net.minecraft.world.entity.animal.Animal s = r.animal();
				if (s.getHealth() > dev.farmings.husbandry.Hygiene.HEALTH_FLOOR) {
					s.setHealth((float) Math.max(dev.farmings.husbandry.Hygiene.HEALTH_FLOOR, s.getHealth() - dev.farmings.husbandry.Hygiene.HEALTH_LOSS_PER_GAME_DAY * dayShare));
				}
			}
		}
		setChanged();
		for (SmallRuminant s : members) {
			double need = s.dryMatterIntakeKgPerDay() * dayShare;
			if (need <= 0) {
				continue;
			}
			double got;
			if (onPasture(s)) {
				got = graze(level, s, need);
				if (got > 0) {
					s.recordRation(dev.farmings.feed.Feedstuff.PASTURE.analysis());
				}
			} else {
				got = 0;
				for (BlockPos r : racks) {
					if (got >= need) {
						break;
					}
					if (level.getBlockEntity(r) instanceof FeederEntity f) {
						double took = f.take(need - got);
						if (took > 0) {
							s.recordRation(f.analysis());
						}
						got += took;
					}
				}
			}
			double water = need * s.waterLPerKgDm();
			double drunk = 0;
			for (BlockPos t : troughs) {
				if (drunk >= water) {
					break;
				}
				if (level.getBlockEntity(t) instanceof TroughEntity tr) {
					drunk += tr.take(water - drunk);
				}
			}
			double fed = s.lastFed() + SMOOTHING * (Math.min(1, got / need) - s.lastFed());
			double watered = s.lastWatered() + SMOOTHING * (Math.min(1, drunk / water) - s.lastWatered());
			s.recordTending(fed, watered);
		}
	}

	/**
	 * Grazes {@code need} kg DM. A goat beside leaves browses its browse share of it first, taking nothing from the world (goats.md); the
	 * rest comes off grass blocks, each grazed bare for 1.5 kg DM.
	 */
	private double graze(ServerLevel level, SmallRuminant s, double need) {
		double browsed = s.browseShare() > 0 && besideLeaves(level, s.animal().blockPosition()) ? need * s.browseShare() : 0;
		need -= browsed;
		java.util.UUID id = s.animal().getUUID();
		double credit = grazeCredit.getOrDefault(id, 0.0);
		while (credit < need) {
			BlockPos grass = nearestGrass(level, s.animal().blockPosition());
			if (grass == null) {
				break;
			}
			level.setBlockAndUpdate(grass, Blocks.DIRT.defaultBlockState());
			grazedBlocks++;
			credit += Flock.GRASS_BLOCK_KG_DM;
		}
		double got = Math.min(credit, need);
		grazeCredit.put(id, credit - got);
		return got + browsed;
	}

	/** Leaves within a block of the animal's feet or head. */
	private static boolean besideLeaves(ServerLevel level, BlockPos at) {
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
			if (level.getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES)) {
				return true;
			}
		}
		return false;
	}

	private @Nullable BlockPos nearestGrass(ServerLevel level, BlockPos at) {
		for (int r = 0; r <= 3; r++) {
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
						continue;
					}
					for (int dy = -1; dy <= 1; dy++) {
						BlockPos feet = at.offset(dx, dy, dz);
						if (pastureCells.contains(feet.asLong()) && level.getBlockState(feet.below()).is(Blocks.GRASS_BLOCK)) {
							return feet.below();
						}
					}
				}
			}
		}
		return null;
	}

	public double grazedBlocks() {
		return grazedBlocks;
	}

	public String readout() {
		if (check == null) {
			return "Sheep shed: not checked yet";
		}
		if (!check.formed()) {
			return "Sheep shed: " + check.status();
		}
		StringBuilder b = new StringBuilder("Sheep shed: FORMED");
		b.append(String.format(Locale.ROOT, ", pen %d cells (room for %d), %d lambing pen%s", check.pen().size(), check.capacity(), check.lambing().size(),
				check.lambing().size() == 1 ? "" : "s"));
		if (check.lambing().size() < check.lambingWanted()) {
			b.append(" (").append(check.lambingWanted()).append(" wanted for a full shed)");
		}
		double hay = 0;
		for (BlockPos r : racks) {
			if (level != null && level.getBlockEntity(r) instanceof FeederEntity f) {
				hay += f.dryMatterKg();
			}
		}
		double water = 0;
		for (BlockPos t : troughs) {
			if (level != null && level.getBlockEntity(t) instanceof TroughEntity tr) {
				water += tr.litres();
			}
		}
		b.append(String.format(Locale.ROOT, ", %d hay rack%s (%.0f kg DM), %d trough%s (%.0f L)", racks.size(), racks.size() == 1 ? "" : "s", hay,
				troughs.size(), troughs.size() == 1 ? "" : "s", water));
		if (check.gates().isEmpty()) {
			b.append(", no pasture gate");
		} else if (pasture != null && !pasture.found()) {
			b.append(", pasture: ").append(pasture.problem());
		} else if (pasture != null) {
			b.append(String.format(Locale.ROOT, ", pasture %d blocks (%d grass)", pasture.spots().size(), pasture.grass()));
		}
		b.append(String.format(Locale.ROOT, ", bedding: %.0f kg straw, %d of %d manure items, %s", bedding.strawKg(), bedding.manureItems(),
				dev.farmings.husbandry.shed.ShedBedding.MAX_ITEMS, dirty ? "DIRTY" : "CLEAN"));
		if (level != null) {
			b.append(", ").append(Flock.date(Flock.dayOfYear(TimeScale.ticksToRealDays(level.getGameTime()))));
		}
		b.append(", flock ").append(flock).append(out ? ", out to pasture" : ", in");
		return b.toString();
	}

	// ---- bedding: straw in by hand or hopper, manure out by a hopper below ----

	public dev.farmings.husbandry.shed.ShedBedding bedding() {
		return bedding;
	}

	public boolean beddingDirty() {
		return dirty;
	}

	/** Straw kg of one item: loose straw 10, a straw bale 454; 0 for anything else. */
	public static double strawKg(net.minecraft.world.item.ItemStack stack) {
		return stack.is(dev.farmings.crops.FieldCrops.STRAW) ? dev.farmings.husbandry.shed.ShedBedding.LOOSE_STRAW_KG
				: stack.is(dev.farmings.crops.FieldCrops.STRAW_BALE) ? dev.farmings.husbandry.shed.ShedBedding.STRAW_BALE_KG : 0;
	}

	/** Beds the shed with one straw item if it fits; true if taken. */
	public boolean addStraw(net.minecraft.world.item.ItemStack stack) {
		double kg = strawKg(stack);
		if (kg <= 0 || !bedding.hasRoomFor(kg)) {
			return false;
		}
		bedding.addStraw(kg);
		setChanged();
		return true;
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		return SLOTS;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, net.minecraft.world.item.ItemStack stack, @Nullable Direction side) {
		return slot == 1 && side != Direction.DOWN && strawKg(stack) > 0 && bedding.hasRoomFor(strawKg(stack));
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, net.minecraft.world.item.ItemStack stack, Direction side) {
		return slot == 0 && side == Direction.DOWN;
	}

	@Override
	public int getContainerSize() {
		return 2;
	}

	@Override
	public boolean isEmpty() {
		return bedding.manureItems() == 0;
	}

	@Override
	public net.minecraft.world.item.ItemStack getItem(int slot) {
		int n = bedding.manureItems();
		return slot == 0 && n > 0 ? new net.minecraft.world.item.ItemStack(dev.farmings.FarmingsItems.MANURE, n) : net.minecraft.world.item.ItemStack.EMPTY;
	}

	@Override
	public net.minecraft.world.item.ItemStack removeItem(int slot, int count) {
		if (slot != 0) {
			return net.minecraft.world.item.ItemStack.EMPTY;
		}
		int n = bedding.takeManure(count);
		setChanged();
		return n == 0 ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(dev.farmings.FarmingsItems.MANURE, n);
	}

	@Override
	public net.minecraft.world.item.ItemStack removeItemNoUpdate(int slot) {
		return removeItem(slot, dev.farmings.husbandry.shed.ShedBedding.MAX_ITEMS);
	}

	@Override
	public void setItem(int slot, net.minecraft.world.item.ItemStack stack) {
		if (slot == 0) {
			// the hopper hands back what it took less what it moved: keep the store in step
			bedding.setManureItems(stack.getCount());
		} else {
			for (int i = 0; i < stack.getCount(); i++) {
				addStraw(stack);
			}
		}
		setChanged();
	}

	@Override
	public boolean stillValid(net.minecraft.world.entity.player.Player player) {
		return true;
	}

	@Override
	public void clearContent() {
	}

	@Override
	protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput out) {
		super.saveAdditional(out);
		out.putDouble("bedding_straw_kg", bedding.strawKg());
		out.putDouble("bedding_soiled_kg", bedding.soiledKg());
	}

	@Override
	protected void loadAdditional(net.minecraft.world.level.storage.ValueInput in) {
		super.loadAdditional(in);
		bedding.load(in.getDoubleOr("bedding_straw_kg", 0), in.getDoubleOr("bedding_soiled_kg", 0));
	}
}
