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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * {@link WorkingCopies} finds the folders the release-key steps work in and their step 9 removes
 * again: {@code release-key-offline}, {@code release-key-ci} and {@code release-key-step9} in the
 * user's home.
 */
class WorkingCopiesTest
{

	@TempDir
	Path userHome;

	@Test
	@DisplayName("a home without any of the folders has no working copy, and the line says so")
	void in_aHomeWithoutThem_findsNone() throws IOException
	{
		Files.createDirectories(userHome.resolve("release-key-notes"));

		List<Path> present = WorkingCopies.in(userHome);

		assertEquals(List.of(), present);
		assertEquals("No working folder of the release-key steps is in " + userHome,
			WorkingCopies.describe(present, userHome));
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "release-key-offline", "release-key-ci", "release-key-step9" })
	@DisplayName("each working folder of the release-key steps is found by its name")
	void in_findsEachWorkingFolder(final String folderName) throws IOException
	{
		Path folder = Files.createDirectories(userHome.resolve(folderName));

		List<Path> present = WorkingCopies.in(userHome);

		assertEquals(List.of(folder), present);
		assertEquals(
			"Still on this machine, for step 9 of the release-key steps to remove: " + folder,
			WorkingCopies.describe(present, userHome));
	}

	@Test
	@DisplayName("all three are named in the order the release-key steps make them")
	void in_namesAllThree() throws IOException
	{
		Path stepNine = Files.createDirectories(userHome.resolve("release-key-step9"));
		Path continuousIntegration = Files.createDirectories(userHome.resolve("release-key-ci"));
		Path offline = Files.createDirectories(userHome.resolve("release-key-offline"));

		List<Path> present = WorkingCopies.in(userHome);

		assertEquals(List.of(offline, continuousIntegration, stepNine), present);
		assertEquals(
			"Still on this machine, for step 9 of the release-key steps to remove: " + offline
				+ ", " + continuousIntegration + ", " + stepNine,
			WorkingCopies.describe(present, userHome));
	}

	@Test
	@DisplayName("a file that only carries the name is not a working folder")
	void in_aFileOfThatName_isNoWorkingFolder() throws IOException
	{
		Files.writeString(userHome.resolve("release-key-ci"), "not a folder");

		assertEquals(List.of(), WorkingCopies.in(userHome));
	}
}
