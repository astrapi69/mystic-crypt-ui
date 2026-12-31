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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * {@link HostDialogs} gives a dialog the window of the component that asks for it (#63); what the
 * lock does to it is in {@link WindowsBehindTheLockTest}
 */
@NeedsADisplay
class HostDialogsTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private JFrame frame;

	/** The dialogs too: one that a test left open would hold the event dispatch thread */
	@AfterEach
	void disposeTheWindows() throws Exception
	{
		SwingUtilities
			.invokeAndWait(() -> Arrays.stream(Window.getWindows()).forEach(Window::dispose));
	}

	@Test
	@DisplayName("the option dialog belongs to the caller's window, returns the option chosen and is disposed then")
	void theOptionDialog_belongsToTheCallersWindow() throws Exception
	{
		JPanel caller = new JPanel();
		SwingUtilities.invokeAndWait(() -> {
			frame = new JFrame("caller");
			frame.add(caller);
			frame.setBounds(100, 100, 400, 300);
			frame.setVisible(true);
		});
		JPanel asked = new JPanel();
		CompletableFuture<Window> opened = new CompletableFuture<>();
		asked.addHierarchyListener(event -> {
			if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && asked.isShowing())
			{
				opened.complete(SwingUtilities.getWindowAncestor(asked));
			}
		});
		FutureTask<Integer> asking = new FutureTask<>(() -> HostDialogs.selectedOption(caller,
			asked, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, "asked", null));
		SwingUtilities.invokeLater(asking);

		Window dialog = opened.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		assertSame(frame, dialog.getOwner(), "the dialog belongs to the caller's window");
		SwingUtilities.invokeAndWait(
			() -> ((JOptionPane)SwingUtilities.getAncestorOfClass(JOptionPane.class, asked))
				.setValue(JOptionPane.OK_OPTION));

		assertEquals(JOptionPane.OK_OPTION, asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
		assertFalse(dialog.isDisplayable(), "the dialog is disposed once it is answered");
	}
}
