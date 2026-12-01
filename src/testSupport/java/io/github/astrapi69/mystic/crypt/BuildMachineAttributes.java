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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.jar.Attributes;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Reads an archive the build made for the manifest attributes that name the machine or the moment
 * of the build, the ones that make two builds of the same commit differ (#920, RL-116). Every
 * manifest of the archive is read, wherever it stands in it, and every manifest of every jar the
 * archive carries.
 * <p>
 * It is test support, shared by the suites: the end-to-end suite holds the archives of a real build
 * to it, the unit suite holds it to archives it makes itself.
 */
public final class BuildMachineAttributes
{

	/** The attributes that make two builds of the same commit differ */
	public static final List<String> NAMES = List.of("Build-Jdk", "Build-OS", "Build-Timestamp",
		"Build-Date", "Build-Time", "Bnd-LastModified");

	/** Where a jar keeps its manifest */
	public static final String MANIFEST_ENTRY = "META-INF/MANIFEST.MF";

	private BuildMachineAttributes()
	{
	}

	/**
	 * A manifest found inside an archive, with where it was found
	 *
	 * @param location
	 *            the path of the manifest inside the archive, a jar inside it named with a trailing
	 *            {@code !}
	 * @param manifest
	 *            the manifest
	 */
	public record FoundManifest(String location, Manifest manifest) {
	}

	/**
	 * An attribute of a manifest that names the machine or the moment of the build
	 *
	 * @param location
	 *            where the manifest stands inside the archive
	 * @param name
	 *            the name of the attribute
	 * @param value
	 *            its value
	 */
	public record MachineAttribute(String location, String name, String value) {
		@Override
		public String toString()
		{
			return location + ": " + name + ": " + value;
		}
	}

	/**
	 * Every attribute of {@link #NAMES} in every manifest of the archive
	 *
	 * @param archive
	 *            a jar or a zip
	 * @return the attributes found, in the order of the archive; empty when it names no machine
	 * @throws IOException
	 *             when the archive cannot be read
	 */
	public static List<MachineAttribute> in(final Path archive) throws IOException
	{
		List<MachineAttribute> found = new ArrayList<>();
		for (FoundManifest manifest : manifestsIn(archive))
		{
			Attributes main = manifest.manifest().getMainAttributes();
			for (String attribute : NAMES)
			{
				String value = main.getValue(attribute);
				if (value != null)
				{
					found.add(new MachineAttribute(manifest.location(), attribute, value));
				}
			}
		}
		return found;
	}

	/**
	 * Every manifest of the archive, wherever it stands in it, and of every jar inside it
	 *
	 * @param archive
	 *            a jar or a zip
	 * @return the manifests, each with its place
	 * @throws IOException
	 *             when the archive cannot be read
	 */
	public static List<FoundManifest> manifestsIn(final Path archive) throws IOException
	{
		List<FoundManifest> found = new ArrayList<>();
		try (InputStream in = Files.newInputStream(archive))
		{
			collectManifests(in, "", found);
		}
		return found;
	}

	private static void collectManifests(final InputStream archive, final String prefix,
		final List<FoundManifest> found) throws IOException
	{
		ZipInputStream entries = new ZipInputStream(archive);
		for (ZipEntry entry = entries.getNextEntry(); entry != null; entry = entries.getNextEntry())
		{
			String name = entry.getName();
			// a manifest at any depth: a plugin's zip has its class path root under classes/, where
			// pf4j reads a plugin's own META-INF/MANIFEST.MF
			if (name.toUpperCase(Locale.ROOT).endsWith(MANIFEST_ENTRY))
			{
				found.add(new FoundManifest(prefix + name,
					new Manifest(new ByteArrayInputStream(entries.readAllBytes()))));
			}
			else if (name.endsWith(".jar"))
			{
				collectManifests(new ByteArrayInputStream(entries.readAllBytes()),
					prefix + name + "!", found);
			}
		}
	}
}
