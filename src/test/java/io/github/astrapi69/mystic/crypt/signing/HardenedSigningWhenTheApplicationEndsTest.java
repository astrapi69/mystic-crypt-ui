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
package io.github.astrapi69.mystic.crypt.signing;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * An application that is closed while it signs takes the child with it (mystic-crypt-ui#1447):
 * otherwise a child nobody sees any more writes a signature later, and its work directory stays
 */
class HardenedSigningWhenTheApplicationEndsTest
{

	@TempDir
	Path directory;

	@Test
	void theChildAndItsWorkDirectoryAreGoneOnceTheApplicationHasEnded()
		throws IOException, InterruptedException
	{
		Process application = SigningApplication
			.startOf(SigningApplication.class, directory.toString()).inheritIO().start();
		boolean ended = application.waitFor(1, TimeUnit.MINUTES);
		application.destroyForcibly().waitFor();
		assertTrue(ended, "the application did not end within a minute");
		assertEquals(0, application.exitValue());

		List<String> signing = Files.readAllLines(directory.resolve(SigningApplication.SIGNING),
			StandardCharsets.UTF_8);
		Optional<ProcessHandle> child = ProcessHandle.of(Long.parseLong(signing.getFirst()));
		boolean childRuns = child.isPresent() && child.get().isAlive();
		Path workDirectory = Path.of(signing.getLast());
		boolean workDirectoryExists = Files.exists(workDirectory);
		child.ifPresent(ProcessHandle::destroyForcibly);
		Files.deleteIfExists(workDirectory);

		assertAll(
			() -> assertFalse(childRuns, "the child signs on after the application has ended"),
			() -> assertFalse(workDirectoryExists, workDirectory + " is still there"));
	}
}
