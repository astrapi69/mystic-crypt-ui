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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.bouncycastle.openpgp.bc.BcPGPPublicKeyRing;

/**
 * A public key as it was read when the user clicked, so that what is confirmed is what is sent
 *
 * @param fingerprint
 *            the fingerprint of the primary key
 * @param certificate
 *            the encoded public key with its subkeys
 * @param userIds
 *            its user IDs, which everybody sees once it is published
 */
record ChosenPublicKey(String fingerprint, byte[] certificate, List<String> userIds) {

	/**
	 * Copies the list, so what is confirmed cannot change afterwards
	 */
	ChosenPublicKey {
		userIds = List.copyOf(userIds);
	}

	/**
	 * Reads the key
	 *
	 * @param home
	 *            the GnuPG home
	 * @param fingerprint
	 *            the fingerprint of the primary key
	 * @return the key
	 * @throws IOException
	 *             if the home cannot be read or does not hold the key any more
	 */
	static ChosenPublicKey in(final Path home, final String fingerprint) throws IOException
	{
		byte[] certificate = PrimaryKeys.certificateOf(home, fingerprint);
		List<String> userIds = new ArrayList<>();
		// the bytes, because a user ID need not be the UTF-8 it should be
		new BcPGPPublicKeyRing(certificate).getPublicKey().getRawUserIDs()
			.forEachRemaining(userId -> userIds.add(new String(userId, StandardCharsets.UTF_8)));
		return new ChosenPublicKey(fingerprint, certificate, userIds);
	}
}
