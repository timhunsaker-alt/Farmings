package dev.farmings.fabric.gametest;

import dev.farmings.FarmingsEntities;
import dev.farmings.FarmingsItems;
import dev.farmings.entity.CattleEntity;
import dev.farmings.genetics.Sex;
import dev.farmings.husbandry.CattleBreed;
import dev.farmings.item.MilkArmorItem;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * {@code milkLoop} (FARMINGS_ONLY=milkLoop): the milk armor loop short (docs/milk-armor.md), filmed in a portrait window (540 x 960
 * points: 1080 x 1920 films) at 60 fps, for a Short whose last frame is its first. Three films:
 * <ol>
 * <li>{@code milkloop-1-cycle}: third person from the front, the pasture behind. The player holds a fresh Milk Chestplate, puts it on;
 * one game day runs (the sky 24,000 ticks, the chestplate's own freshness clock moved back by the same ticks each tick, as the milk
 * armor short's day film did), so it spoils by its own rule as the sun comes back round; Hunger and Nausea (the wobble); the spoiled
 * chestplate comes off.</li>
 * <li>{@code milkloop-2-craft}: the crafting screen: eight fresh milk buckets into the chestplate's shape, a new Milk Chestplate taken
 * into the hand (the spoiled one still in the inventory).</li>
 * <li>{@code milkloop-3-back}: the first film's camera again, once the sickness has worn off: the player holding the new chestplate,
 * the sky at the same hour as film 1's start. Its frames match film 1's first: the loop.</li>
 * </ol>
 * Clouds off and the cattle without AI, so nothing in the frame moves between the loop's ends. Every event is logged as
 * {@code [milk-loop] event <film> <what> at <s> s} (video seconds); FARMINGS_FILMS picks films by number.
 */
final class MilkLoopFilms {
	private static final String SEED = "farmings";
	private static final int W = 540, H = 960;
	private static final long HOUR = 1500;
	private static final float PITCH_3P = 10f;
	private static volatile float spin = Float.NaN;
	private static float spinLast;
	private static boolean hooked;
	private final ClientGameTestContext context;
	private TestServerContext server;
	private int g;
	private int sx;
	private int sz;
	private String film = "";
	private long filmStart;
	private double cx = 270;
	private double cy = 480;

	MilkLoopFilms(ClientGameTestContext context) {
		this.context = context;
	}

	private static void log(String line) {
		System.out.println("[milk-loop] " + line);
	}

	private void event(String what) {
		log(String.format(Locale.ROOT, "event %s %s at %.2f s", film, what, (System.nanoTime() - filmStart) / 1e9));
	}

	private static boolean wanted(int n) {
		String only = System.getenv("FARMINGS_FILMS");
		return only == null || only.isBlank() || java.util.Arrays.asList(only.split(",")).contains(Integer.toString(n));
	}

	void run() {
		if (!hooked) {
			hooked = true;
			// the player's body and head turned to {@code spin} at the end of each client tick (the third-person camera stays put)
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
			});
		}
		context.runOnClient(client -> {
			client.options.renderDistance().set(10);
			client.options.graphicsPreset().set(GraphicsPreset.FANCY);
			client.options.particles().set(ParticleStatus.ALL);
			client.options.cloudStatus().set(CloudStatus.OFF);     // clouds drift with game time: the loop's two ends would differ
			client.options.entityDistanceScaling().set(3.0);
			client.options.fov().set(70);
			client.options.bobView().set(false);
			client.options.menuBackgroundBlurriness().set(0);
			client.options.pauseOnLostFocus = false;
			client.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
			client.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
		});
		context.getInput().resizeWindow(W, H);
		context.waitTicks(10);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
			s.setSeed(SEED);
			s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			server = world.getServer();
			context.waitTicks(40);
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("time set " + HOUR);
			server.runCommand("weather clear");
			server.runCommand("difficulty easy");     // not peaceful: peaceful refills the hunger bar
			server.runCommand("gamemode spectator @p");
			hud(false);
			BlockPos plains = server.computeOnServer(srv -> {
				var r = srv.overworld().findClosestBiome3d(h -> h.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace("plains"))),
						new BlockPos(0, 64, 0), 3200, 32, 64);
				return r == null ? new BlockPos(0, 64, 0) : r.getFirst();
			});
			// a new spot: west of the milk armor short's (60 west, 170 north) and the genetics films
			sx = plains.getX() - 140;
			sz = plains.getZ() - 230;
			server.runCommand("tp @p " + sx + " 160 " + sz);
			context.waitTicks(100);
			build();
			context.waitTicks(60);
			server.runCommand("gamemode survival @p");
			server.runOnServer(srv -> {
				ServerPlayer p = player(srv);
				p.getInventory().clearContent();
				p.setHealth(p.getMaxHealth());
				p.getFoodData().setFoodLevel(20);
				p.getFoodData().setSaturation(5);
			});
			context.runOnClient(client -> {
				client.options.guiScale().set(3);     // the largest a 1080 px wide window allows: the crafting screen across half its width
				client.resizeGui();
			});
			context.waitTicks(2);
			try {
				cycle(wanted(1));
				craft(wanted(2));
				back(wanted(3));
			} finally {
				spin = Float.NaN;
				context.runOnClient(client -> {
					client.setScreenAndShow(null);
					client.options.setCameraType(CameraType.FIRST_PERSON);
					client.options.fov().set(70);
				});
			}
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer srv) {
		return srv.getPlayerList().getPlayers().get(0);
	}

	// ---- the set ----

	private BlockPos table() {
		return new BlockPos(sx, g - 2, sz);
	}

	/**
	 * A pasture behind the player (north): fenced, four dairy cows standing still (no AI, so they are where they were when the loop
	 * comes round); a meadow around it. A crafting table is buried under the player (the crafting screen needs one within reach).
	 */
	private void build() {
		server.runOnServer(srv -> {
			ServerLevel level = srv.overworld();
			int ground = MusicVideo.surface(level, sx, sz);
			g = Math.max(ground, level.getSeaLevel() + 2);
			MusicVideo.pad(level, sx - 16, sz - 22, sx + 16, sz + 12, g, 14, 12);
			MusicVideo.meadow(level, sx - 44, sz - 50, sx + 44, sz + 40, 117, 0.30, 0.05);
			for (int x = sx - 5; x <= sx + 5; x++) {
				for (int z = sz - 2; z <= sz + 7; z++) {
					BlockPos p = new BlockPos(x, g, z);
					if (!level.getBlockState(p).isAir() && level.getBlockState(p).canBeReplaced()) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
			MusicVideo.fence(level, new BlockPos(sx, g, sz), -10, -15, 10, -3);
			level.setBlockAndUpdate(table(), Blocks.CRAFTING_TABLE.defaultBlockState());
			for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(new BlockPos(sx, g, sz)).inflate(48))) {
				m.discard();
			}
			long now = level.getGameTime();
			CattleBreed[] breeds = {CattleBreed.HOLSTEIN, CattleBreed.JERSEY, CattleBreed.HOLSTEIN, CattleBreed.BROWN_SWISS};
			double[][] spots = {{-3.5, -7.5, 60}, {3.0, -6.5, 300}, {5.5, -11.0, 200}, {-6.5, -11.5, 120}};
			for (int i = 0; i < breeds.length; i++) {
				CattleEntity c = FarmingsEntities.CATTLE.create(level, EntitySpawnReason.COMMAND);
				c.initFounder(breeds[i], Sex.FEMALE, 9100L + i, (3 + i % 3) * 365, breeds[i].breedingWeightKg(), now);
				c.snapTo(sx + 0.5 + spots[i][0], g, sz + 0.5 + spots[i][1], (float) spots[i][2], 0);
				c.setNoAi(true);
				c.setSilent(true);
				level.addFreshEntity(c);
			}
			MusicVideo.discardItems(level, new BlockPos(sx, g, sz), 60);
			log("site " + sx + "," + sz + " g " + g + " biome " + level.getBiome(new BlockPos(sx, g, sz)).getRegisteredName());
		});
	}

	// ---- camera, cursor ----

	private void stand(float yaw, float pitch) {
		double px = sx + 0.5, py = g, pz = sz + 0.5;
		server.runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", px, py, pz, yaw, pitch));
		context.runOnClient(client -> {
			var p = client.player;
			p.snapTo(px, py, pz, yaw, pitch);
			p.setYHeadRot(yaw);
			p.setYBodyRot(yaw);
			p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		});
		context.waitTicks(2);
	}

	private void firstPerson() {
		spin = Float.NaN;
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.fov().set(70);
		});
		stand(180, 6);
	}

	/** The third-person front camera, the player facing it (south), the pasture behind. */
	private void thirdPerson() {
		stand(0, PITCH_3P);
		spinLast = 0;
		spin = 0;
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			client.options.fov().set(60);
		});
		context.waitTicks(4);
	}

	private void hud(boolean show) {
		context.runOnClient(client -> {
			if (client.gui.hud.isHidden() == show) {
				client.gui.hud.toggle();
			}
		});
	}

	private void hideCursor() {
		context.runOnClient(client -> org.lwjgl.sdl.SDLMouse.SDL_HideCursor());
	}

	private void closeScreen() {
		context.runOnClient(client -> {
			if (client.player != null && client.player.containerMenu != client.player.inventoryMenu) {
				client.player.closeContainer();
			}
			client.setScreenAndShow(null);
		});
		context.waitTicks(2);
	}

	/** A slot's middle in window coordinates, for the open container screen (176 x 166, centred). */
	private double[] slot(int i) {
		return context.computeOnClient(client -> {
			var s = client.player.containerMenu.slots.get(i);
			var w = client.getWindow();
			double toWindow = (double) w.getScreenWidth() / w.getGuiScaledWidth();
			int left = (w.getGuiScaledWidth() - 176) / 2;
			int top = (w.getGuiScaledHeight() - 166) / 2;
			return new double[] {(left + s.x + 8) * toWindow, (top + s.y + 8) * toWindow};
		});
	}

	private void cursorTo(double[] to, int ticks) {
		double x0 = cx, y0 = cy;
		for (int t = 1; t <= ticks; t++) {
			double s = t / (double) ticks;
			s = s * s * (3 - 2 * s);
			context.getInput().setCursorPos(x0 + (to[0] - x0) * s, y0 + (to[1] - y0) * s);
			context.waitTick();
		}
		cx = to[0];
		cy = to[1];
	}

	private void cursorAt(double x, double y) {
		context.getInput().setCursorPos(x, y);
		cx = x;
		cy = y;
	}

	private void click() {
		context.getInput().pressMouse(1);     // SDL numbers the left button 1
		context.waitTick();
	}

	private Filming start(String name, boolean want) {
		film = name;
		filmStart = System.nanoTime();
		if (!want) {
			return null;
		}
		Filming f = context.computeOnClient(client -> Filming.start(client, name));
		hideCursor();
		filmStart = System.nanoTime();
		return f;
	}

	private void stop(Filming f) {
		if (f != null) {
			f.stop();
		}
	}

	private String state() {
		return server.computeOnServer(srv -> {
			ServerPlayer p = player(srv);
			ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
			ItemStack hand = p.getMainHandItem();
			return String.format(Locale.ROOT, "day time %d, chest %s, hand %s, food %d, hunger %s, nausea %s", srv.overworld().getOverworldClockTime() % 24000,
					chest.isEmpty() ? "-" : chest.getHoverName().getString(), hand.isEmpty() ? "-" : hand.getHoverName().getString(),
					p.getFoodData().getFoodLevel(), p.hasEffect(MobEffects.HUNGER), p.hasEffect(MobEffects.NAUSEA));
		});
	}

	/** A fresh Milk Chestplate (its clock started now) in the selected hotbar slot, nothing worn. */
	private void holdFresh(boolean clearAll) {
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			if (clearAll) {
				p.getInventory().clearContent();
			}
			ItemStack chest = new ItemStack(FarmingsItems.MILK_CHESTPLATE);
			MilkArmorItem.setMade(chest, srv.overworld().getGameTime());
			p.getInventory().setSelectedSlot(0);
			p.getInventory().setItem(0, chest);
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		});
	}

	// ---- the films ----

	/**
	 * 1. Third person, the fresh chestplate in hand: on at 1.0 s (the equip sound, the arm's swing), a quarter turn and back, then one
	 * game day run in 6 s (the chestplate's clock moved with the sky, so it spoils by its own rule as the day completes), the sickness's
	 * wobble, and the spoiled chestplate taken off (into the inventory).
	 */
	private void cycle(boolean want) {
		holdFresh(true);
		server.runCommand("time set " + HOUR);
		thirdPerson();
		context.waitTicks(60);
		Filming f = start("milkloop-1-cycle", want);
		event("start: " + state());
		context.waitTicks(20);
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			ItemStack chest = p.getMainHandItem().copy();
			p.getInventory().setItem(0, ItemStack.EMPTY);
			p.setItemSlot(EquipmentSlot.CHEST, chest);
			p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		});
		event("chestplate on: " + state());
		for (int t = 0; t <= 30; t++) {
			double s = t / 30.0;
			spin = (float) (35 * Math.sin(Math.PI * s));
			context.waitTick();
		}
		spin = 0;
		context.waitTicks(4);
		int run = 120;
		long per = MilkArmorItem.SPOIL_TICKS / run;
		event("the day starts running (" + per + " ticks a tick)");
		int spoiledAt = -1;
		for (int t = 0; t < run + 120; t++) {
			if (t < run) {
				server.runCommand("time add " + per);
				server.runOnServer(srv -> {
					ItemStack st = player(srv).getItemBySlot(EquipmentSlot.CHEST);
					MilkArmorItem.setMade(st, MilkArmorItem.made(st) - per);
				});
			}
			if (t == run) {
				event("the day ends: " + state());
			}
			if (spoiledAt < 0 && server.computeOnServer(srv -> MilkArmorItem.spoiled(player(srv).getItemBySlot(EquipmentSlot.CHEST)))) {
				spoiledAt = t;
				event("SPOILED: " + state());
			}
			if (spoiledAt >= 0 && t >= spoiledAt + 70) {
				break;
			}
			context.waitTick();
		}
		event("sick: " + state());
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			ItemStack spoiled = p.getItemBySlot(EquipmentSlot.CHEST).copy();
			p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
			p.getInventory().setItem(17, spoiled);
			p.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		});
		event("chestplate off: " + state());
		context.waitTicks(30);
		event("end");
		stop(f);
	}

	/**
	 * 2. The crafting screen: eight fresh milk buckets from the hotbar into the chestplate's shape, quickly; the new Milk Chestplate
	 * taken and set in the first hotbar slot (the hand). The spoiled one lies in the inventory above.
	 */
	private void craft(boolean want) {
		firstPerson();
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			for (int i = 0; i < 9; i++) {
				p.getInventory().setItem(i, i < 8 ? new ItemStack(Items.MILK_BUCKET) : ItemStack.EMPTY);
			}
			p.getInventory().setSelectedSlot(0);
			p.openMenu(Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(srv.overworld(), table()));
		});
		context.waitTicks(10);
		hideCursor();
		double[] park = slot(5);
		cursorAt(park[0] + 40, park[1] + 10);
		context.waitTicks(20);
		Filming f = start("milkloop-2-craft", want);
		event("start: the crafting screen, eight milk buckets in the hotbar, " + state());
		context.waitTicks(6);
		int[] grid = {1, 3, 4, 5, 6, 7, 8, 9};
		for (int i = 0; i < 8; i++) {
			cursorTo(slot(37 + i), 3);
			click();
			cursorTo(slot(grid[i]), 3);
			click();
			event("bucket " + (i + 1) + " in the grid");
		}
		boolean made = context.computeOnClient(client -> client.player.containerMenu.slots.get(0).getItem().is(FarmingsItems.MILK_CHESTPLATE));
		event("result: " + (made ? "Milk Chestplate" : "NOTHING"));
		context.waitTicks(8);
		cursorTo(slot(0), 5);
		context.waitTicks(10);
		click();
		event("taken");
		context.waitTicks(4);
		cursorTo(slot(37), 6);
		click();
		event("into the hand (hotbar slot 1): " + state());
		context.waitTicks(16);
		event("end");
		stop(f);
		closeScreen();
	}

	/**
	 * 3. Film 1's camera again, once Hunger and Nausea have worn off (and the wobble faded): the player holding the new chestplate, the
	 * sky at film 1's starting hour (the day ran a whole turn). Its frames match film 1's first.
	 */
	private void back(boolean want) {
		thirdPerson();
		for (int t = 0; t < 20 * 30; t++) {
			boolean sick = context.computeOnClient(client -> client.player.hasEffect(MobEffects.NAUSEA) || client.player.hasEffect(MobEffects.HUNGER));
			if (!sick && t > 20 * 2) {
				break;
			}
			context.waitTick();
		}
		context.waitTicks(100);     // the nausea's wobble fades over about 3 s after the effect ends
		server.runOnServer(srv -> {
			ServerPlayer p = player(srv);
			ItemStack hand = p.getInventory().getItem(0);
			if (!hand.is(FarmingsItems.MILK_CHESTPLATE)) {
				log("the crafted chestplate is not in the hand: " + hand);
			}
			p.getInventory().setSelectedSlot(0);
			p.getFoodData().setFoodLevel(20);
		});
		thirdPerson();
		context.waitTicks(40);
		Filming f = start("milkloop-3-back", want);
		event("start: " + state());
		context.waitTicks(80);
		event("end: " + state());
		stop(f);
	}
}
