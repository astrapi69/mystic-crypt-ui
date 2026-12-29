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
package io.github.astrapi69.mystic.crypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.BuildMachineAttributes.UnchangedForeignJar;

/**
 * What the build packs depends on the sources alone, not on the machine that packed it (#920,
 * RL-116): no manifest in the application's jars or in a plugin's zip names the building JDK's
 * patch level, the operating system or the moment of the build. The JDK is named once, as the
 * feature release in {@code Build-Jdk-Spec}, the attribute Maven writes for the same reason; which
 * JDK builds a release is {@code .sdkmanrc}'s to say.
 * <p>
 * Every manifest is read, including those of the jars an archive carries, so a plugin that one day
 * packs a jar of its own is held to the same rule; {@link BuildMachineAttributes} does the reading.
 * The one exception is a foreign jar packed unchanged, which {@link #UNCHANGED_FOREIGN_JARS} names.
 * The archives are the ones the build just made: the two jars of the host by the paths the build
 * hands in, the plugins' zips from {@code make plugins}. One that is missing fails the test rather
 * than leaving nothing to check.
 */
class BuiltArchivesNameNoBuildMachineTest
{

	/** Where the internal plugins are, one directory each */
	private static final Path PLUGINS = Path.of("plugins");

	/**
	 * The foreign jars a built archive carries unchanged, each with the SHA-256 of the file Maven
	 * Central publishes under its coordinates. Such a jar is not held to the rule: its manifest is
	 * its author's build's, and its bytes are the same in every build of ours, so nothing in it
	 * makes two of our builds differ. A jar that was changed, or that this list does not name, is
	 * read like every other (the maintainer's decision of 2026-11-28, #920).
	 * <p>
	 * An entry arrives with the change that packs the jar and leaves with it. Its checksum is taken
	 * from Maven Central, never from the jar the build packed, which is the one being judged:
	 *
	 * <pre>
	 * curl -fsSL https://repo1.maven.org/maven2/GROUP/AS/PATH/ARTIFACT/VERSION/ARTIFACT-VERSION.jar | sha256sum
	 * </pre>
	 */
	private static final List<UnchangedForeignJar> UNCHANGED_FOREIGN_JARS = List.of(
		new UnchangedForeignJar("io.nayuki:qrcodegen:1.8.0",
			"1d1aef3caea19387e7dd8034835054bab83db57a02b69cfc6dbc849746f0be21"),
		new UnchangedForeignJar("org.xerial:sqlite-jdbc:3.55.0.0",
			"e3c658125a6faf6399baa84bb4418c739f4eab8266be9648c0c1a0df97ec2c0f"));

	/** An archive the build made, with what it is */
	record BuiltArchive(String description, Path path) {
		@Override
		public String toString()
		{
			return description;
		}
	}

	@Test
	@DisplayName("the application jars name their JDK only as the feature release in Build-Jdk-Spec")
	void theApplicationJars_nameTheJdkOnlyAsTheFeatureRelease() throws IOException
	{
		for (BuiltArchive archive : hostJars().toList())
		{
			Attributes main = mainManifestOf(archive).getMainAttributes();

			String jdkSpec = main.getValue("Build-Jdk-Spec");
			assertTrue(jdkSpec != null && jdkSpec.matches("\\d+"), archive + ": Build-Jdk-Spec is '"
				+ jdkSpec + "', not a feature release such as 25 (#920)");
		}
	}

	@Test
	@DisplayName("the javadoc jar is written in English whatever language the building machine has")
	void theJavadocJar_isEnglish_whateverTheBuildingMachinesLanguage() throws IOException
	{
		Path jar = builtJar("mystic.crypt.ui.built.javadoc.jar");

		try (ZipFile archive = new ZipFile(jar.toFile()))
		{
			ZipEntry index = archive.getEntry("index.html");
			assertTrue(index != null, jar + " has no index.html");
			String page = new String(archive.getInputStream(index).readAllBytes(),
				StandardCharsets.UTF_8);
			assertTrue(page.contains("<html lang=\"en\">"),
				jar + " is not written in English, so two builds of the same commit on machines "
					+ "of different languages differ (#920, RL-116)");
		}
	}

	@ParameterizedTest(name = "{0} names no build machine and no build time")
	@MethodSource("builtArchives")
	void aBuiltArchive_namesNoBuildMachineAndNoBuildTime(final BuiltArchive archive)
		throws IOException
	{
		assertEquals(List.of(), BuildMachineAttributes.in(archive.path(), UNCHANGED_FOREIGN_JARS),
			archive + " names the machine or the moment of its build, so two builds of the "
				+ "same commit differ (#920, RL-116). A foreign jar the build packs unchanged is "
				+ "exempt once UNCHANGED_FOREIGN_JARS names it with the SHA-256 Maven Central "
				+ "publishes for it");
	}

	static Stream<BuiltArchive> builtArchives() throws IOException
	{
		return Stream.concat(hostJars(), pluginZips());
	}

	/**
	 * The application's jar and the all-dependencies jar the installer packs, by the paths the
	 * build hands in (gradle/testing.gradle)
	 */
	private static Stream<BuiltArchive> hostJars()
	{
		return Stream.of(
			new BuiltArchive("the application jar", builtJar("mystic.crypt.ui.built.jar")),
			new BuiltArchive("the all-dependencies jar",
				builtJar("mystic.crypt.ui.built.all.jar")));
	}

	private static Path builtJar(final String property)
	{
		String path = System.getProperty(property, "");
		if (path.isBlank())
		{
			fail("the build hands in no " + property + " (gradle/testing.gradle): "
				+ "without it there is no jar to check");
		}
		Path jar = Path.of(path);
		if (!Files.isRegularFile(jar))
		{
			fail(property + " is " + jar + ", which is not built");
		}
		return jar;
	}

	/**
	 * One zip per internal plugin, every plugin directory with a build of its own: a missing zip is
	 * a failure, not a smaller set
	 */
	private static Stream<BuiltArchive> pluginZips() throws IOException
	{
		List<BuiltArchive> zips = new ArrayList<>();
		List<String> missing = new ArrayList<>();
		try (Stream<Path> directories = Files.list(PLUGINS))
		{
			for (Path plugin : directories
				.filter(directory -> Files.isRegularFile(directory.resolve("build.gradle")))
				.sorted().toList())
			{
				List<Path> built = zipsIn(plugin.resolve("build/plugin-dist"));
				if (built.size() == 1)
				{
					zips.add(new BuiltArchive("the zip of " + plugin.getFileName(), built.get(0)));
				}
				else
				{
					missing.add(plugin.getFileName() + " (" + built.size() + " zips)");
				}
			}
		}
		if (!missing.isEmpty() || zips.isEmpty())
		{
			fail("not exactly one built zip for " + (zips.isEmpty() ? "any plugin" : missing)
				+ ". Run 'make plugins': a plugin whose zip is missing is a plugin nothing checks");
		}
		return zips.stream();
	}

	private static List<Path> zipsIn(final Path distribution) throws IOException
	{
		if (!Files.isDirectory(distribution))
		{
			return List.of();
		}
		try (Stream<Path> files = Files.list(distribution))
		{
			return files.filter(file -> file.getFileName().toString().endsWith(".zip")).toList();
		}
	}

	private static Manifest mainManifestOf(final BuiltArchive archive) throws IOException
	{
		return BuildMachineAttributes.manifestsIn(archive.path()).stream()
			.filter(manifest -> manifest.location().equals(BuildMachineAttributes.MANIFEST_ENTRY))
			.findFirst()
			.orElseGet(() -> fail(archive + " carries no " + BuildMachineAttributes.MANIFEST_ENTRY))
			.manifest();
	}
}
