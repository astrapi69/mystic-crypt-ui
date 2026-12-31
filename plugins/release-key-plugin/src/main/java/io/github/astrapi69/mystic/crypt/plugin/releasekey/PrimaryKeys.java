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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * The primary keys of a GnuPG home, one of which is worked on, and the line that says what was
 * read. Where the secret part of a primary key is makes no difference here: the one of a release
 * key is offline
 *
 * @param keys
 *            the primary keys, empty when the home has none or could not be read
 * @param preferred
 *            the one to start with: the configured release key, or the only one there is when none
 *            is configured; null when nobody but the user can say which one is meant
 * @param message
 *            how many there are, or why there is none
 */
public record PrimaryKeys(List<SigningKey> keys, SigningKey preferred, String message) {

	/**
	 * Copies the list, so a reading cannot change after it was made
	 */
	public PrimaryKeys {
		keys = List.copyOf(keys);
	}

	/**
	 * Reads the home
	 *
	 * @param home
	 *            the GnuPG home
	 * @param releaseKey
	 *            the fingerprint or long key id of the configured release key, blank when none is
	 * @return its primary keys
	 */
	static PrimaryKeys in(final Path home, final String releaseKey)
	{
		String shownHome = PrintableText.neutralize(home.toString());
		List<KeyRingState> rings;
		try
		{
			rings = GnuPgHome.read(home);
		}
		// a key box that is damaged or being written ends in an unchecked one (mystic-crypt#440)
		catch (IOException | RuntimeException exception)
		{
			return new PrimaryKeys(List.of(), null, KeyAnswerText.unreadable(home, exception));
		}
		List<SigningKey> keys = rings.stream().flatMap(PrimaryKeys::primaryKeyOf).toList();
		return new PrimaryKeys(keys, preferredOf(rings, keys, releaseKey),
			keys.isEmpty()
				? String.format(
					ReleaseKeyMessages.getString("releasekey.subkey.keys.none", "No key is in %s"),
					shownHome)
				: String.format(ReleaseKeyMessages.getString("releasekey.subkey.keys.found",
					"%d primary key(s) in %s"), keys.size(), shownHome));
	}

	/**
	 * A primary key and its subkeys, as the home holds them now
	 *
	 * @param home
	 *            the GnuPG home
	 * @param fingerprint
	 *            the fingerprint of the primary key
	 * @return the state of the keys
	 * @throws IOException
	 *             if the home cannot be read or does not hold the key any more
	 */
	static KeyRingState keyRingOf(final Path home, final String fingerprint) throws IOException
	{
		return GnuPgHome.find(GnuPgHome.read(home), fingerprint)
			.orElseThrow(() -> notThereAnyMore(home, fingerprint));
	}

	/**
	 * The certificate of a primary key, its public part with the subkeys, as gpg keeps it now
	 *
	 * @param home
	 *            the GnuPG home
	 * @param fingerprint
	 *            the fingerprint of the primary key
	 * @return the encoded certificate
	 * @throws IOException
	 *             if the home cannot be read or does not hold the key any more
	 */
	static byte[] certificateOf(final Path home, final String fingerprint) throws IOException
	{
		return GnuPgHome.certificateOf(home, fingerprint)
			.orElseThrow(() -> notThereAnyMore(home, fingerprint));
	}

	/**
	 * What is said when a key that was offered is gone meanwhile
	 *
	 * @param home
	 *            the GnuPG home
	 * @param fingerprint
	 *            the fingerprint of the primary key
	 * @return the failure
	 */
	static IOException notThereAnyMore(final Path home, final String fingerprint)
	{
		return new IOException(String.format(
			ReleaseKeyMessages.getString("releasekey.revoke.key.gone",
				"the key %s is not in %s any more"),
			KeyRows.grouped(fingerprint), PrintableText.neutralize(home.toString())));
	}

	private static SigningKey preferredOf(final List<KeyRingState> rings,
		final List<SigningKey> keys, final String releaseKey)
	{
		if (releaseKey.isBlank())
		{
			return keys.size() == 1 ? keys.getFirst() : null;
		}
		return GnuPgHome.find(rings, releaseKey).stream().flatMap(PrimaryKeys::primaryKeyOf)
			.findFirst().orElse(null);
	}

	private static Stream<SigningKey> primaryKeyOf(final KeyRingState ring)
	{
		return ring.keys().stream().filter(KeyState::primary).map(key -> SigningKey.of(ring, key));
	}
}
