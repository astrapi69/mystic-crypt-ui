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
package io.github.astrapi69.mystic.crypt.plugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Plugin zips for the tests of the check at the start (#1093): small, and each its own content */
final class PluginZipFixtures
{

	private PluginZipFixtures()
	{
	}

	/**
	 * Writes {@code <id>-<version>.zip} into the directory: a plugin descriptor and one file of the
	 * given content under {@code classes/}
	 *
	 * @param directory
	 *            where to write the zip
	 * @param id
	 *            the plugin id
	 * @param content
	 *            what the file {@code classes/payload.txt} holds
	 * @return the zip
	 */
	static Path zipOf(final Path directory, final String id, final String content)
		throws IOException
	{
		return zipOfVersion(directory, id, "1.0.0", content);
	}

	/**
	 * As {@link #zipOf(Path, String, String)}, of the given version, which is part of the file name
	 * as the build of the internal plugins names their zips
	 *
	 * @param directory
	 *            where to write the zip
	 * @param id
	 *            the plugin id
	 * @param version
	 *            the plugin's version
	 * @param content
	 *            what the file {@code classes/payload.txt} holds
	 * @return the zip
	 */
	static Path zipOfVersion(final Path directory, final String id, final String version,
		final String content) throws IOException
	{
		return write(directory.resolve(id + "-" + version + ".zip"), id, version, content);
	}

	/**
	 * As {@link #zipOf(Path, String, String)}, under a file name of the caller's choice
	 *
	 * @param directory
	 *            where to write the zip
	 * @param fileName
	 *            the file name of the zip
	 * @param id
	 *            the plugin id
	 * @param content
	 *            what the file {@code classes/payload.txt} holds
	 * @return the zip
	 */
	static Path zipNamed(final Path directory, final String fileName, final String id,
		final String content) throws IOException
	{
		return write(directory.resolve(fileName), id, "1.0.0", content);
	}

	/**
	 * As {@link #zipOf(Path, String, String)}, of a plugin that brings the given extensions. The
	 * classes stay outside the zip: the plugin finds them on the class path of the tests
	 *
	 * @param directory
	 *            where to write the zip
	 * @param id
	 *            the plugin id
	 * @param extensions
	 *            the extensions, in the order the plugin names them
	 * @return the zip
	 */
	static Path zipWithExtensions(final Path directory, final String id,
		final Class<?>... extensions) throws IOException
	{
		Path zip = directory.resolve(id + "-1.0.0.zip");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip)))
		{
			out.putNextEntry(new ZipEntry("plugin.properties"));
			out.write(
				("plugin.id=" + id + "\nplugin.version=1.0.0\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
			out.putNextEntry(new ZipEntry("classes/META-INF/extensions.idx"));
			for (Class<?> extension : extensions)
			{
				out.write((extension.getName() + "\n").getBytes(StandardCharsets.UTF_8));
			}
			out.closeEntry();
		}
		return zip;
	}

	/**
	 * As {@link #zipOfVersion(Path, String, String, String)}, of a plugin that states which
	 * versions of the plugin API it works with
	 *
	 * @param directory
	 *            where to write the zip
	 * @param id
	 *            the plugin id
	 * @param version
	 *            the plugin's version
	 * @param requires
	 *            what {@code plugin.requires} says
	 * @return the zip
	 */
	static Path zipThatRequires(final Path directory, final String id, final String version,
		final String requires) throws IOException
	{
		return write(directory.resolve(id + "-" + version + ".zip"), id,
			version + "\nplugin.requires=" + requires, version);
	}

	private static Path write(final Path zip, final String id, final String version,
		final String content) throws IOException
	{
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip)))
		{
			out.putNextEntry(new ZipEntry("plugin.properties"));
			out.write(("plugin.id=" + id + "\nplugin.version=" + version + "\n")
				.getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
			out.putNextEntry(new ZipEntry("classes/payload.txt"));
			out.write(content.getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return zip;
	}
}
