/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.signing;

import java.nio.file.Path;
import java.util.Objects;

/**
 * What the hardened child is asked to sign, and with which key; the passphrase is not part of it
 * and travels on the child's standard input only
 *
 * @param file
 *            the file to sign
 * @param keySource
 *            where the secret key is read from
 * @param fingerprint
 *            the full fingerprint of the key that signs
 * @param signature
 *            where the detached armored signature is written
 */
public record SigningRequest(Path file, KeySource keySource, String fingerprint, Path signature) {

	/**
	 * Checks that every part is given
	 *
	 * @param file
	 *            the file to sign
	 * @param keySource
	 *            where the secret key is read from
	 * @param fingerprint
	 *            the full fingerprint of the key that signs
	 * @param signature
	 *            where the signature is written
	 */
	public SigningRequest {
		Objects.requireNonNull(file, "file");
		Objects.requireNonNull(keySource, "keySource");
		Objects.requireNonNull(fingerprint, "fingerprint");
		Objects.requireNonNull(signature, "signature");
	}
}
