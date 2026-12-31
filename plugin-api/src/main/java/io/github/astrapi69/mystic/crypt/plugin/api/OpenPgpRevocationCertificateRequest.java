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
 * Which primary key an {@link OpenPgpKeyMaintenance} is asked to make a revocation certificate for.
 * The passphrase is no part of it
 *
 * @param primaryKeyFile
 *            the file with the secret part of the primary key, the offline copy for one; it is only
 *            read
 * @param primaryKeyFingerprint
 *            the full fingerprint of the primary key
 * @param certificateFile
 *            the new file for the revocation certificate; one that is there is never overwritten
 */
public record OpenPgpRevocationCertificateRequest(Path primaryKeyFile, String primaryKeyFingerprint,
	Path certificateFile) {

	/**
	 * Checks that every part is given
	 *
	 * @param primaryKeyFile
	 *            the file with the secret part of the primary key
	 * @param primaryKeyFingerprint
	 *            the full fingerprint of the primary key
	 * @param certificateFile
	 *            the new file for the revocation certificate
	 */
	public OpenPgpRevocationCertificateRequest {
		Objects.requireNonNull(primaryKeyFile, "primaryKeyFile");
		Objects.requireNonNull(primaryKeyFingerprint, "primaryKeyFingerprint");
		Objects.requireNonNull(certificateFile, "certificateFile");
	}
}
