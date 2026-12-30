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

import java.awt.Dialog;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The end of a test closes the dialogs it left open, and only then the code that showed each of
 * them goes on. The application writes into its home there, as after the notice about refused
 * plugins, so the home is deleted only once that code is done
 */
class TheTeardownWaitsForClosedDialogsUiTest extends AbstractUiTest
{

	private static final String OUTER = "the dialog below";

	private static final String INNER = "the dialog on top";

	/** What the code behind each dialog found when it went on: whether the test's home was there */
	private static final BlockingQueue<String> FOUND = new LinkedBlockingQueue<>();

	@Test
	@DisplayName("the home of a test is still there when the code behind a dialog the teardown closes goes on")
	void aTestEndsWithTwoDialogsOpen()
	{
		SwingUtilities.invokeLater(() -> {
			JFrame owner = new JFrame("owner");
			SwingUtilities.invokeLater(() -> showAndThenLookForTheHome(owner, INNER));
			showAndThenLookForTheHome(owner, OUTER);
		});
		WindowFinder.findDialog(new GenericTypeMatcher<Dialog>(Dialog.class)
		{
			@Override
			protected boolean isMatching(final Dialog dialog)
			{
				return INNER.equals(dialog.getTitle()) && dialog.isShowing();
			}
		}).withTimeout(15, TimeUnit.SECONDS).using(robot);
	}

	private void showAndThenLookForTheHome(final JFrame owner, final String title)
	{
		JDialog dialog = new JDialog(owner, title, true);
		dialog.setSize(300, 200);
		dialog.setVisible(true);
		// as long as a slow disk takes the application to write its file
		Pause.pause(Duration.ofMillis(300).toMillis());
		FOUND.add(title + ": " + (tempHome.isDirectory() ? "home there" : "home gone"));
	}

	@AfterAll
	static void theCodeBehindBothDialogsFoundTheHome() throws InterruptedException
	{
		assertEquals(INNER + ": home there", FOUND.poll(10, TimeUnit.SECONDS));
		assertEquals(OUTER + ": home there", FOUND.poll(10, TimeUnit.SECONDS));
	}
}
