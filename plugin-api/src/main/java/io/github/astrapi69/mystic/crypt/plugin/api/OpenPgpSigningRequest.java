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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.nio.file.Path;
import java.util.Objects;

/**
 * What an {@link OpenPgpSigner} is asked to sign, and with which key. The passphrase is no part of
 * it
 *
 * @param file
 *            the file to sign
 * @param gnuPgHome
 *            the GnuPG home that holds the secret key
 * @param fingerprint
 *            the full fingerprint of the key that signs, a primary key or a subkey
 * @param signature
 *            where the detached armored signature is written, an existing file replaced
 */
public record OpenPgpSigningRequest(Path file, Path gnuPgHome, String fingerprint, Path signature) {

	/**
	 * Checks that every part is given
	 *
	 * @param file
	 *            the file to sign
	 * @param gnuPgHome
	 *            the GnuPG home that holds the secret key
	 * @param fingerprint
	 *            the full fingerprint of the key that signs
	 * @param signature
	 *            where the signature is written
	 */
	public OpenPgpSigningRequest {
		Objects.requireNonNull(file, "file");
		Objects.requireNonNull(gnuPgHome, "gnuPgHome");
		Objects.requireNonNull(fingerprint, "fingerprint");
		Objects.requireNonNull(signature, "signature");
	}
}
