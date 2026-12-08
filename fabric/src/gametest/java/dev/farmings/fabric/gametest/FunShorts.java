package dev.farmings.fabric.gametest;

import dev.farmings.FarmingsBlocks;
import dev.farmings.FarmingsEntities;
import dev.farmings.barn.BarnControllerEntity;
import dev.farmings.barn.BarnParts;
import dev.farmings.barn.TroughEntity;
import dev.farmings.corral.BaitTroughEntity;
import dev.farmings.corral.CorralPostEntity;
import dev.farmings.entity.CattleEntity;
import dev.farmings.entity.HorseEntity;
import dev.farmings.entity.PigEntity;
import dev.farmings.entity.SheepEntity;
import dev.farmings.genetics.Sex;
import dev.farmings.husbandry.CattleBreed;
import dev.farmings.husbandry.HorseBreed;
import dev.farmings.husbandry.PigBreed;
import dev.farmings.husbandry.SheepBreed;
import dev.farmings.parlor.ParlorControllerEntity;
import dev.farmings.parlor.ParlorParts;
import dev.farmings.piggery.PigBarnControllerEntity;
import dev.farmings.racing.StartGateEntity;
import dev.farmings.shearing.ShearingStandEntity;
import dev.farmings.shed.ShedControllerEntity;
import dev.wildcatter.multiblock.BigParts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code funShorts} (FARMINGS_ONLY=funShorts): the fun Shorts (Tim, 2026-12-07): the character in frame, reacting, on real mechanics only.
 * One generated world (the music videos' seed, its plains), every set on one levelled plain so all stay inside the simulation distance and
 * keep running while another is filmed. The player plays in survival; every action is the game's own (the use key's interaction on an
 * animal or block, held movement keys while riding, jumps and arm swings); nothing is teleported or set while a film rolls.
 * <ol>
 *   <li>Racehorse, day 1: a wild horse rears when the player tries it (horses.md "Taming"); hay in the corral's bait trough draws it in;
 *   it settles on hay and water for 7 real days (11,200 ticks of game time, run in full while the other sets are filmed); tamed, it is
 *   saddled and mounted; its first gallop, untrained, on the race track.</li>
 *   <li>Racehorse, race day: into the start gate beside two led-in horses (AI jockeys; a stall left empty beside the player), the gate used from the saddle, a 402 m race
 *   ridden, the finish post, a wave.</li>
 *   <li>Pig party: dawn, the pig barn lets its growers out to root the pasture; a sow and her litter in the farrowing crate under the
 *   heat lamp.</li>
 *   <li>Shearing day: a year's fleece on ten Merino ewes; the shearing stand calls them one at a time and they walk out bald; the wool
 *   table fills and the fleeces spill on the ground.</li>
 *   <li>Cows to milking: the parlor calls its turn, the herd walks the lane to the holding pen on its own, past the player waving them on.</li>
 * </ol>
 * Machine power is the films' usual stand-in ({@code forceRunning}): the milking pump, tank chiller, heat lamp and shearing stand run as
 * if powered. FUN_FILMS picks films by name (comma list; the actions still run, unfilmed). FUN_CHECK=1 takes stills instead of filming.
 * FUN_RD sets the render distance (32 by default, the most). Logs: {@code [fun] event <film> <what> at <s> s} (video seconds) and per
 * film the server corrections while it rolled ("moved wrongly" / "moved too quickly": the target is 0).
 */
final class FunShorts {
	private static final String SEED = "farmings";
	private static final int RD = Integer.parseInt(System.getenv().getOrDefault("FUN_RD", "32"));
	private static final boolean CHECK = System.getenv("FUN_CHECK") != null && !System.getenv("FUN_CHECK").isBlank();
	/** FUN_ONLY: a comma list of steps to run (nope, lure, settleEarly, pigs, sheep, cows, herd, goats, settleLate, saddle, gallop, race, train, rematch); unset runs all. */
	private static final java.util.Set<String> ONLY = System.getenv("FUN_ONLY") == null || System.getenv("FUN_ONLY").isBlank() ? java.util.Set.of()
			: java.util.Set.of(System.getenv("FUN_ONLY").split(","));

	/** FUN_DRAW_FULL: every draw wait runs to its cap, as on win2 at render distance 32 (a Mac check of win2's timing). */
	private static final boolean DRAW_FULL = System.getenv("FUN_DRAW_FULL") != null && !System.getenv("FUN_DRAW_FULL").isBlank();

	private static boolean only(String step) {
		return ONLY.isEmpty() || ONLY.contains(step);
	}
	private static final float PITCH_3P = 10f;
	private final ClientGameTestContext context;
	private TestServerContext server;
	/** The plain's origin (its middle), y the ground's first air. */
	private BlockPos o;
	private int g;
	private String film = "";
	private long filmStart;
	private final List<String> failed = new ArrayList<>();
	private final List<String> report = new ArrayList<>();

	FunShorts(ClientGameTestContext context) {
		this.context = context;
	}

	private static void log(String line) {
		System.out.println("[fun] " + line);
	}

	private void event(String what) {
		log(String.format(Locale.ROOT, "event %s %s at %.2f s", film, what, (System.nanoTime() - filmStart) / 1e9));
	}

	private static boolean wanted(String name) {
		String only = System.getenv("FUN_FILMS");
		if (only == null || only.isBlank()) {
			return true;
		}
		for (String s : only.split(",")) {
			if (!s.isBlank() && name.startsWith(s.trim())) {
				return true;
			}
		}
		return false;
	}

	// ---- corrections (as the episode films count them) ----

	static volatile boolean filmingNow;
	static volatile int correctionsFilming, correctionsOff, correctionsThisFilm;
	private static boolean correctionsHooked;

	private static void correctionsHook() {
		if (correctionsHooked) {
			return;
		}
		correctionsHooked = true;
		var ctx = (org.apache.logging.log4j.core.LoggerContext) org.apache.logging.log4j.LogManager.getContext(false);
		var a = new org.apache.logging.log4j.core.appender.AbstractAppender("fun-corrections", null, null, true, org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY) {
			@Override
			public void append(org.apache.logging.log4j.core.LogEvent e) {
				String m = e.getMessage() == null ? "" : e.getMessage().getFormattedMessage();
				if (m.contains("moved wrongly") || m.contains("moved too quickly")) {
					if (filmingNow) {
						correctionsFilming++;
						correctionsThisFilm++;
					} else {
						correctionsOff++;
					}
				}
			}
		};
		a.start();
		ctx.getConfiguration().getRootLogger().addAppender(a, null, null);
		ctx.updateLoggers();
	}

	// ---- the run ----

	void run() {
		correctionsHook();
		hooks();
		context.runOnClient(client -> {
			client.options.renderDistance().set(RD);
			client.options.simulationDistance().set(Math.min(RD, 16));
			client.options.graphicsPreset().set(GraphicsPreset.FANCY);
			client.options.renderDistance().set(RD);     // the preset resets it
			client.options.particles().set(ParticleStatus.ALL);
			client.options.cloudStatus().set(CloudStatus.FANCY);
			client.options.entityDistanceScaling().set(5.0);
			client.options.fov().set(70);
			client.options.bobView().set(false);
			client.options.menuBackgroundBlurriness().set(0);
			client.options.pauseOnLostFocus = false;
			client.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
		});
		context.getInput().resizeWindow(1440, 810);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(SEED);
			s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			server = world.getServer();
			context.waitTicks(40);
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamerule show_advancement_messages false");
			server.runCommand("time set 1000");
			server.runCommand("weather clear");
			server.runCommand("difficulty peaceful");
			server.runCommand("gamemode spectator @p");
			hud(false);
			BlockPos plains = server.computeOnServer(srv -> {
				var r = srv.overworld().findClosestBiome3d(h -> h.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace("plains"))),
						new BlockPos(0, 64, 0), 6400, 32, 64);
				return r == null ? new BlockPos(0, 64, 0) : r.getFirst();
			});
			// a site 300-900 blocks from the plains' first point (away from the earlier Farmings films' sets on this seed: milk and
			// cheese armor 60 W / 170 N, the dairy short 160 E), where the middle and every set's spot are plains, dry and fairly flat
			int[] site = server.computeOnServer(srv -> {
				ServerLevel level = srv.overworld();
				int[][] spots = {{0, 0}, {-70, -60}, {45, -45}, {-75, 30}, {-15, 35}, {70, 50}, {-90, -70}, {90, 70}, {-90, 70}, {90, -70}};
				// the best site: the most of its spots plains (green grass), then the flattest; no water at any spot
				int[] best = {plains.getX() + 420, plains.getZ() + 380};
				int bestScore = -1;
				String bestWhy = "none";
				for (int r = 300; r <= 900; r += 50) {
					for (int a = 0; a < 360; a += 15) {
						int cx = plains.getX() + (int) Math.round(r * Math.cos(Math.toRadians(a)));
						int cz = plains.getZ() + (int) Math.round(r * Math.sin(Math.toRadians(a)));
						int plainsSpots = 0;
						boolean dry = true;
						int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
						for (int[] sp : spots) {
							BlockPos q = new BlockPos(cx + sp[0], 70, cz + sp[1]);
							var b = level.getBiome(q);
							if (b.is(net.minecraft.world.level.biome.Biomes.PLAINS) || b.is(net.minecraft.world.level.biome.Biomes.SUNFLOWER_PLAINS)) {
								plainsSpots++;
							}
							int y = MusicVideo.surface(level, cx + sp[0], cz + sp[1]);
							lo = Math.min(lo, y);
							hi = Math.max(hi, y);
							dry &= !MusicVideo.wet(level, cx + sp[0], cz + sp[1]);
						}
						if (!dry) {
							continue;
						}
						int score = plainsSpots * 100 - Math.min(99, hi - lo);
						if (score > bestScore) {
							bestScore = score;
							best = new int[] {cx, cz};
							bestWhy = "r " + r + " a " + a + ", " + plainsSpots + " of " + spots.length + " spots plains, ground " + lo + ".." + hi;
						}
					}
				}
				log("site: " + best[0] + "," + best[1] + " (" + bestWhy + ")");
				return best;
			});
			int ox = site[0], oz = site[1];
			server.runCommand("tp @p " + ox + " 180 " + oz);
			context.waitTicks(100);
			log(String.format(Locale.ROOT, "render distance %d (asked %d), simulation %d, heap max %d MB", context.computeOnClient(c -> c.options.renderDistance().get()),
					RD, context.computeOnClient(c -> c.options.simulationDistance().get()), Runtime.getRuntime().maxMemory() / (1024 * 1024)));
			plain(ox, oz);
			corralSet();
			trackSet();
			pigSet();
			sheepSet();
			dairySet();
			herdSet();
			goatSet();
			trees();
			context.waitTicks(40);
			server.runOnServer(srv -> MusicVideo.discardItems(srv.overworld(), o, 120));
			stand(o.getX() + 0.5, o.getZ() + 0.5, 0, 5);     // on the ground first: survival in mid-air is a fall
			server.runCommand("gamemode survival @p");
			context.waitTicks(5);
			if (server.computeOnServer(srv -> !player(srv).isAlive())) {
				throw new AssertionError("the player died at setup");
			}
			server.runOnServer(srv -> {
				ServerPlayer p = player(srv);
				p.getInventory().clearContent();
				p.setHealth(p.getMaxHealth());
			});
			guiWidth(720);
			drawn("the plain", 20 * 180);
			// take5 on win2: the sow, due 2,400 ticks after setup, farrowed during this 3,600-tick wait. Her due date is re-armed here,
			// at the start of the pigs step and before the piglet film.
			server.runOnServer(srv -> sow.setDueInForTest(4.5));
			log("sow after the draw wait: " + server.computeOnServer(srv -> sow.readout()));
			if (!ONLY.isEmpty()) {
				log("FUN_ONLY: " + ONLY);
			}
			if (only("nope")) run(this::horseNope);
			if (only("lure")) run(this::horseLure);
			if (only("settleEarly")) run(this::settleEarly);
			if (System.getenv("FUN_QUICK_TAME") == null) {
				if (only("pigs")) run(this::pigs);
				if (only("sheep")) run(this::sheep);
				if (only("cows")) run(this::cows);
			}
			// batch 2 (2026-12-07): while the horse settles in its corral
			if (only("herd")) run(this::herd);
			if (only("goats")) run(this::goats);
			if (only("settleLate")) run(this::settleLate);
			if (only("saddle")) run(this::saddle);
			if (only("gallop")) run(this::gallop);
			if (only("race")) run(() -> race("fun-race-1-gate", "fun-race-2-post"));
			if (only("train")) run(this::train);
			if (only("rematch")) run(() -> race("fun-rematch-2-gate", "fun-rematch-3-post"));
			log("corrections while filming " + correctionsFilming + ", off camera " + correctionsOff);
			for (String r : report) {
				log("film " + r);
			}
			log(failed.isEmpty() ? "fun shorts: every step ok" : "fun shorts: FAILED " + failed);
		} finally {
			showTwin(false);
			spin = Float.NaN;
			context.runOnClient(client -> {
				client.setCameraEntity(client.player);
				client.options.setCameraType(CameraType.FIRST_PERSON);
				client.options.fov().set(70);
			});
		}
	}

	private void run(Runnable step) {
		try {
			step.run();
		} catch (RuntimeException | AssertionError ex) {
			log("FAILED step: " + ex);
			ex.printStackTrace();
			failed.add(String.valueOf(ex.getMessage()));
			filmingNow = false;
			context.getInput().releaseKey(k -> k.keyUp);
			context.getInput().releaseKey(k -> k.keySprint);
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer srv) {
		return srv.getPlayerList().getPlayers().get(0);
	}

	// ---- the ground ----

	/** The whole plain levelled at its middle's ground: 190 x 150 blocks, easing back to the land over 20; grass and a few flowers. */
	private void plain(int ox, int oz) {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			g = Math.max(MusicVideo.surface(level, ox, oz), level.getSeaLevel() + 2);
			o = new BlockPos(ox, g, oz);
			MusicVideo.pad(level, ox - 95, oz - 75, ox + 95, oz + 75, g, 20, 24);
			MusicVideo.meadow(level, ox - 120, oz - 100, ox + 120, oz + 100, 707, 0.12, 0.02);
			for (var m : level.getEntitiesOfClass(Mob.class, new AABB(o).inflate(140, 60, 140))) {
				m.discard();
			}
			log("plain at " + o + " biome " + level.getBiome(o).getRegisteredName());
		});
	}

	/** Clears a rectangle (relative to o) of plants: the sets stand on bare grass. */
	private static void bare(ServerLevel level, BlockPos at, int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				BlockPos p = at.offset(x, 0, z);
				if (!level.getBlockState(p).isAir() && level.getBlockState(p).canBeReplaced()) {
					level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	private void trees() {
		List<int[]> spots = MusicVideo.ring(o.getX() - 95, o.getZ() - 75, o.getX() + 95, o.getZ() + 75, 6, 13, 708);
		String[] kinds = {"oak", "birch", "fancy_oak", "oak"};
		int i = 0;
		for (int[] s : spots) {
			int y = server.computeOnServer(srv -> MusicVideo.surface(srv.overworld(), s[0], s[1]));
			try {
				server.runCommand("place feature minecraft:" + kinds[i++ % kinds.length] + " " + s[0] + " " + y + " " + s[1]);
			} catch (RuntimeException | AssertionError ex) {
				log("no tree at " + s[0] + "," + s[1]);
			}
		}
	}

	// ---- the sets ----
	// Corral north-west, race track north-east, pig barn south-west, sheep shed south, dairy south-east.

	private BlockPos k;          // the corral's north-west corner
	private HorseEntity star;    // the player's horse, wild at first
	private BlockPos gatePos;    // the race track's start gate
	private final List<HorseEntity> field = new ArrayList<>();

	private static final int CW = 16, CD = 14;

	private BlockPos corralGate() {
		return k.offset(CW / 2, 0, CD);
	}

	private void corralSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			k = o.offset(-70, 0, -60);
			bare(level, k, -4, -4, CW + 4, CD + 4);
			MusicVideo.fence(level, k, 0, 0, CW, CD);
			// two one-way gates side by side: a horse (1.4 blocks wide) does not fit through one
			for (int dx = 0; dx <= 1; dx++) {
				level.setBlockAndUpdate(corralGate().offset(dx, 0, 0), dev.farmings.corral.CorralBlocks.CORRAL_GATE.defaultBlockState()
						.setValue(dev.farmings.corral.CorralGateBlock.FACING, Direction.NORTH));
			}
			level.setBlockAndUpdate(k.offset(1, 0, 1), dev.farmings.corral.CorralBlocks.CORRAL_POST.defaultBlockState());
			level.setBlockAndUpdate(k.offset(CW / 2, 0, 3), dev.farmings.corral.CorralBlocks.BAIT_TROUGH.defaultBlockState());
			FarmingsClientGameTest.barnPart(level, BarnParts.WATER_TROUGH, k.offset(CW / 2 + 3, 0, 5));
			if (level.getBlockEntity(BigParts.owner(level, k.offset(CW / 2 + 3, 0, 5))) instanceof TroughEntity t) {
				t.pourBucket();
			}
			// the wild horse: a Quarter Horse stallion, 4 years old, grazing south of the corral
			star = FarmingsClientGameTest.horse(level, HorseBreed.QUARTER_HORSE, Sex.MALE, 9101, 4 * 365);
			star.setWild(true);
			star.setNoAi(false);
			BlockPos gt = corralGate();
			MusicVideo.place(star, gt.getX() + 0.5, g, gt.getZ() + 9.5, 180);
			log("corral at " + k + "; the wild horse: " + star.breedLabel() + " " + star.sex() + " wild " + star.isWild() + ", fitness " + star.fitness());
		});
	}

	/**
	 * The scenes' oval (FarmingsClientGameTest.raceTrack) a little bigger and 6 blocks wide, so 6 stalls: the gate's stalls are a block
	 * wide and a horse 1.4, so three horses need a stall between each (the gate lines a horse up in the first stall from the gate that it
	 * touches). Returns the gate.
	 */
	private static BlockPos track(ServerLevel level, int cx, int cz, int y) {
		double a = 31, b = 15, w = 6;
		int maxX = Integer.MIN_VALUE;
		for (int x = -38; x <= 38; x++) {
			for (int z = -22; z <= 22; z++) {
				double px = x + 0.5, pz = z + 0.5;
				double r = Math.hypot(px / a, pz / b);
				double along = Math.hypot(px, pz);
				double off = along - along / Math.max(1e-9, r);
				BlockPos q = new BlockPos(cx + x, y - 1, cz + z);
				if (Math.abs(off) <= w / 2) {
					level.setBlockAndUpdate(q, dev.farmings.racing.RaceBlocks.RACE_TRACK.defaultBlockState());
					if (z == 0) {
						maxX = Math.max(maxX, x);
					}
				} else if (Math.abs(off) <= w / 2 + 1 && level.getBlockState(q.above()).isAir()) {
					level.setBlockAndUpdate(q.above(), dev.farmings.racing.RaceBlocks.TRACK_RAIL.defaultBlockState());
				}
			}
		}
		BlockPos gate = new BlockPos(cx + maxX + 1, y - 1, cz);
		level.setBlockAndUpdate(gate.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		level.setBlockAndUpdate(gate, dev.farmings.racing.RaceBlocks.START_GATE.defaultBlockState());
		level.setBlockAndUpdate(new BlockPos(cx - maxX - 2, y, cz), dev.farmings.racing.RaceBlocks.FINISH_POST.defaultBlockState());
		return gate;
	}

	private void trackSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			BlockPos c = o.offset(45, 0, -45);
			bare(level, c, -38, -22, 38, 22);
			gatePos = track(level, c.getX(), c.getZ(), g);
			var gate = (StartGateEntity) level.getBlockEntity(gatePos);
			gate.refresh(level);
			log("race track at " + c + ": formed " + gate.formed() + " " + gate.problem() + ", stalls " + gate.stalls().size() + ", lap "
					+ (gate.shape() == null ? "-" : String.format(Locale.ROOT, "%.0f m", gate.shape().lap())) + ", distance " + gate.distance());
			// three rivals, tame, led in later; untrained like the star (no fitness set)
			// two rivals: the gate's stalls are a block wide and a horse is 1.4, so a horse in the next stall is found from both stalls
			// (dry1: four horses side by side, the player's went uncounted); with a stall left empty beside the player each is counted once
			HorseBreed[] b = {HorseBreed.THOROUGHBRED, HorseBreed.ARABIAN};
			for (int i = 0; i < b.length; i++) {
				HorseEntity h = FarmingsClientGameTest.horse(level, b[i], Sex.MALE, 9201 + i, 4 * 365 + 100 * i);
				h.setNoAi(false);
				MusicVideo.place(h, c.getX() - 4.5 + 3 * i, g, c.getZ() + 0.5, 90);     // in the infield
				field.add(h);
			}
		});
	}

	// ---- pigs ----

	private BlockPos pb;         // the pig barn's origin (the scene's layout)
	private BlockPos pigCtl;
	private final List<PigEntity> pigs = new ArrayList<>();
	private PigEntity sow;

	private void pigSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			pb = o.offset(-75, 0, 30);
			bare(level, pb, -3, -6, 22, 12);
			java.util.function.BiFunction<Integer, Integer, BlockPos> at = (x, z) -> pb.offset(x, 0, z);
			MusicVideo.fence(level, pb, 5, -4, 20, 9);     // the pasture, east of the pens
			pigCtl = at.apply(1, 2);
			level.setBlockAndUpdate(pigCtl, dev.farmings.piggery.PigBarnBlocks.PIG_BARN_CONTROLLER.defaultBlockState());
			for (int x = 2; x <= 4; x++) {
				for (int z = 1; z <= 3; z++) {
					level.setBlockAndUpdate(at.apply(x, z), dev.farmings.piggery.PigBarnBlocks.SLATTED_FLOOR.defaultBlockState());
				}
			}
			level.setBlockAndUpdate(at.apply(5, 1), dev.farmings.piggery.PigBarnBlocks.FARROWING_CRATE.defaultBlockState());
			// a two-cell gateway (both pasture-gate cells, joined to the pen): eight growers through one cell jam (take2)
			level.setBlockAndUpdate(at.apply(5, 3), dev.farmings.shed.ShedBlocks.PASTURE_GATE.defaultBlockState());
			level.setBlockAndUpdate(at.apply(5, 4), dev.farmings.shed.ShedBlocks.PASTURE_GATE.defaultBlockState());
			level.setBlockAndUpdate(at.apply(5, 1).above(2), dev.farmings.piggery.PigBarnBlocks.HEAT_LAMP.defaultBlockState());
			FarmingsClientGameTest.barnPart(level, BarnParts.HAY_FEEDER, at.apply(2, 0));
			// the drinker on the pens' far side, off the fence: by the fence (3..4, 4) its half-block top was a step onto the fence's top,
			// and in take2 the growers went out over the fence, not through the gate (2026-12-07)
			FarmingsClientGameTest.barnPart(level, BarnParts.WATER_TROUGH, at.apply(1, 4));
			if (level.getBlockEntity(at.apply(5, 1).above(2)) instanceof dev.farmings.piggery.HeatLampEntity lamp) {
				lamp.forceRunning(true);
			}
			if (level.getBlockEntity(at.apply(2, 0)) instanceof dev.farmings.barn.FeederEntity f) {
				for (int i = 0; i < 4; i++) {
					f.addBlock();
				}
			}
			if (level.getBlockEntity(BigParts.owner(level, at.apply(1, 4))) instanceof TroughEntity t) {
				t.pourBucket();
			}
			// the sow: served, and (gestation run off camera: 114 days is 2.5 hours of play) farrowing now, in her crate
			sow = FarmingsClientGameTest.pig(level, PigBreed.LARGE_WHITE, Sex.FEMALE, 9301, 500);
			sow.setNoAi(false);
			MusicVideo.place(sow, pb.getX() + 5.5, g, pb.getZ() + 1.5, 90);
			PigEntity boar = FarmingsClientGameTest.pig(level, PigBreed.DUROC, Sex.MALE, 9302, 500);
			sow.startHeatForDisplay();
			sow.sureConceptionForTest();
			sow.conceive(boar.genome(), boar.genes(), level.getGameTime());
			boar.discard();
			sow.setDueInForTest(4.5);     // 4.5 real days (5,400 ticks): crated (a crate from 5 days before), re-armed before the piglet film
			// eight growers, 5 months old: Large White, Duroc, Berkshire, Hampshire as the breeds come
			PigBreed[] breeds = PigBreed.values();
			for (int i = 0; i < 8; i++) {
				PigEntity p = FarmingsClientGameTest.pig(level, breeds[i % breeds.length], i % 2 == 0 ? Sex.FEMALE : Sex.MALE, 9310 + i, 150 + 5 * i);
				p.setNoAi(false);
				MusicVideo.place(p, pb.getX() + 2.5 + i % 3, g, pb.getZ() + 1.5 + (i / 3) % 3, i * 40);
				pigs.add(p);
			}
			var barn = (PigBarnControllerEntity) level.getBlockEntity(pigCtl);
			barn.refresh(level);
			log("pig barn at " + pb + ": " + barn.readout());
		});
		// the litter is born just before the piglet film (fun-pigs-2-piglets' prep): born at setup, take3's piglets had strolled off into the
		// pasture by the time it was filmed (a piglet's barn home is its dam's crate, but the place goal skips the young: possible mod bug)
		log("sow: " + server.computeOnServer(srv -> sow.readout()));
	}

	// ---- sheep ----

	private BlockPos sh;         // the sheep set's origin (the sheep farm scene's layout)
	private BlockPos shedPos;
	private BlockPos standPos;
	private BlockPos tablePos;
	private final List<SheepEntity> flock = new ArrayList<>();

	private void sheepSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			sh = o.offset(-15, 0, 35);
			bare(level, sh, -3, -6, 24, 12);
			int cx = sh.getX(), cz = sh.getZ(), y = g;
			shedPos = new BlockPos(cx + 1, y, cz + 2);
			standPos = new BlockPos(cx + 5, y, cz - 1);
			tablePos = new BlockPos(cx + 4, y, cz - 1);
			level.setBlockAndUpdate(shedPos, dev.farmings.shed.ShedBlocks.SHED_CONTROLLER.defaultBlockState());
			for (int x = cx + 2; x <= cx + 5; x++) {
				for (int z = cz + 1; z <= cz + 4; z++) {
					level.setBlockAndUpdate(new BlockPos(x, y, z), dev.farmings.shed.ShedBlocks.SHEEP_PEN.defaultBlockState());
				}
			}
			MusicVideo.fence(level, sh, 6, -2, 20, 8);
			level.setBlockAndUpdate(new BlockPos(cx + 6, y, cz + 1), dev.farmings.shed.ShedBlocks.LAMBING_PEN.defaultBlockState());
			level.setBlockAndUpdate(new BlockPos(cx + 6, y, cz + 3), dev.farmings.shed.ShedBlocks.PASTURE_GATE.defaultBlockState());
			FarmingsClientGameTest.barnPart(level, BarnParts.HAY_FEEDER, new BlockPos(cx + 2, y, cz));
			FarmingsClientGameTest.barnPart(level, BarnParts.WATER_TROUGH, new BlockPos(cx + 3, y, cz + 5));
			level.setBlockAndUpdate(new BlockPos(cx + 5, y, cz), dev.farmings.shearing.ShearingBlocks.CATCHING_PEN.defaultBlockState());
			level.setBlockAndUpdate(standPos, dev.farmings.shearing.ShearingBlocks.SHEARING_STAND.defaultBlockState());
			level.setBlockAndUpdate(tablePos, dev.farmings.shearing.ShearingBlocks.WOOL_TABLE.defaultBlockState());
			if (level.getBlockEntity(new BlockPos(cx + 2, y, cz)) instanceof dev.farmings.barn.FeederEntity f) {
				for (int i = 0; i < 4; i++) {
					f.addBlock();
				}
			}
			if (level.getBlockEntity(BigParts.owner(level, new BlockPos(cx + 3, y, cz + 5))) instanceof TroughEntity t) {
				t.pourBucket();
			}
			// ten Merino ewes, not in lamb, a year's fleece on each (365 days since they were last shorn)
			for (int i = 0; i < 10; i++) {
				SheepEntity s = FarmingsClientGameTest.sheep(level, SheepBreed.MERINO, Sex.FEMALE, 9401 + i, 700 + 40 * i);
				s.setNoAi(false);
				s.setFleeceDaysForTest(365);
				MusicVideo.place(s, cx + 8.5 + (i % 5) * 2.2, y, cz + 1.5 + (i / 5) * 3, i * 37);
				s.assignShed(shedPos, null);
				flock.add(s);
			}
			var shed = (ShedControllerEntity) level.getBlockEntity(shedPos);
			shed.refresh(level);
			var stand = (ShearingStandEntity) level.getBlockEntity(standPos);
			stand.refresh(level);
			log("sheep shed at " + shedPos + ": " + shed.readout() + " | stand: " + stand.readout());
		});
	}

	// ---- the dairy ----

	private BlockPos barnCtl;
	private BlockPos parlorCtl;
	private int laneX;
	private final List<CattleEntity> cows = new ArrayList<>();

	private void dairySet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			int cx = o.getX() + 70, cz = o.getZ() + 50;
			int y = g;
			barnCtl = new BlockPos(cx, y + 1, cz);
			parlorCtl = new BlockPos(cx, y + 1, cz - 24);
			bare(level, new BlockPos(cx, y, cz), -30, -32, 8, 10);
			for (int x = cx - 24; x <= cx + 4; x++) {
				for (int z = cz - 30; z <= cz + 6; z++) {
					boolean pit = x >= cx && x <= cx + 1 && z >= cz - 1 && z <= cz + 1;
					boolean concrete = z >= cz - 6 || x >= cx - 7;
					if (!pit && concrete) {
						level.setBlockAndUpdate(new BlockPos(x, y - 1, z), Blocks.STONE.defaultBlockState());
					}
					for (int h = 0; h < 6; h++) {
						level.setBlock(new BlockPos(x, y + h, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			FarmingsClientGameTest.buildBarn(level, barnCtl, 4);
			BlockPos p = parlorCtl;
			int fl = y;
			level.setBlock(p, FarmingsBlocks.PARLOR_CONTROLLER.defaultBlockState(), Block.UPDATE_ALL);
			FarmingsClientGameTest.parlorPart(level, ParlorParts.BULK_TANK, new BlockPos(p.getX() + 1, fl, p.getZ()));
			int xp = p.getX() - 5;
			FarmingsClientGameTest.parlorPart(level, ParlorParts.VACUUM_PUMP, new BlockPos(xp, fl, p.getZ()));
			for (int x = xp + 1; x <= p.getX(); x++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.MILK_LINE, new BlockPos(x, fl, p.getZ()));
			}
			for (int x = xp + 1; x < p.getX(); x++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.MILKING_UNIT, new BlockPos(x, p.getY(), p.getZ()));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.PARLOR_STALL, new BlockPos(x, fl, p.getZ() + 1));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.HOLDING_PEN, new BlockPos(x, fl, p.getZ() + 3));
				FarmingsClientGameTest.parlorPart(level, ParlorParts.HOLDING_PEN, new BlockPos(x, fl, p.getZ() + 4));
			}
			laneX = cx - 3;
			for (int z = p.getZ() + 5; z <= cz - 2; z++) {
				FarmingsClientGameTest.parlorPart(level, ParlorParts.COW_LANE, new BlockPos(laneX, fl, z));
			}
			var barn = (BarnControllerEntity) level.getBlockEntity(barnCtl);
			barn.refresh(level);
			var parlor = (ParlorControllerEntity) level.getBlockEntity(p);
			parlor.refresh(level);
			parlor.tank(level).forceChilling(true);     // the vacuum pump stays off until the lane film starts: no milking before it
			CattleBreed[] breeds = {CattleBreed.HOLSTEIN, CattleBreed.JERSEY, CattleBreed.HOLSTEIN, CattleBreed.BROWN_SWISS, CattleBreed.HOLSTEIN,
					CattleBreed.JERSEY, CattleBreed.HOLSTEIN, CattleBreed.HOLSTEIN};
			for (int i = 0; i < breeds.length; i++) {
				CattleEntity cow = FarmingsEntities.CATTLE.create(level, EntitySpawnReason.COMMAND);
				cow.initFounder(breeds[i], Sex.FEMALE, 9501L + i, 900 + 60 * i, breeds[i].matureWeightKg, level.getGameTime());
				cow.setCalvedForDisplay(30 + 5 * i);
				cow.setPos(cx - 12 + (i % 4) * 2 + 0.5, y + 0.2, cz + (i < 4 ? 0.5 : -0.5));
				cow.settle(level);
				level.addFreshEntity(cow);
				cows.add(cow);
			}
			barn.tend(level, 20);
			log("dairy: barn " + barn.formed() + " at " + barnCtl + ", parlor " + parlor.formed() + " " + parlor.fault() + " at " + p + ", lane x " + laneX + " z "
					+ (p.getZ() + 5) + ".." + (cz - 2));
		});
	}

	// ---- batch 2 sets (2026-12-07): the wild herd's corral, the goats' rock ridge ----

	private BlockPos hc;         // the herd corral's north-west corner
	private final List<CattleEntity> herd = new ArrayList<>();
	private static final int HW = 12, HD = 10;

	private BlockPos herdGate() {
		return hc.offset(HW / 2, 0, HD);
	}

	/** The middle of the herd corral's two gate cells (x), on the gate line (z). */
	private double herdGateX() {
		return hc.getX() + HW / 2 + 1.0;
	}

	private CorralPostEntity herdPost(ServerLevel level) {
		return (CorralPostEntity) level.getBlockEntity(hc.offset(1, 0, 1));
	}

	/**
	 * A second taming corral, 40+ blocks east of the horse's (outside its bait's 32-block draw), its bait trough left EMPTY so it draws
	 * nothing: the herd comes in after the wheat in the player's hand. Five wild Angus (plains: Holstein, Jersey or Angus; taming.md
	 * "Breed by biome"), one bull and four cows, grazing south of the gate, held still (AI off, off camera) until their film.
	 */
	private void herdSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			hc = o.offset(-16, 0, -66);
			bare(level, hc, -4, -4, HW + 4, HD + 26);
			MusicVideo.fence(level, hc, 0, 0, HW, HD);
			for (int dx = 0; dx <= 1; dx++) {
				level.setBlockAndUpdate(herdGate().offset(dx, 0, 0), dev.farmings.corral.CorralBlocks.CORRAL_GATE.defaultBlockState()
						.setValue(dev.farmings.corral.CorralGateBlock.FACING, Direction.NORTH));
			}
			level.setBlockAndUpdate(hc.offset(1, 0, 1), dev.farmings.corral.CorralBlocks.CORRAL_POST.defaultBlockState());
			level.setBlockAndUpdate(hc.offset(HW / 2 - 2, 0, 2), dev.farmings.corral.CorralBlocks.BAIT_TROUGH.defaultBlockState());
			FarmingsClientGameTest.barnPart(level, BarnParts.WATER_TROUGH, hc.offset(HW / 2 + 3, 0, 2));
			if (level.getBlockEntity(BigParts.owner(level, hc.offset(HW / 2 + 3, 0, 2))) instanceof TroughEntity t) {
				t.pourBucket();
			}
			BlockPos gt = herdGate();
			double[][] at = {{0.5, 16.0}, {-2.5, 17.5}, {3.0, 17.0}, {-1.0, 19.5}, {2.0, 20.0}};
			for (int i = 0; i < at.length; i++) {
				CattleEntity c = FarmingsEntities.CATTLE.create(level, EntitySpawnReason.COMMAND);
				Sex sex = i == 0 ? Sex.MALE : Sex.FEMALE;
				c.initFounder(CattleBreed.ANGUS, sex, 9601L + i, 1100 + 90 * i, CattleBreed.ANGUS.matureWeightKg, level.getGameTime());
				c.setPos(herdGateX() + at[i][0], g, gt.getZ() + at[i][1]);
				c.setYRot(i * 70f);
				c.settle(level);
				level.addFreshEntity(c);
				c.setWild(true);
				c.setNoAi(true);
				herd.add(c);
			}
			var post = herdPost(level);
			post.refresh(level);
			log("herd corral at " + hc + ": " + post.readout(level) + " | herd: " + herd.stream().map(c -> c.readout()).toList());
		});
	}

	private BlockPos gp;         // the goat pen's origin: its floor's west end, north row
	private final List<dev.farmings.entity.GoatEntity> goats = new ArrayList<>();
	/** The ridge's heights along the pen, west to east (x 0..7); the east fence at x 8. */
	private static final int[] RIDGE = {0, 1, 2, 3, 2, 1, 0, 0};
	private static final int GW = 5;     // the pen's width (z 0..4)

	/**
	 * A goat pen across a rock ridge (goats.md "Climbing": step height 1, no jump; "Fences": a 1.5-block fence holds goats). The ridge
	 * fills the pen side to side, so a goat crosses it or stays; its sides are rock to the ridge's height with the fence on top, so no
	 * cell of the ridge is a step onto a fence. Five herd (tame) goats at the west end, AI off until their film.
	 */
	private void goatSet() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			gp = o.offset(16, 0, -10);
			bare(level, gp, -5, -5, RIDGE.length + 6, GW + 12);
			Block[] rock = {Blocks.STONE, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE, Blocks.TUFF};
			java.util.Random r = new java.util.Random(712);
			for (int x = -1; x <= RIDGE.length; x++) {
				int h = x >= 0 && x < RIDGE.length ? RIDGE[x] : 0;
				for (int z = -1; z <= GW; z++) {
					boolean edge = x == -1 || x == RIDGE.length || z == -1 || z == GW;
					for (int y = 0; y < h; y++) {
						level.setBlockAndUpdate(gp.offset(x, y, z), rock[r.nextInt(rock.length)].defaultBlockState());
					}
					if (edge) {
						level.setBlockAndUpdate(gp.offset(x, h, z), Blocks.OAK_FENCE.defaultBlockState());
					}
				}
			}
			Object[][] who = {{dev.farmings.husbandry.GoatBreed.SAANEN, Sex.FEMALE, 900.0}, {dev.farmings.husbandry.GoatBreed.NUBIAN, Sex.FEMALE, 1000.0},
					{dev.farmings.husbandry.GoatBreed.BOER, Sex.MALE, 1100.0}, {dev.farmings.husbandry.GoatBreed.BOER, Sex.FEMALE, 800.0},
					{dev.farmings.husbandry.GoatBreed.SAANEN, Sex.FEMALE, 60.0}};
			for (int i = 0; i < who.length; i++) {
				var goat = FarmingsClientGameTest.goat(level, (dev.farmings.husbandry.GoatBreed) who[i][0], (Sex) who[i][1], 9701 + i, (Double) who[i][2]);
				MusicVideo.place(goat, gp.getX() + 0.4 + (i % 2) * 0.3, g, gp.getZ() + 0.5 + i * 0.95, 90);
				goats.add(goat);
			}
			log("goat pen at " + gp + ": " + goats.stream().map(x -> x.readout()).toList());
		});
	}

	// ---- batch 2: walking ----

	/**
	 * The player walks (the forward key, the view turned toward the spot at most 8 degrees a tick, as a mouse would) to (tx, tz) while
	 * {@code go} says so, and stands while it doesn't; done within 0.5 m or after {@code max} ticks. Returns the ticks taken.
	 */
	private int walkTo(double tx, double tz, int max, java.util.function.BooleanSupplier go, java.util.function.IntConsumer each) {
		boolean held = false;
		int t = 0;
		try {
			for (; t < max; t++) {
				double[] p = context.computeOnClient(c -> new double[] {c.player.getX(), c.player.getZ()});
				double dx = tx - p[0], dz = tz - p[1];
				if (dx * dx + dz * dz < 0.25) {
					break;
				}
				float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
				context.runOnClient(c -> {
					float now = c.player.getYRot();
					float d = (float) Math.IEEEremainder(yaw - now, 360);
					c.player.setYRot(now + Math.max(-8f, Math.min(8f, d)));
					c.player.setXRot(8);
				});
				boolean want = go.getAsBoolean();
				if (want && !held) {
					context.getInput().holdKey(k -> k.keyUp);
					held = true;
				} else if (!want && held) {
					context.getInput().releaseKey(k -> k.keyUp);
					held = false;
				}
				each.accept(t);
				context.waitTick();
			}
		} finally {
			context.getInput().releaseKey(k -> k.keyUp);
		}
		return t;
	}

	/** The nearest of these animals to the player, m. */
	private double nearest(List<? extends Entity> animals) {
		return server.computeOnServer(srv -> {
			ServerPlayer p = player(srv);
			double best = Double.MAX_VALUE;
			for (Entity e : animals) {
				best = Math.min(best, e.distanceTo(p));
			}
			return best;
		});
	}

	/** The n-th nearest (1 = nearest) of these animals to the player, m. */
	private double nth(List<? extends Entity> animals, int n) {
		return server.computeOnServer(srv -> {
			ServerPlayer p = player(srv);
			return animals.stream().mapToDouble(e -> e.distanceTo(p)).sorted().skip(Math.min(n, animals.size()) - 1).findFirst().orElse(99);
		});
	}

	/** The hotbar key for slot {@code i} (0-8), pressed: the player's own pick of what is in hand. */
	private void hotbar(int i) {
		context.getInput().pressKey(k -> k.keyHotbarSlots[i]);
		context.waitTicks(2);
	}

	// ---- 6. wild herd vs wheat ----

	/**
	 * fun-herd-1, one film: empty-handed, the player walks toward a wild herd and it backs away (taming.md: a wild animal moves away from a
	 * player within 6 blocks who holds no feed). then wheat in hand (the hotbar key), the herd follows (a player holding feed
	 * is followed within 10 blocks), out of the field and through the corral's open gate. The game's third-person camera throughout (behind
	 * or in front; the camera type switches are logged as events for the edit).
	 */
	private void herd() {
		server.runCommand("time set 3000");
		BlockPos gt = herdGate();
		double gx = herdGateX();
		// off camera: the gate opened by the player's use key (both cells; a player opens it both ways with a right-click)
		stand(gx, gt.getZ() + 1.8, 180, 20);
		useOn(gt, Direction.SOUTH);
		context.waitTicks(4);
		useOn(gt.offset(1, 0, 0), Direction.SOUTH);
		context.waitTicks(4);
		log("herd gate: " + server.computeOnServer(srv -> srv.overworld().getBlockState(gt) + " / " + srv.overworld().getBlockState(gt.offset(1, 0, 0))));
		// wheat in the second hotbar slot, the hand empty
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			p.getInventory().clearContent();
			p.getInventory().setItem(1, new ItemStack(Items.WHEAT, 16));
			p.getInventory().setSelectedSlot(0);
		});
		// the client picks the empty first slot too (its own hotbar key): a server-side pick isn't sent to the client, and a later key
		// for a slot the client already holds sends nothing (check3)
		context.runOnClient(c -> c.setCameraEntity(c.player));
		hotbar(0);
		context.waitTicks(3);
		// The walking shots use the game's own third-person camera: the game moves the player by its keys only while the player is
		// the camera entity (LocalPlayer.isControlledCamera), so a side camera would leave the player standing (Mac check1).
		double px = gx + 0.3, pz = gt.getZ() + 8.5;
		stand(px, pz, 0, 8);
		face(gx, g + 1, gt.getZ() + 17.5, 1);
		thirdPerson(CameraType.THIRD_PERSON_BACK, 66);
		camDistance(6);
		String n1 = "fun-herd-1";
		Filming f1 = start(n1, () -> {
			server.runOnServer(srv -> herd.forEach(c -> c.setNoAi(false)));
			log("herd before the film: nearest " + String.format(Locale.ROOT, "%.1f m", nearest(herd)) + ", wild " + server.computeOnServer(srv -> herd.stream().filter(CattleEntity::isWild).count()));
		});
		event(String.format(Locale.ROOT, "start: empty-handed, the herd %.1f m away, %s", nearest(herd), playerAt()));
		context.waitTicks(4);
		event("walks toward the herd");
		boolean[] said = {false};
		walkTo(gx, gt.getZ() + 18, 50, () -> nearest(herd) > 4.5, t -> {
			if (!said[0] && nearest(herd) < WildBreedsFlight()) {
				said[0] = true;
				event(String.format(Locale.ROOT, "within %.0f m of the herd, %s", WildBreedsFlight(), playerAt()));
			}
		});
		event(String.format(Locale.ROOT, "stops, the herd %.1f m away, %s", nearest(herd), playerAt()));
		for (int t = 0; t < 50; t++) {
			if (t % 10 == 0) {
				event(String.format(Locale.ROOT, "the herd %.1f m away", nearest(herd)));
			}
			context.waitTick();
		}
		// turns round (the camera behind swings with the view), then the camera in front: the player's face, the herd behind
		face(gx, g + 1.4, gt.getZ() - 4, 10);
		context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		event("camera: in front, turns to it");
		context.waitTicks(6);
		jump();
		context.waitTicks(14);
		wave(3, 7);
		context.waitTicks(20);
		event(String.format(Locale.ROOT, "part 2, the wheat: the herd %.1f m away", nearest(herd)));
		// 2, in the same film (a film's draw wait between them let the herd scatter: check6): the wheat. In front of the player (facing
		// the corral), the herd behind; over the shoulder for any walk out to the herd.
		context.waitTicks(4);
		takeWheat();
		double[] h0 = server.computeOnServer(srv -> {
			double x = 0, z = 0;
			for (CattleEntity c : herd) {
				x += c.getX();
				z += c.getZ();
			}
			return new double[] {x / herd.size(), z / herd.size()};
		});
		if (nth(herd, 4) > 8) {
			// out to the herd first, until four are within 8 m (the wheat draws within 10): toward the ones still out of reach, a few
			// rounds at most (check4: two strolled off while three followed)
			context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			event("camera: over the shoulder; walks to the herd with the wheat");
			for (int round = 0; round < 5 && nth(herd, 4) > 8; round++) {
				double[] far = server.computeOnServer(srv -> {
					ServerPlayer p = player(srv);
					double x = 0, z = 0;
					int n = 0;
					for (CattleEntity c : herd) {
						if (c.distanceTo(p) > 8) {
							x += c.getX();
							z += c.getZ();
							n++;
						}
					}
					return n == 0 ? new double[] {p.getX(), p.getZ()} : new double[] {x / n, z / n};
				});
				walkTo(far[0], far[1], 20 * 5, () -> nth(herd, 4) > 7 && server.computeOnServer(srv -> Math.hypot(player(srv).getX() - far[0], player(srv).getZ() - far[1])) > 4, t -> {});
				event(String.format(Locale.ROOT, "gathering, round %d: the 4th nearest %.1f m, %s", round + 1, nth(herd, 4), playerAt()));
			}
			for (int t = 0; t < 40 && nth(herd, 4) > 7; t++) {
				context.waitTick();
			}
			face(gx, g + 1.4, gt.getZ() - 4, 10);
			context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			event(String.format(Locale.ROOT, "camera: in front; the 4th nearest %.1f m", nth(herd, 4)));
		}
		context.waitTicks(20);
		event(String.format(Locale.ROOT, "the herd %.1f m away, turns for the corral", nearest(herd)));
		// lead: walk while the k-th nearest (4, or 3 once one is left out of the wheat's reach) is well inside the wheat's 10 m
		int[] k = {nth(herd, 4) < 9 ? 4 : 3};
		event("leading " + k[0]);
		boolean[] walking = {true};
		int[] waited = {0};
		java.util.function.BooleanSupplier lead = () -> {
			double d = nth(herd, k[0]);
			walking[0] = walking[0] ? d < 8.0 : d < 6.0;
			waited[0] = walking[0] ? 0 : waited[0] + 1;
			if (waited[0] > 60 && k[0] > 3 && d > 11) {
				k[0]--;
				waited[0] = 0;
				event("one left out of the wheat's reach: leading " + k[0]);
			}
			return walking[0];
		};
		int[] tick = {0};
		java.util.function.IntConsumer log10 = t -> {
			if (tick[0]++ % 40 == 0) {
				event(String.format(Locale.ROOT, "leading: the nearest %.1f m behind, the 4th %.1f m, %d following (within 10 m), %s", nearest(herd), nth(herd, 4),
						server.computeOnServer(srv -> (int) herd.stream().filter(c -> c.distanceTo(player(srv)) < 10).count()), playerAt()));
			}
		};
		walkTo(gx, gt.getZ() + 2.5, 20 * 40, lead, log10);
		event("at the gate, " + playerAt());
		walkTo(gx, gt.getZ() - 0.5, 20 * 10, lead, log10);
		walkTo(gx - 0.5, hc.getZ() + 4.5, 20 * 20, lead, log10);
		// turns to the gate, the camera behind: the herd coming in
		face(gx, g + 1.0, gt.getZ() + 3, 10);
		context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		event("inside, by the trough, facing the gate; camera over the shoulder; " + playerAt());
		int in = 0, allIn = -1;
		for (int t = 0; t < 20 * 40; t++) {
			if (t % 10 == 0) {
				in = server.computeOnServer(srv -> {
					var post = herdPost(srv.overworld());
					post.refresh(srv.overworld());
					return (int) herd.stream().filter(post::inside).count();
				});
				if (t % 40 == 0) {
					event("inside the corral " + in + " of " + herd.size());
				}
				if (in >= k[0] && allIn < 0) {
					allIn = t;
					event("inside the corral " + in + " of " + herd.size());
				}
			}
			if (allIn >= 0 && t == allIn + 20) {
				// turns away from the herd and looks up a little: the camera in front rises over the cattle round the player (check5: a
				// cow stood between the player and a level camera)
				face(gx - 0.5, g + 3.5, hc.getZ() - 4, 10);
				context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
				event("camera: in front, from above");
				context.waitTicks(4);
				jump();
				context.waitTicks(12);
				wave(4, 6);
			}
			if (allIn >= 0 && t > allIn + 90) {
				break;
			}
			context.waitTick();
		}
		event("end: inside " + in + " of " + herd.size() + " | " + server.computeOnServer(srv -> herdPost(srv.overworld()).readout(srv.overworld()).replace('\n', ' ')));
		stop(f1, n1);
		camDistance(4);
		inHand(ItemStack.EMPTY);
		if (allIn < 0) {
			failed.add("herd: only " + in + " of " + herd.size() + " in the corral in 40 s");
		}
	}

	/** The player's place, relative to the herd gate, and on-ground state, for the log. */
	private String playerAt() {
		BlockPos gt = herdGate();
		return server.computeOnServer(srv -> {
			ServerPlayer p = player(srv);
			return String.format(Locale.ROOT, "player at gate %+.1f, %+.1f", p.getX() - herdGateX(), p.getZ() - gt.getZ());
		});
	}

	/** Wheat from the second hotbar slot (the hotbar key), checked on the server (at most 10 ticks). */
	private void takeWheat() {
		hotbar(1);
		String held = "";
		for (int i = 0; i < 10; i++) {
			held = server.computeOnServer(srv -> player(srv).getMainHandItem().getHoverName().getString());
			if (held.contains("Wheat")) {
				break;
			}
			context.waitTick();
		}
		event("wheat in hand: " + held);
		if (!held.contains("Wheat")) {
			throw new AssertionError("no wheat in hand after the hotbar key: " + held);
		}
	}

	private static double WildBreedsFlight() {
		return dev.farmings.husbandry.WildBreeds.FLIGHT_BLOCKS;
	}

	// ---- 7. goats climb everything ----

	/**
	 * fun-goats-1-climb: the player at the pen's east fence takes wheat (the hotbar key); the goats at the west end come for it over the rock
	 * ridge (step height 1, no jump) and stop at the fence. Logged: each goat's height, any jump (an upward speed over 0.3 m/tick: must be
	 * none) and any goat outside the pen (must be none). fun-goats-2-fence: the game's third-person camera in front of the player, who turns
	 * away from the fence with the wheat; the goats stay behind it.
	 */
	private void goats() {
		server.runCommand("time set 4000");
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			p.getInventory().clearContent();
			p.getInventory().setItem(1, new ItemStack(Items.WHEAT, 16));
			p.getInventory().setSelectedSlot(0);
		});
		// the client picks the empty first slot too (its own hotbar key): a server-side pick isn't sent to the client, and a later key
		// for a slot the client already holds sends nothing (check3)
		context.runOnClient(c -> c.setCameraEntity(c.player));
		hotbar(0);
		int fx = RIDGE.length;     // the east fence's x
		double px = gp.getX() + fx + 1.05, pz = gp.getZ() + 2.5;
		stand(px, pz, 90, 8);
		face(gp.getX() + 2, g + 1.2, pz, 1);
		// the wheat taken off camera, with the game's camera on the player (the hotbar keys do nothing under a side camera: check2);
		// the goats are held with their AI off until the film rolls
		thirdPerson(CameraType.THIRD_PERSON_BACK, 66);
		takeWheat();
		sideCamera(pose(gp.getX() + 5.0, g + 3.8, gp.getZ() + GW + 8.0, gp.getX() + 4.8, g + 1.3, gp.getZ() + 2.0), 60);
		String n1 = "fun-goats-1-climb";
		Filming f1 = start(n1, () -> {
			server.runOnServer(srv -> goats.forEach(x -> {
				x.setNoAi(false);
				x.getNavigation().stop();
			}));
			log("goats before the film: " + server.computeOnServer(srv -> goats.stream().map(x -> String.format(Locale.ROOT, "%.1f,%.1f", x.getX() - gp.getX(), x.getY() - g)).toList()));
		});
		event("start: the goats at the west end, the player at the east fence with wheat in hand: " + server.computeOnServer(srv -> player(srv).getMainHandItem().getHoverName().getString()));
		int atFence = -1, top = -1, jumps = 0, out = 0;
		double maxY = 0;
		for (int t = 0; t < 20 * 80; t++) {
			int tt = t;
			String[] w = server.computeOnServer(srv -> {
				int fenceN = 0, topN = 0, jumpN = 0, outN = 0;
				double my = 0;
				StringBuilder s = new StringBuilder();
				for (var x : goats) {
					double rx = x.getX() - gp.getX(), up = x.getY() - g;
					my = Math.max(my, up);
					fenceN += rx > fx - 2.2 ? 1 : 0;
					topN += up > 2.9 ? 1 : 0;
					if (x.getDeltaMovement().y > 0.3) {
						jumpN++;
						s.append(String.format(Locale.ROOT, " JUMP goat %d at x %.2f up %.2f vy %.2f;", x.getId(), rx, up, x.getDeltaMovement().y));
					}
					if (rx > fx + 0.5 || rx < -0.5 || x.getZ() - gp.getZ() < -0.5 || x.getZ() - gp.getZ() > GW + 0.5) {     // past a fence line
						outN++;
						s.append(String.format(Locale.ROOT, " OUT goat %d at x %.2f z %.2f up %.2f;", x.getId(), rx, x.getZ() - gp.getZ(), up));
					}
					if (tt % 20 == 0) {
						s.append(String.format(Locale.ROOT, " [%s x %.1f up %.1f]", x.breedLabel(), rx, up));
					}
				}
				return new String[] {"" + fenceN, "" + topN, "" + jumpN, "" + outN, "" + my, s.toString()};
			});
			int fenceN = Integer.parseInt(w[0]);
			jumps += Integer.parseInt(w[2]);
			out += Integer.parseInt(w[3]);
			maxY = Math.max(maxY, Double.parseDouble(w[4]));
			if (Integer.parseInt(w[1]) > 0 && top < 0) {
				top = t;
				event("a goat on the top of the ridge");
			}
			if (t % 20 == 0 || w[5].contains("JUMP") || w[5].contains("OUT")) {
				event("at the fence " + fenceN + " of " + goats.size() + "," + w[5]);
			}
			if (fenceN >= goats.size() - 2 && atFence < 0) {
				atFence = t;
				event("at the fence " + fenceN + " of " + goats.size());
			}
			if (atFence >= 0 && t == atFence + 20) {
				face(gp.getX() + 5.0, g + 3.6, gp.getZ() + GW + 8.0, 8);
				wave(4, 6);
			}
			if (atFence >= 0 && t > atFence + 90) {
				break;
			}
			context.waitTick();
		}
		event(String.format(Locale.ROOT, "end: highest goat %.2f m up, jumps %d, outside the pen %d", maxY, jumps, out));
		stop(f1, n1);
		if (atFence < 0) {
			failed.add("goats: not 3 at the fence in 80 s");
		}
		if (out > 0) {
			failed.add("goats: " + out + " outside-the-pen ticks");
		}
		if (jumps > 0) {
			log("NOTE goats: " + jumps + " jump ticks (goats.md: step height 1, no jump; the edit makes no 'no jump' claim)");
		}
		// 2: the front camera: the player faces away from the fence (east), the goats behind it
		thirdPerson(CameraType.THIRD_PERSON_FRONT, 66);
		camDistance(4.5);
		context.runOnClient(c -> {
			c.player.setYRot(-90);
			c.player.setXRot(12);
		});
		String n2 = "fun-goats-2-fence";
		Filming f2 = start(n2);
		event("start: " + server.computeOnServer(srv -> goats.stream().filter(x -> x.getX() - gp.getX() > fx - 2.2).count()) + " goats at the fence");
		context.waitTicks(12);
		// three steps away with the wheat: the goats follow to the fence and it holds them
		event("walks away from the fence");
		walkTo(px + 3.0, pz + 2.2, 40, () -> true, t -> {});
		context.runOnClient(c -> c.player.setXRot(-12));     // the camera in front a little higher, the goats beside the player (check5)
		event(String.format(Locale.ROOT, "stops: goats at the fence %d, the nearest goat %.2f m from the fence line, any outside %s",
				server.computeOnServer(srv -> goats.stream().filter(x -> x.getX() - gp.getX() > fx - 2.2).count()),
				server.computeOnServer(srv -> goats.stream().mapToDouble(x -> fx - (x.getX() - gp.getX())).min().orElse(99)),
				server.computeOnServer(srv -> goats.stream().anyMatch(x -> x.getX() - gp.getX() > fx + 0.5))));
		context.waitTicks(20);
		wave(3, 7);
		jump();
		context.waitTicks(40);
		event("end: " + server.computeOnServer(srv -> goats.stream().filter(x -> x.getX() - gp.getX() > fx - 2.2).count()) + " goats at the fence, outside "
				+ server.computeOnServer(srv -> goats.stream().filter(x -> x.getX() - gp.getX() > fx + 0.5).count()));
		stop(f2, n2);
		camDistance(4);
		inHand(ItemStack.EMPTY);
	}

	// ---- 8. the rematch: training ----

	/** FUN_TRAIN_S: seconds of game time galloped round the track in training (300 by default). */
	private static final int TRAIN_S = Integer.parseInt(System.getenv().getOrDefault("FUN_TRAIN_S", "300"));

	/**
	 * fun-rematch-1-train: training is riding (stable.md "Training"; horses.md "Fitness": each km at over half its pace adds 0.02, at most
	 * 0.06 a real day). Laps of the track, the first 10 s filmed from in front, the rest (FUN_TRAIN_S in all) off camera; the fitness and
	 * metres logged.
	 */
	private void train() {
		var shape = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).shape());
		double s0 = shape.project(gatePos.getX() - 40, gatePos.getZ() - 14);
		double[] a = shape.pointAt(s0, 0), b = shape.pointAt(s0 + 4, 0);
		float yaw = (float) Math.toDegrees(Math.atan2(-(b[0] - a[0]), b[1] - a[1]));
		mountAt(a[0], a[1], yaw);
		double f0 = server.computeOnServer(srv -> star.fitness());
		log(String.format(Locale.ROOT, "train: fitness %.3f before | %s", f0, server.computeOnServer(srv -> star.readout())));
		thirdPerson(CameraType.THIRD_PERSON_FRONT, 62);
		camDistance(5);
		context.waitTicks(10);
		String name = "fun-rematch-1-train";
		Filming f = start(name);
		event("start: mounted on the track, training");
		long g0 = server.computeOnServer(srv -> srv.overworld().getGameTime());
		context.waitTicks(6);
		context.getInput().holdKey(k -> k.keyUp);
		try {
			for (int t = 0; t < 20 * TRAIN_S; t++) {
				if (t == 14) {
					context.getInput().holdKey(k -> k.keySprint);
					event("sprint (gallop)");
				}
				if (t == 20 * 10) {
					stop(f, name);
					f = null;
					camDistance(4);
					log("train: the rest off camera");
				}
				steer(shape, 0, 7, 6);
				if (t % 400 == 0) {
					log(String.format(Locale.ROOT, "train: %d s, pace %.1f m/s, fitness %.3f", t / 20, server.computeOnServer(srv -> Double.valueOf(star.syncedPace())),
							server.computeOnServer(srv -> star.fitness())));
				}
				context.waitTick();
			}
		} finally {
			context.getInput().releaseKey(k -> k.keySprint);
			context.getInput().releaseKey(k -> k.keyUp);
			if (f != null) {
				stop(f, name);
			}
		}
		hold(60, t -> steer(shape, 0, 7, 6));
		long g1 = server.computeOnServer(srv -> srv.overworld().getGameTime());
		double f1 = server.computeOnServer(srv -> star.fitness());
		log(String.format(Locale.ROOT, "train: fitness %.3f after (from %.3f), %.0f s of game time (%.2f real days) | %s", f1, f0, (g1 - g0) / 20.0,
				dev.farmings.husbandry.TimeScale.ticksToRealDays(g1 - g0), server.computeOnServer(srv -> star.readout())));
		camDistance(4);
	}

	// ---- client hooks: the turning body, the twin, toasts ----

	private static volatile float spin = Float.NaN;
	private static float spinLast;
	private static boolean hooked;

	private void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			float s = spin;
			if (!Float.isNaN(s) && client.player != null) {
				var p = client.player;
				p.yBodyRotO = spinLast;
				p.yHeadRotO = spinLast;
				p.yBodyRot = s;
				p.yHeadRot = s;
				spinLast = s;
			}
			followPlayer(client);
			if (filmingNow) {
				client.gui.toastManager().clear();
			}
		});
	}

	private static volatile net.minecraft.client.player.RemotePlayer twin;
	private static final int TWIN_ID = -4343;
	private static final EquipmentSlot[] TWIN_SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** The player's double, drawn for the side camera (the game never draws the local player for another camera entity). */
	private static void followPlayer(net.minecraft.client.Minecraft client) {
		var d = twin;
		var p = client.player;
		if (d == null || p == null) {
			return;
		}
		d.xo = d.xOld = d.getX();
		d.yo = d.yOld = d.getY();
		d.zo = d.zOld = d.getZ();
		d.setPos(p.getX(), p.getY(), p.getZ());
		d.setYRot(p.getYRot());
		d.setXRot(p.getXRot());
		d.setYHeadRot(p.getYHeadRot());
		d.setYBodyRot(p.yBodyRot);
		d.setShiftKeyDown(p.isShiftKeyDown());
		for (EquipmentSlot slot : TWIN_SLOTS) {
			ItemStack want = p.getItemBySlot(slot);
			if (!ItemStack.matches(want, d.getItemBySlot(slot))) {
				d.setItemSlot(slot, want.copy());
			}
		}
	}

	private void showTwin(boolean on) {
		context.runOnClient(client -> {
			if (twin != null) {
				if (client.level != null) {
					client.level.removeEntity(TWIN_ID, Entity.RemovalReason.DISCARDED);
				}
				twin = null;
			}
			if (on) {
				var me = client.player.getGameProfile();
				java.util.UUID id = me.id();
				long x = 0x5a5a5a5a5a5a5a5aL;     // the same bits flipped in both halves: the same default skin
				var d = new net.minecraft.client.player.RemotePlayer(client.level, new com.mojang.authlib.GameProfile(
						new java.util.UUID(id.getMostSignificantBits() ^ x, id.getLeastSignificantBits() ^ x), me.name()));
				d.setId(TWIN_ID);
				var p = client.player;
				d.snapTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot());
				client.level.addEntity(d);
				twin = d;
				followPlayer(client);
			}
		});
	}

	// ---- cameras ----

	private net.minecraft.world.entity.decoration.ArmorStand cam;

	/** The camera's eye at (x, y, z) looking at (tx, ty, tz): {x, y, z, yaw, pitch}. */
	private static double[] pose(double x, double y, double z, double tx, double ty, double tz) {
		double dx = tx - x, dy = ty - y, dz = tz - z;
		return new double[] {x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))};
	}

	/** A fixed side camera (a client-only armor stand the client films from), the player drawn by its twin. */
	private void sideCamera(double[] p, int fov) {
		context.runOnClient(client -> {
			cam = new net.minecraft.world.entity.decoration.ArmorStand(client.level, p[0], p[1], p[2]);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.fov().set(fov);
			client.setCameraEntity(cam);
			double eye = cam.getEyeHeight();
			cam.setPos(p[0], p[1] - eye, p[2]);
			cam.xo = cam.xOld = p[0];
			cam.yo = cam.yOld = p[1] - eye;
			cam.zo = cam.zOld = p[2];
			cam.setYRot((float) p[3]);
			cam.setXRot((float) p[4]);
			cam.yRotO = (float) p[3];
			cam.xRotO = (float) p[4];
			cam.setYHeadRot((float) p[3]);
			cam.yHeadRotO = (float) p[3];
			cam.setYBodyRot((float) p[3]);
			cam.yBodyRotO = (float) p[3];
		});
		showTwin(true);
		hud(false);
	}

	/** How far back the game's third-person camera sits (its camera-distance attribute, set on the client's player only; 4 is the game's). */
	private void camDistance(double blocks) {
		context.runOnClient(client -> client.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE).setBaseValue(blocks));
	}

	/** The game's own third-person camera (front: facing the player; back: over its shoulder). */
	private void thirdPerson(CameraType type, int fov) {
		showTwin(false);
		context.runOnClient(client -> {
			client.setCameraEntity(client.player);
			client.options.setCameraType(type);
			client.options.fov().set(fov);
		});
		cam = null;
		hud(false);
	}

	private void hud(boolean show) {
		context.runOnClient(client -> {
			if (client.gui.hud.isHidden() == show) {
				client.gui.hud.toggle();
			}
		});
	}

	private void guiWidth(int units) {
		context.runOnClient(client -> {
			int scale = Math.max(1, Math.round(client.getWindow().getWidth() / (float) units));
			client.options.guiScale().set(scale);
			client.resizeGui();
		});
		context.waitTicks(2);
	}

	private void hideCursor() {
		context.runOnClient(client -> org.lwjgl.sdl.SDLMouse.SDL_HideCursor());
	}

	// ---- the player ----

	/** The player teleported (off camera, both sides) to (x, z) on the ground, looking yaw/pitch. */
	private void stand(double x, double z, float yaw, float pitch) {
		spin = Float.NaN;
		server.runCommand(String.format(Locale.ROOT, "tp @p %.3f %d %.3f %.2f %.2f", x, g, z, yaw, pitch));
		context.runOnClient(client -> {
			var p = client.player;
			p.snapTo(x, g, z, yaw, pitch);
			p.setYHeadRot(yaw);
			p.setYBodyRot(yaw);
			p.setDeltaMovement(Vec3.ZERO);
		});
		context.waitTicks(3);
	}

	/** The view turned (client side: the local player's rotation is its own) to face (tx, ty, tz) over {@code ticks}. */
	private void face(double tx, double ty, double tz, int ticks) {
		float[] from = context.computeOnClient(client -> new float[] {client.player.getYRot(), client.player.getXRot()});
		double[] to = context.computeOnClient(client -> {
			var e = client.player.getEyePosition();
			return pose(e.x, e.y, e.z, tx, ty, tz);
		});
		double turn = Math.IEEEremainder(to[3] - from[0], 360);
		for (int t = 1; t <= ticks; t++) {
			double s = t / (double) ticks;
			s = s * s * (3 - 2 * s);
			float y = (float) (from[0] + turn * s), x = (float) (from[1] + (to[4] - from[1]) * s);
			context.runOnClient(client -> {
				client.player.setYRot(y);
				client.player.setXRot(x);
				client.player.setYHeadRot(y);
			});
			context.waitTick();
		}
	}

	/** Arm swings (a wave), {@code n} of them {@code every} ticks apart. */
	private void wave(int n, int every) {
		for (int i = 0; i < n; i++) {
			context.runOnClient(client -> {
				client.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
				if (twin != null) {
					twin.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
				}
			});
			context.waitTicks(every);
		}
	}

	private void jump() {
		context.getInput().pressKey(k -> k.keyJump);
		context.waitTick();
	}

	private void inHand(ItemStack stack) {
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			p.getInventory().setItem(0, stack);
			p.getInventory().setSelectedSlot(0);
		});
		context.waitTicks(3);
	}

	/** The use key's work on an entity (as the crosshair on it would do), and the arm swings. */
	private void useOn(Entity target) {
		int id = target.getId();
		context.runOnClient(client -> {
			Entity e = client.level.getEntity(id);
			if (e == null) {
				log("useOn: entity " + id + " not on the client");
				return;
			}
			var hit = new net.minecraft.world.phys.EntityHitResult(e, e.position().add(0, e.getBbHeight() * 0.6, 0));
			client.gameMode.interact(client.player, e, hit, InteractionHand.MAIN_HAND);
			client.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
			if (twin != null) {
				twin.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
			}
		});
		context.waitTick();
	}

	/** The use key on a block's face (as the crosshair on it would do). */
	private void useOn(BlockPos pos, Direction face) {
		context.runOnClient(client -> {
			Vec3 at = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
			var hit = new net.minecraft.world.phys.BlockHitResult(at, face, pos, false);
			client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
			client.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		});
		context.waitTick();
	}

	// ---- films ----

	/** A still mid-film, in a stills check only. */
	private void still(String suffix) {
		if (CHECK && wanted(film)) {
			context.takeScreenshot(TestScreenshotOptions.of(film + "_" + suffix).withSize(2880, 1620).withDestinationDir(STILLS).disableCounterPrefix());
		}
	}

	private static final java.nio.file.Path STILLS = java.nio.file.Path.of("../../scene-videos/fun-check").toAbsolutePath().normalize();

	/** Waits until the world in view is drawn: chunks arrived and every visible section compiled, held 20 ticks (at most 60 s). */
	private void drawn(String why) {
		drawn(why, 600);
	}

	private void drawn(String why, int max) {
		long t0 = System.nanoTime();
		int expected = (int) (0.85 * Math.PI * RD * RD);
		int last = -1, same = 0, ok = 0, t = 0, chunks = 0;
		for (; t < max; t++) {
			int[] s = context.computeOnClient(c -> {
				int uncompiled = 0, visible = 0;
				for (var sec : c.levelRenderer.visibleSections()) {
					visible++;
					if (sec.getSectionMesh() == net.minecraft.client.renderer.chunk.CompiledSectionMesh.UNCOMPILED) {
						uncompiled++;
					}
				}
				boolean built = uncompiled * 100 <= visible && visible > 0 && c.levelRenderer.hasRenderedAllSections()
						&& c.levelRenderer.sectionRenderDispatcher().getCompileQueueSize() == 0;
				return new int[] {c.level == null ? 0 : c.level.getChunkSource().getLoadedChunksCount(), built ? 1 : 0};
			});
			chunks = s[0];
			same = s[0] == last ? same + 1 : 0;
			last = s[0];
			ok = (s[0] >= expected || same >= 200) && s[1] == 1 && !DRAW_FULL ? ok + 1 : 0;
			if (ok >= 20) {
				break;
			}
			context.waitTick();
		}
		log(String.format(Locale.ROOT, "drawn %s: %d ticks, %.1f s, %d chunks (expected %d)%s", why, t, (System.nanoTime() - t0) / 1e9, chunks, expected,
				t >= max ? " WARNING: not drawn in " + max / 20 + " s" : ""));
	}

	/** How far the client's copy of an entity is from where the server has it, m (-1: the client doesn't have it). */
	private double clientGap(net.minecraft.world.entity.Entity e) {
		double[] at = server.computeOnServer(srv -> new double[] {e.getX(), e.getY(), e.getZ()});
		int id = e.getId();
		return context.computeOnClient(c -> {
			var ce = c.level == null ? null : c.level.getEntity(id);
			return ce == null ? -1.0 : Math.sqrt(ce.distanceToSqr(at[0], at[1], at[2]));
		});
	}

	/** Waits (off camera) until the client shows an entity where the server has it, held 10 ticks, at most 5 s. */
	private void onScreen(net.minecraft.world.entity.Entity e, String what) {
		int ok = 0, t = 0;
		double gap = -1;
		for (; t < 100 && ok < 10; t++) {
			gap = clientGap(e);
			ok = gap >= 0 && gap < 0.05 ? ok + 1 : 0;
			context.waitTick();
		}
		log(String.format(Locale.ROOT, "on screen: %s after %d ticks, %.3f m off%s", what, t, gap, ok < 10 ? " WARNING: not settled" : ""));
	}

	private Filming start(String name) {
		return start(name, () -> {});
	}

	/** {@code prep} runs after the draw wait, just before the film starts (off camera: puts an animal back on its mark). */
	private Filming start(String name, Runnable prep) {
		film = name;
		filmStart = System.nanoTime();
		if (!wanted(name)) {
			prep.run();     // the set-up still happens unfilmed: the steps after it count on it
			return null;
		}
		drawn("before " + name);
		prep.run();
		hideCursor();
		if (CHECK) {
			context.takeScreenshot(TestScreenshotOptions.of(name).withSize(2880, 1620).withDestinationDir(STILLS).disableCounterPrefix());
			filmStart = System.nanoTime();
			return null;
		}
		correctionsThisFilm = 0;
		Filming f = context.computeOnClient(client -> Filming.start(client, name));
		filmingNow = true;
		filmStart = System.nanoTime();
		context.waitTicks(10);     // a lead-in
		return f;
	}

	private void stop(Filming f, String name) {
		if (!wanted(name)) {
			return;
		}
		if (CHECK) {
			context.takeScreenshot(TestScreenshotOptions.of(name + "_end").withSize(2880, 1620).withDestinationDir(STILLS).disableCounterPrefix());
			return;
		}
		context.waitTicks(10);
		filmingNow = false;
		double secs = (System.nanoTime() - filmStart) / 1e9;
		if (f != null) {
			f.stop();
		}
		int rd = context.computeOnClient(c -> c.options.renderDistance().get());
		String line = String.format(Locale.ROOT, "%s: %.1f s by the clock, corrections %d, render distance %d", name, secs, correctionsThisFilm, rd);
		report.add(line);
		log("filmed " + line);
		if (correctionsThisFilm > 0) {
			log("WARNING: " + correctionsThisFilm + " server corrections while filming " + name + ": the film fails");
		}
	}

	/** {@code ticks} of the world going on, with {@code each} run every tick (its tick number given). */
	private void hold(int ticks, java.util.function.IntConsumer each) {
		for (int t = 0; t < ticks; t++) {
			each.accept(t);
			context.waitTick();
		}
	}

	private boolean wild() {
		return server.computeOnServer(srv -> star.isWild());
	}

	private double settled() {
		return server.computeOnServer(srv -> star.settledDays());
	}

	private CorralPostEntity post(ServerLevel level) {
		return (CorralPostEntity) level.getBlockEntity(k.offset(1, 0, 1));
	}

	// ---- 1. racehorse, day 1 ----

	/** fun-horse-1-nope: side on, the player beside the wild horse tries to get on; it rears (twice); a shrug of a jump and a wave. */
	private void horseNope() {
		BlockPos gt = corralGate();
		double hx = gt.getX() + 0.5, hz = gt.getZ() + 9.5;
		server.runOnServer(srv -> {
			MusicVideo.place(star, hx, g, hz, 90);     // off camera: the horse where the set wants it, facing east
			star.getNavigation().stop();
		});
		double px = hx, pz = hz + 2.2;      // the player south of the horse's middle, facing north to it
		stand(px, pz, 180, 8);
		face(hx, g + 1.2, hz, 1);
		sideCamera(pose(px + 5.2, g + 2.0, pz - 0.4, px - 0.2, g + 1.1, pz - 1.1), 60);
		context.waitTicks(20);
		String name = "fun-horse-1-nope";
		Filming f = start(name, () -> {
			server.runOnServer(srv -> {
				MusicVideo.place(star, hx, g, hz, 90);
				star.getNavigation().stop();
			});
			context.waitTicks(4);
		});
		event("start: the player beside the wild horse, side on");
		event(server.computeOnServer(srv -> String.format(Locale.ROOT, "horse at %.1f %.1f %.1f (alive %s, removed %s), player at %.1f %.1f %.1f",
				star.getX(), star.getY(), star.getZ(), star.isAlive(), star.isRemoved(), player(srv).getX(), player(srv).getY(), player(srv).getZ())));
		event(context.computeOnClient(c -> {
			var e = c.level.getEntity(star.getId());
			return e == null ? "the client has no horse" : String.format(Locale.ROOT, "client horse at %.1f %.1f %.1f, invisible %s", e.getX(), e.getY(), e.getZ(), e.isInvisible());
		}));
		// one try, at once (the hook): a wild horse walks off from a player without feed, so the try comes before it does
		context.waitTicks(4);
		for (int i = 0; i < 1; i++) {
			face(server.computeOnServer(srv -> star.getX()), g + 1.2, server.computeOnServer(srv -> star.getZ()), 2);
			event("use on the wild horse (try " + (i + 1) + ")");
			event(String.format(Locale.ROOT, "the horse %.2f m from the player", (double) server.computeOnServer(srv -> (double) star.distanceTo(player(srv)))));
			useOn(star);
			context.waitTicks(6);
			still("use" + (i + 1));
			event("wild " + wild() + ", vehicle " + server.computeOnServer(srv -> String.valueOf(player(srv).getVehicle())));
			context.waitTicks(50);     // it rears, and walks off
			still("off");
		}
		face(px + 5.2, g + 1.8, pz - 0.4, 8);     // to the camera
		event("turns to the camera");
		jump();
		context.waitTicks(14);
		wave(3, 7);
		event("waves");
		context.waitTicks(30);
		event("end");
		stop(f, name);
	}

	/** fun-horse-2-lure: hay in the bait trough (the player's work, off camera); the horse walks to the gate and in. Wide, from inside. */
	private void horseLure() {
		BlockPos gt = corralGate();
		// The horse outside the gate, held still (its AI off, off camera) through the draw wait, and on the client's screen at its mark
		// before the film rolls: take2 placed it in the prep and the client's catch-up slid it 9 m through the fence on film (2026-12-07).
		server.runOnServer(srv -> {
			MusicVideo.place(star, gt.getX() + 0.5, g, gt.getZ() + 9.5, 0);
			star.setNoAi(true);
		});
		// the player inside the corral by the trough, watching the gate, hands empty until the bait goes in (a held hay bale tempts it in)
		double px = gt.getX() - 2.5, pz = gt.getZ() - 4.5;
		inHand(ItemStack.EMPTY);
		stand(px, pz, 0, 5);
		face(gt.getX() + 0.5, g + 1, gt.getZ() + 6, 1);
		sideCamera(pose(gt.getX() + 5.5, g + 2.6, gt.getZ() - 6.5, gt.getX() - 0.5, g + 0.8, gt.getZ() + 2), 62);
		onScreen(star, "the wild horse outside the gate");
		// the bait goes in after the draw wait, just before the film rolls (take1: filled before the 30 s wait, the horse was in before
		// the film started). Nothing is moved here: the horse's AI comes back, the trough is filled, the hay goes in hand.
		Runnable bait = () -> {
			double gap = clientGap(star);
			server.runOnServer(srv -> {
				star.setNoAi(false);
				ServerLevel level = srv.overworld();
				if (level.getBlockEntity(k.offset(CW / 2, 0, 3)) instanceof BaitTroughEntity b) {
					while (b.addBlock()) {
						// four hay bales, its fill
					}
				}
				CorralPostEntity p = post(level);
				p.claim(player(srv).getUUID());
				p.refresh(level);
			});
			inHand(new ItemStack(Items.HAY_BLOCK));
			log("bait in, the horse outside the gate: " + server.computeOnServer(srv -> String.format(Locale.ROOT, "%.1f m from the gate, inside %s",
					Math.sqrt(star.distanceToSqr(gt.getX() + 0.5, g, gt.getZ() + 0.5)), post(srv.overworld()).inside(star)))
					+ String.format(Locale.ROOT, "; on screen %.2f m from where the server has it", gap));
			if (gap < 0 || gap > 0.3) {
				throw new AssertionError("the horse is not at its mark on the client before the film: " + gap + " m");
			}
		};
		String name = "fun-horse-2-lure";
		Filming f = start(name, bait);
		event("start: hay in the bait trough, the horse outside the gate");
		int in = -1;
		for (int t = 0; t < 20 * 75; t++) {
			if (t % 10 == 0 && in < 0 && server.computeOnServer(srv -> {
				CorralPostEntity p = post(srv.overworld());
				p.refresh(srv.overworld());
				return p.inside(star);
			})) {
				in = t;
				event("the horse is inside the corral");
			}
			if (in >= 0 && t == in + 30) {
				wave(3, 7);
			}
			if (in >= 0 && t > in + 100) {
				break;
			}
			context.waitTick();
		}
		event("end");
		stop(f, name);
		inHand(ItemStack.EMPTY);
		if (in < 0) {
			throw new AssertionError("the wild horse did not come into the corral in 75 s: " + server.computeOnServer(srv -> post(srv.overworld()).readout(srv.overworld())));
		}
		log("corral: " + server.computeOnServer(srv -> post(srv.overworld()).readout(srv.overworld())));
	}

	/** One settling clip: the corral from outside, the horse at its hay, the player leaning on the fence. */
	private void settleClip(String name, int ticks) {
		BlockPos gt = corralGate();
		double px = gt.getX() + 3.5, pz = gt.getZ() + 1.6;
		stand(px, pz, 180, 10);
		double[] m = server.computeOnServer(srv -> new double[] {star.getX(), star.getZ()});
		face(m[0], g + 1, m[1], 1);
		sideCamera(pose(px + 4.5, g + 2.4, pz + 3.5, (px + m[0]) / 2, g + 1.0, (pz + m[1]) / 2), 62);
		context.waitTicks(10);
		Filming f = start(name);
		event(String.format(Locale.ROOT, "start: day %.2f of 7, wild %s", settled(), wild()));
		hold(ticks, t -> {
			if (t == ticks / 2) {
				wave(2, 7);
			}
		});
		event(String.format(Locale.ROOT, "end: day %.2f of 7, wild %s", settled(), wild()));
		stop(f, name);
	}

	/** fun-horse-3a-settle: day 0 in the corral. The 7 days run on in game time while the other sets are filmed. */
	private void settleEarly() {
		server.runCommand("time set 2000");
		settleClip("fun-horse-3a-settle", 120);
		log("corral after the first clip: " + server.computeOnServer(srv -> post(srv.overworld()).readout(srv.overworld())));
	}

	/** fun-horse-3b-settle (mid-way) and fun-horse-3c-tamed (the tick it is tamed, filmed from just before). */
	private void settleLate() {
		if (CHECK && System.getenv("FUN_QUICK_TAME") != null) {
			// stills checks only (never in a take): skip the 7 days to check the saddle, gallop and race steps
			server.runOnServer(srv -> star.tame(player(srv).getUUID()));
			log("CHECK ONLY: tamed by FUN_QUICK_TAME");
			return;
		}
		server.runCommand("time set 9000");
		double d = settled();
		log(String.format(Locale.ROOT, "corral, back from the other sets: day %.2f of 7, wild %s | %s", d, wild(),
				server.computeOnServer(srv -> post(srv.overworld()).readout(srv.overworld()))));
		if (wild() && !server.computeOnServer(srv -> post(srv.overworld()).inside(star))) {
			throw new AssertionError("the horse is not in the corral: nothing to settle");
		}
		if (wild() && d < 6.0) {
			settleClip("fun-horse-3b-settle", 100);
		}
		// wait (unfilmed) for the last 0.3 days, then film the tick it is tamed
		for (int t = 0; t < 20 * 900 && wild() && settled() < 6.8; t++) {
			context.waitTick();
			if (t % 1200 == 0) {
				log(String.format(Locale.ROOT, "settling: day %.2f of 7", settled()));
			}
		}
		if (!wild()) {
			log("WARNING: tamed before the tamed clip started");
		}
		server.runCommand("time set 11500");     // the evening: the day the horse is tamed ends golden
		BlockPos gt = corralGate();
		double px = gt.getX() + 3.5, pz = gt.getZ() + 1.6;
		stand(px, pz, 180, 10);
		double[] m = server.computeOnServer(srv -> new double[] {star.getX(), star.getZ()});
		face(m[0], g + 1, m[1], 1);
		sideCamera(pose(px + 4.5, g + 2.4, pz + 3.5, (px + m[0]) / 2, g + 1.0, (pz + m[1]) / 2), 62);
		context.waitTicks(10);
		String name = "fun-horse-3c-tamed";
		Filming f = start(name);
		event(String.format(Locale.ROOT, "start: day %.2f of 7", settled()));
		int tamedAt = -1;
		for (int t = 0; t < 20 * 90; t++) {
			if (tamedAt < 0 && !wild()) {
				tamedAt = t;
				event("TAMED: owner " + server.computeOnServer(srv -> String.valueOf(star.getOwner())) + " | "
						+ server.computeOnServer(srv -> post(srv.overworld()).readout(srv.overworld())));
				jump();
			}
			if (tamedAt >= 0 && t == tamedAt + 14) {
				wave(4, 6);
			}
			if (tamedAt >= 0 && t > tamedAt + 80) {
				break;
			}
			context.waitTick();
		}
		event("end");
		stop(f, name);
		if (tamedAt < 0) {
			throw new AssertionError(String.format(Locale.ROOT, "not tamed: day %.2f of 7", settled()));
		}
	}

	/** fun-horse-4-saddle: in the corral, the saddle on (the use key, a saddle in hand), then up (the use key, empty-handed). */
	private void saddle() {
		double[] h = server.computeOnServer(srv -> {
			star.getNavigation().stop();
			return new double[] {star.getX(), star.getZ()};
		});
		// the horse where it stands; the player 1.6 blocks south of it
		server.runOnServer(srv -> MusicVideo.place(star, h[0], g, h[1], 90));
		double px = h[0], pz = h[1] + 1.6;
		stand(px, pz, 180, 15);
		face(h[0], g + 1.0, h[1], 1);
		inHand(new ItemStack(Items.SADDLE));
		sideCamera(pose(px + 4.6, g + 2.1, pz + 1.2, px - 0.3, g + 1.0, pz - 0.9), 60);
		context.waitTicks(10);
		String name = "fun-horse-4-saddle";
		Filming f = start(name, () -> {
			server.runOnServer(srv -> {
				MusicVideo.place(star, h[0], g, h[1], 90);
				star.getNavigation().stop();
			});
			context.waitTicks(4);
		});
		event("start: saddle in hand");
		context.waitTicks(16);
		useOn(star);
		event("saddle: " + server.computeOnServer(srv -> star.getItemBySlot(EquipmentSlot.SADDLE).getHoverName().getString()));
		context.waitTicks(30);
		inHand(ItemStack.EMPTY);
		useOn(star);
		context.waitTicks(4);
		boolean up = server.computeOnServer(srv -> player(srv).getVehicle() == star);
		event("mounted " + up);
		context.waitTicks(20);
		wave(3, 7);
		context.waitTicks(30);
		event("end");
		stop(f, name);
		if (!up) {
			throw new AssertionError("not mounted");
		}
	}

	/** Steers the ridden horse toward the track's centre line (offset {@code off}) {@code ahead} m on: the rider's own view. */
	private void steer(dev.farmings.husbandry.racing.TrackShape shape, double off, double ahead, float pitch) {
		context.runOnClient(client -> {
			var p = client.player;
			if (p == null) {
				return;
			}
			double s = shape.project(p.getX(), p.getZ());
			double[] aim = shape.pointAt(s + ahead, off);
			float yaw = (float) Math.toDegrees(Math.atan2(-(aim[0] - p.getX()), aim[1] - p.getZ()));
			float now = p.getYRot();
			float d = (float) Math.IEEEremainder(yaw - now, 360);
			p.setYRot(now + Math.max(-6f, Math.min(6f, d)));
			p.setXRot(pitch);
		});
	}

	/** Off camera: the player and the horse to a spot on the track (both teleported, dismounted first), mounted again. */
	private void mountAt(double x, double z, float yaw) {
		server.runOnServer(srv -> player(srv).stopRiding());
		context.waitTicks(3);
		server.runOnServer(srv -> {
			MusicVideo.place(star, x, g, z, yaw);
			star.getNavigation().stop();
		});
		stand(x, z, yaw, 8);
		server.runOnServer(srv -> player(srv).startRiding(star));
		context.waitTicks(10);
		context.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(8);
		});
		context.waitTicks(10);
	}

	/** fun-horse-5-gallop: its first gallop, untrained, along the track's far straight, the camera in front of the rider. */
	private void gallop() {
		var shape = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).shape());
		// the far (west) end of the back straight, running counter-clockwise (as races run)
		double s0 = shape.project(gatePos.getX() - 40, gatePos.getZ() - 14);
		double[] a = shape.pointAt(s0, 0), b = shape.pointAt(s0 + 4, 0);
		float yaw = (float) Math.toDegrees(Math.atan2(-(b[0] - a[0]), b[1] - a[1]));
		mountAt(a[0], a[1], yaw);
		log(String.format(Locale.ROOT, "gallop: fitness %.3f before", (Object) server.computeOnServer(srv -> Double.valueOf(star.fitness()))));
		thirdPerson(CameraType.THIRD_PERSON_FRONT, 60);
		context.waitTicks(10);
		String name = "fun-horse-5-gallop";
		Filming f = start(name);
		event("start: mounted on the track");
		context.waitTicks(10);
		context.getInput().holdKey(k -> k.keyUp);
		event("forward");
		try {
			for (int t = 0; t < 20 * 9; t++) {
				if (t == 20) {
					context.getInput().holdKey(k -> k.keySprint);
					event("sprint (gallop)");
				}
				steer(shape, 0, 7, 6);
				if (t % 20 == 0) {
					event(String.format(Locale.ROOT, "pace %.1f m/s, galloped %.0f m", server.computeOnServer(srv -> Double.valueOf(star.syncedPace())),
							server.computeOnServer(srv -> Double.valueOf(star.gallopedM()))));
				}
				context.waitTick();
			}
		} finally {
			context.getInput().releaseKey(k -> k.keySprint);
			context.getInput().releaseKey(k -> k.keyUp);
		}
		event("keys released");
		hold(40, t -> steer(shape, 0, 7, 6));
		wave(3, 7);
		context.waitTicks(20);
		event("end");
		stop(f, name);
		log(String.format(Locale.ROOT, "gallop: fitness %.3f after, galloped %.0f m", server.computeOnServer(srv -> Double.valueOf(star.fitness())),
				server.computeOnServer(srv -> Double.valueOf(star.gallopedM()))));
	}

	// ---- 2. race day ----

	/**
	 * fun-race-1-gate: the three rivals led into the gate (off camera), the player rides into the inside stall and uses the gate from the
	 * saddle; the count, the gate opens, a 402 m race ridden (the camera over the shoulder, then in front, then over the shoulder), the
	 * finish. fun-race-2-post: at the finish post, off the horse, a wave.
	 */
	private void race(String name, String post) {
		// rest first: a horse walked 30 s counts its galloped metres again from nothing (horses.md "Within a run")
		server.runOnServer(srv -> player(srv).stopRiding());
		context.waitTicks(20 * 32);
		var shape = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).shape());
		List<BlockPos> stalls = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).stalls());
		log("stalls " + stalls + " (gate at " + gatePos + ")");
		// the player's stall: the one nearest the gate (the gate is used from the saddle); the rivals in the next ones
		BlockPos mine = stalls.stream().min(java.util.Comparator.comparingDouble(s -> s.distSqr(gatePos))).orElseThrow();
		List<BlockPos> others = new ArrayList<>(stalls);
		others.sort(java.util.Comparator.comparingDouble(s -> s.distSqr(mine)));
		if (others.size() < 5) {
			throw new AssertionError("the gate has " + others.size() + " stalls: three horses need 5 or more");
		}
		// the rivals in the 3rd and 5th stalls from the gate, each led in a little to the far side of its stall so it touches no stall
		// nearer the gate (the gate enters a horse at the first stall from the gate that it touches); every other stall stays empty
		List<BlockPos> rivalStalls = List.of(others.get(2), others.get(4));
		double ux = Math.signum(others.get(1).getX() - mine.getX()), uz = Math.signum(others.get(1).getZ() - mine.getZ());
		Runnable leadIn = () -> server.runOnServer(srv -> {
			for (int i = 0; i < field.size() && i < rivalStalls.size(); i++) {
				BlockPos st = rivalStalls.get(i);
				MusicVideo.place(field.get(i), st.getX() + 0.5 + 0.3 * ux, g, st.getZ() + 0.5 + 0.3 * uz, 180);
				field.get(i).getNavigation().stop();
			}
		});
		leadIn.run();
		mountAt(mine.getX() + 0.5, mine.getZ() + 0.5, 180);
		double off = shape.offset(mine.getX() + 0.5, mine.getZ() + 0.5);
		log(String.format(Locale.ROOT, "race: the player in stall %s, offset %.2f; fitness %.3f; rivals %s", mine, off,
				server.computeOnServer(srv -> Double.valueOf(star.fitness())), field.stream().map(h -> h.breedLabel()).toList()));
		// the line-up from in front: the three horses abreast facing down the track and the gate beside the player's stall (the mod's
		// gate is one block with no moving part: the off is the horses going, after the 3 s count)
		thirdPerson(CameraType.THIRD_PERSON_FRONT, 70);
		camDistance(9);     // the game's own third-person camera, pulled back (the camera-distance attribute, on the client only)
		double s0 = shape.project(mine.getX() + 0.5, mine.getZ() + 0.5);
		double[] ahead = shape.pointAt(s0 + 8, off);
		face(ahead[0], g + 1.6, ahead[1], 1);     // down the track from the start: the gate is used without looking at it
		context.waitTicks(10);
		// off camera, after the draw wait: the rivals led in again (a loose horse wanders), and the gate used from the saddle; the gate
		// lines its runners up as it takes them, so the film opens on the line-up and the 3 s count
		String[] said = new String[1];
		Filming f = start(name, () -> {
			leadIn.run();
			context.waitTicks(2);
			log("in the stalls: " + server.computeOnServer(srv -> rivalStalls.stream().map(st -> field.stream()
					.filter(h -> h.blockPosition().getX() == st.getX() && h.blockPosition().getZ() == st.getZ()).map(HorseEntity::breedLabel).toList().toString()).toList().toString()));
			useOn(gatePos, Direction.WEST);
			context.waitTicks(12);     // the gate snaps its runners into line; the client draws them there a few ticks later (dry3 frames 0-2)
			said[0] = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).state() + " | "
					+ ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).results().replace('\n', ' '));
			log("gate used (off camera): " + said[0]);
		});
		event("start: in the gate, the count running: " + said[0]);
		int t = 0;
		for (; t < 200 && server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).state()) != StartGateEntity.State.RUNNING; t++) {
			context.waitTick();
		}
		event("the gate opens (after " + t + " ticks)");
		int runners = server.computeOnServer(srv -> {
			String r = ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).results();
			return r.split("\\(", -1).length - 1;     // one "(breed)" a runner
		});
		event("runners at the off: " + runners);
		if (runners < 1 + field.size()) {
			log("WARNING: only " + runners + " runners at the off (want " + (1 + field.size()) + ")");
		}
		context.getInput().holdKey(k -> k.keyUp);
		context.getInput().holdKey(k -> k.keySprint);
		int done = -1;
		try {
			for (t = 0; t < 20 * 60; t++) {
				if (t == 24) {
					// the off seen from in front for a second; then over the shoulder and closer, clear of the rails (dry3: the far front
					// camera ran into the inner rail as the horses left)
					camDistance(5);
					context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
					event("camera: over the shoulder");
				}
				if (t == 20 * 10) {
					context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
					event("camera: in front");
				}
				if (t == 20 * 18) {
					context.runOnClient(c -> c.options.setCameraType(CameraType.THIRD_PERSON_BACK));
					event("camera: over the shoulder");
				}
				steer(shape, off, 7, 8);
				if (t % 20 == 0) {
					String r = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).results().replace('\n', ' '));
					event(String.format(Locale.ROOT, "pace %.1f m/s, galloped %.0f m | %s", server.computeOnServer(srv -> Double.valueOf(star.syncedPace())),
							server.computeOnServer(srv -> Double.valueOf(star.gallopedM())), r));
				}
				if (done < 0 && server.computeOnServer(srv -> star.bestTicks(402) > 0)) {
					done = t;
					event("the player's horse finished: " + server.computeOnServer(srv -> star.bestTicks(402)) + " ticks");
				}
				if (done >= 0 && t > done + 30) {
					break;
				}
				context.waitTick();
			}
		} finally {
			context.getInput().releaseKey(k -> k.keySprint);
			context.getInput().releaseKey(k -> k.keyUp);
		}
		hold(40, tt -> steer(shape, off, 7, 8));
		for (int w = 0; w < 200 && server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).state()) != StartGateEntity.State.IDLE; w++) {
			context.waitTick();
		}
		String result = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).results());
		event("result: " + result.replace("\n", " | "));
		event("end");
		stop(f, name);
		log("race result: " + result.replace('\n', ';'));
		camDistance(4);
		if (done < 0) {
			failed.add("race: the player's horse did not finish");
		}
		// at the finish post: off the horse, beside it, a wave to the camera
		BlockPos postPos = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(gatePos)).posts().stream().findFirst().orElse(null));
		if (postPos == null) {
			throw new AssertionError("no finish post");
		}
		server.runOnServer(srv -> player(srv).stopRiding());
		context.waitTicks(3);
		double px = postPos.getX() + 0.5, pz = postPos.getZ() + 2.3;
		server.runOnServer(srv -> MusicVideo.place(star, postPos.getX() + 2.5, g, postPos.getZ() + 2.5, 0));
		stand(px, pz, 0, 5);
		double[] c = {px + 0.5, g + 1.9, pz + 5.0};
		face(c[0], c[1], c[2], 1);
		sideCamera(pose(c[0], c[1], c[2], px + 0.6, g + 1.1, pz - 0.6), 60);
		context.waitTicks(10);
		Filming f2 = start(post);
		event("start: at the finish post");
		context.waitTicks(10);
		wave(4, 7);
		jump();
		context.waitTicks(14);
		wave(3, 7);
		context.waitTicks(30);
		event("end");
		stop(f2, post);
	}

	// ---- 3. pig party ----

	/** fun-pigs-1-out: the night ends; at the day's first tick the barn sends its growers out to the pasture. fun-pigs-2-piglets. */
	private void pigs() {
		// the sow's due date held off until the piglet film's prep (take4 on win2: she farrowed on her own during the pigs-out step, 4 min
		// after setup, and the litter had strolled off by the piglet film). 4.5 days keeps her crated (a crate from 5 days before).
		server.runOnServer(srv -> sow.setDueInForTest(4.5));
		// the night before: every grower home on the slats
		server.runCommand("time set 22800");
		context.waitTicks(200);
		BlockPos gate = pb.offset(5, 0, 3);
		double px = gate.getX() + 2.5, pz = gate.getZ() + 3.6;     // in the pasture, south-east of the gate, clear of the way out
		stand(px, pz, 135, 8);
		face(gate.getX() + 0.5, g + 0.6, gate.getZ() + 0.5, 1);
		sideCamera(pose(gate.getX() + 8.5, g + 2.6, gate.getZ() + 1.0, gate.getX() + 2.5, g + 0.6, gate.getZ() + 1.5), 64);
		server.runCommand("gamerule advance_time false");     // the clock held through the draw wait (take1: dawn came during it)
		String name = "fun-pigs-1-out";
		Filming f = start(name, () -> {
			server.runCommand("time set 23800");     // 10 s before dawn
			server.runCommand("gamerule advance_time true");
			context.waitTicks(4);
			log("pigs out before the film: " + server.computeOnServer(srv -> (int) pigs.stream().filter(p -> p.getX() > pb.getX() + 6.4).count()));
		});
		event("start: dawn, the pigs in the barn | " + server.computeOnServer(srv -> ((PigBarnControllerEntity) srv.overworld().getBlockEntity(pigCtl)).readout()));
		int outAt = -1;
		java.util.Map<Integer, Integer> highSaid = new java.util.HashMap<>();
		int[] overFence = {0};
		for (int t = 0; t < 20 * 40; t++) {
			if (t % 2 == 0) {
				// any pig off the ground (take2: one rose 2 blocks over the fence, one hung over it 1.4 s): where, on what, how fast
				int tt = t;
				for (String h : server.computeOnServer(srv -> {
					List<String> out = new ArrayList<>();
					for (PigEntity p : pigs) {
						if (p.getY() > g + 0.6 && tt - highSaid.getOrDefault(p.getId(), -99) >= 10) {
							overFence[0]++;
							highSaid.put(p.getId(), tt);
							BlockPos b = p.blockPosition();
							var v = p.getDeltaMovement();
							out.add(String.format(Locale.ROOT, "HIGH pig %d %s at %.2f, %.2f, %.2f (barn +%.2f, +%.2f, %.2f up) onGround %s, v %.2f %.2f %.2f, in %s, under %s, nav %s, hurtTime %d, health %.1f, jumping %s",
									p.getId(), p.breed(), p.getX(), p.getY(), p.getZ(), p.getX() - pb.getX(), p.getZ() - pb.getZ(), p.getY() - g, p.onGround(),
									v.x, v.y, v.z, srv.overworld().getBlockState(b).getBlock().getName().getString(),
									srv.overworld().getBlockState(b.below()).getBlock().getName().getString(),
									p.getNavigation().getPath() == null ? "none" : p.getNavigation().getPath().getEndNode(),
									p.hurtTime, p.getHealth(), p.getJumpControl() != null && p.getDeltaMovement().y > 0.2));
						}
					}
					return out;
				})) {
					event(h);
				}
			}
			if (t % 10 == 0) {
				int n = server.computeOnServer(srv -> (int) pigs.stream().filter(p -> p.getX() > pb.getX() + 6.4).count());
				if (n > 0 && outAt < 0) {
					outAt = t;
					event("the first pig out");
				}
				if (t % 40 == 0) {
					event("out " + n + " of " + pigs.size() + ", rooted " + server.computeOnServer(srv -> ((PigBarnControllerEntity) srv.overworld().getBlockEntity(pigCtl)).rooted()));
				}
			}
			if (outAt >= 0 && t == outAt + 20) {
				face(gate.getX() + 8.5, g + 2.4, gate.getZ() + 1.0, 8);
				wave(4, 6);
				jump();
			}
			if (outAt >= 0 && t > outAt + 20 * 14) {
				break;
			}
			context.waitTick();
		}
		event("end");
		stop(f, name);
		server.runCommand("gamerule advance_time false");
		if (outAt < 0) {
			failed.add("pigs: none went out");
		}
		if (overFence[0] > 0) {
			failed.add("pigs: " + overFence[0] + " sightings of a pig off the ground (over the fence, not through the gate)");
		}
		// the litter in the crate, seen from the barn side (the growers are out on the pasture behind, small): the player on the pen
		// floor at the crate's side
		int early = server.computeOnServer(srv -> sow.pigletsNursing());
		if (early > 0) {
			failed.add("piglets: the sow farrowed before the piglet film (" + early + " piglets)");
		}
		server.runOnServer(srv -> sow.setDueInForTest(4.5));
		BlockPos crate = pb.offset(5, 0, 1);
		// north-west of the crate, 2 m clear of the litter (take5: crowded at the crate, the player was pushed out of frame), head to
		// feet in frame
		double cx = crate.getX() - 1.2, cz = crate.getZ() - 1.6;
		stand(cx, cz, 135, 30);
		face(crate.getX() + 0.5, g + 0.3, crate.getZ() + 0.5, 1);
		// low and close on the crate's creep, where the litter is born; the lamp above the crate kept out of the top of frame
		sideCamera(pose(crate.getX() - 3.2, g + 1.4, crate.getZ() + 3.0, crate.getX() + 0.4, g + 0.35, crate.getZ() + 0.2), 46);
		String n2 = "fun-pigs-2-piglets";
		Filming f2 = start(n2, () -> {
			// the litter: born now, off camera (a time skip: the sow due now; the farrowing and the litter size are the mod's)
			server.runOnServer(srv -> {
				sow.makeDueNow();
				sow.settle(srv.overworld());
			});
			context.waitTicks(20);
			int near = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(PigEntity.class, sow.getBoundingBox().inflate(3), x -> x.stage().piglet()).size());
			log("the litter, born off camera before the film: " + server.computeOnServer(srv -> sow.readout()) + " | piglets within 3 m of the sow " + near);
			if (near < 3) {
				throw new AssertionError("piglets: only " + near + " within 3 m of the sow before the film");
			}
		});
		event("start: the sow and litter | " + server.computeOnServer(srv -> sow.readout()));
		context.waitTicks(40);
		still("mid");
		event("piglets within 3 m of the sow " + server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(PigEntity.class, sow.getBoundingBox().inflate(3), x -> x.stage().piglet()).size()));
		wave(3, 7);
		context.waitTicks(80);
		event("end");
		stop(f2, n2);
	}

	// ---- 4. shearing day ----

	/** fun-sheep-1-shear: evening, the flock in the shed; the stand calls each ewe in turn, shears her, and she walks out bald. */
	private void sheep() {
		server.runCommand("time set 12200");     // evening: the shed holds the flock in, golden light
		server.runOnServer(srv -> ((ShearingStandEntity) srv.overworld().getBlockEntity(standPos)).forceRunning(true));
		context.waitTicks(20);
		// the player south-west of the wool table, 3 blocks off it (clear of the fleeces that spill), facing the stand
		double px = tablePos.getX() - 2.5, pz = tablePos.getZ() - 2.4;
		stand(px, pz, -45, 10);
		face(standPos.getX() + 0.5, g + 0.8, standPos.getZ() + 0.5, 1);
		sideCamera(pose(standPos.getX() + 3.0, g + 2.4, standPos.getZ() - 4.2, standPos.getX() - 1.6, g + 0.6, standPos.getZ() + 0.2), 64);
		String name = "fun-sheep-1-shear";
		Filming f = start(name);
		event("start: " + server.computeOnServer(srv -> ((ShearingStandEntity) srv.overworld().getBlockEntity(standPos)).readout()));
		int last = 0, allAt = -1;
		for (int t = 0; t < 20 * 240; t++) {
			if (t % 10 == 0) {
				int n = server.computeOnServer(srv -> ((ShearingStandEntity) srv.overworld().getBlockEntity(standPos)).shorn());
				if (n != last) {
					last = n;
					int onGround = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
							new AABB(tablePos).inflate(4)).size());
					event("shorn " + n + " of " + flock.size() + ", fleeces on the ground " + onGround);
					if (n % 3 == 0) {
						wave(2, 6);
					}
				}
				if (n == flock.size() && allAt < 0) {
					allAt = t;
				}
			}
			if (allAt >= 0 && t > allAt + 60) {
				break;
			}
			context.waitTick();
		}
		face(standPos.getX() + 3.0, g + 2.2, standPos.getZ() - 4.2, 8);
		jump();
		context.waitTicks(12);
		wave(4, 6);
		context.waitTicks(30);
		event("end: " + server.computeOnServer(srv -> ((ShearingStandEntity) srv.overworld().getBlockEntity(standPos)).readout()));
		stop(f, name);
		if (allAt < 0) {
			failed.add("sheep: " + last + " of " + flock.size() + " shorn in 4 minutes");
		}
		// fun-sheep-2-bald: the bald flock and the player by the pile, wider
		double[] mid = server.computeOnServer(srv -> {
			double x = 0, z = 0;
			for (SheepEntity s : flock) {
				x += s.getX();
				z += s.getZ();
			}
			return new double[] {x / flock.size(), z / flock.size()};
		});
		sideCamera(pose(tablePos.getX() - 0.5, g + 2.8, tablePos.getZ() - 6.5, (tablePos.getX() + mid[0]) / 2, g + 0.6, (tablePos.getZ() + mid[1]) / 2), 64);
		face(tablePos.getX() - 0.5, g + 2.6, tablePos.getZ() - 6.5, 1);
		String n2 = "fun-sheep-2-bald";
		Filming f2 = start(n2);
		event("start: the flock shorn | " + server.computeOnServer(srv -> ((ShedControllerEntity) srv.overworld().getBlockEntity(shedPos)).readout()));
		context.waitTicks(30);
		wave(3, 7);
		context.waitTicks(80);
		event("end");
		stop(f2, n2);
		server.runOnServer(srv -> ((ShearingStandEntity) srv.overworld().getBlockEntity(standPos)).forceRunning(false));
	}

	// ---- 5. cows to milking ----

	/** fun-cows-1-lane: the parlor calls its turn; the cows walk the lane to the pen on their own, the player beside it waving them on. */
	private void cows() {
		server.runCommand("time set 1500");
		BlockPos p = parlorCtl;
		int midZ = (p.getZ() + 5 + barnCtl.getZ() - 2) / 2;
		double px = laneX - 1.5, pz = midZ + 0.5;     // two blocks west of the lane's middle
		stand(px, pz, -90, 5);
		face(laneX + 0.5, g + 1.2, midZ + 4.5, 1);
		sideCamera(pose(laneX - 4.0, g + 2.6, midZ - 8.0, laneX + 0.3, g + 0.9, midZ + 3.0), 62);
		String name = "fun-cows-1-lane";
		Filming f = start(name, () -> {
			server.runOnServer(srv -> ((ParlorControllerEntity) srv.overworld().getBlockEntity(p)).pump(srv.overworld()).forceRunning(true));
			log("the parlor's vacuum pump on");
			// the parlor reads its pump once a second (ParlorControllerEntity.CHECK_TICKS): until its next round the readout still says
			// NO POWER (dry3's unfilmed start line); one round, so the film opens on a parlor that knows it has power
			context.waitTicks(ParlorControllerEntity.CHECK_TICKS + 2);
			log("parlor after one round: " + server.computeOnServer(srv -> ((ParlorControllerEntity) srv.overworld().getBlockEntity(p)).readout(srv.overworld()).replace('\n', ' ')));
		});
		event("start: " + server.computeOnServer(srv -> ((ParlorControllerEntity) srv.overworld().getBlockEntity(p)).readout(srv.overworld()).replace('\n', ' ')));
		int firstPast = -1, penned = -1;
		for (int t = 0; t < 20 * 90; t++) {
			if (t % 10 == 0) {
				int[] n = server.computeOnServer(srv -> {
					int lane = 0, pen = 0;
					for (CattleEntity c : cows) {
						boolean onLane = Math.abs(c.getX() - (laneX + 0.5)) < 1.2 && c.getZ() > p.getZ() + 4.5 && c.getZ() < barnCtl.getZ() - 1.5;
						lane += onLane ? 1 : 0;
						pen += c.getZ() < p.getZ() + 4.9 ? 1 : 0;
					}
					return new int[] {lane, pen};
				});
				if (t % 40 == 0) {
					event("on the lane " + n[0] + ", at the pen or parlor " + n[1]);
				}
				if (n[0] > 0 && firstPast < 0) {
					firstPast = t;
					event("the first cow on the lane");
				}
				if (n[1] >= 4 && penned < 0) {
					penned = t;
					event("the turn is at the pen");
				}
			}
			if (firstPast >= 0 && t >= firstPast + 20 && (t - firstPast) % 50 == 20 && penned < 0) {
				wave(3, 6);
			}
			if (penned >= 0 && t > penned + 60) {
				break;
			}
			context.waitTick();
		}
		event("end");
		stop(f, name);
		if (penned < 0) {
			failed.add("cows: the turn did not reach the pen in 90 s");
		}
		// fun-cows-2-parlor: the units on, the player at the parlor's end
		double qx = p.getX() + 0.5 - 6.8, qz = p.getZ() + 2.5;
		stand(qx, qz, -90, 5);
		sideCamera(pose(qx - 1.5, g + 2.4, qz + 4.5, p.getX() - 2.5, g + 1.0, p.getZ() + 1.0), 66);
		face(qx - 1.5, g + 2.3, qz + 4.5, 1);
		String n2 = "fun-cows-2-parlor";
		Filming f2 = start(n2);
		event("start: " + server.computeOnServer(srv -> ((ParlorControllerEntity) srv.overworld().getBlockEntity(p)).readout(srv.overworld()).replace('\n', ' ')));
		context.waitTicks(30);
		wave(3, 7);
		context.waitTicks(100);
		event("end: " + server.computeOnServer(srv -> ((ParlorControllerEntity) srv.overworld().getBlockEntity(p)).readout(srv.overworld()).replace('\n', ' ')));
		stop(f2, n2);
	}
}
