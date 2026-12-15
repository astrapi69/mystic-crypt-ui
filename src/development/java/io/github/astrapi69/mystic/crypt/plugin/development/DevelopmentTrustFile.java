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
package io.github.astrapi69.mystic.crypt.plugin.development;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import io.github.astrapi69.mystic.crypt.plugin.PluginTrustSet;

/**
 * The file of the throwaway keys a development build trusts for plugin zips: US-ASCII text with
 * {@code \n} line ends, in the configuration directory beside the plugins directory. Version 1:
 *
 * <pre>
 * mystic-crypt-ui development plugin trust v1
 * key &lt;the full fingerprint of the pinned signing key, 40 or 64 hex digits&gt;
 * -----BEGIN PGP PUBLIC KEY BLOCK-----
 * ...
 * -----END PGP PUBLIC KEY BLOCK-----
 * &lt;one more "key" line and block per key&gt;
 * </pre>
 *
 * A file that is anything else, or larger than {@value #MAXIMUM_FILE_SIZE} bytes, or no regular
 * file, holds no key at all: the keys before the damage do not count, since a half-read trust file
 * is not one to trust (#1093).
 */
public final class DevelopmentTrustFile
{

	/** The name of the file */
	public static final String FILE_NAME = "development-plugin-trust.txt";

	static final String HEADER = "mystic-crypt-ui development plugin trust v1";

	static final long MAXIMUM_FILE_SIZE = 256L * 1024L;

	private static final String KEY_PREFIX = "key ";

	private static final String BLOCK_BEGIN = "-----BEGIN PGP PUBLIC KEY BLOCK-----";

	private static final String BLOCK_END = "-----END PGP PUBLIC KEY BLOCK-----";

	private static final Pattern ARMOR_LINE = Pattern.compile("[\\x20-\\x7E]*");

	private static final Logger LOGGER = Logger.getLogger(DevelopmentTrustFile.class.getName());

	private DevelopmentTrustFile()
	{
	}

	/**
	 * Writes the keys, replacing the file
	 *
	 * @param configurationDirectory
	 *            the directory that holds the plugins directory; it is made when it is missing
	 * @param keys
	 *            the keys to trust
	 * @throws IOException
	 *             if the file cannot be written
	 */
	public static void write(final Path configurationDirectory, final List<PluginTrustSet.Key> keys)
		throws IOException
	{
		StringBuilder text = new StringBuilder(HEADER).append('\n');
		for (PluginTrustSet.Key key : keys)
		{
			text.append(KEY_PREFIX).append(key.signingKeyFingerprint()).append('\n');
			text.append(key.armoredCertificate().strip().replace("\r\n", "\n")).append('\n');
		}
		Files.createDirectories(configurationDirectory);
		Files.writeString(configurationDirectory.resolve(FILE_NAME), text,
			StandardCharsets.US_ASCII);
	}

	/**
	 * Reads the keys
	 *
	 * @param configurationDirectory
	 *            the directory that holds the plugins directory
	 * @return the keys of the file, none when it is absent or damaged
	 */
	public static List<PluginTrustSet.Key> read(final Path configurationDirectory)
	{
		Path file = configurationDirectory.resolve(FILE_NAME);
		if (!Files.exists(file))
		{
			return List.of();
		}
		try
		{
			if (!Files.isRegularFile(file) || Files.size(file) > MAXIMUM_FILE_SIZE)
			{
				return damaged(file, "it is no regular file or is too large");
			}
			return parse(Files.readAllLines(file, StandardCharsets.US_ASCII), file);
		}
		catch (IOException | RuntimeException unreadable)
		{
			return damaged(file, unreadable.toString());
		}
	}

	private static List<PluginTrustSet.Key> parse(final List<String> lines, final Path file)
	{
		if (lines.isEmpty() || !HEADER.equals(lines.get(0)))
		{
			return damaged(file, "its first line is not the header of version 1");
		}
		List<PluginTrustSet.Key> keys = new ArrayList<>();
		int index = 1;
		while (index < lines.size())
		{
			String keyLine = lines.get(index++);
			if (!keyLine.startsWith(KEY_PREFIX) || index >= lines.size()
				|| !BLOCK_BEGIN.equals(lines.get(index)))
			{
				return damaged(file, "a key entry is not a key line and a certificate block");
			}
			StringBuilder block = new StringBuilder();
			boolean closed = false;
			while (index < lines.size() && !closed)
			{
				String line = lines.get(index++);
				if (!ARMOR_LINE.matcher(line).matches())
				{
					return damaged(file, "a certificate block holds a byte that is not text");
				}
				block.append(line).append('\n');
				closed = BLOCK_END.equals(line);
			}
			if (!closed)
			{
				return damaged(file, "a certificate block is cut off");
			}
			keys.add(
				new PluginTrustSet.Key(block.toString(), keyLine.substring(KEY_PREFIX.length())));
		}
		return List.copyOf(keys);
	}

	private static List<PluginTrustSet.Key> damaged(final Path file, final String why)
	{
		LOGGER.log(Level.WARNING, () -> file + " is damaged and holds no plugin key: " + why);
		return List.of();
	}
}
