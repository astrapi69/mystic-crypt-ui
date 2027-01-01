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
package io.github.astrapi69.mystic.crypt.smoke;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Writer;
import java.lang.module.ModuleDescriptor.Version;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.smoke.agent.SmokePlan;

/**
 * A release installed unattended into a throwaway home (#1004), and the starts of it. The installer
 * is run with {@code -Duser.home} and an options file that holds only {@code INSTALL_PATH}; the
 * application is started with the start line of the desktop entry the installer wrote, unchanged,
 * and the smoke agent given through {@code JAVA_TOOL_OPTIONS}. {@code -Duser.home} goes to both
 * JVMs: Java takes the home from the password database, not from {@code $HOME}.
 * <p>
 * A second installer run over the same home is the upgrade of #998: the options file names the same
 * installation directory, and the profile in the home stays where it is.
 */
final class InstalledApplication
{

	static final String END_LINE = "END File > Exit";

	private static final String DESKTOP_ENTRY = ".local/share/applications/mystic-crypt-ui.desktop";
	private static final String SHIPPED_PLUGINS = "app/mystic-crypt-ui/plugins";
	private static final String UNPACKED_PLUGINS = ".cache/mystic-crypt-ui/plugins";

	/**
	 * The first release that has its plugins in its installation; a patch release of 8.20 is built
	 * from 8.20 and puts them into the profile of the user who runs the installer, as 8.20 does
	 */
	private static final Version FIRST_WITH_THE_PLUGINS_IN_THE_INSTALLATION = Version.parse("8.21");

	private static final long INSTALL_MINUTES = 5;
	private static final long RUN_MINUTES = 8;

	private final Path work;
	private final List<String> startLine;

	private InstalledApplication(final Path work, final List<String> startLine)
	{
		this.work = work;
		this.startLine = startLine;
	}

	/**
	 * Installs a release into a home and reads the start line of the desktop entry it wrote
	 *
	 * @param installer
	 *            the installer of the release
	 * @param home
	 *            the throwaway home, which also holds the files of the starts
	 * @param label
	 *            names the installer's files in the home: the options and the log
	 * @return the installed application
	 * @throws IOException
	 *             when a file cannot be written or read
	 * @throws InterruptedException
	 *             when the wait for the installer is interrupted
	 */
	static InstalledApplication install(final Path installer, final Path home, final String label)
		throws IOException, InterruptedException
	{
		Path options = home.resolve("install-" + label + ".options");
		Path logFile = home.resolve("install-" + label + ".log");
		Files.writeString(options, "INSTALL_PATH=" + home.resolve("app/mystic-crypt-ui") + "\n",
			StandardCharsets.UTF_8);
		Process install = new ProcessBuilder(javaOfThisJvm(), "-Duser.home=" + home, "-jar",
			installer.toString(), "-options", options.toString()).redirectErrorStream(true)
				.redirectOutput(logFile.toFile()).start();
		boolean ended = install.waitFor(INSTALL_MINUTES, TimeUnit.MINUTES);
		if (!ended)
		{
			install.destroyForcibly().waitFor();
		}
		String log = contentOf(logFile);
		assertTrue(ended,
			"the installer did not end within " + INSTALL_MINUTES + " minutes\n" + log);
		assertEquals(0, install.exitValue(), "the installer's exit code\n" + log);
		return new InstalledApplication(home, DesktopEntry.startLine(home.resolve(DESKTOP_ENTRY)));
	}

	/**
	 * One start of the application, run to its end. While it runs, {@link WindowManagerClock} keeps
	 * the window manager's time current, without which a start can come up with no window active
	 *
	 * @param name
	 *            names the plan, the results and the log of the start in the work directory
	 * @param plan
	 *            what the agent is to do
	 * @param userHome
	 *            the home of the application's JVM, whose profile the start uses
	 * @return what the start wrote, how it ended, what it printed
	 * @throws IOException
	 *             when a file cannot be written or read
	 * @throws InterruptedException
	 *             when the wait for the application is interrupted
	 */
	Run run(final String name, final Properties plan, final Path userHome)
		throws IOException, InterruptedException
	{
		Path planFile = work.resolve("release-smoke-plan-" + name + ".properties");
		try (Writer writer = Files.newBufferedWriter(planFile, StandardCharsets.UTF_8))
		{
			plan.store(writer, null);
		}
		Path results = work.resolve("release-smoke-results-" + name + ".txt");
		Path log = work.resolve("application-" + name + ".log");
		try (WindowManagerClock _ = WindowManagerClock.start())
		{
			Process application = start(planFile, results, log, userHome);
			boolean ended = application.waitFor(RUN_MINUTES, TimeUnit.MINUTES);
			if (!ended)
			{
				application.destroyForcibly().waitFor();
			}
			List<String> lines = Files.exists(results)
				? Files.readAllLines(results, StandardCharsets.UTF_8)
				: List.of();
			return new Run(ended, ended ? application.exitValue() : -1, lines, contentOf(log));
		}
	}

	/**
	 * The plugins a release ships in its installation directory (#1612): none before 8.21, and some
	 * from 8.21 on, so a folder that is missing there fails and is not read as empty
	 *
	 * @param home
	 *            the home the release was installed into
	 * @param version
	 *            the version of the release
	 * @return the names of the plugin zips without {@code .zip}, in name order
	 * @throws IOException
	 *             when the folder cannot be listed
	 */
	static List<String> pluginsShippedIn(final Path home, final String version) throws IOException
	{
		List<String> names = namesIn(home.resolve(SHIPPED_PLUGINS)).stream()
			.filter(name -> name.endsWith(".zip"))
			.map(name -> name.substring(0, name.length() - ".zip".length())).toList();
		assertEquals(shipsItsPlugins(version), !names.isEmpty(),
			"whether release " + version + " ships plugins in " + SHIPPED_PLUGINS + ": " + names);
		return names;
	}

	/**
	 * Puts a plugin zip of an older version and its signature where an installation has its
	 * plugins, as the release before leaves them there when a plugin has a new version (#1614)
	 *
	 * @param home
	 *            the home the release is installed into
	 * @return the two files
	 * @throws IOException
	 *             when a file cannot be written
	 */
	static List<Path> leaveAnOlderPluginZipIn(final Path home) throws IOException
	{
		Path folder = Files.createDirectories(home.resolve(SHIPPED_PLUGINS));
		return List.of(
			Files.writeString(folder.resolve("checksum-plugin-0.0.1.zip"), "an older version"),
			Files.writeString(folder.resolve("checksum-plugin-0.0.1.zip.asc"), "its signature"));
	}

	/**
	 * Whether a release ships its plugins in its installation directory (#1612)
	 *
	 * @param version
	 *            the version of the release
	 * @return false before 8.21, for the patch releases of 8.20 too
	 */
	static boolean shipsItsPlugins(final String version)
	{
		return Version.parse(version).compareTo(FIRST_WITH_THE_PLUGINS_IN_THE_INSTALLATION) >= 0;
	}

	/**
	 * The shipped plugins a start has checked and unpacked for a user: a zip whose signature the
	 * application does not trust is not unpacked
	 *
	 * @param userHome
	 *            the home of the application's JVM
	 * @return the names of the plugin directories, in name order
	 * @throws IOException
	 *             when the folder cannot be listed
	 */
	static List<String> pluginsUnpackedFor(final Path userHome) throws IOException
	{
		Path cache = userHome.resolve(UNPACKED_PLUGINS);
		return namesIn(cache).stream().filter(name -> Files.isDirectory(cache.resolve(name)))
			.toList();
	}

	private static List<String> namesIn(final Path folder) throws IOException
	{
		if (!Files.isDirectory(folder))
		{
			return List.of();
		}
		try (Stream<Path> entries = Files.list(folder))
		{
			return entries.map(entry -> entry.getFileName().toString()).sorted().toList();
		}
	}

	private Process start(final Path planFile, final Path results, final Path log,
		final Path userHome) throws IOException
	{
		Path agent = Path.of(required("mystic.crypt.ui.release.smoke.agent"));
		List<String> toolOptions = List.of("-Duser.home=" + userHome,
			"-D" + SmokePlan.PROPERTY + "=" + planFile, "-javaagent:" + agent + "=" + results);
		toolOptions.forEach(option -> assertTrue(!option.contains(" ") && !option.contains("\""),
			"JAVA_TOOL_OPTIONS splits at a space and takes no quotes: " + option));
		ProcessBuilder builder = new ProcessBuilder(startLine).redirectErrorStream(true)
			.redirectOutput(log.toFile());
		builder.environment().put("JAVA_TOOL_OPTIONS", String.join(" ", toolOptions));
		return builder.start();
	}

	private static String javaOfThisJvm()
	{
		return ProcessHandle.current().info().command().orElseThrow(() -> new IllegalStateException(
			"the command of this JVM is not known, so no java to install with"));
	}

	static String required(final String property)
	{
		String value = System.getProperty(property, "");
		assertTrue(!value.isBlank(),
			"the build gives " + property + "; run the task releaseSmokeTest");
		return value;
	}

	static String contentOf(final Path log) throws IOException
	{
		return Files.exists(log)
			? Files.readString(log, StandardCharsets.UTF_8)
			: "(no " + log.getFileName() + ")";
	}

	/** One start of the installed application: what it wrote, how it ended, what it printed */
	static final class Run
	{
		final boolean ended;
		final int exitCode;
		final List<String> lines;
		final String log;

		private Run(final boolean ended, final int exitCode, final List<String> lines,
			final String log)
		{
			this.ended = ended;
			this.exitCode = exitCode;
			this.lines = lines;
			this.log = log;
		}

		/** The lines of one scenario, without their {@code SEEN <scenario> } */
		List<String> seen(final String scenario)
		{
			String prefix = "SEEN " + scenario + " ";
			return lines.stream().filter(line -> line.startsWith(prefix))
				.map(line -> line.substring(prefix.length())).toList();
		}

		void assertEnded()
		{
			assertAll(
				() -> assertTrue(ended,
					"the application did not end within " + RUN_MINUTES + " minutes\n"
						+ evidence()),
				() -> assertEquals(0, ended ? exitCode : -1, "exit code\n" + evidence()),
				() -> assertEquals(END_LINE,
					lines.isEmpty() ? "(no line)" : lines.get(lines.size() - 1),
					"the last line the agent wrote\n" + evidence()),
				() -> assertTrue(lines.stream().noneMatch(line -> line.startsWith("FAIL ")),
					"a scenario failed\n" + evidence()));
		}

		String evidence()
		{
			return "agent lines " + lines + "\napplication output:\n" + log;
		}
	}
}
