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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.Robot;
import org.assertj.swing.timing.Pause;

/**
 * File &gt; Save of the installed application, shared by the scenarios that build a database before
 * they do something else with it (#1004): the save is pressed and the file is looked at until it
 * has been rewritten, so the scenario goes on with a database on the disk.
 */
final class SaveSteps
{

	static final String SAVE_ITEM = "global.menu.file.save";

	/** the time the application gets to finish a save before its file is looked at again */
	private static final long SAVE_SETTLE_MILLIS = 1500;

	private SaveSteps()
	{
	}

	/**
	 * Presses File &gt; Save and waits until the database file has been rewritten
	 *
	 * @param robot
	 *            the robot of the scenarios
	 * @param database
	 *            the database file
	 */
	static void save(final Robot robot, final Path database)
	{
		long lengthBefore = sizeOf(database);
		long modifiedBefore = modifiedOf(database);
		JMenuItem save = SwingSteps.enabledMenuItem(robot, SAVE_ITEM);
		SwingUtilities.invokeLater(save::doClick);
		SwingSteps.waitUntil("the database file " + database + " was rewritten",
			() -> sizeOf(database) != lengthBefore || modifiedOf(database) != modifiedBefore);
		Pause.pause(SAVE_SETTLE_MILLIS);
		robot.waitForIdle();
	}

	private static long sizeOf(final Path file)
	{
		try
		{
			return Files.size(file);
		}
		catch (IOException failed)
		{
			throw new UncheckedIOException("the size of " + file + " is not known", failed);
		}
	}

	private static long modifiedOf(final Path file)
	{
		try
		{
			return Files.getLastModifiedTime(file).toMillis();
		}
		catch (IOException failed)
		{
			throw new UncheckedIOException("the modification time of " + file + " is not known",
				failed);
		}
	}
}
