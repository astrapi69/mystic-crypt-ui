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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The test plan's TC-0130: every tool window of every shipped plugin is opened from its menu entry
 * and closed again, one after the other in one session, and the application goes on working.
 * <p>
 * The tools open in different ways, a wizard as a dialog, the others as an internal frame. What
 * they have in common is what a user sees: after the click there is a window on the screen that was
 * not there before, and after its close button there is none left. That is what this test waits
 * for, so it needs to know nothing about a tool, and a new plugin or a new entry is measured here
 * by existing.
 */
class EveryPluginToolOpensAndClosesUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The plugin directories that are not installed, each with the reason */
	private static final Map<String, String> NOT_INSTALLED = Map.of("menu-designer-plugin",
		"development tooling, not shipped by the installer (architecture.md)");

	/** The tools the wallet window opens and the Plugins menu has no entry for (#804 A1) */
	private static final List<String> TOOLS_OF_THE_WALLET_WINDOW = List.of("Show a Balance",
		"Show the History", "Send LETH", "Mine a Pun", "Sweep One-Time Payments");

	private static final long TIMEOUT_SECONDS = 15;

	@Test
	@DisplayName("every tool of every shipped plugin opens a window and closes it, all in one session")
	void everyToolOpensAWindowAndClosesIt_inOneSession() throws Exception
	{
		List<String> installed = installEveryPluginRequiringItBuilt(NOT_INSTALLED.keySet());
		File databaseFile = new File(tempHome, "every-tool.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		// a tool puts the frame into the desktop view, where the vault has a window of its own; in
		// that view from the start, the only new window after a click is the tool's
		application.switchToDesktopMode();
		Map<String, Boolean> entriesBefore = PluginMenuEntries.ofTheRunningApplication();
		Map<String, List<JMenuItem>> itemsByPlugin = PluginMenuEntries.clickableItemsByPlugin();
		long withAMenu = installed.stream().filter(PluginMenuEntries::bringsAMenu).count();
		assertEquals(withAMenu, itemsByPlugin.size(),
			"every installed plugin with a menu has its submenu, installed: " + installed
				+ ", submenus: " + itemsByPlugin.keySet());

		Set<String> walked = new LinkedHashSet<>();
		try (StartupWatch watch = StartupWatch.begin())
		{
			itemsByPlugin.forEach((plugin, items) -> {
				assertFalse(items.isEmpty(), "the plugin menu '" + plugin + "' has no entry");
				for (JMenuItem item : items)
				{
					String tool = plugin + " > " + GuiActionRunner.execute(item::getText);
					openAndClose(tool, () -> SwingUtilities.invokeLater(item::doClick));
					walked.add(tool);
				}
			});
			application.openLethenonWallet();
			for (String title : TOOLS_OF_THE_WALLET_WINDOW)
			{
				openAndClose("the wallet window > " + title,
					() -> application.openLethenonTool(title));
				walked.add(title);
			}
			assertEquals(List.of(), watch.uncaught(), "a tool threw while it opened or closed");
		}

		assertEquals(
			itemsByPlugin.values().stream().mapToInt(List::size).sum()
				+ TOOLS_OF_THE_WALLET_WINDOW.size(),
			walked.size(), "every tool was walked once: " + walked);
		assertEquals(entriesBefore, PluginMenuEntries.ofTheRunningApplication(),
			"the Plugins menu offers after the round what it offered before it");
		assertTrue(
			GuiActionRunner.execute(
				() -> MysticCryptApplicationFrame.getInstance().getModelObject().isSignedIn()),
			"the database is still open after the round");
	}

	/**
	 * Opens a tool, closes its window the way its close button does, and asks the application for a
	 * sign of life after each
	 */
	private void openAndClose(final String tool, final Runnable opener)
	{
		List<Object> before = windowsOnScreen();
		opener.run();
		List<Object> opened = awaitNewWindows(tool, before);
		assertEquals(1, opened.size(), tool + " opened one window: " + described(opened));
		requireTheEventThreadAnswers("after " + tool + " opened");

		opened.forEach(EveryPluginToolOpensAndClosesUiTest::pressTheCloseButton);
		requireTheEventThreadAnswers("after " + tool + " was closed");
		robot.waitForIdle();
		assertEquals(described(before), described(windowsOnScreen()),
			tool + " is closed, and it took no other window with it and left none behind");
	}

	/**
	 * The windows that are on the screen now and were not before, waited for until there is one
	 */
	private static List<Object> awaitNewWindows(final String tool, final List<Object> before)
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (System.nanoTime() < deadline)
		{
			List<Object> opened = new ArrayList<>(windowsOnScreen());
			opened.removeAll(before);
			if (!opened.isEmpty())
			{
				return opened;
			}
			UiTestSpeed.windowManagerSettle();
		}
		throw new AssertionError(tool + " opened no window within " + TIMEOUT_SECONDS
			+ " seconds, on the screen: " + described(before));
	}

	/** The windows and dialogs that show, then the visible internal frames on the desktop pane */
	private static List<Object> windowsOnScreen()
	{
		return GuiActionRunner.execute(() -> {
			Stream<Window> windows = Arrays.stream(Window.getWindows())
				.filter(window -> window == MysticCryptApplicationFrame.getInstance()
					|| window instanceof Dialog)
				.filter(Window::isShowing);
			Stream<JInternalFrame> internalFrames = Arrays.stream(MysticCryptApplicationFrame
				.getInstance().getDesktopPanePanel().getDesktopPane().getAllFrames())
				.filter(JInternalFrame::isVisible);
			return Stream.<Object> concat(windows, internalFrames).toList();
		});
	}

	private static void pressTheCloseButton(final Object window)
	{
		GuiActionRunner.execute(() -> {
			if (window instanceof JInternalFrame internalFrame)
			{
				internalFrame.doDefaultCloseAction();
			}
			else
			{
				Window dialog = (Window)window;
				dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING));
			}
		});
	}

	/** Fails when the event thread does not get to a new event, which a user sees as a freeze */
	private static void requireTheEventThreadAnswers(final String when)
	{
		CountDownLatch answered = new CountDownLatch(1);
		SwingUtilities.invokeLater(answered::countDown);
		try
		{
			assertTrue(answered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS),
				"the application does not answer " + when);
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new AssertionError("interrupted while waiting " + when, interrupted);
		}
	}

	private static List<String> described(final List<Object> windows)
	{
		return GuiActionRunner.execute(() -> windows.stream()
			.map(window -> window instanceof JInternalFrame internalFrame
				? "internal frame '" + internalFrame.getTitle() + "'"
				: window instanceof Dialog dialog
					? "dialog '" + dialog.getTitle() + "'"
					: "the main window")
			.sorted().toList());
	}
}
