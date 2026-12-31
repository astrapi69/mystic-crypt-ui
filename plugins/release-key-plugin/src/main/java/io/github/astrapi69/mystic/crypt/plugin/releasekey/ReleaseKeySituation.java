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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a GnuPG home knows of the release key, in the lines that say which steps are due: the key,
 * and every subkey of it that signs with the day it expires. Nothing secret is read
 */
final class ReleaseKeySituation
{

	private ReleaseKeySituation()
	{
	}

	/**
	 * Reads the home
	 *
	 * @param home
	 *            the GnuPG home
	 * @param releaseKey
	 *            the fingerprint or long key id of the release key, blank when none is configured
	 * @param today
	 *            the day a key counts as expired after, in UTC
	 * @return the lines, or the one that says why there are none
	 */
	static String of(final Path home, final String releaseKey, final LocalDate today)
	{
		PrimaryKeys primaryKeys = PrimaryKeys.in(home, releaseKey);
		SigningKey primaryKey = primaryKeys.preferred();
		if (primaryKey == null)
		{
			return primaryKeys.keys().isEmpty()
				? primaryKeys.message()
				: primaryKeys.message() + "\n"
					+ ReleaseKeyMessages.getString("releasekey.steps.key.unnamed",
						"Which one is your release key? Name it in the settings of this plugin.");
		}
		SigningSubkeys subkeys = SigningSubkeys.of(home, primaryKey);
		return Stream
			.concat(Stream.of(primaryKey.label(today), subkeys.message()),
				subkeys.keys().stream().map(subkey -> subkey.label(today)))
			.collect(Collectors.joining("\n"));
	}
}
