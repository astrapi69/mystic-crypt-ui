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
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * Copies a plugin zip and the {@code .asc} beside it into a directory of this process, so that the
 * copy can be judged and unpacked (#1093). Only a regular file of a sane size is copied: a named
 * pipe or a device called like a zip would block the copy for ever, and a zip or signature of many
 * gigabytes would fill the temporary directory at every start. The size is checked on the file
 * before the copy and again while it is copied, since a file can grow in between.
 * <p>
 * A link is followed or refused as the caller says: the start check refuses one in the plugins
 * directory, which nothing of the application makes, and Install from Zip follows the one the user
 * chose.
 */
final class PluginZipCopy
{

	/** The largest zip that is copied, the largest plugin zip being a few megabytes */
	static final long MAXIMUM_ZIP_SIZE = 256L * 1024 * 1024;

	/** The largest signature file that is copied, as large as the library reads */
	static final long MAXIMUM_SIGNATURE_SIZE = 1024L * 1024;

	private static final int BUFFER_SIZE = 64 * 1024;

	private PluginZipCopy()
	{
	}

	/**
	 * Copies the zip and, when there is one, its signature into the directory, side by side under
	 * the zip's own name
	 *
	 * @param zip
	 *            the plugin zip
	 * @param directory
	 *            the directory to copy into
	 * @param followLinks
	 *            whether a zip or signature that is a link is followed; when not, it is refused
	 * @return the copy of the zip
	 * @throws IOException
	 *             when the zip or the signature is no regular file, is too large, is a refused link
	 *             or cannot be copied
	 */
	static Path copyForJudging(final Path zip, final Path directory, final boolean followLinks)
		throws IOException
	{
		Path copy = directory.resolve(zip.getFileName().toString());
		copyBounded(zip, copy, MAXIMUM_ZIP_SIZE, followLinks);
		Path signature = PluginZipTrust.signatureOf(zip);
		if (exists(signature))
		{
			copyBounded(signature, PluginZipTrust.signatureOf(copy), MAXIMUM_SIGNATURE_SIZE,
				followLinks);
		}
		return copy;
	}

	private static boolean exists(final Path file)
	{
		return Files.exists(file, LinkOption.NOFOLLOW_LINKS);
	}

	private static void copyBounded(final Path source, final Path target, final long maximumSize,
		final boolean followLinks) throws IOException
	{
		LinkOption[] options = followLinks
			? new LinkOption[0]
			: new LinkOption[] { LinkOption.NOFOLLOW_LINKS };
		BasicFileAttributes attributes;
		try
		{
			attributes = Files.readAttributes(source, BasicFileAttributes.class, options);
		}
		catch (NoSuchFileException absent)
		{
			throw new IOException(source + " is not a file", absent);
		}
		if (attributes.isSymbolicLink())
		{
			throw new IOException(
				source + " is a link, which a plugin zip or its signature is not");
		}
		if (!attributes.isRegularFile())
		{
			throw new IOException(source + " is not a regular file");
		}
		if (attributes.size() > maximumSize)
		{
			throw new IOException(source + " is larger than " + maximumSize + " bytes");
		}
		try (InputStream in = Files.newInputStream(source, options);
			OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW,
				StandardOpenOption.WRITE))
		{
			long copied = 0;
			byte[] buffer = new byte[BUFFER_SIZE];
			for (int read = in.read(buffer); read >= 0; read = in.read(buffer))
			{
				copied += read;
				if (copied > maximumSize)
				{
					throw new IOException(
						source + " grew beyond " + maximumSize + " bytes while it was copied");
				}
				out.write(buffer, 0, read);
			}
		}
	}
}
