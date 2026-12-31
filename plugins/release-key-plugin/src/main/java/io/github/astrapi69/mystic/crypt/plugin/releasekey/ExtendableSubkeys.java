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

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;

/**
 * The subkeys of a release key that expire and are not revoked, one of which can be given a later
 * expiry, and the line that says what was read. Nothing secret is read
 *
 * @param keys
 *            the subkeys to choose from; an expired one is among them, and so is one that encrypts
 * @param message
 *            how many there are, or why there is none; empty when no release key is chosen
 */
public record ExtendableSubkeys(List<SigningKey> keys, String message) {

	/**
	 * Copies the list, so a reading cannot change after it was made
	 *
	 * @param keys
	 *            the subkeys to choose from
	 * @param message
	 *            the line about them
	 */
	public ExtendableSubkeys {
		keys = List.copyOf(keys);
	}

	/**
	 * Reads the subkeys of a release key
	 *
	 * @param home
	 *            the GnuPG home that knows the release key
	 * @param primaryKey
	 *            its primary key, null when none is chosen
	 * @return what to show
	 */
	static ExtendableSubkeys of(final Path home, final SigningKey primaryKey)
	{
		if (primaryKey == null)
		{
			return new ExtendableSubkeys(List.of(), "");
		}
		try
		{
			return in(PrimaryKeys.keyRingOf(home, primaryKey.fingerprint()));
		}
		// a key box that is damaged or being written ends in an unchecked one (mystic-crypt#440)
		catch (IOException | RuntimeException exception)
		{
			return new ExtendableSubkeys(List.of(), KeyAnswerText.unreadable(home, exception));
		}
	}

	private static ExtendableSubkeys in(final KeyRingState ring)
	{
		List<SigningKey> keys = ring.keys().stream()
			.filter(key -> !key.primary() && key.expires() != null && key.revoked() == null)
			.map(key -> SigningKey.of(ring, key)).toList();
		return new ExtendableSubkeys(keys,
			keys.isEmpty()
				? ReleaseKeyMessages.getString("releasekey.extend.subkeys.none",
					"The key has no subkey that expires and is not revoked")
				: String.format(ReleaseKeyMessages.getString("releasekey.extend.subkeys.found",
					"%d subkey(s) that expire and are not revoked"), keys.size()));
	}

	/**
	 * The subkey to start with
	 *
	 * @return the only one there is, or null when nobody but the user can say which one is meant
	 */
	SigningKey preferred()
	{
		return keys.size() == 1 ? keys.getFirst() : null;
	}
}
