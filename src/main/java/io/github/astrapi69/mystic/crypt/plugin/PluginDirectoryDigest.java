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
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The SHA-256 over what an unpacked plugin directory holds: every entry below it, by its relative
 * path with {@code /} as the separator, in the order of those paths, and for a file the SHA-256 of
 * its content (#1093, T3 of the threat model). A directory is recorded when it is unpacked and
 * compared at every start, so that a file changed, added or removed in it afterwards is noticed:
 * the record of the zip's SHA-256 alone says what the directory was unpacked from, not what it
 * holds now.
 * <p>
 * Links are not followed. A link counts by the path it points at, so a link that appears or changes
 * changes the digest; a directory counts by its path alone.
 */
public final class PluginDirectoryDigest
{

	private PluginDirectoryDigest()
	{
	}

	/**
	 * The first link the directory is or holds: the directory itself, or an entry below it, that is
	 * a symbolic link or another kind of link (a junction). Unpacking a zip makes none, so one
	 * means the directory was changed afterwards; a digest is no answer there, since it counts a
	 * link by its target path only and the content behind it lies outside the directory
	 *
	 * @param directory
	 *            the unpacked plugin directory
	 * @return the link, empty when there is none or the directory does not exist
	 * @throws IOException
	 *             if the directory cannot be read
	 */
	public static Optional<Path> firstLinkIn(final Path directory) throws IOException
	{
		if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS))
		{
			return Optional.empty();
		}
		if (isLink(directory))
		{
			return Optional.of(directory);
		}
		try (Stream<Path> walk = Files.walk(directory))
		{
			return walk.filter(PluginDirectoryDigest::isLink).sorted().findFirst();
		}
		catch (UncheckedIOException unreadable)
		{
			throw unreadable.getCause();
		}
	}

	private static boolean isLink(final Path entry)
	{
		try
		{
			BasicFileAttributes attributes = Files.readAttributes(entry, BasicFileAttributes.class,
				LinkOption.NOFOLLOW_LINKS);
			return attributes.isSymbolicLink() || attributes.isOther();
		}
		catch (IOException unreadable)
		{
			throw new UncheckedIOException(unreadable);
		}
	}

	/**
	 * The digest of the directory's content
	 *
	 * @param directory
	 *            the unpacked plugin directory
	 * @return the SHA-256 in lower case hex
	 * @throws IOException
	 *             if the directory or a file in it cannot be read
	 */
	public static String of(final Path directory) throws IOException
	{
		List<Path> entries = new ArrayList<>();
		try (Stream<Path> walk = Files.walk(directory))
		{
			walk.filter(entry -> !entry.equals(directory)).forEach(entries::add);
		}
		Collections.sort(entries,
			(first, second) -> relative(directory, first).compareTo(relative(directory, second)));
		MessageDigest total = sha256();
		for (Path entry : entries)
		{
			total.update(line(directory, entry).getBytes(StandardCharsets.UTF_8));
		}
		return HexFormat.of().formatHex(total.digest());
	}

	private static String line(final Path directory, final Path entry) throws IOException
	{
		String path = relative(directory, entry);
		if (Files.isSymbolicLink(entry))
		{
			return "L " + path + " " + Files.readSymbolicLink(entry) + "\n";
		}
		if (Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS))
		{
			return "D " + path + "\n";
		}
		return "F " + path + " " + contentOf(entry) + "\n";
	}

	private static String relative(final Path directory, final Path entry)
	{
		return directory.relativize(entry).toString().replace('\\', '/');
	}

	private static String contentOf(final Path file) throws IOException
	{
		MessageDigest digest = sha256();
		try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest))
		{
			in.transferTo(java.io.OutputStream.nullOutputStream());
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static MessageDigest sha256()
	{
		try
		{
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException exception)
		{
			throw new IllegalStateException("this JVM offers no SHA-256", exception);
		}
	}
}
