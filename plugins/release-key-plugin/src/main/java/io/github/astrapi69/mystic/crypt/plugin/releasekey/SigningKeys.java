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
		List<KeyRingState> rings;
		try
		{
			rings = GnuPgHome.read(home);
		}
		// a key box that is damaged or being written ends in an unchecked one (mystic-crypt#440)
		catch (IOException | RuntimeException exception)
		{
			return new SigningKeys(List.of(),
				String.format(
					ReleaseKeyMessages.getString("releasekey.result.unreadable",
						"Could not read the GnuPG home %s: %s"),
					shownHome, FileSigning.reasonOf(exception)));
		}
		List<SigningKey> keys = of(rings);
		return new SigningKeys(keys, summaryOf(keys.size(), shownHome) + notOffered(rings));
	}

	private static String summaryOf(final int numberOfKeys, final String shownHome)
	{
		return numberOfKeys == 0
			? String.format(ReleaseKeyMessages.getString("releasekey.sign.keys.none",
				"No key in %s is marked for signing and has its secret part there"), shownHome)
			: String.format(ReleaseKeyMessages.getString("releasekey.sign.keys.found",
				"%d signing key(s) in %s"), numberOfKeys, shownHome);
	}

	/**
	 * What is said about the signing keys whose secret part was not found although it may be there:
	 * nothing is offered that cannot sign, and a user who looks for such a key reads why
	 */
	private static String notOffered(final List<KeyRingState> rings)
	{
		long unknown = signingKeysWith(SecretPart.UNKNOWN, rings).count();
		return unknown == 0
			? ""
			: String.format(ReleaseKeyMessages.getString("releasekey.sign.keys.unknown",
				". Not offered: %d whose secret part was not found there, for example because it "
					+ "is on a smartcard"),
				unknown);
	}

	/**
	 * The keys that are marked for signing and whose secret part is in the home, which is what the
	 * signing needs. An expired key is among them, marked as expired, so that a user who looks for
	 * it finds it and reads why it does not sign
	 *
	 * @param rings
	 *            the certificates
	 * @return their signing keys, in the order of the keyring
	 */
	static List<SigningKey> of(final List<KeyRingState> rings)
	{
		return signingKeysWith(SecretPart.HERE, rings).toList();
	}

	private static Stream<SigningKey> signingKeysWith(final SecretPart secret,
		final List<KeyRingState> rings)
	{
		return rings.stream()
			.flatMap(ring -> ring.keys().stream()
				.filter(key -> key.usage().contains(SIGNS) && key.secret() == secret)
				.map(key -> SigningKey.of(ring, key)));
	}
}
