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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ContainerEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The components of the application window are built on the event dispatch thread, where Swing
 * components are created and used, not on the thread that starts the application.
 * <p>
 * Only the sign-in dialog and the look and feel switch ran there before (#1072, #1097): the
 * toolbar, the menus, the entries of the plugins, the desktop and the view of the vault were built
 * by the start thread, while the event thread was already running. AWT reports every component that
 * is put into a container on the thread that puts it there, so the test listens to one start and
 * names what the start thread still did itself.
 */
class TheWindowIsBuiltOnTheEventThreadUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String START_THREAD = WhatWasOnScreen.START_THREAD;

	@Test
	@DisplayName("a start with a vault and a plugin puts every component of the window in place on the event thread")
	void everyComponentOfTheWindow_isPutInPlaceOnTheEventThread() throws IOException
	{
		installPluginRequiringItBuilt(CHECKSUM_ZIP);
		File databaseFile = new File(tempHome, "event-thread-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		List<String> byTheStartThread = new CopyOnWriteArrayList<>();
		List<String> menuItemsOnTheEventThread = new CopyOnWriteArrayList<>();
		AWTEventListener listener = event -> {
			if (event instanceof ContainerEvent added
				&& added.getID() == ContainerEvent.COMPONENT_ADDED)
			{
				if (SwingUtilities.isEventDispatchThread())
				{
					if (added.getChild()instanceof JMenuItem menuItem)
					{
						menuItemsOnTheEventThread.add(String.valueOf(menuItem.getName()));
					}
				}
				else if (START_THREAD.equals(Thread.currentThread().getName())
					&& !isDoneByTheConstructorOfTheFrame())
				{
					byTheStartThread.add(added.getChild().getClass().getSimpleName() + " in "
						+ added.getContainer().getClass().getSimpleName());
				}
			}
		};
		Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.CONTAINER_EVENT_MASK);
		try
		{
			signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
			awaitApplicationInitialized();
		}
		finally
		{
			Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
		}

		assertEquals(List.of(), byTheStartThread,
			byTheStartThread.size() + " components were put in place by the start thread");
		assertTrue(menuItemsOnTheEventThread.contains(MenuId.NEW_DATABASE.propertiesKey()),
			"the listener saw the menu being built: " + menuItemsOnTheEventThread);
	}

	/**
	 * Whether the JDK's {@link JFrame} is just putting its own empty panes together, which it does
	 * in its constructor, before the application adds anything to it
	 */
	private static boolean isDoneByTheConstructorOfTheFrame()
	{
		return StackWalker.getInstance().walk(
			frames -> frames.anyMatch(frame -> frame.getClassName().equals(JFrame.class.getName())
				&& frame.getMethodName().equals("frameInit")));
	}
}
