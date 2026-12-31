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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/**
 * What a task of the hardened child leaves behind (mystic-crypt-ui#1447): nothing, and no child is
 * started once it is over
 */
class HardenedChildSessionTest
{

	private static final ChildTask TASK = new ChildTask(List.of("sign-openpgp"),
		Duration.ofMinutes(2));

	@Test
	void aClosedSessionHasDeletedItsWorkDirectoryWithWhatIsInIt() throws IOException
	{
		HardenedChildSession session = HardenedChildSession.open();
		Path workDirectory = session.workDirectory();
		Files.writeString(workDirectory.resolve("hs_err_pid1.log"), "a crash log");
		assertTrue(Files.isDirectory(workDirectory));

		session.close();

		assertFalse(Files.exists(workDirectory), workDirectory + " is still there");
	}

	/** A crash log can hold memory contents, so it is kept off the disk where that is possible */
	@Test
	void theWorkDirectoryIsInMemoryWhereThereIsAFileSystemForIt() throws IOException
	{
		Path sharedMemory = Path.of("/dev/shm");
		boolean inMemory = Files.isDirectory(sharedMemory) && Files.isWritable(sharedMemory);

		try (HardenedChildSession session = HardenedChildSession.open())
		{
			assertEquals(inMemory, session.workDirectory().startsWith(sharedMemory),
				session.workDirectory().toString());
		}
	}

	@Test
	void anInterruptWhileTheChildIsBeingEndedIsStillHeardAfterwards() throws IOException
	{
		HardenedChildSession session = HardenedChildSession.open();
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", 0)
			.thatNeverEndsByItself();
		session.start(TASK, (task, workDirectory) -> child);

		Thread.currentThread().interrupt();
		session.close();

		assertTrue(Thread.interrupted(), "the thread is interrupted no longer");
		assertTrue(child.wasEnded(), "the child was ended");
		assertFalse(Files.exists(session.workDirectory()),
			session.workDirectory() + " is still there");
	}

	/** The application may end between the click and the start of the child */
	@Test
	void anEndedSessionStartsNoChildAnyMore() throws IOException
	{
		AtomicInteger started = new AtomicInteger();
		HardenedChildSession session = HardenedChildSession.open();
		session.close();

		IOException refused = assertThrows(IOException.class,
			() -> session.start(TASK, (task, workDirectory) -> {
				started.incrementAndGet();
				return ScriptedChild.that(ScriptedChild.PROTECTED, "", 0);
			}));

		assertTrue(refused.getMessage().contains("the application is ending"),
			refused.getMessage());
		assertEquals(0, started.get(), "children started");
	}
}
