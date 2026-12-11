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
package io.github.astrapi69.mystic.crypt.smoke;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The release smoke against an installed release (#1004): the installer of a published release is
 * installed unattended into a throwaway home, the application is started with the start line of the
 * desktop entry the installer wrote, and the smoke agent, given through {@code JAVA_TOOL_OPTIONS},
 * drives it from inside its JVM and writes what it saw. This test judges those lines and the exit
 * code.
 * <p>
 * {@code -Duser.home} goes to both JVMs, the installer's and the application's: Java takes the home
 * from the password database, not from {@code $HOME}, and the throwaway home is the whole point.
 * The application runs on the display of this test task, which it inherits.
 */
class ReleaseSmokeTest
{

	private static final String DESKTOP_ENTRY = ".local/share/applications/mystic-crypt-ui.desktop";
	private static final long INSTALL_MINUTES = 5;
	private static final long RUN_MINUTES = 6;

	@Test
	@DisplayName("TC-0150 and TC-0151: the release installs unattended, starts from its installed launcher with the "
		+ "sign-in dialog, Help > Info names its version, and File > Exit ends it")
	void theInstalledReleaseStartsNamesItsVersionAndEnds(@TempDir final Path home)
		throws IOException, InterruptedException
	{
		String version = required("mystic.crypt.ui.release.smoke.version");
		Path installer = Path.of(required("mystic.crypt.ui.release.smoke.installer"));
		Path agent = Path.of(required("mystic.crypt.ui.release.smoke.agent"));

		install(installer, home);
		List<String> startLine = DesktopEntry.startLine(home.resolve(DESKTOP_ENTRY));
		Path results = home.resolve("release-smoke-results.txt");
		Process application = start(startLine, home, agent, results);
		boolean ended = application.waitFor(RUN_MINUTES, TimeUnit.MINUTES);
		if (!ended)
		{
			application.destroyForcibly().waitFor();
		}
		List<String> lines = Files.exists(results)
			? Files.readAllLines(results, StandardCharsets.UTF_8)
			: List.of();
		String evidence = "agent lines " + lines + "\napplication output:\n"
			+ logOf(home, "application.log");

		assertAll(
			() -> assertTrue(ended,
				"the application did not end within " + RUN_MINUTES + " minutes\n" + evidence),
			() -> assertEquals(0, ended ? application.exitValue() : -1, "exit code\n" + evidence),
			() -> assertEquals(List.of("SEEN S0 the dialog \"Enter your credentials\"",
				"SEEN S1 Version " + version, "END File > Exit"), lines, evidence));
	}

	private static void install(final Path installer, final Path home)
		throws IOException, InterruptedException
	{
		Path options = home.resolve("install.options");
		Files.writeString(options, "INSTALL_PATH=" + home.resolve("app/mystic-crypt-ui") + "\n",
			StandardCharsets.UTF_8);
		Process install = new ProcessBuilder(javaOfThisJvm(), "-Duser.home=" + home, "-jar",
			installer.toString(), "-options", options.toString()).redirectErrorStream(true)
				.redirectOutput(home.resolve("install.log").toFile()).start();
		boolean ended = install.waitFor(INSTALL_MINUTES, TimeUnit.MINUTES);
		if (!ended)
		{
			install.destroyForcibly().waitFor();
		}
		String log = logOf(home, "install.log");
		assertTrue(ended,
			"the installer did not end within " + INSTALL_MINUTES + " minutes\n" + log);
		assertEquals(0, install.exitValue(), "the installer's exit code\n" + log);
	}

	private static Process start(final List<String> startLine, final Path home, final Path agent,
		final Path results) throws IOException
	{
		String toolOptions = "-Duser.home=" + home + " -javaagent:" + agent + "=" + results;
		assertTrue(!toolOptions.contains("\""),
			"JAVA_TOOL_OPTIONS takes no quotes: " + toolOptions);
		assertEquals(3, toolOptions.split(" ").length,
			"a path with a space would split JAVA_TOOL_OPTIONS: " + toolOptions);
		ProcessBuilder builder = new ProcessBuilder(startLine).redirectErrorStream(true)
			.redirectOutput(home.resolve("application.log").toFile());
		builder.environment().put("JAVA_TOOL_OPTIONS", toolOptions);
		return builder.start();
	}

	private static String javaOfThisJvm()
	{
		return ProcessHandle.current().info().command().orElseThrow(() -> new IllegalStateException(
			"the command of this JVM is not known, so no java to install with"));
	}

	private static String required(final String property)
	{
		String value = System.getProperty(property, "");
		assertTrue(!value.isBlank(),
			"the build gives " + property + "; run the task releaseSmokeTest");
		return value;
	}

	private static String logOf(final Path home, final String name) throws IOException
	{
		Path log = home.resolve(name);
		return Files.exists(log)
			? Files.readString(log, StandardCharsets.UTF_8)
			: "(no " + name + ")";
	}
}
