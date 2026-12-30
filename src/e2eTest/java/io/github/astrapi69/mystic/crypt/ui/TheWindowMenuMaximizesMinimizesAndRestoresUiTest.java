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

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Frame;
import java.awt.Rectangle;
import java.io.File;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.ui.screen.WindowStateSupport;

/**
 * View > Window offers Maximize, Minimize and Restore for the main window. Before, a window that
 * was maximized on a second screen could not be made smaller again: the application opens as a
 * normal window as big as its screen, and the menu had no way back.
 */
class TheWindowMenuMaximizesMinimizesAndRestoresUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final long WAIT_MILLIS = 15000;

	@Test
	@DisplayName("Maximize maximizes the window, Restore makes it normal again and Minimize iconifies it")
	void maximizeRestoreAndMinimize_changeTheStateOfTheWindow() throws Exception
	{
		FrameFixture frame = signedInMainFrame("window-menu-states.mcrdb");

		clickWindowItem(frame, "Maximize");
		awaitExtendedState(Frame.MAXIMIZED_BOTH);

		clickWindowItem(frame, "Restore");
		awaitExtendedState(Frame.NORMAL);

		clickWindowItem(frame, "Minimize");
		awaitExtendedState(Frame.ICONIFIED);
	}

	@Test
	@DisplayName("Restore gives a window as big as its screen a smaller size, which is the case that had no way out")
	void restore_makesAWindowThatFillsItsScreenSmaller() throws Exception
	{
		FrameFixture frame = signedInMainFrame("window-menu-fills-screen.mcrdb");
		MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
		GuiActionRunner
			.execute(() -> ScreenPlacement.fillScreenOf(applicationFrame, applicationFrame));
		robot.waitForIdle();
		awaitCondition("the window fills its screen", () -> fillsItsScreen(applicationFrame));

		clickWindowItem(frame, "Restore");

		awaitCondition("the restored window is smaller than its screen",
			() -> !fillsItsScreen(applicationFrame));
		awaitExtendedState(Frame.NORMAL);
	}

	@Test
	@DisplayName("the main window opens as a normal window that is as big as its screen")
	void theMainWindow_fillsItsScreenAfterTheStart() throws Exception
	{
		MysticCryptApplicationFrame applicationFrame = mainWindowAsItOpens(
			"window-menu-start.mcrdb");

		awaitExtendedState(Frame.NORMAL);
		assertTrue(fillsItsScreen(applicationFrame), "the main window after the start");
	}

	/**
	 * The window manager restores the window itself when its button in the title bar is used: the
	 * window goes back to the bounds it had as a normal window, and nothing of the application
	 * corrects them. Setting the state asks the window manager for the same
	 */
	@Test
	@DisplayName("restored without the menu, the window is as big as its screen")
	void aRestoreByTheWindowManager_goesBackToTheNormalBounds() throws Exception
	{
		MysticCryptApplicationFrame applicationFrame = mainWindowAsItOpens(
			"window-manager-restores.mcrdb");
		GuiActionRunner.execute(() -> applicationFrame.setExtendedState(Frame.MAXIMIZED_BOTH));
		awaitExtendedState(Frame.MAXIMIZED_BOTH);
		UiTestSpeed.awaitSettled(applicationFrame);

		GuiActionRunner.execute(() -> applicationFrame.setExtendedState(Frame.NORMAL));
		awaitExtendedState(Frame.NORMAL);
		Rectangle restored = UiTestSpeed.awaitSettled(applicationFrame)[0];

		assertTrue(fillsItsScreen(applicationFrame), "the restored window " + restored);
	}

	private FrameFixture signedInMainFrame(final String databaseName) throws Exception
	{
		return signedIn(databaseName).showMainFrame();
	}

	/**
	 * Signs in and shows the main window with the size and the state the application gave it, which
	 * {@link ApplicationSteps#showMainFrame()} replaces by a size of its own
	 */
	private MysticCryptApplicationFrame mainWindowAsItOpens(final String databaseName)
		throws Exception
	{
		signedIn(databaseName);
		MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
		GuiActionRunner.execute(() -> applicationFrame.setVisible(true));
		UiTestSpeed.awaitSettled(applicationFrame);
		return applicationFrame;
	}

	private ApplicationSteps signedIn(final String databaseName) throws Exception
	{
		File databaseFile = new File(tempHome, databaseName);
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		return signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
	}

	private static void clickWindowItem(final FrameFixture frame, final String itemText)
	{
		frame.menuItemWithPath("View", "Window", itemText).click();
	}

	private static boolean fillsItsScreen(final MysticCryptApplicationFrame applicationFrame)
	{
		return GuiActionRunner.execute(() -> {
			Rectangle usableBounds = ScreenPlacement
				.usableBoundsOf(applicationFrame.getGraphicsConfiguration());
			return WindowStateSupport.fillsUsableArea(applicationFrame.getBounds(), usableBounds);
		});
	}

	private static void awaitExtendedState(final int expected)
	{
		awaitCondition("the extended state is " + expected, () -> GuiActionRunner.execute(
			() -> MysticCryptApplicationFrame.getInstance().getExtendedState()) == expected);
	}

	private static void awaitCondition(final String description,
		final java.util.function.BooleanSupplier supplier)
	{
		Pause.pause(new Condition(description)
		{
			@Override
			public boolean test()
			{
				return supplier.getAsBoolean();
			}
		}, WAIT_MILLIS);
	}

}
