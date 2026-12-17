package dev.farmings.fabric.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.farmings.client.manual.ManualScreen;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.EditBox;

/**
 * The screen that reads the keyboard itself, driven by key presses (FARMINGS_ONLY=keys): the Field Manual's sheets on the arrows, its
 * search box, and the keys that close it. Each press goes through the game's own keyboard handler with the key's number in
 * {@link InputConstants}; what it did is read from the screen. Unlike the other client scenes this one fails when a check does.
 */
final class KeyClientScenes {
	private final ClientGameTestContext context;

	KeyClientScenes(ClientGameTestContext context) {
		this.context = context;
	}

	void keys() {
		openManual();
		press(InputConstants.KEY_E);
		check(!manualOpen(), "the inventory key should close the manual");
		openManual();
		String page = longPage();
		arrows(page);
		searchBox();
		press(InputConstants.KEY_ESCAPE);
		check(!manualOpen(), "Escape should close the manual");
		System.out.println("[farmings-test] keys ok: manual page " + page);
	}

	/** Opens the first of the manual scene's pages with three sheets or more: room for Left and Right to miss in both directions. */
	private String longPage() {
		for (String page : FarmingsClientGameTest.MANUAL_SCENE_PAGES) {
			check(manual(m -> m.openPage(page)), "the manual should have the page " + page);
			if (manual(ManualScreen::sheetCount) >= 3) {
				return page;
			}
		}
		throw new AssertionError("none of the manual scene's pages runs to three sheets");
	}

	/** Right turns a sheet on and Left a sheet back, each stopping at its end, and neither moves the focus to the search box. */
	private void arrows(String page) {
		int last = manual(ManualScreen::sheetCount) - 1;
		expectSheet(0, page + " opens");
		context.takeScreenshot("farmings-keys-manual-first-sheet");
		press(InputConstants.KEY_RIGHT);
		expectSheet(1, "Right");
		context.takeScreenshot("farmings-keys-manual-right");
		press(InputConstants.KEY_LEFT);
		expectSheet(0, "Left");
		context.takeScreenshot("farmings-keys-manual-left");
		press(InputConstants.KEY_LEFT);
		expectSheet(0, "Left on the first sheet");
		for (int i = 1; i <= last; i++) {
			press(InputConstants.KEY_RIGHT);
			expectSheet(i, "Right, press " + i);
		}
		press(InputConstants.KEY_RIGHT);
		expectSheet(last, "Right on the last sheet");
		press(InputConstants.KEY_LEFT);
		expectSheet(last - 1, "Left from the last sheet");
		check(!manual(m -> searchOf(m).isFocused()), "the arrows should leave the search box alone");
	}

	/** With the search box clicked, the same keys belong to its text: the arrows move its caret and E does not close the book. */
	private void searchBox() {
		int sheet = manual(ManualScreen::sheet);
		int[] at = manual(m -> new int[] {searchOf(m).getX() + searchOf(m).getWidth() / 2, searchOf(m).getY() + searchOf(m).getHeight() / 2});
		double toWindow = context.computeOnClient(client -> (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth());
		context.getInput().setCursorPos(at[0] * toWindow, at[1] * toWindow);
		context.waitTick();
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTick();
		check(manual(m -> searchOf(m).isFocused()), "a click should put the caret in the search box");
		context.getInput().typeChars("hy");
		press(InputConstants.KEY_LEFT);
		context.getInput().typeChars("a");
		expectSearch("hay", "Left and a");
		press(InputConstants.KEY_RIGHT);
		context.getInput().typeChars("s");
		expectSearch("hays", "Right and s");
		press(InputConstants.KEY_BACKSPACE);
		expectSearch("hay", "Backspace");
		press(InputConstants.KEY_E);
		check(manualOpen(), "E in the search box should not close the manual");
		expectSheet(sheet, "keys pressed in the search box");
		context.takeScreenshot("farmings-keys-manual-search");
	}

	private void openManual() {
		context.runOnClient(client -> dev.farmings.Farmings.openManual.run());
		context.waitTicks(5);
		check(manualOpen(), "the manual should open");
	}

	private void press(int key) {
		context.getInput().pressKey(key);
		context.waitTick();
	}

	private boolean manualOpen() {
		return context.computeOnClient(client -> client.gui.screen() instanceof ManualScreen);
	}

	private <T> T manual(Function<ManualScreen, T> read) {
		return context.computeOnClient(client -> {
			if (client.gui.screen() instanceof ManualScreen m) {
				return read.apply(m);
			}
			throw new AssertionError("the manual should be open, not " + client.gui.screen());
		});
	}

	private static EditBox searchOf(ManualScreen m) {
		return (EditBox) m.children().get(0);
	}

	private void expectSheet(int want, String what) {
		int have = manual(ManualScreen::sheet);
		check(have == want, what + ": want sheet " + want + ", have " + have);
	}

	private void expectSearch(String want, String what) {
		String have = manual(m -> searchOf(m).getValue());
		check(have.equals(want), what + ": want \"" + want + "\" in the search box, have \"" + have + "\"");
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError("keys: " + message);
		}
	}
}
