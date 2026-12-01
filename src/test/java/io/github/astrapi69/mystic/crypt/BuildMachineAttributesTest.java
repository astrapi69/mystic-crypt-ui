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
package io.github.astrapi69.mystic.crypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.BuildMachineAttributes.MachineAttribute;
import io.github.astrapi69.mystic.crypt.BuildMachineAttributes.UnchangedForeignJar;

/**
 * {@link BuildMachineAttributes} against archives made here: what it reports of a manifest that
 * names the building machine, at the top of an archive, below a directory, and in a jar the archive
 * carries, and which jar it leaves unread: a foreign one the build packs unchanged, named by the
 * checksum Maven Central publishes for it (#920). The end-to-end suite holds the archives of a real
 * build to the same class.
 */
class BuildMachineAttributesTest
{

	private static final String NAMES_NO_MACHINE = "Manifest-Version: 1.0\r\nBuild-Jdk-Spec: 25\r\n\r\n";

	private static final String NAMES_THE_JDK = "Manifest-Version: 1.0\r\nBuild-Jdk: 25.0.5\r\n\r\n";

	@TempDir
	Path directory;

	/** A zip of the given entries, name to content, in their order */
	private static byte[] zipOf(final Map<String, byte[]> entries) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes))
		{
			for (Map.Entry<String, byte[]> entry : entries.entrySet())
			{
				zip.putNextEntry(new ZipEntry(entry.getKey()));
				zip.write(entry.getValue());
				zip.closeEntry();
			}
		}
		return bytes.toByteArray();
	}

	private static byte[] jarWithManifest(final String manifest) throws IOException
	{
		return zipOf(Map.of(BuildMachineAttributes.MANIFEST_ENTRY,
			manifest.getBytes(StandardCharsets.UTF_8)));
	}

	private Path archiveOf(final Map<String, byte[]> entries) throws IOException
	{
		Path archive = directory.resolve("built.zip");
		Files.write(archive, zipOf(entries));
		return archive;
	}

	@Test
	@DisplayName("an archive whose manifests name no machine reports nothing")
	void anArchiveThatNamesNoMachine_reportsNothing() throws IOException
	{
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put(BuildMachineAttributes.MANIFEST_ENTRY,
			NAMES_NO_MACHINE.getBytes(StandardCharsets.UTF_8));
		entries.put("lib/foreign-1.0.jar", jarWithManifest(NAMES_NO_MACHINE));

		assertEquals(List.of(), BuildMachineAttributes.in(archiveOf(entries)));
	}

	@Test
	@DisplayName("the archive's own manifest that names the JDK is reported with its place")
	void theArchivesOwnManifest_isReported() throws IOException
	{
		Path archive = archiveOf(Map.of(BuildMachineAttributes.MANIFEST_ENTRY,
			NAMES_THE_JDK.getBytes(StandardCharsets.UTF_8)));

		assertEquals(List.of(new MachineAttribute("META-INF/MANIFEST.MF", "Build-Jdk", "25.0.5")),
			BuildMachineAttributes.in(archive));
	}

	@Test
	@DisplayName("a manifest below a directory is read, as pf4j reads a plugin's under classes/")
	void aManifestBelowADirectory_isReported() throws IOException
	{
		Path archive = archiveOf(
			Map.of("classes/META-INF/MANIFEST.MF", NAMES_THE_JDK.getBytes(StandardCharsets.UTF_8)));

		assertEquals(
			List.of(new MachineAttribute("classes/META-INF/MANIFEST.MF", "Build-Jdk", "25.0.5")),
			BuildMachineAttributes.in(archive));
	}

	@Test
	@DisplayName("a jar the archive carries is read too, and its place names the jar")
	void aJarInsideTheArchive_isReported() throws IOException
	{
		Path archive = archiveOf(Map.of("lib/foreign-1.0.jar", jarWithManifest(NAMES_THE_JDK)));

		assertEquals(List.of(new MachineAttribute("lib/foreign-1.0.jar!META-INF/MANIFEST.MF",
			"Build-Jdk", "25.0.5")), BuildMachineAttributes.in(archive));
	}

	@Test
	@DisplayName("every attribute that names the machine or the moment is reported, each once")
	void everyMachineAttribute_isReported() throws IOException
	{
		StringBuilder manifest = new StringBuilder("Manifest-Version: 1.0\r\n");
		for (String name : BuildMachineAttributes.NAMES)
		{
			manifest.append(name).append(": value of ").append(name).append("\r\n");
		}
		manifest.append("\r\n");
		Path archive = archiveOf(Map.of(BuildMachineAttributes.MANIFEST_ENTRY,
			manifest.toString().getBytes(StandardCharsets.UTF_8)));

		assertEquals(BuildMachineAttributes.NAMES.stream()
			.map(name -> new MachineAttribute("META-INF/MANIFEST.MF", name, "value of " + name))
			.toList(), BuildMachineAttributes.in(archive));
	}

	/** The SHA-256 of the bytes as lower case hex, computed here and not by the class under test */
	private static String sha256Of(final byte[] bytes)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException missing)
		{
			throw new IllegalStateException("this Java runtime has no SHA-256", missing);
		}
	}

	@Test
	@DisplayName("a foreign jar the list names by its checksum is not read, whatever its author's build wrote")
	void anUnchangedForeignJar_isNotReported() throws IOException
	{
		byte[] foreignJar = jarWithManifest(NAMES_THE_JDK);
		Path archive = archiveOf(Map.of("lib/foreign-1.0.jar", foreignJar));

		assertEquals(List.of(), BuildMachineAttributes.in(archive,
			List.of(new UnchangedForeignJar("org.example:foreign:1.0", sha256Of(foreignJar)))));
	}

	@Test
	@DisplayName("a listed jar whose bytes are not the published ones is read like every other")
	void aChangedForeignJar_isReported() throws IOException
	{
		byte[] publishedJar = jarWithManifest(NAMES_THE_JDK);
		byte[] changedJar = jarWithManifest(
			"Manifest-Version: 1.0\r\nBuild-Jdk: 25.0.5\r\nRepacked-By: somebody\r\n\r\n");
		Path archive = archiveOf(Map.of("lib/foreign-1.0.jar", changedJar));

		assertEquals(
			List.of(new MachineAttribute("lib/foreign-1.0.jar!META-INF/MANIFEST.MF", "Build-Jdk",
				"25.0.5")),
			BuildMachineAttributes.in(archive, List
				.of(new UnchangedForeignJar("org.example:foreign:1.0", sha256Of(publishedJar)))));
	}

	@Test
	@DisplayName("a jar the list does not name is read like every other")
	void anUnknownForeignJar_isReported() throws IOException
	{
		byte[] listedJar = jarWithManifest("Manifest-Version: 1.0\r\nBuild-Jdk: 16.0.1\r\n\r\n");
		Path archive = archiveOf(Map.of("lib/unknown-2.0.jar", jarWithManifest(NAMES_THE_JDK)));

		assertEquals(
			List.of(new MachineAttribute("lib/unknown-2.0.jar!META-INF/MANIFEST.MF", "Build-Jdk",
				"25.0.5")),
			BuildMachineAttributes.in(archive,
				List.of(new UnchangedForeignJar("org.example:foreign:1.0", sha256Of(listedJar)))));
	}

	@Test
	@DisplayName("the exemption is the foreign jar's alone: the archive's own manifest next to it is still reported")
	void theArchivesOwnManifest_isReported_nextToAnUnchangedForeignJar() throws IOException
	{
		byte[] foreignJar = jarWithManifest("Manifest-Version: 1.0\r\nBuild-Jdk: 16.0.1\r\n\r\n");
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put(BuildMachineAttributes.MANIFEST_ENTRY,
			NAMES_THE_JDK.getBytes(StandardCharsets.UTF_8));
		entries.put("lib/foreign-1.0.jar", foreignJar);

		assertEquals(List.of(new MachineAttribute("META-INF/MANIFEST.MF", "Build-Jdk", "25.0.5")),
			BuildMachineAttributes.in(archiveOf(entries),
				List.of(new UnchangedForeignJar("org.example:foreign:1.0", sha256Of(foreignJar)))));
	}

	/** A checksum the list must not take, with what is wrong with it */
	record RefusedChecksum(String name, String sha256) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<RefusedChecksum> refusedChecksums()
	{
		String published = sha256Of("abc".getBytes(StandardCharsets.UTF_8));
		return Stream.of(new RefusedChecksum("an empty checksum", ""),
			new RefusedChecksum("63 digits, one short", published.substring(1)),
			new RefusedChecksum("65 digits, one long", published + "0"),
			new RefusedChecksum("upper case digits", published.toUpperCase(Locale.ROOT)),
			new RefusedChecksum("a letter that is no hex digit", "g" + published.substring(1)),
			new RefusedChecksum("40 digits, the length of the SHA-1 Maven Central also publishes",
				published.substring(0, 40)),
			new RefusedChecksum("a blank in front of 63 digits", " " + published.substring(1)));
	}

	@ParameterizedTest(name = "{0} is refused where the list is written")
	@MethodSource("refusedChecksums")
	void aChecksumThatIsNoSha256_isRefused(final RefusedChecksum refused)
	{
		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> new UnchangedForeignJar("org.example:foreign:1.0", refused.sha256()));

		assertTrue(
			refusal.getMessage().contains("org.example:foreign:1.0")
				&& refusal.getMessage().contains("'" + refused.sha256() + "'"),
			"the refusal names the jar and the checksum it was given: " + refusal.getMessage());
	}
}
