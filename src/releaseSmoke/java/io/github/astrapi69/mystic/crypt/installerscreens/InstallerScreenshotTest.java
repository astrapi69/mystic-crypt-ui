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
package io.github.astrapi69.mystic.crypt.installerscreens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.installerscreens.agent.ScreenLanguage;

/**
 * Starts an installer in its graphical mode in a throwaway home, lets the screenshot agent walk it
 * through every page it shows on Linux and takes a picture of each one, so the installer can be
 * compared before and after a change. The pages come from {@code install.xml}; the run fails when
 * one did not appear, when fewer were captured than expected, or when a picture is missing, empty
 * or blank. The display is the build's own Xvfb with a window manager, which the Test task gets
 * from the own-display plugin.
 */
class InstallerScreenshotTest
{

	private static final long INSTALLER_MINUTES = 25;
	private static final long QUIT_SECONDS = 60;

	@TempDir
	Path home;

	@Test
	void everyPageOfTheInstallerIsCaptured() throws Exception
	{
		Path installer = Path.of(required("mystic.crypt.ui.installer.screens.installer"));
		Path installXml = Path.of(required("mystic.crypt.ui.installer.screens.install.xml"));
		Path agent = Path.of(required("mystic.crypt.ui.installer.screens.agent"));
		Path out = Path.of(required("mystic.crypt.ui.installer.screens.out"));
		ScreenLanguage language = ScreenLanguage
			.of(System.getProperty("mystic.crypt.ui.installer.screens.language", "eng").strip());
		List<String> expected = InstallerPages.expectedFileNames(installXml, language);
		prepare(out, expected);
		Path log = home.resolve("installer.log");
		Process installerProcess = start(installer, agent, out, log, language);
		try
		{
			boolean ended = installerProcess.waitFor(INSTALLER_MINUTES, TimeUnit.MINUTES);
			if (!ended)
			{
				installerProcess.destroyForcibly().waitFor();
			}
			keep(log, out);
			checkReport(out, expected);
			assertTrue(ended, "the installer did not end within " + INSTALLER_MINUTES + " minutes");
			assertEquals(0, installerProcess.exitValue(),
				"the installer's exit code, its log is installer.log in " + out);
		}
		finally
		{
			installerProcess.destroyForcibly();
		}
	}

	private void checkReport(final Path out, final List<String> expected) throws IOException
	{
		List<String> lines = Files.readAllLines(out.resolve("pages.txt"), StandardCharsets.UTF_8);
		assertFalse(lines.stream().anyMatch(line -> line.startsWith("FAILED ")),
			"the agent reported a failure: " + lines);
		String difference = InstallerPages.difference(expected, lines);
		assertEquals("", difference);
		for (String fileName : expected)
		{
			assertEquals("", PngCheck.problemOf(out.resolve(fileName)));
		}
	}

	private Process start(final Path installer, final Path agent, final Path out, final Path log,
		final ScreenLanguage language) throws IOException
	{
		Path temporary = Files.createDirectories(home.resolve("tmp"));
		Path target = home.resolve("app/mystic-crypt-ui");
		return new ProcessBuilder(javaOfThisJvm(), "-Duser.home=" + home,
			"-Djava.io.tmpdir=" + temporary, "-Dinstaller.screens.plan=" + out.resolve("plan.txt"),
			"-Dinstaller.screens.out=" + out, "-Dinstaller.screens.target=" + target,
			"-Dinstaller.screens.language=" + language.iso3(), "-javaagent:" + agent, "-jar",
			installer.toString()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
	}

	private static void prepare(final Path out, final List<String> expected) throws IOException
	{
		if (Files.exists(out))
		{
			try (Stream<Path> tree = Files.walk(out))
			{
				for (Path path : (Iterable<Path>)tree.sorted(Comparator.reverseOrder())::iterator)
				{
					Files.delete(path);
				}
			}
		}
		Files.createDirectories(out);
		Files.write(out.resolve("plan.txt"), expected, StandardCharsets.UTF_8);
	}

	private static void keep(final Path log, final Path out) throws IOException
	{
		if (Files.exists(log))
		{
			Files.copy(log, out.resolve("installer.log"));
		}
		Path report = out.resolve("pages.txt");
		if (!Files.exists(report))
		{
			Files.createFile(report);
		}
	}

	private static String javaOfThisJvm()
	{
		return ProcessHandle.current().info().command().orElseThrow(() -> new IllegalStateException(
			"the command of this JVM is not known, so no java to start the installer with"));
	}

	private static String required(final String property)
	{
		String value = System.getProperty(property, "");
		assertTrue(!value.isBlank(),
			"the build gives " + property + "; run the task installerScreenshotTest");
		return value;
	}
}
