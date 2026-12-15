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
package io.github.astrapi69.mystic.crypt.plugin;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * What {@link PluginZipTrust} found out about a plugin zip: which case holds, the SHA-256 of the
 * zip, and the key that signed it where its signature verified (#1093). A signature that does not
 * verify names no signer, since what it claims about its maker is not proven.
 * <p>
 * Only {@link Outcome#SIGNED_BY_TRUSTED_KEY} lets a zip load; every other outcome is not trusted
 * ({@link #trusted()}), so a case added later is refused until a caller opts it in.
 *
 * @param outcome
 *            which case holds
 * @param zip
 *            the zip that was judged
 * @param sha256
 *            the SHA-256 of the zip in lower case hex; what the consent record is keyed by
 * @param reason
 *            why the zip is not trusted, in one sentence without a full stop; empty for a trusted
 *            zip and for a zip without a signature file
 * @param primaryKeyFingerprint
 *            the full fingerprint of the signer's primary key in upper case hex; empty unless the
 *            signature verified ({@link Outcome#SIGNED_BY_TRUSTED_KEY},
 *            {@link Outcome#SIGNING_KEY_NOT_PINNED})
 * @param signingKeyFingerprint
 *            the full fingerprint of the key that made the signature, in upper case hex; empty
 *            unless the signature verified
 * @param userIds
 *            the user IDs of the signer's key; empty unless the signature verified
 */
public record PluginZipVerdict(Outcome outcome, Path zip, String sha256, String reason,
	String primaryKeyFingerprint, String signingKeyFingerprint, List<String> userIds) {

	/** The cases a plugin zip can be in */
	public enum Outcome
	{
		/** the signature is valid, made by the pinned signing key of a trusted certificate */
		SIGNED_BY_TRUSTED_KEY,
		/** there is no {@code <zip>.asc} beside the zip */
		NO_SIGNATURE_FILE,
		/**
		 * the signature does not verify: it is by a key that is not trusted, does not match the
		 * zip, or its key was expired or revoked when it signed; the reason is the library's
		 */
		SIGNATURE_NOT_VALID,
		/**
		 * the signature is valid for a trusted certificate but made by another key than the one
		 * pinned beside that certificate, for example another subkey of the same primary key, or a
		 * key that only another entry pins
		 */
		SIGNING_KEY_NOT_PINNED,
		/**
		 * the check could not be made: the signature file is empty, corrupt or too large, or the
		 * trust set holds no key that can be read; the reason is the library's
		 */
		CANNOT_BE_CHECKED
	}

	/**
	 * Instantiates a new {@link PluginZipVerdict}
	 *
	 * @param outcome
	 *            which case holds
	 * @param zip
	 *            the zip that was judged
	 * @param sha256
	 *            the SHA-256 of the zip
	 * @param reason
	 *            why it is not trusted, empty for none
	 * @param primaryKeyFingerprint
	 *            the signer's primary key, or empty
	 * @param signingKeyFingerprint
	 *            the key that signed, or empty
	 * @param userIds
	 *            the user IDs of the signer's key
	 */
	public PluginZipVerdict {
		Objects.requireNonNull(outcome, "outcome");
		Objects.requireNonNull(zip, "zip");
		Objects.requireNonNull(sha256, "sha256");
		Objects.requireNonNull(reason, "reason");
		Objects.requireNonNull(primaryKeyFingerprint, "primaryKeyFingerprint");
		Objects.requireNonNull(signingKeyFingerprint, "signingKeyFingerprint");
		userIds = List.copyOf(userIds);
	}

	/**
	 * Whether the zip may be loaded without the user's consent
	 *
	 * @return true only for {@link Outcome#SIGNED_BY_TRUSTED_KEY}
	 */
	public boolean trusted()
	{
		return outcome == Outcome.SIGNED_BY_TRUSTED_KEY;
	}
}
