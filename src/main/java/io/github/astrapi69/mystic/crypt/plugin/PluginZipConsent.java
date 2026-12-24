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
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * The record of the plugin zips the user accepted although no trusted key signed them: the SHA-256
 * of each, kept in a file of the directory the caller gives (#1093). Consent holds for that SHA-256
 * only; a changed zip has another one and asks again.
 * <p>
 * That directory is the application's configuration directory, beside {@code settings.json}, and
 * never the plugins directory (the maintainer's decision of 2026-12-15): Install from Zip and the
 * unpacking at the start write only into the plugins directory, so neither writes a consent, and a
 * zip copied there by hand brings none with it. The record holds for the application whichever
 * vault is open, and for the command line, which loads plugins without one.
 * <p>
 * The file {@value #FILE_NAME} is plain US-ASCII text with {@code \n} line ends, and this is its
 * whole format (version 1):
 *
 * <pre>
 * mystic-crypt-ui plugin zip consent v1
 * &lt;64 lower case hex digits, the SHA-256 of an accepted zip&gt;
 * &lt;one more such line per accepted zip&gt;
 * </pre>
 *
 * The first line is the header, every other line is one SHA-256, the last line ends with
 * {@code \n}. The file may hold at most {@value #MAXIMUM_ENTRIES} entries and be at most
 * {@value #MAXIMUM_FILE_SIZE} bytes. What does not match this exactly (another header, a line that
 * is no SHA-256, a missing final line end, a byte outside US-ASCII, a larger file) is corrupt, and
 * a corrupt file counts as no consent at all: nothing in it is believed. The next
 * {@link #accept(String)} then writes a new file with that one entry. A path that is no regular
 * file (a directory, or a link to a device or a pipe) is not read at all and is an error, and of a
 * regular file no more than one byte over the largest size is read.
 * <p>
 * The file is written to a file of its own first and moved over the old one, so a crash of the
 * application leaves the old or the new file, never half of one. The new file is not forced to the
 * disk, so after a power loss it can be empty, which is corrupt and counts as no consent: the user
 * is asked again. Two {@link #accept(String)} calls at the same time, from two windows or two
 * processes, can lose one of the two entries; that zip, too, asks again. Each loss refuses, none
 * trusts.
 * <p>
 * Limit, as the decision record states it: the file lies in a directory a process with the user's
 * rights can write, so the record is no defence against a zip replaced by such a process, only
 * against a zip the user did not choose. A file that holds an entry is trusted as far as that
 * directory is.
 */
public final class PluginZipConsent
{

	/** The name of the consent file in the directory */
	public static final String FILE_NAME = "plugin-zip-consent.txt";

	/** The first line of the file; a later format changes the version in it */
	static final String HEADER = "mystic-crypt-ui plugin zip consent v1";

	/** More entries than this make the file corrupt; a user installs a handful of zips */
	static final int MAXIMUM_ENTRIES = 1000;

	/** Larger files are corrupt: 1000 entries of 65 bytes and the header are below it */
	static final long MAXIMUM_FILE_SIZE = 128L * 1024L;

	private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

	private static final Logger LOGGER = Logger.getLogger(PluginZipConsent.class.getName());

	private final Path file;

	private PluginZipConsent(final Path file)
	{
		this.file = file;
	}

	/**
	 * The consent record kept in the given directory
	 *
	 * @param directory
	 *            the directory of the file, which need not exist yet: the application's
	 *            configuration directory, not the plugins directory
	 * @return the record
	 */
	public static PluginZipConsent in(final Path directory)
	{
		return new PluginZipConsent(directory.resolve(FILE_NAME));
	}

	/**
	 * Whether the user accepted the zip with this SHA-256
	 *
	 * @param sha256
	 *            the SHA-256 of the zip as 64 hex digits, in either case
	 * @return true when the file lists it; false when there is no file, the file is corrupt or it
	 *         lists other zips only
	 * @throws IllegalArgumentException
	 *             when the argument is no SHA-256
	 * @throws IOException
	 *             when the file exists and is no regular file or cannot be read
	 */
	public boolean isAccepted(final String sha256) throws IOException
	{
		String wanted = normalized(sha256);
		return entries().map(entries -> entries.contains(wanted)).orElse(false);
	}

	/**
	 * Records that the user accepted the zip with this SHA-256; accepting it twice changes nothing.
	 * Over a corrupt file it writes a new file holding this entry alone, since nothing in the
	 * corrupt one counted
	 *
	 * @param sha256
	 *            the SHA-256 of the zip as 64 hex digits, in either case
	 * @throws IllegalArgumentException
	 *             when the argument is no SHA-256
	 * @throws IOException
	 *             when the file cannot be read or written, or already holds the maximum of entries
	 */
	public void accept(final String sha256) throws IOException
	{
		String accepted = normalized(sha256);
		Set<String> entries = new LinkedHashSet<>(entries().orElse(Set.of()));
		if (!entries.add(accepted))
		{
			return;
		}
		if (entries.size() > MAXIMUM_ENTRIES)
		{
			throw new IOException(file + " already holds " + MAXIMUM_ENTRIES + " accepted zips");
		}
		write(entries);
	}

	/**
	 * Takes back the acceptance of the zip with this SHA-256, as when the install it was given for
	 * failed; withdrawing what is not accepted, or over a file that is absent or corrupt, changes
	 * nothing
	 *
	 * @param sha256
	 *            the SHA-256 of the zip as 64 hex digits, in either case
	 * @throws IllegalArgumentException
	 *             when the argument is no SHA-256
	 * @throws IOException
	 *             when the file cannot be read or written
	 */
	public void withdraw(final String sha256) throws IOException
	{
		String withdrawn = normalized(sha256);
		Set<String> entries = new LinkedHashSet<>(entries().orElse(Set.of()));
		if (entries.remove(withdrawn))
		{
			write(entries);
		}
	}

	/**
	 * The entries of the file, empty (as {@link Optional#empty()}) when it is absent or corrupt
	 */
	private Optional<Set<String>> entries() throws IOException
	{
		if (Files.exists(file) && !Files.isRegularFile(file))
		{
			throw new IOException(file + " is no regular file and is not read");
		}
		byte[] content;
		try (InputStream in = Files.newInputStream(file))
		{
			content = in.readNBytes((int)MAXIMUM_FILE_SIZE + 1);
		}
		catch (NoSuchFileException absent)
		{
			return Optional.empty();
		}
		if (content.length > MAXIMUM_FILE_SIZE)
		{
			return corrupt("it is larger than " + MAXIMUM_FILE_SIZE + " bytes");
		}
		return parsed(content);
	}

	private Optional<Set<String>> parsed(final byte[] content)
	{
		for (byte one : content)
		{
			if (one < 0)
			{
				return corrupt("it holds a byte that is not US-ASCII");
			}
		}
		String[] lines = new String(content, StandardCharsets.US_ASCII).split("\n", -1);
		if (lines.length < 2 || !HEADER.equals(lines[0]) || !lines[lines.length - 1].isEmpty())
		{
			return corrupt("its header or its last line end is not the one of version 1");
		}
		if (lines.length - 2 > MAXIMUM_ENTRIES)
		{
			return corrupt("it holds more than " + MAXIMUM_ENTRIES + " entries");
		}
		Set<String> entries = new LinkedHashSet<>();
		for (int index = 1; index < lines.length - 1; index++)
		{
			if (!SHA_256.matcher(lines[index]).matches())
			{
				return corrupt("line " + (index + 1) + " is no SHA-256");
			}
			entries.add(lines[index]);
		}
		return Optional.of(entries);
	}

	private Optional<Set<String>> corrupt(final String why)
	{
		LOGGER.log(Level.WARNING,
			"{0} is corrupt ({1}) and counts as no consent; no plugin zip is accepted by it",
			new Object[] { file, why });
		return Optional.empty();
	}

	private void write(final Set<String> entries) throws IOException
	{
		Files.createDirectories(file.getParent());
		Path temporary = Files.createTempFile(file.getParent(), FILE_NAME, ".tmp");
		try
		{
			StringBuilder text = new StringBuilder(HEADER).append('\n');
			entries.forEach(entry -> text.append(entry).append('\n'));
			Files.writeString(temporary, text, StandardCharsets.US_ASCII);
			moveOverTheOldFile(temporary);
		}
		finally
		{
			Files.deleteIfExists(temporary);
		}
	}

	private void moveOverTheOldFile(final Path temporary) throws IOException
	{
		try
		{
			Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
				StandardCopyOption.REPLACE_EXISTING);
		}
		catch (AtomicMoveNotSupportedException notAtomic)
		{
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private static String normalized(final String sha256)
	{
		if (sha256 == null)
		{
			throw new IllegalArgumentException("not a SHA-256 but null");
		}
		String lower = sha256.toLowerCase(Locale.ROOT);
		if (!SHA_256.matcher(lower).matches())
		{
			throw new IllegalArgumentException("not a SHA-256: 64 hexadecimal digits are expected");
		}
		return lower;
	}
}
