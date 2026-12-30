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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * The version of a plugin stands in one place, {@code plugin.version} in its
 * {@code plugin.properties} (#1614). It used to stand in four, and a new version in one of them
 * broke the build of the installer or left a zip whose name and descriptor disagree.
 * <p>
 * Here the files are read: no plugin build and no element of {@code install.xml} writes a version
 * out. {@code gradle/plugin-version.gradle}, which hands the version to the builds, runs in a small
 * build of its own. That the zips really built say the same is
 * {@code BuiltPluginZipsCarryTheirVersionTest}'s, and the list {@code make} takes for signing and
 * for the SBOM is tested in {@code scripts/shipped_plugin_zips_test.py}.
 */
class PluginVersionStandsInOnePlaceTest
{

	private static final Path PLUGINS = Path.of("plugins");

	/** How a plugin build takes its version */
	private static final String VERSION_OF_THE_DESCRIPTOR = "version = pluginVersionOf(projectDir)";

	/** An element of install.xml that packs a single file, its source and its target */
	private static final Pattern PACKED_FILE = Pattern
		.compile("<singlefile\\s+src=\"([^\"]*)\"\\s+target=\"([^\"]*)\"");

	/** Where the zips are built, up to the file name, which starts with the plugin's */
	private static final Pattern BUILT_ZIP = Pattern
		.compile("\\.\\./plugins/([a-z0-9-]+-plugin)/build/plugin-dist/(.*)");

	/** Where the installer lays the zips down, up to the file name */
	private static final String PLUGINS_DIRECTORY = "${USER_HOME}/.config/mystic-crypt-ui/plugins/";

	@Test
	@DisplayName("every plugin build takes its version from the plugin's descriptor and writes none of its own")
	void everyPluginBuild_takesItsVersionFromTheDescriptor() throws IOException
	{
		List<String> otherwise = new ArrayList<>();
		List<Path> builds = pluginBuilds();
		for (Path build : builds)
		{
			List<String> versions = Files.readAllLines(build).stream()
				.filter(line -> line.matches("\\s*(project\\.)?version\\s*=.*")).toList();
			if (!versions.equals(List.of(VERSION_OF_THE_DESCRIPTOR)))
			{
				otherwise.add(build + ": " + versions);
			}
		}

		assertFalse(builds.isEmpty(), "no plugin build found, so nothing was checked");
		assertTrue(otherwise.isEmpty(),
			builds.size() + " plugin builds, of which these do not take "
				+ "their version from plugin.properties: " + otherwise);
	}

	@Test
	@DisplayName("the installer packs every plugin zip and its signature by the version of the plugin's descriptor")
	void theInstaller_namesEveryZipAndItsSignature_byThePlaceholderOfItsVersion() throws IOException
	{
		List<String> packed = new ArrayList<>();
		List<String> expected = new ArrayList<>();
		String installXml = Files.readString(Path.of("src/main/izpack/install.xml"));
		Matcher files = PACKED_FILE.matcher(installXml);
		while (files.find())
		{
			Matcher zip = BUILT_ZIP.matcher(files.group(1));
			if (zip.matches())
			{
				String plugin = zip.group(1);
				String name = plugin + "-@{" + plugin + ".version}.zip";
				expected.add(packed.size() % 2 == 0 ? name : name + ".asc");
				packed.add(zip.group(2));
				assertEquals(PLUGINS_DIRECTORY + zip.group(2), files.group(2),
					"the installer lays the file down under the name it was built with");
			}
		}

		assertFalse(packed.isEmpty(), "install.xml packs no plugin zip, so nothing was checked");
		assertEquals(expected, packed, "each zip, then its signature");
		assertFalse(Pattern.compile("-plugin-\\d").matcher(installXml).find(),
			"install.xml writes the version of a plugin out");
	}

	@Test
	@Timeout(value = 5, unit = TimeUnit.MINUTES)
	@DisplayName("a new version in the descriptor names the next zip, and the zip of the version before goes with its signature")
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "starts the shell script gradlew, which Windows does not start (#1111)")
	void aNewVersion_namesTheNextZip_andTheEarlierZipGoes(@TempDir Path plugin) throws Exception
	{
		writeAPluginBuild(plugin);
		declareTheVersion(plugin, "1.0.0");
		Run first = build(plugin, "pluginZip");
		assertEquals(0, first.exit(), first.output());
		Path distribution = plugin.resolve("build/plugin-dist");
		assertEquals(Set.of("demo-plugin-1.0.0.zip"), namesIn(distribution));
		Files.writeString(distribution.resolve("demo-plugin-1.0.0.zip.asc"), "no signature");
		Files.writeString(distribution.resolve("notes.txt"), "not a zip");

		declareTheVersion(plugin, "1.1.0");
		Run second = build(plugin, "pluginZip");

		assertEquals(0, second.exit(), second.output());
		assertEquals(Set.of("demo-plugin-1.1.0.zip", "notes.txt"), namesIn(distribution));
	}

	@Test
	@Timeout(value = 5, unit = TimeUnit.MINUTES)
	@DisplayName("a descriptor whose version is not MAJOR.MINOR.PATCH stops the build and names the file")
	@DisabledOnOs(value = OS.WINDOWS, disabledReason = "starts the shell script gradlew, which Windows does not start (#1111)")
	void aVersionOfAnotherForm_stopsTheBuild(@TempDir Path plugin) throws Exception
	{
		writeAPluginBuild(plugin);
		declareTheVersion(plugin, "1.1");

		Run run = build(plugin, "pluginZip");

		assertNotEquals(0, run.exit(), run.output());
		assertTrue(run.output().contains("plugin.version is '1.1', not MAJOR.MINOR.PATCH"),
			run.output());
		assertTrue(run.output().contains("plugin.properties"), run.output());
	}

	private static List<Path> pluginBuilds() throws IOException
	{
		try (Stream<Path> directories = Files.list(PLUGINS))
		{
			return directories.map(directory -> directory.resolve("build.gradle"))
				.filter(Files::isRegularFile).sorted().toList();
		}
	}

	/** A build that takes its version and packs its zip as a plugin build does, and nothing else */
	private static void writeAPluginBuild(final Path plugin) throws IOException
	{
		Files.writeString(plugin.resolve("settings.gradle"), "rootProject.name = 'demo-plugin'\n");
		String script = Path.of("gradle/plugin-version.gradle").toAbsolutePath().toString();
		Files.writeString(plugin.resolve("build.gradle"), """
			plugins {
			    id 'base'
			}
			apply from: '%s'
			%s
			tasks.register('pluginZip', Zip) {
			    archiveFileName = "demo-plugin-${version}.zip"
			    destinationDirectory = layout.buildDirectory.dir("plugin-dist")
			    from("src/main/resources")
			}
			""".formatted(script, VERSION_OF_THE_DESCRIPTOR));
	}

	private static void declareTheVersion(final Path plugin, final String version)
		throws IOException
	{
		Path resources = Files.createDirectories(plugin.resolve("src/main/resources"));
		Files.writeString(resources.resolve("plugin.properties"),
			"plugin.id=demo-plugin\nplugin.version=" + version + "\n");
	}

	private static Set<String> namesIn(final Path directory) throws IOException
	{
		try (Stream<Path> files = Files.list(directory))
		{
			return files.map(file -> file.getFileName().toString()).collect(Collectors.toSet());
		}
	}

	/** Runs the small build, which resolves nothing, offline and without leaving a daemon behind */
	private static Run build(final Path plugin, final String task) throws Exception
	{
		Process process = new ProcessBuilder(new File("gradlew").getAbsolutePath(), "--no-daemon",
			"-p", plugin.toString(), "--offline", "--no-configuration-cache", "--console=plain",
			task).redirectErrorStream(true).start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue(process.waitFor(2, TimeUnit.MINUTES), "the build did not finish: " + output);
		return new Run(process.exitValue(), output);
	}

	private record Run(int exit, String output) {
	}
}
