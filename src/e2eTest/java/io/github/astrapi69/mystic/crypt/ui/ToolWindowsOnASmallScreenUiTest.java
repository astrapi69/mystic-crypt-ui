/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * Which windows behind the items of the Plugins menu are larger than the desktop of a small laptop,
 * 1366x768 without the 40 pixels of a panel, so that a part of them is out of reach (#1427). The
 * plugins are installed from their built zips; the menu designer is development tooling the
 * installer does not ship.
 */
class ToolWindowsOnASmallScreenUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@Test
	@DisplayName("as of today, at least four tool windows are larger than the desktop on a screen of 1366x768, in English")
	void fourWindowsAtLeastAreLargerThanTheDesktop_whenTheScreenIsSmall() throws Exception
	{
		installEveryPluginRequiringItBuilt(Set.of("menu-designer-plugin"));
		File databaseFile = new File(tempHome, "tool-windows.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		signInWithExistingDatabase(databaseFile, MASTER_PASSWORD).showMainFrame();
		EveryToolWindow.showOnASmallScreen(robot);

		Map<String, List<String>> defects = EveryToolWindow.outOfReach(robot);

		assertFalse(defects.isEmpty(), "the Plugins menu offers tools to open");
		Map<String, List<String>> outOfReach = new LinkedHashMap<>(defects);
		outOfReach.values().removeIf(List::isEmpty);
		assertTrue(
			outOfReach.keySet().containsAll(
				Set.of("Key Encapsulation > Key Exchange", "Key Generation > Key Generation",
					"Obfuscation > Simple Obfuscation", "Obfuscation > Operated Obfuscation")),
			"out of reach: " + outOfReach + ", windows opened: " + defects.keySet());
	}

	@Test
	@DisplayName("as of today, the tab key reaches a control nobody sees")
	void theTabKey_leavesTheViewAlone_whenTheControlItReachesIsBelowTheEdge() throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "tab-key.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
		EveryToolWindow.showOnASmallScreen(robot);
		application.openPluginTool("Operated Obfuscation", "Operated Obfuscation");
		JInternalFrame window = application.requireInternalFrame("Operated Obfuscation");
		awaitFocusIn(window, null);
		JComponent first = GuiActionRunner.execute(ToolWindowsOnASmallScreenUiTest::focusOwner);
		assertFalse(GuiActionRunner.execute(first::getVisibleRect).isEmpty(),
			"the first control is in view as the window opens");

		robot.pressKey(KeyEvent.VK_SHIFT);
		robot.pressAndReleaseKeys(KeyEvent.VK_TAB);
		robot.releaseKey(KeyEvent.VK_SHIFT);

		awaitFocusIn(window, first);
		JComponent last = GuiActionRunner.execute(ToolWindowsOnASmallScreenUiTest::focusOwner);
		robot.waitForIdle();
		assertTrue(GuiActionRunner.execute(() -> last.getVisibleRect().height < last.getHeight()),
			"the last control has the focus and is not wholly in view");
		assertFalse(GuiActionRunner.execute(first::getVisibleRect).isEmpty(), "nothing moved");
	}

	private static void awaitFocusIn(final JInternalFrame window, final JComponent notThisOne)
	{
		Pause.pause(new Condition("a control of the window has the focus")
		{
			@Override
			public boolean test()
			{
				JComponent owner = GuiActionRunner
					.execute(ToolWindowsOnASmallScreenUiTest::focusOwner);
				return owner != null && owner != notThisOne
					&& SwingUtilities.isDescendingFrom(owner, window);
			}
		}, 10_000);
	}

	private static JComponent focusOwner()
	{
		return KeyboardFocusManager.getCurrentKeyboardFocusManager()
			.getFocusOwner()instanceof JComponent owner ? owner : null;
	}
}
