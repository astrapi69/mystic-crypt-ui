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
		return zipNamed(directory, id + "-1.0.0.zip", id, content);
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
		Path zip = directory.resolve(fileName);
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip)))
		{
			out.putNextEntry(new ZipEntry("plugin.properties"));
			out.write(
				("plugin.id=" + id + "\nplugin.version=1.0.0\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
			out.putNextEntry(new ZipEntry("classes/payload.txt"));
			out.write(content.getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return zip;
	}
}
