/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Frame;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.File;
import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;

import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.ui.TwoScreens.OnTwoScreens;

/**
 * Where the windows of the application open on a desk with two screens (TC-0090, TC-0091 and
 * TC-0185, #1427): the sign-in dialog and the main window on the screen that has the pointer, every
 * dialog on the screen of the main window, and Maximize and Restore on the screen the window is on.
 * And how the main window gets from the one to the other (TC-0198).
 */
@OnTwoScreens
class TheSecondScreenUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String TITLE = "Mail Account";

	private static final String MOVE_TO_SCREEN = "global.menu.view.window.move.to.screen";

	private static final long WAIT_MILLIS = 15000;

	/** How far a centre may be off, for the window manager's frame decorations */
	private static final int TOLERANCE = 40;

	/** What the frame of a maximized window may reach onto the next screen, 1 pixel with fluxbox */
	private static final int WINDOW_FRAME = 4;

	/**
	 * FlatLaf puts an event queue of its own in front of the system's while a submenu is open and
	 * takes it away again. The robot of the tests remembers that queue and from then on waits 10
	 * seconds for it at every step, since nobody serves it any more
	 */
	@BeforeAll
	static void openSubmenusWithoutAnEventQueueOfTheirOwn()
	{
		System.setProperty("flatlaf.useSubMenuSafeTriangle", "false");
	}

	/** The two screens of the desk */
	enum Screen
	{
		FIRST, SECOND;

		Rectangle bounds()
		{
			return this == FIRST ? TwoScreens.first() : TwoScreens.second();
		}

		Screen other()
		{
			return this == FIRST ? SECOND : FIRST;
		}

		/** The number in the menu, which counts from left to right */
		int number()
		{
			return ordinal() + 1;
		}
	}

	@ParameterizedTest(name = "the pointer is on the {0} screen")
	@EnumSource(Screen.class)
	@DisplayName("TC-0090: the sign-in dialog and the main window open on the screen that has the pointer")
	void theApplication_opensOnTheScreenOfThePointer(final Screen screen) throws Exception
	{
		Started started = startWithThePointerOn(screen, "two-screens-start-" + screen + ".mcrdb");

		assertAll(() -> assertCentredIn(screen, started.signInDialog(), "the sign-in dialog"),
			() -> assertOn(screen, started.mainWindow(), "the main window"),
			() -> assertFills(screen, started.mainWindow(), "the main window"));
	}

	@Test
	@DisplayName("TC-0091: settings, edit entry and create certificate open on the screen of the main window, not on that of the pointer")
	void everyDialog_opensOnTheScreenOfTheMainWindow() throws Exception
	{
		installPluginRequiringItBuilt(KEYGEN_ZIP);
		File databaseFile = newDatabase("two-screens-dialogs.mcrdb");
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, TITLE, "mail-user", TestPasswords.throwaway());
		application.saveDatabase();
		placeMainWindowOn(Screen.SECOND);

		movePointerTo(Screen.FIRST);
		Rectangle settings = boundsAndClose(application.openSettingsDialog());
		application.selectEntryRowByTitle(frame, TITLE);
		application.openTheEditDialog(frame);
		Rectangle editEntry = boundsAndClose(application.findDialogWithTitle("Edit Crypt Entry"));
		application.openPluginTool("Key Generation", "Key generation demo");
		GuiActionRunner.execute(() -> frame.button("btnGenerate").target().doClick());
		robot.waitForIdle();
		movePointerTo(Screen.FIRST);
		SwingUtilities.invokeLater(
			() -> frame.button(JButtonMatcher.withText("Save certificate...")).target().doClick());
		Rectangle certificate = boundsAndClose(
			application.findDialogWithTitle("Create certificate"));

		assertAll(() -> assertOn(Screen.SECOND, settings, "the settings dialog"),
			() -> assertOn(Screen.SECOND, editEntry, "the edit entry dialog"),
			() -> assertOn(Screen.SECOND, certificate, "the create certificate dialog"));
	}

	@ParameterizedTest(name = "the main window is on the {0} screen")
	@EnumSource(Screen.class)
	@DisplayName("TC-0185: Maximize, Restore and Minimize act on the screen the main window is on")
	void theWindowMenu_actsOnTheScreenOfTheMainWindow(final Screen screen) throws Exception
	{
		startWithThePointerOn(screen, "two-screens-window-" + screen + ".mcrdb");
		MysticCryptApplicationFrame mainWindow = MysticCryptApplicationFrame.getInstance();
		FrameFixture frame = new FrameFixture(robot, mainWindow);

		awaitState("maximized", state -> (state & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH);
		Rectangle maximized = UiTestSpeed.awaitSettled(mainWindow)[0];
		frame.menuItemWithPath("View", "Window").click();
		boolean maximizeOffered = isEnabled(MenuId.VIEW_WINDOW_MAXIMIZE.propertiesKey());
		robot.click(itemInTheOpenMenu(MenuId.VIEW_WINDOW_RESTORE.propertiesKey()));
		awaitState("restored", state -> state == Frame.NORMAL);
		Rectangle restored = UiTestSpeed.awaitSettled(mainWindow)[0];
		clickWindowItem(frame, "Maximize");
		awaitState("maximized again",
			state -> (state & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH);
		Rectangle maximizedAgain = UiTestSpeed.awaitSettled(mainWindow)[0];
		clickWindowItem(frame, "Minimize");
		awaitState("minimized", state -> (state & Frame.ICONIFIED) != 0);

		assertAll(() -> assertOn(screen, maximized, "the maximized main window"),
			() -> assertFills(screen, maximized, "the maximized main window"),
			() -> assertOn(screen, maximizedAgain, "the main window maximized by the menu"),
			() -> assertFills(screen, maximizedAgain, "the main window maximized by the menu"),
			() -> assertFalse(maximizeOffered, "Maximize is greyed out on a maximized window"),
			() -> assertOn(screen, restored, "the restored main window"),
			() -> assertCentredIn(screen, restored, "the restored main window"),
			() -> assertTrue(restored.width < maximized.width && restored.height < maximized.height,
				"the restored main window " + restored + " is smaller than " + maximized));
	}

	@ParameterizedTest(name = "from the {0} screen to the other one")
	@EnumSource(Screen.class)
	@DisplayName("TC-0198: a maximized window is maximized on the other screen as well, and Restore leaves it there")
	void moveToScreen_keepsTheMainWindowMaximized(final Screen from) throws Exception
	{
		startWithThePointerOn(from, "two-screens-move-maximized-" + from + ".mcrdb");
		MysticCryptApplicationFrame mainWindow = MysticCryptApplicationFrame.getInstance();
		FrameFixture frame = new FrameFixture(robot, mainWindow);
		awaitState("maximized", state -> (state & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH);
		UiTestSpeed.awaitSettled(mainWindow);

		moveToTheOtherScreen(frame, from);
		awaitState("maximized again",
			state -> (state & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH);
		Rectangle moved = UiTestSpeed.awaitSettled(mainWindow)[0];
		clickWindowItem(frame, "Restore");
		awaitState("restored", state -> state == Frame.NORMAL);
		Rectangle restored = UiTestSpeed.awaitSettled(mainWindow)[0];

		assertAll(() -> assertOn(from.other(), moved, "the moved main window"),
			() -> assertFills(from.other(), moved, "the moved main window"),
			() -> assertOn(from.other(), restored, "the restored main window"),
			() -> assertTrue(restored.width < moved.width && restored.height < moved.height,
				"the restored main window " + restored + " is smaller than " + moved));
	}

	@ParameterizedTest(name = "from the {0} screen to the other one")
	@EnumSource(Screen.class)
	@DisplayName("TC-0198: a window of its own size keeps it on the other screen")
	void moveToScreen_keepsTheSizeOfTheMainWindow(final Screen from) throws Exception
	{
		startWithThePointerOn(from, "two-screens-move-normal-" + from + ".mcrdb");
		MysticCryptApplicationFrame mainWindow = MysticCryptApplicationFrame.getInstance();
		FrameFixture frame = new FrameFixture(robot, mainWindow);
		clickWindowItem(frame, "Restore");
		awaitState("restored", state -> state == Frame.NORMAL);
		UiTestSpeed.awaitSettled(mainWindow);
		Rectangle before = placeMainWindowOn(from);

		moveToTheOtherScreen(frame, from);
		await("the main window is on the " + from.other() + " screen",
			() -> from.other().bounds().contains(centreOf(mainWindow.getBounds())));
		Rectangle moved = UiTestSpeed.awaitSettled(mainWindow)[0];

		assertAll(() -> assertOn(from.other(), moved, "the moved main window"),
			() -> assertTrue(
				Math.abs(before.width - moved.width) <= TOLERANCE
					&& Math.abs(before.height - moved.height) <= TOLERANCE,
				"the moved main window " + moved + " has the size of " + before));
	}

	/** Opens the submenu and clicks the other screen, the only one that is offered */
	private void moveToTheOtherScreen(final FrameFixture frame, final Screen from)
	{
		frame.menuItemWithPath("View", "Window").click();
		robot.click(itemInTheOpenMenu(MOVE_TO_SCREEN));
		assertFalse(isEnabled(MOVE_TO_SCREEN + "." + from.number()),
			"the screen the main window is on is greyed out");
		robot.click(itemInTheOpenMenu(MOVE_TO_SCREEN + "." + from.other().number()));
	}

	/**
	 * Starts the application with the pointer on the given screen, signs in and shows the main
	 * window where and as large as the application made it
	 *
	 * @param screen
	 *            the screen that has the pointer
	 * @param databaseName
	 *            the name of the new database
	 * @return the settled bounds of the sign-in dialog and of the main window
	 */
	private Started startWithThePointerOn(final Screen screen, final String databaseName)
		throws Exception
	{
		File databaseFile = newDatabase(databaseName);
		movePointerTo(screen);
		SignInDialogSteps signIn = launchApplication();
		Rectangle dialog = UiTestSpeed.awaitSettled(signIn.dialog().target())[0];
		signIn.requireOkDisabled().checkMasterPassword().typeMasterPassword(MASTER_PASSWORD)
			.browseApplicationFile(databaseFile).requireOkEnabled().okAndAwaitSignIn();
		new ApplicationSteps(robot).awaitSignedIn();
		MysticCryptApplicationFrame mainWindow = MysticCryptApplicationFrame.getInstance();
		GuiActionRunner.execute(() -> mainWindow.setVisible(true));
		return new Started(dialog, UiTestSpeed.awaitSettled(mainWindow)[0]);
	}

	private static void clickWindowItem(final FrameFixture frame, final String itemText)
	{
		frame.menuItemWithPath("View", "Window", itemText).click();
	}

	private boolean isEnabled(final String itemName)
	{
		JMenuItem menuItem = itemInTheOpenMenu(itemName);
		return GuiActionRunner.execute(menuItem::isEnabled);
	}

	private JMenuItem itemInTheOpenMenu(final String itemName)
	{
		return robot.finder().findByName(itemName, JMenuItem.class, true);
	}

	private File newDatabase(final String name) throws Exception
	{
		File databaseFile = new File(tempHome, name);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return databaseFile;
	}

	/** Moves the pointer to the middle of the given screen */
	private void movePointerTo(final Screen screen)
	{
		Point middle = centreOf(screen.bounds());
		robot.moveMouse(middle);
		await("the pointer is on the " + screen + " screen",
			() -> screen.bounds().contains(MouseInfo.getPointerInfo().getLocation()));
	}

	/**
	 * Puts the main window on the given screen, smaller than the screen, and returns where it is
	 * once it stands still
	 */
	private Rectangle placeMainWindowOn(final Screen screen)
	{
		MysticCryptApplicationFrame mainWindow = MysticCryptApplicationFrame.getInstance();
		Rectangle bounds = screen.bounds();
		GuiActionRunner.execute(() -> mainWindow.setBounds(bounds.x + 60, bounds.y + 80, 840, 700));
		Rectangle placed = UiTestSpeed.awaitSettled(mainWindow)[0];
		assertOn(screen, placed, "precondition: the main window");
		return placed;
	}

	private static Rectangle boundsAndClose(final DialogFixture dialog)
	{
		Rectangle bounds = UiTestSpeed.awaitSettled(dialog.target())[0];
		dialog.close();
		UiTestSpeed.awaitClosed(dialog.target());
		return bounds;
	}

	private static void assertFills(final Screen screen, final Rectangle window, final String name)
	{
		Rectangle bounds = screen.bounds();
		assertTrue(window.width >= bounds.width * 0.95 && window.height >= bounds.height * 0.9,
			name + " " + window + " fills the " + screen + " screen " + bounds);
	}

	private static void assertCentredIn(final Screen screen, final Rectangle window,
		final String name)
	{
		Point expected = centreOf(screen.bounds());
		Point actual = centreOf(window);
		assertTrue(
			Math.abs(expected.x - actual.x) <= TOLERANCE
				&& Math.abs(expected.y - actual.y) <= TOLERANCE,
			name + " " + window + " is centred on the " + screen + " screen " + screen.bounds());
	}

	/** The whole window lies on the given screen, up to the frame the window manager draws */
	private static void assertOn(final Screen screen, final Rectangle window, final String name)
	{
		Rectangle bounds = screen.bounds();
		assertTrue(bounds.contains(centreOf(window)),
			name + " " + window + " is on the " + screen + " screen " + bounds);
		Rectangle withoutFrame = new Rectangle(window);
		withoutFrame.grow(-WINDOW_FRAME, -WINDOW_FRAME);
		assertFalse(screen.other().bounds().intersects(withoutFrame),
			name + " " + window + " reaches onto the other screen " + screen.other().bounds());
	}

	private static Point centreOf(final Rectangle bounds)
	{
		return new Point((int)bounds.getCenterX(), (int)bounds.getCenterY());
	}

	private static void awaitState(final String name, final IntPredicate reached)
	{
		await("the main window is " + name,
			() -> reached.test(MysticCryptApplicationFrame.getInstance().getExtendedState()));
	}

	private static void await(final String description, final BooleanSupplier condition)
	{
		Pause.pause(new Condition(description)
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(condition::getAsBoolean);
			}
		}, WAIT_MILLIS);
	}

	/**
	 * Where the application put its windows at the start
	 *
	 * @param signInDialog
	 *            the bounds of the sign-in dialog
	 * @param mainWindow
	 *            the bounds of the main window after the sign-in
	 */
	private record Started(Rectangle signInDialog, Rectangle mainWindow) {
	}
}
