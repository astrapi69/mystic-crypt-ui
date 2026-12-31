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
 * Which subkey an {@link OpenPgpKeyMaintenance} is asked to revoke. The passphrase is no part of it
 *
 * @param primaryKeyFile
 *            the file with the secret part of the primary key, the offline copy for one; it is only
 *            read, and it may be older than the subkey
 * @param certificateFile
 *            the file with the public key that holds the subkey; it is only read
 * @param subkeyFingerprint
 *            the full fingerprint of the subkey
 * @param reason
 *            why it is revoked, which decides whether what it signed before still counts
 * @param revokedFile
 *            the new file for the public key with the revocation; one that is there is never
 *            overwritten
 */
public record OpenPgpSubkeyRevocationRequest(Path primaryKeyFile, Path certificateFile,
	String subkeyFingerprint, Reason reason, Path revokedFile) {

	/** Why a subkey is revoked, in the words of the standard (RFC 9580, 5.2.3.31) */
	public enum Reason
	{
		/** Another subkey took its place: what it signed before still counts */
		SUPERSEDED,

		/** Somebody else has its secret part or may have it: nothing it ever signed counts */
		COMPROMISED
	}

	/**
	 * Checks that every part is given
	 *
	 * @param primaryKeyFile
	 *            the file with the secret part of the primary key
	 * @param certificateFile
	 *            the file with the public key that holds the subkey
	 * @param subkeyFingerprint
	 *            the full fingerprint of the subkey
	 * @param reason
	 *            why it is revoked
	 * @param revokedFile
	 *            the new file for the public key with the revocation
	 */
	public OpenPgpSubkeyRevocationRequest {
		Objects.requireNonNull(primaryKeyFile, "primaryKeyFile");
		Objects.requireNonNull(certificateFile, "certificateFile");
		Objects.requireNonNull(subkeyFingerprint, "subkeyFingerprint");
		Objects.requireNonNull(reason, "reason");
		Objects.requireNonNull(revokedFile, "revokedFile");
	}
}
