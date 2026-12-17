package dev.farmings.fabric.gametest;

import dev.farmings.barn.BarnParts;
import dev.farmings.entity.FowlEntity;
import dev.farmings.entity.HorseEntity;
import dev.farmings.entity.PigEntity;
import dev.farmings.entity.SheepEntity;
import dev.farmings.genetics.Sex;
import dev.farmings.husbandry.HorseBreed;
import dev.farmings.husbandry.PigBreed;
import dev.farmings.husbandry.SheepBreed;
import dev.farmings.husbandry.health.Disease;
import dev.farmings.husbandry.health.HealthRecord;
import dev.farmings.husbandry.poultry.FowlBreed;
import dev.farmings.piggery.HeatLampEntity;
import dev.farmings.piggery.PigBarnBlocks;
import dev.farmings.racing.StartGateEntity;
import dev.farmings.shed.ShedBlocks;
import dev.farmings.stable.StableBlocks;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Scenes of the 2026-12-17 fixes: {@code FARMINGS_ONLY=marek}, {@code younghome}, {@code racegate}, or {@code smallfixes} for all three. */
final class SmallFixScenes {
	private SmallFixScenes() {
	}

	/**
	 * Marek's disease (docs/animal-health.md): a hen with it beside a well one, close up from three sides; then filmed getting up, walking
	 * and sitting down again.
	 */
	static void marek(ClientGameTestContext context, TestServerContext server, int y) {
		List<FowlEntity> hens = new ArrayList<>();
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			FarmingsClientGameTest.clear(level, 0, 20, y, 12, 12, 6);
			for (int i = 0; i < 2; i++) {
				FowlEntity f = FarmingsClientGameTest.bird(level, FowlBreed.RHODE_ISLAND_RED, Sex.FEMALE, 4100 + i, 220);
				face(f, -0.2 + 1.4 * i, y, 20.5, 90);
				hens.add(f);
			}
			long now = level.getGameTime();
			hens.get(0).health().setLastTick(now);
			hens.get(0).health().infect(Disease.MAREKS, HealthRecord.Stage.CHRONIC, now, now + 10_000_000);
			hens.get(0).settle(level);
		});
		context.waitTicks(20);
		// from its right, where the forward leg is; from the front; from its left and behind, where the other leg is
		String[] names = {"right-side", "front", "left-behind"};
		String[] at = {"-0.4 %s 18.3 0 24", "-2.3 %s 19.6 -65 24", "1.0 %s 22.4 145 26"};
		for (int i = 0; i < names.length; i++) {
			server.runCommand("tp @p " + String.format(at[i], y - 0.5));
			FarmingsClientGameTest.actionbar(server, "Marek's disease: a hen sits with one leg forward and one back, beside a well hen");
			context.waitTicks(30);
			context.takeScreenshot("farmings-marek-" + names[i]);
		}
		// filmed with its AI on, in a run walled with barriers (unseen) so it stays in frame: it gets up, walks, stops and sits down again
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			for (int x = -3; x <= 3; x++) {
				for (int z = 19; z <= 22; z++) {
					if (x == -3 || x == 3 || z == 19 || z == 22) {
						level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.BARRIER.defaultBlockState());
						level.setBlockAndUpdate(new BlockPos(x, y + 1, z), Blocks.BARRIER.defaultBlockState());
					}
				}
			}
			face(hens.get(1), 1.5, y, 20.4, 90);
		});
		server.runCommand("tp @p 0.3 " + (y - 0.3) + " 24.2 180 20");
		context.waitTicks(20);
		Filming film = context.computeOnClient(client -> Filming.start(client, "marek-sits"));
		context.waitTicks(40);
		server.runOnServer(srv -> hens.get(0).setNoAi(false));
		for (double x : new double[] {-1.4, 0.4, -1.4}) {
			server.runOnServer(srv -> hens.get(0).getNavigation().moveTo(x, y, 21.3, 0, 1.0));
			context.waitTicks(100);
			System.out.println("[farmings-marek] at " + server.computeOnServer(srv -> hens.get(0).position() + ", signs " + hens.get(0).syncedSigns()));
		}
		film.stop();
		server.runOnServer(srv -> {
			hens.forEach(net.minecraft.world.entity.Entity::discard);
			FarmingsClientGameTest.clear(srv.overworld(), 0, 20, y, 12, 12, 6);
		});
	}

	/**
	 * The young stay by their dams: a sow with ten piglets, a ewe with twins and a mare with her foal, all with their AI on, filmed
	 * for 30 s from above and photographed as they are born and at the end.
	 */
	static void youngAtHome(ClientGameTestContext context, TestServerContext server, int y) {
		int[] ox = {-14, -2, 10};
		int oz = 60;
		List<PigEntity> sow = new ArrayList<>();
		List<SheepEntity> ewe = new ArrayList<>();
		List<HorseEntity> mare = new ArrayList<>();
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			FarmingsClientGameTest.clear(level, 2, oz + 4, y, 22, 12, 6);
			Block[] controller = {PigBarnBlocks.PIG_BARN_CONTROLLER, ShedBlocks.SHED_CONTROLLER, StableBlocks.STABLE_CONTROLLER};
			Block[] floor = {PigBarnBlocks.SLATTED_FLOOR, ShedBlocks.SHEEP_PEN, StableBlocks.HORSE_STALL};
			for (int i = 0; i < 3; i++) {
				int depth = i == 2 ? 8 : 3;
				level.setBlockAndUpdate(new BlockPos(ox[i] + 1, y, oz + 2), controller[i].defaultBlockState());
				for (int x = 2; x <= 4; x++) {
					for (int z = 1; z <= depth; z++) {
						level.setBlockAndUpdate(new BlockPos(ox[i] + x, y, oz + z), floor[i].defaultBlockState());
					}
				}
				FarmingsClientGameTest.barnPart(level, BarnParts.HAY_FEEDER, new BlockPos(ox[i] + 2, y, oz));
				FarmingsClientGameTest.barnPart(level, BarnParts.WATER_TROUGH, new BlockPos(ox[i] + 3, y, oz + depth + 1));
			}
			BlockPos crate = new BlockPos(ox[0] + 5, y, oz + 1);
			level.setBlockAndUpdate(crate, PigBarnBlocks.FARROWING_CRATE.defaultBlockState());
			level.setBlockAndUpdate(crate.above(3), PigBarnBlocks.HEAT_LAMP.defaultBlockState());
			if (level.getBlockEntity(crate.above(3)) instanceof HeatLampEntity lamp) {
				lamp.forceRunning(true);
			}
			level.setBlockAndUpdate(new BlockPos(ox[1] + 5, y, oz + 1), ShedBlocks.LAMBING_PEN.defaultBlockState());
			long now = level.getGameTime();
			PigEntity s = FarmingsClientGameTest.pig(level, PigBreed.LARGE_WHITE, Sex.FEMALE, 4200, 400);
			PigEntity boar = FarmingsClientGameTest.pig(level, PigBreed.DUROC, Sex.MALE, 4201, 400);
			s.snapTo(ox[0] + 4.5, y, oz + 1.5, 90, 0);
			s.startHeatForDisplay();
			s.sureConceptionForTest();
			s.conceive(boar.genome(), boar.genes(), now);
			s.setDueInForTest(2);
			s.forcePigletsForTest(10);
			SheepEntity e = FarmingsClientGameTest.sheep(level, SheepBreed.EAST_FRIESIAN, Sex.FEMALE, 4202, 800);
			SheepEntity ram = FarmingsClientGameTest.sheep(level, SheepBreed.SUFFOLK, Sex.MALE, 4203, 800);
			e.snapTo(ox[1] + 4.5, y, oz + 1.5, 90, 0);
			e.startHeatForDisplay();
			e.conceive(ram.genome(), ram.genes(), now);
			e.setDueInForTest(2);
			e.forceLambsForTest(2);
			HorseEntity m = FarmingsClientGameTest.horse(level, HorseBreed.THOROUGHBRED, Sex.FEMALE, 4204, 5 * 365);
			HorseEntity stallion = FarmingsClientGameTest.horse(level, HorseBreed.ARABIAN, Sex.MALE, 4205, 5 * 365);
			m.snapTo(ox[2] + 3.5, y, oz + 2.5, 90, 0);
			m.forceDayOfYearForTest(120);
			m.sureConceptionForTest();
			m.startHeatForDisplay();
			stallion.snapTo(ox[2] + 3.5, y, oz + 3.5, 90, 0);
			m.settle(level);
			for (net.minecraft.world.entity.Entity gone : List.of(boar, ram, stallion)) {
				gone.discard();
			}
			for (net.minecraft.world.entity.Mob a : List.of(s, e, m)) {
				a.setNoAi(false);
			}
			sow.add(s);
			ewe.add(e);
			mare.add(m);
		});
		server.runCommand("tp @p 1.5 " + (y + 8) + " " + (oz + 13) + " 180 42");
		context.waitTicks(200);     // the controllers take them in, and the sow and ewe walk to the crate and the lambing pen
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			sow.get(0).makeDueNow();
			sow.get(0).settle(level);
			ewe.get(0).makeDueNow();
			ewe.get(0).settle(level);
			mare.get(0).makeDueNow();
			mare.get(0).settle(level);
		});
		context.waitTicks(20);
		context.takeScreenshot("farmings-younghome-born");
		Filming film = context.computeOnClient(client -> Filming.start(client, "young-stay-home"));
		for (int i = 0; i < 12; i++) {
			context.waitTicks(50);
			String far = server.computeOnServer(srv -> furthest(srv.overworld(), sow.get(0), ewe.get(0), mare.get(0)));
			FarmingsClientGameTest.actionbar(server, far);
			System.out.println("[farmings-younghome] " + (i + 1) * 50 + " ticks: " + far);
		}
		context.takeScreenshot("farmings-younghome-30s");
		film.stop();
		String[] names = {"piglets", "lambs", "foal"};
		for (int i = 0; i < 3; i++) {
			server.runCommand("tp @p " + (ox[i] + 7.5) + " " + (y + 1.5) + " " + (oz + (i == 2 ? 6.5 : 4.5)) + (i == 2 ? " 105 25" : " 140 35"));
			context.waitTicks(30);
			context.takeScreenshot("farmings-younghome-" + names[i]);
		}
	}

	/** How far the furthest young animal of each kind stands from its home cell. */
	private static String furthest(ServerLevel level, PigEntity sow, SheepEntity ewe, HorseEntity mare) {
		var box = sow.getBoundingBox().inflate(40);
		double pig = level.getEntitiesOfClass(PigEntity.class, box, p -> p.damId().equals(sow.herdId())).stream().mapToDouble(p -> off(p, p.place().home())).max().orElse(-1);
		double lamb = level.getEntitiesOfClass(SheepEntity.class, box, p -> p.damId().equals(ewe.herdId())).stream().mapToDouble(p -> off(p, p.home())).max().orElse(-1);
		double foal = level.getEntitiesOfClass(HorseEntity.class, box, p -> p.damId().equals(mare.herdId())).stream().mapToDouble(p -> off(p, p.place().home())).max().orElse(-1);
		return String.format(java.util.Locale.ROOT, "furthest from home: piglets %.1f m, lambs %.1f m, foal %.1f m", pig, lamb, foal);
	}

	private static double off(net.minecraft.world.entity.Entity e, BlockPos home) {
		return home == null ? Double.NaN : Math.hypot(e.getX() - home.getX() - 0.5, e.getZ() - home.getZ() - 0.5);
	}

	/** A full start gate: four horses standing a little off their stalls' middles, spawned out of order; all four are entered and run. */
	static void raceGate(ClientGameTestContext context, TestServerContext server, int y) {
		int cx = 0;
		int cz = 140;
		BlockPos[] gatePos = new BlockPos[1];
		double[] off = {0.2, -0.3, 0.3, -0.1};
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			FarmingsClientGameTest.clear(level, cx, cz, y, 40, 24, 6);
			gatePos[0] = FarmingsClientGameTest.raceTrack(level, cx, cz, y);
			StartGateEntity gate = (StartGateEntity) level.getBlockEntity(gatePos[0]);
			gate.refresh(level);
			HorseBreed[] breeds = {HorseBreed.QUARTER_HORSE, HorseBreed.THOROUGHBRED, HorseBreed.ARABIAN, HorseBreed.THOROUGHBRED};
			for (int i : new int[] {2, 0, 3, 1}) {
				HorseEntity h = FarmingsClientGameTest.horse(level, breeds[i], Sex.MALE, 4300 + i, 5 * 365);
				h.setFitnessForTest(0.9);
				BlockPos st = gate.stalls().get(i);
				boolean alongX = gate.stalls().get(0).getX() != gate.stalls().get(1).getX();
				h.snapTo(st.getX() + 0.5 + (alongX ? off[i] : 0), y, st.getZ() + 0.5 + (alongX ? 0 : off[i]), 180, 0);
			}
		});
		BlockPos g = gatePos[0];
		server.runCommand("tp @p " + (g.getX() - 2.5) + " " + (y + 6) + " " + (g.getZ() - 5.5) + " 0 45");
		context.waitTicks(40);
		context.takeScreenshot("farmings-racegate-lined-up");
		Filming film = context.computeOnClient(client -> Filming.start(client, "full-race-gate"));
		String said = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(g)).start(srv.overworld()));
		System.out.println("[farmings-racegate] " + said);
		FarmingsClientGameTest.actionbar(server, said);
		context.waitTicks(40);
		context.takeScreenshot("farmings-racegate-in-stalls");
		context.waitTicks(30);
		server.runCommand("tp @p " + (cx + 6) + " " + (y + 9) + " " + (cz + 2) + " 90 30");
		for (int i = 0; i < 80; i++) {
			context.waitTicks(10);
			if (i == 8) {
				context.takeScreenshot("farmings-racegate-running");
			}
			if (server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(g)).state() == StartGateEntity.State.IDLE)) {
				break;
			}
		}
		film.stop();
		String result = server.computeOnServer(srv -> ((StartGateEntity) srv.overworld().getBlockEntity(g)).results());
		System.out.println("[farmings-racegate] " + result.replace('\n', ';'));
		FarmingsClientGameTest.actionbar(server, result.replace('\n', ' '));
		context.waitTicks(20);
		context.takeScreenshot("farmings-racegate-result");
	}

	private static void face(FowlEntity f, double x, int y, double z, float yaw) {
		f.snapTo(x, y, z, yaw, 0);
		f.setYHeadRot(yaw);
		f.setYBodyRot(yaw);
		f.setOnGround(true);     // with no AI it never lands, and would hold its wings out
	}
}
