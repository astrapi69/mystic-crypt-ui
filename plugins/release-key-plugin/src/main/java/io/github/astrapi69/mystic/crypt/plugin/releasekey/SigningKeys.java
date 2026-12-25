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

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * The keys of a GnuPG home a file can be signed with, and the line that says what was read
 *
 * @param keys
 *            the keys to choose from, empty when the home has none or could not be read
 * @param message
 *            how many there are, or why there is none
 */
public record SigningKeys(List<SigningKey> keys, String message) {

	/** The letter gpg marks a key for signing with */
	private static final String SIGNS = "S";

	/**
	 * Copies the list, so a reading cannot change after it was made
	 */
	public SigningKeys {
		keys = List.copyOf(keys);
	}

	/**
	 * Reads the home
	 *
	 * @param home
	 *            the GnuPG home
	 * @return its keys that can be chosen for signing
	 */
	static SigningKeys in(final Path home)
	{
		String shownHome = PrintableText.neutralize(home.toString());
		List<SigningKey> keys;
		try
		{
			keys = of(GnuPgHome.read(home));
		}
		catch (IOException exception)
		{
			return new SigningKeys(List.of(),
				String.format(
					ReleaseKeyMessages.getString("releasekey.result.unreadable",
						"Could not read the GnuPG home %s: %s"),
					shownHome, FileSigning.reasonOf(exception)));
		}
		if (keys.isEmpty())
		{
			return new SigningKeys(keys,
				String.format(
					ReleaseKeyMessages.getString("releasekey.sign.keys.none",
						"No key in %s is marked for signing and has its secret part there"),
					shownHome));
		}
		return new SigningKeys(keys, String.format(
			ReleaseKeyMessages.getString("releasekey.sign.keys.found", "%d signing key(s) in %s"),
			keys.size(), shownHome));
	}

	/**
	 * The keys that are marked for signing and whose secret part is not known to be elsewhere. An
	 * expired key is among them, marked as expired, so that a user who looks for it finds it and
	 * reads why it does not sign
	 *
	 * @param rings
	 *            the certificates
	 * @return their signing keys, in the order of the keyring
	 */
	static List<SigningKey> of(final List<KeyRingState> rings)
	{
		return rings.stream()
			.flatMap(ring -> ring.keys().stream()
				.filter(key -> key.usage().contains(SIGNS) && key.secret() != SecretPart.OFFLINE)
				.map(key -> SigningKey.of(ring, key)))
			.toList();
	}
}
