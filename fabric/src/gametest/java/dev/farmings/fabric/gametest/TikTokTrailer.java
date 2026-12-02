package dev.farmings.fabric.gametest;

import dev.farmings.FarmingsEntities;
import dev.farmings.FarmingsItems;
import dev.farmings.barn.BarnControllerEntity;
import dev.farmings.barn.DriveEntity;
import dev.farmings.barn.FeederEntity;
import dev.farmings.barn.TroughEntity;
import dev.farmings.digester.DigesterBlocks;
import dev.farmings.digester.DigesterEntity;
import dev.farmings.entity.CattleEntity;
import dev.farmings.entity.GoatEntity;
import dev.farmings.entity.HorseEntity;
import dev.farmings.entity.SheepEntity;
import dev.farmings.genetics.Sex;
import dev.farmings.husbandry.CattleBreed;
import dev.farmings.husbandry.GoatBreed;
import dev.farmings.husbandry.HorseBreed;
import dev.farmings.husbandry.SheepBreed;
import dev.farmings.husbandry.barn.BarnLayout;
import dev.farmings.parlor.ParlorControllerEntity;
import dev.farmings.parlor.ParlorParts;
import dev.wildcatter.block.GensetControlPanelBlockEntity;
import dev.wildcatter.multiblock.BigParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * {@code tiktok} (FARMINGS_ONLY=tiktok): the vertical (9:16) shaded TikTok trailer's shots (videos/footage/films-tiktok/BRIEF.md), on the
 * music videos' generated world (fixed seed, its plains), at golden hour. One farm, all of it running for real: a 6-stall-a-side freestall
 * barn of twelve milking cows with its scraper and pit; a cow lane north to a holding pen and a 4-stall parlor with its vacuum pump and bulk
 * tank; the pit feeding the full-size digester and its gas holder; the holder piped to a Wildcatter gas set, whose 480 V cable runs to the
 * digester's mixer, the scraper drive, the parlor's pump and the tank's chiller, and through a breaker and a dry-type transformer to the
 * barn's lamps. Nothing is forced on: the set starts on the holder's biogas (filled at set-up, 20 real days of the dairy's manure stepped as
 * the farm short does), and the parlor calls its cows only once the set's power reaches its pump. South of the barn, two paddocks: the
 * cattle breeds, and horses, sheep and goats.
 * <p>
 * The window is 540 x 960 (films 1080 x 1920, 60 fps of game time). Each shot is one film {@code tiktok_NN_<name>}; FARMINGS_TIKTOK_SHOTS
 * picks shots by number (the others still run their ticks, unfilmed, so the farm stays in step). Every sound-worthy event is logged as
 * {@code [tiktok] shot N event <what> at film tick T}.
 */
final class TikTokTrailer {
	private static final String SEED = "farmings";
	/** Golden hour: the sun low in the west, down the barn's alley. */
	private static final int GOLDEN = 12300;
	/** Stalls a side: a longer barn than the shorts' four, for scale. */
	private static final int S = 6;

	private final ClientGameTestContext context;
	private TestServerContext server;
	private BlockPos c;            // the barn controller
	private BlockPos p;            // the parlor controller
	private int g;                 // the floor: blocks stand at g, the ground's top is g - 1
	private int cx, cz, xd;
	private BlockPos tank;
	private BlockPos panelAt;
	private BlockPos breakerAt;
	private final List<BlockPos> lamps = new ArrayList<>();
	private final List<CattleEntity> milkers = new ArrayList<>();
	private final List<CattleEntity> herd = new ArrayList<>();
	private final List<Mob> horses = new ArrayList<>();
	private final List<Mob> flock = new ArrayList<>();
	private int shotNo;
	private int filmTick = -1;

	TikTokTrailer(ClientGameTestContext context) {
		this.context = context;
	}

	private static void log(String line) {
		System.out.println("[tiktok] " + line);
	}

	private static boolean wanted(int shot) {
		String only = System.getenv("FARMINGS_TIKTOK_SHOTS");
		return only == null || only.isBlank() || java.util.Arrays.asList(only.split(",")).contains(Integer.toString(shot));
	}

	void run() {
		context.runOnClient(client -> {
			client.options.renderDistance().set(12);
			client.options.graphicsPreset().set(GraphicsPreset.FANCY);
			client.options.particles().set(ParticleStatus.ALL);
			client.options.cloudStatus().set(CloudStatus.FANCY);
			client.options.entityDistanceScaling().set(3.0);
			client.options.fov().set(75);
			client.options.bobView().set(false);
			client.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
		});
		context.getInput().resizeWindow(540, 960);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(SEED);
			s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			server = world.getServer();
			context.waitTicks(40);
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("weather clear");
			server.runCommand("difficulty peaceful");
			server.runCommand("gamemode spectator @p");
			server.runCommand("time set " + GOLDEN);
			context.runOnClient(client -> {
				if (!client.gui.hud.isHidden()) {
					client.gui.hud.toggle();
				}
			});
			BlockPos plains = server.computeOnServer(srv -> {
				var r = srv.overworld().findClosestBiome3d(h -> h.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace("plains"))),
						new BlockPos(0, 64, 0), 3200, 32, 64);
				return r == null ? new BlockPos(0, 64, 0) : r.getFirst();
			});
			// the music video's dairy site, 160 east of the plains point
			int sx = plains.getX() + 160, sz = plains.getZ();
			server.runCommand("tp @p " + sx + " 160 " + sz);
			context.waitTicks(100);
			build(sx, sz);
			shots();
		}
	}

	// =====================================================================================================================
	// the set
	// =====================================================================================================================

	private void build(int sx, int sz) {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			cx = sx + 34;
			cz = sz + 18;
			xd = cx - BarnLayout.alleyLength(S);
			int ground = MusicVideo.surface(level, cx - 10, cz);
			g = Math.max(ground, level.getSeaLevel() + 2);
			MusicVideo.pad(level, cx - 54, cz - 24, cx + 24, cz + 44, g, 14, 20);
			MusicVideo.meadow(level, cx - 80, cz - 50, cx + 50, cz + 70, 41, 0.3, 0.012);
			c = new BlockPos(cx, g + 1, cz);
			p = new BlockPos(cx, g + 1, cz - 13);
			// stone under the barn and the parlor, the pit sunk at the barn's east end
			for (int x = xd - 2; x <= cx + 4; x++) {
				for (int z = cz - 18; z <= cz + 8; z++) {
					boolean pit = x >= cx && x <= cx + 1 && z >= cz - 1 && z <= cz + 1;
					if (!pit) {
						level.setBlockAndUpdate(new BlockPos(x, g - 1, z), Blocks.STONE.defaultBlockState());
					}
					for (int h = 0; h < 6; h++) {
						level.setBlock(new BlockPos(x, g + h, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			FarmingsClientGameTest.buildBarn(level, c, S);
			int row = xd + S;
			for (int dir = -1; dir <= 1; dir += 2) {
				if (BigParts.entity(level, new BlockPos(cx + 1, g, cz + dir * 2)) instanceof TroughEntity t) {
					t.pourBucket();
				}
				for (int i = 0; i < S; i++) {
					if (BigParts.entity(level, new BlockPos(row + 1 + 2 * i, g + 1, cz + dir * 5)) instanceof FeederEntity f) {
						f.addBlock();
						f.addBlock();
					}
				}
			}
			// the parlor, its pen and the lane to the barn's open stretch, as the dairy scene builds them
			level.setBlock(p, dev.farmings.FarmingsBlocks.PARLOR_CONTROLLER.defaultBlockState(), Block.UPDATE_ALL);
			FarmingsClientGameTest.parlorPart(level, ParlorParts.BULK_TANK, new BlockPos(p.getX() + 1, g, p.getZ()));
			int xp = p.getX() - 5;
			FarmingsClientGameTest.parlorPart(level, ParlorParts.VACUUM_PUMP, new BlockPos(xp, g, p.getZ()));
			for (int x = xp + 1; x <= p.getX(); x++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.MILK_LINE, new BlockPos(x, g, p.getZ()));
			}
			for (int x = xp + 1; x < p.getX(); x++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.MILKING_UNIT, new BlockPos(x, p.getY(), p.getZ()));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.PARLOR_STALL, new BlockPos(x, g, p.getZ() + 1));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.HOLDING_PEN, new BlockPos(x, g, p.getZ() + 3));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.HOLDING_PEN, new BlockPos(x, g, p.getZ() + 4));
			}
			for (int z = p.getZ() + 5; z <= cz - 2; z++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.COW_LANE, new BlockPos(cx - 3, g, z));
			}
			// the digester east of the pit, the feed pit between them, as the farm short lays it out
			tank = new BlockPos(cx + 4, g, cz);
			for (int x = cx + 3; x <= cx + 14; x++) {
				for (int z = cz - 8; z <= cz + 12; z++) {
					level.setBlockAndUpdate(new BlockPos(x, g - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
					for (int h = 0; h < 8; h++) {
						level.setBlock(new BlockPos(x, g + h, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			FarmingsClientGameTest.bigPart(level, DigesterBlocks.DIGESTER_TANK, tank);
			level.setBlockAndUpdate(tank.offset(0, 3, 0), DigesterBlocks.GAS_HOLDER.defaultBlockState());
			level.setBlockAndUpdate(tank.offset(-2, 0, 0), DigesterBlocks.FEED_PIT.defaultBlockState());
			level.setBlockAndUpdate(tank.offset(2, 0, 0), DigesterBlocks.DIGESTATE_TANK.defaultBlockState());
			level.setBlockAndUpdate(tank.offset(3, 0, 0), DigesterBlocks.SCREW_PRESS.defaultBlockState());
			var d = (DigesterEntity) level.getBlockEntity(tank);
			d.digester().feed(20_000);     // a dairy's manure, 20 real days on: the holder full
			d.forceRunning(true);
			d.step(20);
			d.forceRunning(false);         // from here the mixer runs only on the gas set's power
			d.digester().feed(2_000);      // today's manure, fresh in the tank
			var gasLine = BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("gas_line"));
			for (BlockPos q : new BlockPos[] {tank.offset(0, 3, 1), tank.offset(0, 3, 2), tank.offset(0, 2, 2), tank.offset(0, 1, 2), tank.offset(0, 0, 2)}) {
				level.setBlockAndUpdate(q, gasLine.defaultBlockState());
			}
			var cable = BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("cable_industrial")).defaultBlockState();
			panelAt = tank.offset(5, 0, 3);
			// the set's cable: north past the digester's east side, then west along the north of the barn to its scraper drive
			for (int z = tank.getZ() + 3; z >= cz - 7; z--) {
				level.setBlockAndUpdate(new BlockPos(tank.getX() + 6, g, z), cable);
			}
			for (int x = tank.getX() + 5; x >= tank.getX() + 2; x--) {
				level.setBlockAndUpdate(new BlockPos(x, g, tank.getZ() - 1), cable);
			}
			for (BlockPos q : new BlockPos[] {tank.offset(2, -1, -1), tank.offset(1, -1, -1), tank.offset(0, -1, -1), tank.offset(0, -1, 0)}) {
				level.setBlockAndUpdate(q, cable);     // under the tank's main cell: the mixer's feed (the farm short's fix)
			}
			for (int x = tank.getX() + 5; x >= xd - 1; x--) {
				if (x == cx - 3) {
					// under the cow lane: down a block and back up either side of it
					level.setBlockAndUpdate(new BlockPos(x + 1, g - 1, cz - 7), cable);
					level.setBlockAndUpdate(new BlockPos(x, g - 1, cz - 7), cable);
					level.setBlockAndUpdate(new BlockPos(x - 1, g - 1, cz - 7), cable);
					continue;
				}
				level.setBlockAndUpdate(new BlockPos(x, g, cz - 7), cable);
			}
			for (int z = cz - 6; z <= cz; z++) {
				level.setBlockAndUpdate(new BlockPos(xd - 1, g, z), cable);
			}
			level.setBlockAndUpdate(new BlockPos(xd - 1, g + 1, cz), cable);
			// branches north to the parlor: to the vacuum pump's west side, and to the bulk tank's east side (its chiller)
			for (int z = cz - 8; z >= p.getZ(); z--) {
				level.setBlockAndUpdate(new BlockPos(xp - 1, g, z), cable);
				level.setBlockAndUpdate(new BlockPos(cx + 3, g, z), cable);
			}
			level.setBlockAndUpdate(new BlockPos(cx + 3, g, p.getZ() + 1), cable);
			// and under the tank to its main cell (as the digester's mixer needs its feed at the main cell)
			for (int x = cx + 3; x >= cx + 1; x--) {
				level.setBlockAndUpdate(new BlockPos(x, g - 1, p.getZ()), cable);
			}
			List<BlockPos> skid = dev.wildcatter.block.GensetSkid.build(level, panelAt, Direction.NORTH, true);
			log("gas set cells " + skid.size() + ": " + skid.stream().map(BlockPos::toShortString).toList());
			// the barn's lights: a 480 V branch through a breaker (open) to a dry-type transformer by the barn's south side, its 208Y/120 V
			// side to three lamps on wire posts along the stalls (as the farm short wires them)
			List<BlockPos> branch = new ArrayList<>();
			breakerAt = new BlockPos(tank.getX() + 6, g, cz + 5);
			for (int z = cz + 4; z <= cz + 9; z++) {
				branch.add(new BlockPos(tank.getX() + 6, g, z));
			}
			for (int x = tank.getX() + 5; x >= cx - 2; x--) {
				branch.add(new BlockPos(x, g, cz + 9));
			}
			branch.add(new BlockPos(cx - 2, g, cz + 8));
			branch.add(new BlockPos(cx - 2, g, cz + 7));
			branch.add(new BlockPos(cx - 2, g + 1, cz + 7));
			branch.add(new BlockPos(cx - 3, g + 1, cz + 7));
			for (BlockPos q : branch) {
				if (!level.getBlockState(q).canBeReplaced()) {
					log("branch blocked at " + q.toShortString() + " by " + level.getBlockState(q));
					continue;
				}
				level.setBlockAndUpdate(q, q.equals(breakerAt) ? BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("breaker_3p_industrial")).defaultBlockState()
						.setValue(dev.wildcatter.block.BreakerBlock.FACING, Direction.SOUTH).setValue(dev.wildcatter.block.BreakerBlock.POSITION, dev.wildcatter.block.BreakerBlock.Position.OFF) : cable);
			}
			BlockPos xf = new BlockPos(cx - 3, g, cz + 7);
			level.setBlockAndUpdate(xf, BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("dry_type_transformer")).defaultBlockState());
			var hot = BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("wool_wire_hot")).defaultBlockState();
			var neutral = BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("wool_wire_neutral")).defaultBlockState();
			var lamp = BuiltInRegistries.BLOCK.getValue(dev.wildcatter.Wildcatter.id("electric_lamp")).defaultBlockState();
			for (int x = cx - 4; x >= cx - 24; x--) {
				level.setBlockAndUpdate(new BlockPos(x, g, cz + 7), hot);
			}
			level.setBlockAndUpdate(xf.below(), neutral);
			for (int x = cx - 3; x >= cx - 24; x--) {
				level.setBlockAndUpdate(new BlockPos(x, g - 1, cz + 8), neutral);
			}
			for (int x = cx - 7; x >= cx - 23; x -= 4) {
				level.setBlockAndUpdate(new BlockPos(x, g + 1, cz + 7), hot);
				level.setBlockAndUpdate(new BlockPos(x, g + 2, cz + 7), hot);
				level.setBlockAndUpdate(new BlockPos(x, g + 3, cz + 7), lamp);
				for (int y = g; y <= g + 3; y++) {
					level.setBlockAndUpdate(new BlockPos(x, y, cz + 8), neutral);
				}
				lamps.add(new BlockPos(x, g + 3, cz + 7));
			}
			var barn = (BarnControllerEntity) level.getBlockEntity(c);
			barn.refresh(level);
			var parlor = (ParlorControllerEntity) level.getBlockEntity(p);
			parlor.refresh(level);
			// twelve cows at their stalls: the dairy breeds
			CattleBreed[] breeds = {CattleBreed.HOLSTEIN, CattleBreed.JERSEY, CattleBreed.HOLSTEIN, CattleBreed.BROWN_SWISS, CattleBreed.HOLSTEIN, CattleBreed.GYR,
					CattleBreed.JERSEY, CattleBreed.HOLSTEIN, CattleBreed.BROWN_SWISS, CattleBreed.HOLSTEIN, CattleBreed.JERSEY, CattleBreed.HOLSTEIN};
			for (int i = 0; i < 2 * S; i++) {
				int side = i < S ? -1 : 1;
				CattleEntity cow = FarmingsEntities.CATTLE.create(level, EntitySpawnReason.COMMAND);
				cow.initFounder(breeds[i], Sex.FEMALE, 8100L + i, 4 * 365, breeds[i].matureWeightKg, level.getGameTime());
				if (i % 3 == 0) {
					// four of the twelve in milk (the rest dry): the 4-stall parlor's pen holds five, and the dairy scenes milk four
					cow.setCalvedForDisplay(40);
				}
				cow.snapTo(row + 1 + 2 * (i % S) + 0.5, g + 0.2, cz + side * 3 + 0.5, side < 0 ? 180 : 0, 0);
				level.addFreshEntity(cow);
				cow.settle(level);
				milkers.add(cow);
			}
			barn.tend(level, 20);
			MusicVideo.discardItems(level, c, 60);
			log("site " + sx + "," + sz + " g " + g + "; barn " + barn.formed() + " " + barn.readout() + "; parlor " + parlor.formed() + " " + parlor.fault()
					+ "; digester " + d.readout());
		});
		context.waitTicks(40);
		server.runOnServer(srv -> ((BarnControllerEntity) srv.overworld().getBlockEntity(c)).tend(srv.overworld(), 20));
		// the paddocks south of the barn, built once the milkers have their stalls (the barn's twelve stalls are all taken)
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			BlockPos o = new BlockPos(cx, g, cz);
			// the paddocks' grass thinned, so it does not hide the animals from a low camera
			for (int x = cx - 50; x <= cx; x++) {
				for (int z = cz + 14; z <= cz + 46; z++) {
					BlockPos q = new BlockPos(x, g, z);
					if (level.getBlockState(q).is(Blocks.SHORT_GRASS) && Math.floorMod(x * 31 + z * 17, 6) != 0) {
						level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			MusicVideo.fence(level, o, -26, 14, -1, 40);
			MusicVideo.fence(level, o, -50, 14, -26, 40);
			// the cattle breeds: beef and dairy, cows, a bull and heifers, none in milk
			Object[][] cattle = {{CattleBreed.ANGUS, Sex.FEMALE, 560.0}, {CattleBreed.WAGYU, Sex.FEMALE, 480.0}, {CattleBreed.HOLSTEIN, Sex.FEMALE, 420.0},
					{CattleBreed.BROWN_SWISS, Sex.MALE, 950.0}, {CattleBreed.JERSEY, Sex.FEMALE, 330.0}, {CattleBreed.GYR, Sex.FEMALE, 380.0},
					{CattleBreed.ANGUS, Sex.MALE, 900.0}, {CattleBreed.WAGYU, Sex.FEMALE, 300.0}, {CattleBreed.HOLSTEIN, Sex.FEMALE, 160.0}};
			for (int i = 0; i < cattle.length; i++) {
				double kg = (double) cattle[i][2];
				CattleEntity k = FarmingsEntities.CATTLE.create(level, EntitySpawnReason.COMMAND);
				k.initFounder((CattleBreed) cattle[i][0], (Sex) cattle[i][1], 5200L + i, kg < 200 ? 120 : kg < 450 ? 500 : 4 * 365, kg, level.getGameTime());
				k.setVisualGenome(k.visualGenome());
				level.addFreshEntity(k);
				herd.add(k);
			}
			// horses: bay, palomino, grey, buckskin
			Object[][] hs = {{HorseBreed.THOROUGHBRED, Sex.MALE, new int[] {2, 2, 0, 0, 0, 0, 0}}, {HorseBreed.QUARTER_HORSE, Sex.FEMALE, new int[] {0, 0, 1, 0, 0, 0, 0}},
					{HorseBreed.ARABIAN, Sex.FEMALE, new int[] {2, 2, 0, 0, 1, 0, 0}}, {HorseBreed.QUARTER_HORSE, Sex.MALE, new int[] {2, 2, 1, 0, 0, 0, 0}}};
			for (int i = 0; i < hs.length; i++) {
				HorseEntity h = FarmingsClientGameTest.horse(level, (HorseBreed) hs[i][0], (Sex) hs[i][1], 6100L + i, 6 * 365);
				int[] k = (int[]) hs[i][2];
				h.setGenesForTest(FarmingsClientGameTest.coat(h.genes(), k[0], k[1], k[2], k[3], k[4], k[5], k[6]));
				horses.add(h);
			}
			SheepBreed[] sb = {SheepBreed.MERINO, SheepBreed.SUFFOLK, SheepBreed.DORPER, SheepBreed.EAST_FRIESIAN, SheepBreed.MERINO, SheepBreed.SUFFOLK};
			for (int i = 0; i < sb.length; i++) {
				SheepEntity s = FarmingsClientGameTest.sheep(level, sb[i], i % 3 == 0 ? Sex.MALE : Sex.FEMALE, 6200L + i, 3 * 365);
				s.setFleeceDaysForTest(250);
				flock.add(s);
			}
			GoatBreed[] gb = {GoatBreed.SAANEN, GoatBreed.NUBIAN, GoatBreed.BOER, GoatBreed.SAANEN, GoatBreed.BOER};
			for (int i = 0; i < gb.length; i++) {
				flock.add(FarmingsClientGameTest.goat(level, gb[i], i == 2 ? Sex.MALE : Sex.FEMALE, 6300L + i, 3 * 365));
			}
			for (Mob m : horses) {
				m.setNoAi(false);
			}
			for (Mob m : flock) {
				m.setNoAi(false);
			}
			placeHerd(level);
			placeHorsesAndFlock(level);
		});
		List<int[]> spots = MusicVideo.ring(cx - 54, cz - 24, cx + 24, cz + 44, 10, 11, 9);
		for (int[] s : spots) {
			int y = server.computeOnServer(srv -> MusicVideo.surface(srv.overworld(), s[0], s[1]));
			try {
				server.runCommand("place feature minecraft:" + (Math.floorMod(s[0], 3) == 0 ? "birch" : Math.floorMod(s[1], 4) == 0 ? "fancy_oak" : "oak") + " " + s[0] + " " + y + " " + s[1]);
			} catch (RuntimeException | AssertionError ex) {
				log("no tree at " + s[0] + "," + s[1]);
			}
		}
		context.waitTicks(40);
		server.runOnServer(srv -> ((BarnControllerEntity) srv.overworld().getBlockEntity(c)).tend(srv.overworld(), 20));
		log("stalls taken " + server.computeOnServer(srv -> ((BarnControllerEntity) srv.overworld().getBlockEntity(c)).stallsTaken(srv.overworld()))
				+ "; milkers with a stall " + server.computeOnServer(srv -> milkers.stream().filter(m -> c.equals(m.stallController())).count())
				+ "; pasture cattle with a stall " + server.computeOnServer(srv -> herd.stream().filter(m -> m.stallController() != null).count()));
	}

	/** The cattle at the paddock's west end, held, facing east, ready to walk across it. */
	private void placeHerd(ServerLevel level) {
		double[][] at = {{-23, 23}, {-21, 26}, {-24, 29}, {-20, 31}, {-22, 34}, {-19, 22}, {-25, 33}, {-18, 28}, {-21, 37}};
		for (int i = 0; i < herd.size(); i++) {
			CattleEntity k = herd.get(i);
			k.setNoAi(true);
			MusicVideo.place(k, cx + at[i][0] + 0.5, g, cz + at[i][1] + 0.5, -90 + (i * 13 % 30) - 15);
		}
	}

	/** The horses at the west paddock's south-west corner, the sheep and goats grazing in its east half. */
	private void placeHorsesAndFlock(ServerLevel level) {
		for (int i = 0; i < horses.size(); i++) {
			Mob h = horses.get(i);
			h.setNoAi(true);
			MusicVideo.place(h, cx - 48.5 + (i % 2) * 1.2, g, cz + 20.5 + i * 1.8, -90);
		}
		for (int i = 0; i < flock.size(); i++) {
			MusicVideo.place(flock.get(i), cx - 42.5 + (i % 4) * 2.1, g, cz + 28.5 + (i / 4) * 1.9, (float) (i * 67 % 360));
		}
	}

	// =====================================================================================================================
	// reading the farm
	// =====================================================================================================================

	private GensetControlPanelBlockEntity panel(ServerLevel level) {
		return (GensetControlPanelBlockEntity) level.getBlockEntity(panelAt);
	}

	private DigesterEntity digester(ServerLevel level) {
		return (DigesterEntity) level.getBlockEntity(tank);
	}

	private BarnControllerEntity barn(ServerLevel level) {
		return (BarnControllerEntity) level.getBlockEntity(c);
	}

	private ParlorControllerEntity parlor(ServerLevel level) {
		return (ParlorControllerEntity) level.getBlockEntity(p);
	}

	/** What a change of marks an event: the set, biogas, what runs on its power, the parlor's stalls and its tank, the lamps. */
	private String state() {
		return server.computeOnServer(srv -> {
			ServerLevel level = srv.overworld();
			var pn = panel(level);
			DriveEntity drive = barn(level).drive(level);
			var pl = parlor(level);
			var pump = pl.pump(level);
			var bulk = pl.tank(level);
			long atStall = milkers.stream().filter(m -> m.milkingStand() != null).count();
			long inPen = milkers.stream().filter(m -> m.penSpot() != null).count();
			return "set " + pn.run() + (pn.onBiogas() ? " on biogas" : "") + ", mixer " + (digester(level).powered() ? "on" : "off")
					+ ", scraper " + (drive != null && drive.powered() ? "powered" : "off") + (barn(level).pass().running() ? " moving" : "")
					+ ", pump " + (pump != null && pump.powered() ? "on" : "off") + ", chiller " + (bulk != null && bulk.chilling() ? "on" : "off")
					+ ", cows called " + inPen + ", at stalls " + atStall
					+ ", tank " + (bulk == null ? "?" : String.format(Locale.ROOT, "%.0f L", Math.floor(bulk.tank().litres() / 10) * 10))
					+ ", lamps lit " + lamps.stream().filter(l -> level.getBlockState(l).hasProperty(dev.wildcatter.block.LoadBlock.LIT)
							&& level.getBlockState(l).getValue(dev.wildcatter.block.LoadBlock.LIT)).count();
		});
	}

	private String numbers() {
		return server.computeOnServer(srv -> {
			ServerLevel level = srv.overworld();
			var pn = panel(level);
			var d = digester(level);
			return String.format(Locale.ROOT, "%.1f kW, %.3f m3 biogas burned, holder %.1f m3; parlor: %s", pn.watts() / 1000, pn.biogasBurned(),
					d.digester().gasM3(), parlor(level).readout(level));
		});
	}

	private void diagnose(String when) {
		log(when + ": " + server.computeOnServer(srv -> {
			ServerLevel level = srv.overworld();
			var pl = parlor(level);
			return digester(level).inspect().getString() + " | set " + panel(level).inspect().getString() + " | pump "
					+ (pl.pump(level) == null ? "?" : pl.pump(level).inspect().getString()) + " | tank " + (pl.tank(level) == null ? "?" : pl.tank(level).inspect().getString())
					+ " | parlor " + pl.readout(level) + " fault '" + pl.fault() + "'";
		}));
	}

	// =====================================================================================================================
	// filming
	// =====================================================================================================================

	/** A camera: the eye at x, y, z looking at tx, ty, tz. */
	record Cam(double x, double y, double z, double tx, double ty, double tz) {
		Cam lerp(Cam o, double t) {
			return new Cam(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t, tx + (o.tx - tx) * t, ty + (o.ty - ty) * t, tz + (o.tz - tz) * t);
		}
	}

	@FunctionalInterface
	interface Path {
		Cam at(double s);
	}

	@FunctionalInterface
	interface Beat {
		void at(int t);
	}

	/** A camera from the farm's origin (the barn controller's column, on the floor): offsets, the eye's height over the floor. */
	private Cam cam(double x, double y, double z, double tx, double ty, double tz) {
		return new Cam(cx + x, g + y, cz + z, cx + tx, g + ty, cz + tz);
	}

	/** A slow eased move a to b. */
	private static Path move(Cam a, Cam b) {
		return s -> a.lerp(b, MusicVideo.ease(s));
	}

	private void mark(String what) {
		log(String.format(Locale.ROOT, "shot %d event %s at film tick %d", shotNo, what, filmTick));
	}

	private void look(Cam cam, boolean snap) {
		double dx = cam.tx() - cam.x(), dy = cam.ty() - cam.y(), dz = cam.tz() - cam.z();
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		double fy = cam.y() - 1.62;
		if (snap) {
			server.runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", cam.x(), fy, cam.z(), yaw, pitch));
		}
		context.runOnClient(client -> {
			var pl = client.player;
			if (pl == null) {
				return;
			}
			if (snap) {
				pl.snapTo(cam.x(), fy, cam.z(), yaw, pitch);
			} else {
				pl.setPos(cam.x(), fy, cam.z());
				pl.setYRot(yaw);
				pl.setXRot(pitch);
			}
			pl.setYHeadRot(yaw);
			pl.setDeltaMovement(Vec3.ZERO);
		});
	}

	/**
	 * One shot: the clock set, the camera to its start, the chunks settled, then {@code ticks} ticks filmed with {@code beat} run on each and
	 * the camera on its path; every change of {@link #state()} is marked. A shot not picked runs its beats, unfilmed, so the farm stays in step.
	 */
	private void shot(int n, String name, int clock, Path path, int ticks, Beat beat) {
		shotNo = n;
		String id = String.format(Locale.ROOT, "%02d_%s", n, name);
		boolean film = wanted(n);
		log("shot " + id + (film ? "" : " (not filmed)"));
		server.runCommand("time set " + clock);
		look(path.at(0), true);
		if (film) {
			context.waitTicks(30);
			try {
				context.waitFor(client -> client.levelRenderer.hasRenderedAllSections(), 300);
			} catch (RuntimeException | AssertionError ex) {
				log("sections still compiling");
			}
			look(path.at(0), true);
			context.waitTicks(3);
		}
		Filming rec = film ? context.computeOnClient(client -> Filming.start(client, "tiktok_" + id)) : null;
		filmTick = 0;
		String last = state();
		mark("start: " + last);
		log("numbers: " + numbers());
		try {
			for (int t = 0; t <= ticks; t++) {
				filmTick = t;
				look(path.at((double) t / ticks), false);
				beat.at(t);
				context.waitTick();
				String now = state();
				if (!now.equals(last)) {
					mark(now);
					last = now;
				}
			}
			mark("end");
			log("numbers: " + numbers());
		} finally {
			filmTick = -1;
			if (rec != null) {
				rec.stop();
			}
		}
	}

	/** Manure on the alley ahead of the blade, as the cows leave it between passes (the farm short's scraper shot does the same). */
	private void manureInAlley() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			for (int x = xd + 3; x < cx - 1; x += 2) {
				ItemEntity e = new ItemEntity(level, x + 0.5, g + 0.3, cz + 0.5, new ItemStack(FarmingsItems.MANURE, 8));
				e.setDeltaMovement(Vec3.ZERO);
				e.setPickUpDelay(32767);
				level.addFreshEntity(e);
			}
		});
	}

	private static void walk(Mob m, double x, double z, double speed) {
		m.setNoAi(false);
		m.getNavigation().moveTo(x, m.getY(), z, speed);
	}

	/** Waits (unfilmed, at most a minute) for the parlor to give a cow a stall, so the parlor shots start on one walking in. */
	private void waitForStall(String why) {
		for (int i = 0; i < 120; i++) {
			if (server.computeOnServer(srv -> milkers.stream().anyMatch(m -> m.milkingStand() != null))) {
				log("a cow has a stall (" + why + ") after " + i * 10 + " ticks; " + state());
				return;
			}
			context.waitTicks(10);
		}
		log("no cow given a stall (" + why + "); " + state());
	}

	private void shots() {
		diagnose("before");
		int x0 = cx, z0 = cz;
		// ---- the animals (no power needed) ----
		// 2. the herd at golden hour: the cattle breeds walking across the paddock, low in the grass, the sun to the left
		shot(2, "herd_golden", GOLDEN, move(cam(-8, 1.8, 36, -17, 0.9, 28), cam(-7, 2.1, 35, -15, 0.9, 28)), 140, t -> {
			if (t == 0) {
				server.runOnServer(srv -> {
					double[][] to = {{-11, 25}, {-9, 27}, {-12, 29}, {-8, 31}, {-10, 33}, {-7, 24}, {-13, 32}, {-6, 28}, {-9, 35}};
					for (int i = 0; i < herd.size(); i++) {
						walk(herd.get(i), x0 + to[i][0] + 0.5, z0 + to[i][1] + 0.5, 0.9);
					}
				});
				mark("herd walks");
			}
		});
		// 3. the breeds, close: an orbit round the herd where it stopped, from the sunny side
		// the herd stood where it was walking to, held still for the orbit
		double[][] stand = {{-11, 25}, {-9, 27}, {-12, 29}, {-8, 31}, {-10, 33}, {-7, 24}, {-13, 32}, {-6, 28}, {-9, 35}};
		server.runOnServer(srv -> {
			for (int i = 0; i < herd.size(); i++) {
				herd.get(i).setNoAi(true);
				MusicVideo.place(herd.get(i), x0 + stand[i][0] + 0.5, g, z0 + stand[i][1] + 0.5, (float) (-60 + i * 37 % 120));
			}
		});
		Vec3 mid = new Vec3(x0 - 9.5, g, z0 + 29.5);
		shot(3, "breeds_orbit", 12450, s -> {
			double e = 0.15 * MusicVideo.ease(s) + 0.85 * s;
			double a = Math.toRadians(70 + 50 * e), r = 9.0 - 1.5 * e, h = 2.6 - 0.7 * e;
			return new Cam(mid.x + r * Math.cos(a), g + h, mid.z + r * Math.sin(a), mid.x, g + 0.9, mid.z);
		}, 140, t -> {
		});
		// 4. horses trotting across the west paddock behind the sheep and goats grazing
		server.runOnServer(srv -> {
			for (CattleEntity k : herd) {
				k.setNoAi(false);
			}
		});
		shot(4, "horses_flock", GOLDEN, move(cam(-34, 2.4, 44, -40, 1.0, 28), cam(-32, 2.6, 43.5, -38, 1.0, 27)), 140, t -> {
			if (t == 0) {
				server.runOnServer(srv -> {
					for (int i = 0; i < horses.size(); i++) {
						walk(horses.get(i), x0 - 30.5 - (i % 2) * 1.2, z0 + 20.5 + i * 1.8, 1.6);
					}
				});
				mark("horses trot");
			}
		});
		// ---- the power: the gas set starts on the holder's biogas ----
		diagnose("before start");
		// 8. the gas set starting: low south of the skid, the digester and its dome behind; START at tick 15
		shot(8, "genset_start", GOLDEN, move(cam(0.5, 2.4, 11, 6.5, 1.8, 3.5), cam(1.8, 2.0, 9.5, 6.5, 2.0, 3.5)), 290, t -> {
			if (t == 15) {
				server.runOnServer(srv -> panel(srv.overworld()).setWantRun(true));
				mark("START pressed (remote start)");
			}
		});
		for (int i = 0; i < 40 && !server.computeOnServer(srv -> parlor(srv.overworld()).pump(srv.overworld()).powered()); i++) {
			context.waitTicks(10);
		}
		diagnose("after start");
		// ---- the parlor, on the set's power ----
		waitForStall("cold open");
		// 1. the cold open: the parlor milking, cows in the stalls and more coming up the lane into the pen; a slow push in
		shot(1, "parlor_cold_open", GOLDEN, move(cam(-7.5, 3.6, -17.5, -2.5, 0.7, -10.5), cam(-6.2, 2.8, -15.8, -2.5, 0.8, -10.5)), 130, t -> {
		});
		waitForStall("units");
		// 5. along the milking units at the cows' heads, pump end to tank
		shot(5, "parlor_units", GOLDEN, move(cam(-6.5, 1.9, -15.4, -3, 1.0, -12), cam(-0.5, 1.9, -15.4, 1, 1.0, -12)), 130, t -> {
		});
		// 6. milked cows walking home down the lane into the barn, from above the bunks
		shot(6, "lane_to_barn", GOLDEN, move(cam(-9, 5.0, -7, -3, 0.5, -5.5), cam(-8, 4.5, -3.5, -3, 0.5, -2.5)), 150, t -> {
		});
		// 7. the digester: a crane up the tank to the gas holder, the running set's exhaust beyond
		shot(7, "digester_crane", 12350, move(cam(0.5, 1.4, -6.5, 4, 2.0, 0), cam(-1.5, 7.5, -8.5, 5, 2.8, 2)), 140, t -> {
		});
		// ---- the barn ----
		// 9. the scraper, on the set's power, bringing the manure down the alley toward the camera, the sun behind it
		manureInAlley();
		int xa = xd - cx;
		shot(9, "scraper_alley", GOLDEN, move(cam(xa + 6, 1.3, 0.5, xa + 1, 0.6, 0.5), cam(xa + 9, 1.6, 0.5, xa + 3, 0.6, 0.5)), 150, t -> {
			if (t == 0) {
				boolean started = server.computeOnServer(srv -> barn(srv.overworld()).startPass(srv.overworld()));
				mark("scraper pass started " + started);
			}
		});
		// 10. the whole farm: a crane up from the barn's drive end to the parlor, the digester and the set beyond
		shot(10, "farm_wide", 12500, move(cam(xa - 5, 4.0, -10, -14, 1, 0), cam(xa - 10, 18, -21, -6, 0, -2)), 180, t -> {
		});
		// 11. dusk: the barn's lamps come on as the lighting breaker closes (tick 30)
		shot(11, "barn_lamps", 13150, move(cam(-2, 1.6, 12.5, -12, 2.5, 6), cam(-4, 2.0, 11.5, -13, 2.5, 6)), 150, t -> {
			if (t == 30) {
				server.runOnServer(srv -> ((dev.wildcatter.block.BreakerBlockEntity) srv.overworld().getBlockEntity(breakerAt)).setSwitch(true));
				mark("lighting breaker closed");
			}
		});
		diagnose("done");
	}
}
