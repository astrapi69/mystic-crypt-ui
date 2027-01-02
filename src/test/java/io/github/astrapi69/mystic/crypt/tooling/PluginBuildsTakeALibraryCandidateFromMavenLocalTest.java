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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * A plugin build checks a family library candidate that is only published locally when it is asked
 * to with {@code -PuseMavenLocal}, and otherwise takes nothing from the local repository but the
 * host (#508, #475).
 * <p>
 * {@code make bump-check} is the pre-check before a crypt-data or mystic-crypt release, and the
 * plugins depend on those libraries directly, so a breaking change shows there first (#480). Its
 * point is to run before the candidate is on Central, where a version can never be replaced. The
 * plugin builds took only the host from the local repository, with or without the switch, so the
 * check could not see the candidate at the one moment it mattered.
 * <p>
 * The test runs a real plugin build against a local repository of its own
 * ({@code -Dmaven.repo.local}) that holds a made-up version of mystic-crypt, which exists nowhere
 * else, and asks the build to resolve it. Offline, so the answer can only come from that
 * repository. Every plugin takes its repositories from the same file, which the last test pins, so
 * one plugin build stands for all of them.
 * <p>
 * Every plugin build checks the SHA-256 of what it resolves against its own
 * {@code gradle/verification-metadata.xml} (#1109), which knows no candidate. The switch is
 * therefore used the way {@code docs/development.md} gives it, with Gradle's option that reports a
 * mismatch instead of stopping at it; without that option the check refuses the candidate.
 */
class PluginBuildsTakeALibraryCandidateFromMavenLocalTest
{

	/** A version of the library that exists only in the test's own local repository */
	private static final String CANDIDATE = "io.github.astrapi69:mystic-crypt:0.0.1-candidate508";

	/** The plugin build the test runs; any would do, they share their repositories */
	private static final String PLUGIN = "plugins/checksum-plugin";

	/** What the init script prints for the resolved candidate */
	private static final String RESOLVED = "RESOLVED ";

	/** The line every plugin build takes its repositories from */
	private static final String PLUGIN_APPLIES_REPOSITORIES = "apply from: '../../gradle/plugin-repositories.gradle'";

	/** The switch that lets a plugin build take a library from the local repository */
	private static final String USE_MAVEN_LOCAL = "-PuseMavenLocal";

	/**
	 * Gradle's option that reports what the verification file does not know instead of stopping at
	 * it, given with the switch in {@code docs/development.md}
	 */
	private static final List<String> LENIENT_VERIFICATION = List.of("--dependency-verification",
		"lenient");

	/** How many online builds may be needed before the plugin build can be configured offline */
	private static final int MOST_ONLINE_BUILDS = 3;

	/** Set once the plugin build could be configured offline in this JVM */
	private static boolean pluginBuildIsWarm;

	@Test
	@Timeout(value = 5, unit = TimeUnit.MINUTES)
	@DisplayName("with -PuseMavenLocal, a plugin build resolves a library candidate from the local repository")
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "starts the shell script gradlew, which Windows does not start (#1111)")
	void withTheSwitchTheCandidateComesFromTheLocalRepository(@TempDir File directory)
		throws Exception
	{
		File localRepository = localRepositoryWithTheCandidate(directory);

		List<String> options = new ArrayList<>(List.of(USE_MAVEN_LOCAL));
		options.addAll(LENIENT_VERIFICATION);
		Run run = resolveTheCandidate(directory, localRepository, options);

		assertEquals(0, run.exit(), run.output());
		String resolved = run.resolvedFile();
		assertNotNull(resolved, "the build printed no resolved file: " + run.output());
		assertTrue(resolved.startsWith(localRepository.getAbsolutePath()),
			"the candidate came from " + resolved + ", not from the local repository "
				+ localRepository);
	}

	@Test
	@Timeout(value = 5, unit = TimeUnit.MINUTES)
	@DisplayName("with -PuseMavenLocal and the strict check, a plugin build refuses a candidate its verification file does not know (#1109)")
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "starts the shell script gradlew, which Windows does not start (#1111)")
	void withTheSwitchAloneTheVerificationRefusesTheCandidate(@TempDir File directory)
		throws Exception
	{
		File localRepository = localRepositoryWithTheCandidate(directory);

		Run run = resolveTheCandidate(directory, localRepository, List.of(USE_MAVEN_LOCAL));

		assertNotEquals(0, run.exit(), "the candidate must not pass unchecked: " + run.output());
		assertFalse(run.output().contains(RESOLVED), run.output());
		assertTrue(run.output().contains("Dependency verification failed"),
			"the failure is the verification's: " + run.output());
		assertTrue(run.output().contains("mystic-crypt-0.0.1-candidate508"),
			"the verification refused the candidate, not something else the build resolves: "
				+ run.output());
	}

	@Test
	@Timeout(value = 5, unit = TimeUnit.MINUTES)
	@DisplayName("without the switch, the local repository gives a plugin build the host only, never a library (#475)")
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "starts the shell script gradlew, which Windows does not start (#1111)")
	void withoutTheSwitchTheLocalRepositoryGivesNoLibrary(@TempDir File directory) throws Exception
	{
		File localRepository = localRepositoryWithTheCandidate(directory);

		Run run = resolveTheCandidate(directory, localRepository, List.of());

		assertNotEquals(0, run.exit(), "the candidate must not resolve: " + run.output());
		assertFalse(run.output().contains(RESOLVED), run.output());
		assertTrue(run.output().contains("io.github.astrapi69:mystic-crypt:0.0.1-candidate508"),
			"the failure names what could not be found: " + run.output());
	}

	@Test
	@DisplayName("every plugin build takes its repositories from the one shared file, so one plugin stands for all")
	void everyPluginBuildAppliesTheSharedRepositories() throws IOException
	{
		File[] plugins = new File("plugins").listFiles(File::isDirectory);
		assertNotNull(plugins, "the plugins directory is where it was");
		List<String> missing = new ArrayList<>();
		int builds = 0;
		for (File plugin : plugins)
		{
			File buildFile = new File(plugin, "build.gradle");
			if (!buildFile.isFile())
			{
				continue;
			}
			builds++;
			String build = Files.readString(buildFile.toPath(), StandardCharsets.UTF_8);
			if (!build.contains(PLUGIN_APPLIES_REPOSITORIES) || build.contains("mavenLocal {")
				|| build.contains("mavenLocal()"))
			{
				missing.add(plugin.getName());
			}
		}

		assertTrue(builds > 0, "no plugin build found - an empty set is not a clean result");
		assertTrue(missing.isEmpty(), builds
			+ " plugin builds; without the shared repositories, or with a mavenLocal of their own: "
			+ missing);
	}

	/**
	 * A local repository in Maven's layout holding the made-up candidate: a pom and an empty jar,
	 * which is all resolution looks at
	 */
	private static File localRepositoryWithTheCandidate(File directory) throws IOException
	{
		File localRepository = new File(directory, "m2");
		File version = new File(localRepository,
			"io/github/astrapi69/mystic-crypt/0.0.1-candidate508");
		assertTrue(version.mkdirs());
		Files.writeString(new File(version, "mystic-crypt-0.0.1-candidate508.pom").toPath(),
			"<project xmlns=\"http://maven.apache.org/POM/4.0.0\"><modelVersion>4.0.0</modelVersion>"
				+ "<groupId>io.github.astrapi69</groupId><artifactId>mystic-crypt</artifactId>"
				+ "<version>0.0.1-candidate508</version></project>",
			StandardCharsets.UTF_8);
		Files.write(new File(version, "mystic-crypt-0.0.1-candidate508.jar").toPath(), new byte[0]);
		return localRepository;
	}

	/**
	 * Runs the plugin build with an init script that resolves the candidate against the build's own
	 * repositories, offline, with the test's local repository and the given options
	 */
	private static Run resolveTheCandidate(File directory, File localRepository,
		List<String> options) throws Exception
	{
		warmUpThePluginBuildOnline();
		File initScript = new File(directory, "resolve-candidate.init.gradle");
		Files.writeString(initScript.toPath(), "allprojects {\n"
			+ "    tasks.register('resolveCandidate') {\n"
			+ "        def candidate = configurations.detachedConfiguration(dependencies.create('"
			+ CANDIDATE + "'))\n" + "        candidate.transitive = false\n"
			+ "        doLast { println '" + RESOLVED + "' + candidate.singleFile }\n" + "    }\n"
			+ "}\n", StandardCharsets.UTF_8);
		List<String> command = new ArrayList<>(
			// --no-daemon: the outer build's daemon is busy running this test, and a daemon of the
			// plugin build's own would stay idle for hours after it (#580)
			List.of(new File("gradlew").getAbsolutePath(), "--no-daemon", "-p", PLUGIN, "--offline",
				"--no-configuration-cache", "--console=plain", "-I", initScript.getAbsolutePath(),
				"-Dmaven.repo.local=" + localRepository.getAbsolutePath()));
		command.addAll(options);
		command.add("resolveCandidate");
		return run(command, "the plugin build did not finish: ");
	}

	/**
	 * Lets the plugin build resolve its own Gradle plugins with the network until it can be
	 * configured offline. The test's builds are offline, and an offline build does not always
	 * accept the Gradle plugins an online build has left in the Gradle home: with an empty Gradle
	 * home, as on a runner without a cache, the first online build of the plugin passed, the
	 * offline build after it failed on the verification of three POMs of slf4j, although they and
	 * their signatures lay there, and passed after a second online build (#1700). So the offline
	 * build itself says whether the Gradle home is warm. Where the plugin builds ran online before,
	 * as in this repository's Java CI, nothing goes to the network.
	 */
	private static synchronized void warmUpThePluginBuildOnline() throws Exception
	{
		if (pluginBuildIsWarm)
		{
			return;
		}
		Run offline = configureThePluginBuild("--offline");
		for (int onlineBuilds = 0; offline.exit() != 0
			&& onlineBuilds < MOST_ONLINE_BUILDS; onlineBuilds++)
		{
			Run online = configureThePluginBuild();
			assertEquals(0, online.exit(),
				"the online warm-up of the plugin build: " + online.output());
			offline = configureThePluginBuild("--offline");
		}
		assertEquals(0, offline.exit(), "the plugin build cannot be configured offline after "
			+ MOST_ONLINE_BUILDS + " online builds: " + offline.output());
		pluginBuildIsWarm = true;
	}

	/** Runs the plugin build's task help, which resolves nothing but the build's Gradle plugins */
	private static Run configureThePluginBuild(String... options) throws Exception
	{
		List<String> command = new ArrayList<>(List.of(new File("gradlew").getAbsolutePath(),
			"--no-daemon", "-p", PLUGIN, "--no-configuration-cache", "--console=plain"));
		command.addAll(List.of(options));
		command.add("help");
		return run(command, "the build that configures the plugin did not finish: ");
	}

	private static Run run(List<String> command, String whenItHangs) throws Exception
	{
		Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue(process.waitFor(4, TimeUnit.MINUTES), whenItHangs + output);
		return new Run(process.exitValue(), output);
	}

	private record Run(int exit, String output) {

		/** The file the init script printed for the candidate, or null */
		String resolvedFile()
		{
			return output.lines().filter(line -> line.startsWith(RESOLVED))
				.map(line -> line.substring(RESOLVED.length()).trim()).findFirst().orElse(null);
		}
	}
}
