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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;
import javax.swing.event.InternalFrameListener;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * Locking closes the windows on the desktop, and what a window does while it is closed is its own
 * code. The lock finishes whatever that code does: the vault is off the screen, the clipboard is
 * empty and the unlock prompt is there.
 */
class LockFinishesWhateverAWindowDoesUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String ENTRY_TITLE = "Entry behind the lock";

	private static final String ENTRY_PASSWORD = TestPasswords.throwaway();

	static Stream<Named<InternalFrameListener>> windows()
	{
		return Stream.of(Named.of("windows that close", new InternalFrameAdapter()
		{
		}), Named.of("windows that fail when they are closed", new InternalFrameAdapter()
		{
			@Override
			public void internalFrameClosed(final InternalFrameEvent event)
			{
				throw new IllegalStateException("the window fails when it is closed");
			}
		}), Named.of("windows that fail when the one before them closes", new InternalFrameAdapter()
		{
			private boolean opened;

			@Override
			public void internalFrameActivated(final InternalFrameEvent event)
			{
				if (opened)
				{
					throw new NoClassDefFoundError("a/plugin/Class");
				}
			}

			@Override
			public void internalFrameOpened(final InternalFrameEvent event)
			{
				SwingUtilities.invokeLater(() -> opened = true);
			}
		}));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("windows")
	@DisplayName("the lock is complete with")
	void theLockIsComplete(final InternalFrameListener listener) throws IOException
	{
		File databaseFile = new File(tempHome, "lock-finishes-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRow(frame, 0);
		application.addEntry(frame, ENTRY_TITLE, "user", ENTRY_PASSWORD);
		application.selectEntryRowByTitle(frame, ENTRY_TITLE);
		application.copyPasswordOfSelectedEntry(frame);
		assertEquals(ENTRY_PASSWORD, application.clipboardText(),
			"precondition: the password is on the clipboard when the lock happens");
		assertTrue(anEntryTableShows(), "precondition: the entries are on screen");
		List<JInternalFrame> windows = openThreeWindows(listener);
		assertEquals(3L, showing(windows), "precondition: the windows are on screen");

		application.lockWorkspace();

		String clipboard = application.clipboardText();
		assertAll(() -> assertFalse(anEntryTableShows(), "the entries are still on screen"),
			() -> assertEquals(0L, showing(windows), "windows are still on screen"),
			() -> assertNotEquals(ENTRY_PASSWORD, clipboard,
				"the password is still on the clipboard"));
		application.unlockWorkspace(MASTER_PASSWORD);
	}

	private static long showing(final List<JInternalFrame> windows)
	{
		return GuiActionRunner
			.execute(() -> windows.stream().filter(JInternalFrame::isShowing).count());
	}

	private static List<JInternalFrame> openThreeWindows(final InternalFrameListener listener)
	{
		List<JInternalFrame> windows = GuiActionRunner.execute(() -> {
			MysticCryptApplicationFrame application = MysticCryptApplicationFrame.getInstance();
			application.switchToDesktopPane();
			JDesktopPane desktop = application.getDesktopPanePanel().getDesktopPane();
			List<JInternalFrame> opened = new ArrayList<>();
			for (int number = 1; number <= 3; number++)
			{
				JInternalFrame window = new JInternalFrame("window " + number, true, true);
				window.setBounds(20 * number, 20 * number, 200, 100);
				window.addInternalFrameListener(listener);
				desktop.add(window);
				window.setVisible(true);
				opened.add(window);
			}
			return opened;
		});
		UiTestSpeed.windowManagerSettle();
		return windows;
	}

	private static boolean anEntryTableShows()
	{
		return GuiActionRunner.execute(() -> containsAShowingTable(
			MysticCryptApplicationFrame.getInstance().getContentPane()));
	}

	private static boolean containsAShowingTable(final Component component)
	{
		if (component instanceof JTable table && table.isShowing())
		{
			return true;
		}
		return component instanceof Container container && Stream.of(container.getComponents())
			.anyMatch(LockFinishesWhateverAWindowDoesUiTest::containsAShowingTable);
	}
}
