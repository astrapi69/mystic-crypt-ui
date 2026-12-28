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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * {@link WindowsBehindTheLock} covers every window that is open and gives it back as it was
 */
@NeedsADisplay
class WindowsBehindTheLockTest
{

	private final AtomicInteger askedToUnlock = new AtomicInteger();

	private JFrame mainWindow;

	private JTextField inTheMainWindow;

	private JDialog dialog;

	private JTextField typed;

	private JButton ok;

	@BeforeEach
	void openTheMainWindowAndADialog() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			mainWindow = new JFrame("main");
			inTheMainWindow = new JTextField("main");
			mainWindow.add(inTheMainWindow);
			mainWindow.setBounds(50, 50, 500, 400);
			mainWindow.setVisible(true);

			dialog = new JDialog(mainWindow, "entry");
			typed = new JTextField("typed");
			ok = new JButton("OK");
			JPanel content = new JPanel();
			content.add(typed);
			content.add(ok);
			dialog.setContentPane(content);
			dialog.getRootPane().setDefaultButton(ok);
			dialog.setBounds(100, 100, 300, 200);
			dialog.setVisible(true);
		});
	}

	/** The windows of a test that failed too: one left open would hold the others' focus */
	@AfterEach
	void disposeTheWindows() throws Exception
	{
		SwingUtilities
			.invokeAndWait(() -> Arrays.stream(Window.getWindows()).forEach(Window::dispose));
	}

	private void cover() throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> WindowsBehindTheLock.cover(mainWindow, askedToUnlock::incrementAndGet));
	}

	private static void uncover() throws Exception
	{
		SwingUtilities.invokeAndWait(WindowsBehindTheLock::uncover);
	}

	private static <T> T onTheEventThread(final Callable<T> reading) throws Exception
	{
		FutureTask<T> task = new FutureTask<>(reading);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private static JButton unlockButtonOf(final Window window)
	{
		JPanel cover = (JPanel)SwingUtilities.getRootPane(window).getGlassPane();
		assertEquals(WindowsBehindTheLock.COVER, cover.getName(), "the cover");
		return Arrays.stream(cover.getComponents()).filter(JButton.class::isInstance)
			.map(JButton.class::cast).findFirst().orElseThrow();
	}

	@Test
	@DisplayName("a covered dialog shows none of its content, only a line and the button that unlocks")
	void aCoveredDialog_showsTheCoverAlone() throws Exception
	{
		assertTrue(onTheEventThread(typed::isShowing), "the field shows before the lock");

		cover();

		JButton unlock = onTheEventThread(() -> unlockButtonOf(dialog));
		assertAll(() -> assertTrue(onTheEventThread(dialog::isShowing), "the dialog is still open"),
			() -> assertFalse(onTheEventThread(typed::isShowing), "its content does not show"),
			() -> assertTrue(onTheEventThread(unlock::isShowing), "the button shows"),
			() -> assertSame(unlock,
				onTheEventThread(() -> dialog.getRootPane().getDefaultButton()),
				"Enter reaches the button of the cover"),
			() -> assertEquals(0, askedToUnlock.get()));

		SwingUtilities.invokeAndWait(unlock::doClick);

		assertEquals(1, askedToUnlock.get(), "the button asks for the unlock");
	}

	@Test
	@DisplayName("the dialog comes back as it was, with what was typed and its default button")
	void theDialog_comesBackAsItWas() throws Exception
	{
		Component glassPane = onTheEventThread(dialog::getGlassPane);

		cover();
		assertNotSame(glassPane, onTheEventThread(dialog::getGlassPane));
		uncover();

		assertAll(() -> assertTrue(onTheEventThread(typed::isShowing), "its content shows again"),
			() -> assertEquals("typed", onTheEventThread(typed::getText)),
			() -> assertSame(glassPane, onTheEventThread(dialog::getGlassPane)),
			() -> assertFalse(onTheEventThread(glassPane::isVisible)),
			() -> assertSame(ok, onTheEventThread(() -> dialog.getRootPane().getDefaultButton())),
			() -> assertFalse(onTheEventThread(() -> WindowsBehindTheLock.isCovered(typed))));
	}

	@Test
	@DisplayName("the main window is not covered, its content is the business of the lock")
	void theMainWindow_isNotCovered() throws Exception
	{
		cover();

		assertTrue(onTheEventThread(inTheMainWindow::isShowing));
		assertFalse(onTheEventThread(() -> WindowsBehindTheLock.isCovered(inTheMainWindow)));
	}

	@Test
	@DisplayName("a second window keeps its menu bar to itself until the unlock")
	void aSecondWindowWithAMenuBar_isCoveredWithIt() throws Exception
	{
		JMenuBar menuBar = new JMenuBar();
		JFrame second = onTheEventThread(() -> {
			JFrame frame = new JFrame("second");
			menuBar.add(new JMenu("File"));
			frame.setJMenuBar(menuBar);
			frame.add(new JLabel("text"));
			frame.setBounds(200, 200, 300, 200);
			frame.setVisible(true);
			return frame;
		});

		cover();
		assertFalse(onTheEventThread(menuBar::isShowing), "the menu bar while locked");
		assertTrue(onTheEventThread(() -> unlockButtonOf(second).isShowing()));

		uncover();
		assertTrue(onTheEventThread(menuBar::isShowing), "the menu bar after the unlock");
	}

	@Test
	@DisplayName("a menu that is open is closed")
	void anOpenMenu_isClosed() throws Exception
	{
		JPopupMenu popup = new JPopupMenu();
		SwingUtilities.invokeAndWait(() -> {
			popup.setLightWeightPopupEnabled(false);
			popup.add("copy");
			popup.show(inTheMainWindow, 5, 5);
		});
		assertTrue(onTheEventThread(popup::isShowing), "the menu is open");

		cover();

		assertFalse(onTheEventThread(popup::isShowing), "the menu is closed");
	}

	@Test
	@DisplayName("a window that hangs over another as a popup is taken away")
	void aPopupWindow_isTakenAway() throws Exception
	{
		JWindow popup = onTheEventThread(() -> {
			JWindow window = new JWindow(mainWindow);
			window.setType(Window.Type.POPUP);
			window.add(new JLabel("text"));
			window.setBounds(120, 120, 80, 40);
			window.setVisible(true);
			return window;
		});

		cover();

		assertFalse(onTheEventThread(popup::isShowing));
	}

	@Test
	@DisplayName("a window that was closed before the lock stays closed after the unlock")
	void aWindowThatWasClosed_staysClosed() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> dialog.setVisible(false));

		cover();
		assertFalse(onTheEventThread(() -> WindowsBehindTheLock.isCovered(typed)));
		uncover();

		assertFalse(onTheEventThread(dialog::isShowing));
	}

	@Test
	@DisplayName("a second lock over a covered dialog changes nothing, one unlock gives it back")
	void aSecondLock_changesNothing() throws Exception
	{
		cover();
		cover();
		uncover();

		assertTrue(onTheEventThread(typed::isShowing));
		assertSame(ok, onTheEventThread(() -> dialog.getRootPane().getDefaultButton()));
	}

	@Test
	@DisplayName("closing the vault closes the covered dialogs and no other window")
	void closingTheVault_closesTheCoveredDialogsOnly() throws Exception
	{
		cover();
		JDialog afterTheLock = onTheEventThread(() -> {
			JDialog prompt = new JDialog(mainWindow, "unlock");
			prompt.setBounds(150, 150, 200, 100);
			prompt.setVisible(true);
			return prompt;
		});

		SwingUtilities.invokeAndWait(WindowsBehindTheLock::close);

		assertFalse(onTheEventThread(dialog::isDisplayable), "the covered dialog is closed");
		assertTrue(onTheEventThread(afterTheLock::isShowing), "a dialog opened later is not");
		assertTrue(onTheEventThread(mainWindow::isShowing), "nor is the main window");
	}

	@Test
	@DisplayName("a question that ends while it is covered counts as closed, whatever its pane says")
	void aQuestionThatEndsWhileCovered_countsAsClosed() throws Exception
	{
		JPanel asked = new JPanel();
		AtomicInteger chosen = new AtomicInteger(Integer.MIN_VALUE);
		SwingUtilities.invokeLater(() -> chosen.set(OwnedDialogs.selectedOption(mainWindow, asked,
			JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, "asked", null)));
		awaitShowing(asked);

		cover();
		SwingUtilities.invokeAndWait(() -> paneOf(asked).setValue(JOptionPane.OK_OPTION));
		SwingUtilities.invokeAndWait(() -> {
		});

		assertEquals(JOptionPane.CLOSED_OPTION, chosen.get());
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "closed with the locked vault, true, false", "closed by the user, false, true" })
	@DisplayName("a message counts as closed by the user unless the lock closed it")
	void aMessage_isClosedByTheUserUnlessItWasCovered(final String description,
		final boolean locked, final boolean closedByTheUser) throws Exception
	{
		AtomicReference<Boolean> answered = new AtomicReference<>();
		SwingUtilities.invokeLater(() -> answered.set(OwnedDialogs.tellAndAwaitTheUser(mainWindow,
			"message", "told", JOptionPane.WARNING_MESSAGE)));
		JDialog told = awaitDialog("told");

		if (locked)
		{
			cover();
			SwingUtilities.invokeAndWait(WindowsBehindTheLock::close);
		}
		else
		{
			SwingUtilities.invokeAndWait(told::dispose);
		}
		SwingUtilities.invokeAndWait(() -> {
		});

		assertEquals(closedByTheUser, answered.get(), description);
	}

	private static JDialog awaitDialog(final String title) throws Exception
	{
		for (int attempt = 0; attempt < 100; attempt++)
		{
			Optional<JDialog> dialog = onTheEventThread(() -> Arrays.stream(Window.getWindows())
				.filter(JDialog.class::isInstance).map(JDialog.class::cast)
				.filter(shown -> title.equals(shown.getTitle()) && shown.isShowing()).findFirst());
			if (dialog.isPresent())
			{
				return dialog.get();
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no dialog titled " + title + " opened");
	}

	private static JOptionPane paneOf(final Component inside)
	{
		Container parent = inside.getParent();
		while (!(parent instanceof JOptionPane))
		{
			parent = parent.getParent();
		}
		return (JOptionPane)parent;
	}

	private static void awaitShowing(final Component component) throws Exception
	{
		for (int attempt = 0; attempt < 100; attempt++)
		{
			if (onTheEventThread(component::isShowing))
			{
				return;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the question did not open");
	}
}
