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
package io.github.astrapi69.mystic.crypt.hardened;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.stream.Stream;

import lombok.extern.java.Log;

/**
 * What one task of the hardened child must not leave behind: the child itself and its work
 * directory (mystic-crypt-ui#1447). Both are gone once this is closed, and also when the
 * application ends before that, since a child that runs on would write a signature or a key nobody
 * waits for any more
 */
@Log
final class HardenedChildSession implements AutoCloseable
{

	/** How long a child that was ended may take to be gone */
	private static final Duration ENDING_TIMEOUT = Duration.ofSeconds(10);

	/** Where the work directory goes when there is a file system in memory */
	private static final Path SHARED_MEMORY = Path.of("/dev/shm");

	/** Why no child is started any more */
	private static final String APPLICATION_ENDS = "the application is ending, so it starts no "
		+ "protected process any more";

	private final Path workDirectory;

	private final Thread endsWithTheApplication = new Thread(this::end, "hardened-child-end");

	private Process child;

	private boolean ended;

	private HardenedChildSession(final Path workDirectory)
	{
		this.workDirectory = workDirectory;
	}

	/**
	 * Makes the work directory, which only this user can enter
	 *
	 * @return the session, without a child yet
	 * @throws IOException
	 *             if the directory could not be made or the application is ending
	 */
	static HardenedChildSession open() throws IOException
	{
		HardenedChildSession session = new HardenedChildSession(newWorkDirectory());
		try
		{
			Runtime.getRuntime().addShutdownHook(session.endsWithTheApplication);
		}
		catch (IllegalStateException applicationEnds)
		{
			session.end();
			throw new IOException(APPLICATION_ENDS, applicationEnds);
		}
		return session;
	}

	/**
	 * A directory only this user can enter, for the child's error output and a crash log, in memory
	 * where there is a file system for it, since a crash log can hold memory contents
	 */
	private static Path newWorkDirectory() throws IOException
	{
		String prefix = "mystic-crypt-child-";
		if (Files.isDirectory(SHARED_MEMORY) && Files.isWritable(SHARED_MEMORY))
		{
			return Files.createTempDirectory(SHARED_MEMORY, prefix);
		}
		return Files.createTempDirectory(prefix);
	}

	/**
	 * Starts the child of this session
	 *
	 * @param task
	 *            what the child is asked to do
	 * @param childStart
	 *            starts the child
	 * @return the started child
	 * @throws IOException
	 *             if it could not be started or the application is ending
	 */
	synchronized Process start(final ChildTask task, final HardenedChild.ChildStart childStart)
		throws IOException
	{
		if (ended)
		{
			throw new IOException(APPLICATION_ENDS);
		}
		child = childStart.start(task, workDirectory);
		return child;
	}

	/**
	 * The directory for the child's error output and a crash log
	 *
	 * @return the directory
	 */
	Path workDirectory()
	{
		return workDirectory;
	}

	/**
	 * Ends the child if it still runs and deletes the work directory. What goes wrong here is
	 * logged and never thrown: the child has given its answer, and what it has written stays
	 * written
	 */
	@Override
	public void close()
	{
		end();
		try
		{
			Runtime.getRuntime().removeShutdownHook(endsWithTheApplication);
		}
		catch (IllegalStateException applicationEnds)
		{
			log.log(Level.FINE, "the application is ending, so its hook stays", applicationEnds);
		}
	}

	private synchronized void end()
	{
		if (ended)
		{
			return;
		}
		ended = true;
		endTheChild();
		deleteTheWorkDirectory();
	}

	/**
	 * Waits for the ended child, so it no longer holds a file of the work directory open when that
	 * is deleted, which Windows would refuse
	 */
	private void endTheChild()
	{
		if (child == null)
		{
			return;
		}
		try
		{
			if (!child.destroyForcibly().waitFor(ENDING_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS))
			{
				log.warning("the hardened child still runs " + ENDING_TIMEOUT.toSeconds()
					+ " seconds after it was ended");
			}
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
		}
	}

	private void deleteTheWorkDirectory()
	{
		try (Stream<Path> paths = Files.walk(workDirectory))
		{
			for (Path path : paths.sorted(Comparator.reverseOrder()).toList())
			{
				Files.delete(path);
			}
		}
		catch (IOException | UncheckedIOException notDeleted)
		{
			log.log(Level.WARNING,
				"the work directory " + workDirectory + " of the hardened child was not deleted",
				notDeleted);
		}
	}
}
