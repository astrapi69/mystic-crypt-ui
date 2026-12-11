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

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The public keys a host trusts to sign plugin zips, handed to {@link PluginZipTrust} so that a
 * test can pass keys of its own and the real application passes the embedded ones (#1093).
 * <p>
 * Each entry is a certificate (the armored public key, with the binding of its subkeys) and the
 * full fingerprint of the one signing key that is pinned: a signature counts only when it was made
 * by exactly that key, not by another subkey of the same primary key. An empty set trusts nothing.
 *
 * @param keys
 *            the trusted entries; copied, never null
 */
public record PluginTrustSet(List<Key> keys) {

	/** A full fingerprint: 40 hexadecimal digits for a version 4 key, 64 for a version 6 key */
	private static final Pattern FULL_FINGERPRINT = Pattern.compile("[0-9A-F]{40}|[0-9A-F]{64}");

	/** The set that trusts nothing: every zip is judged as not trusted against it */
	public static final PluginTrustSet EMPTY = new PluginTrustSet(List.of());

	/**
	 * Instantiates a new {@link PluginTrustSet}
	 *
	 * @param keys
	 *            the trusted entries
	 */
	public PluginTrustSet {
		keys = List.copyOf(Objects.requireNonNull(keys, "keys"));
	}

	/**
	 * A set of the given entries
	 *
	 * @param keys
	 *            the trusted entries
	 * @return the set
	 */
	public static PluginTrustSet of(final Key... keys)
	{
		return new PluginTrustSet(List.of(keys));
	}

	/**
	 * Whether the set trusts nothing
	 *
	 * @return true when it holds no entry
	 */
	public boolean isEmpty()
	{
		return keys.isEmpty();
	}

	/**
	 * The pinned signing fingerprints of all entries, in upper case hex
	 *
	 * @return the fingerprints
	 */
	Set<String> pinnedSigningFingerprints()
	{
		return keys.stream().map(Key::signingKeyFingerprint).collect(Collectors.toSet());
	}

	/**
	 * One trusted key: the armored certificate and the full fingerprint of its pinned signing key
	 *
	 * @param armoredCertificate
	 *            the armored public key, as {@code gpg --armor --export} writes it
	 * @param signingKeyFingerprint
	 *            the full fingerprint of the signing key to pin, in upper case hex; spaces and a
	 *            leading {@code 0x} are removed, and a key ID is refused as too short to name a key
	 */
	public record Key(String armoredCertificate, String signingKeyFingerprint) {

		/**
		 * Instantiates a new {@link Key}
		 *
		 * @param armoredCertificate
		 *            the armored public key
		 * @param signingKeyFingerprint
		 *            the full fingerprint of the signing key to pin
		 * @throws IllegalArgumentException
		 *             when the certificate is blank or the fingerprint is not a full one
		 */
		public Key {
			Objects.requireNonNull(armoredCertificate, "armoredCertificate");
			Objects.requireNonNull(signingKeyFingerprint, "signingKeyFingerprint");
			if (armoredCertificate.isBlank())
			{
				throw new IllegalArgumentException("the certificate of a trusted key is empty");
			}
			signingKeyFingerprint = normalized(signingKeyFingerprint);
		}

		private static String normalized(final String typed)
		{
			String digits = typed.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
			digits = digits.startsWith("0X") ? digits.substring(2) : digits;
			if (!FULL_FINGERPRINT.matcher(digits).matches())
			{
				throw new IllegalArgumentException(
					"the pinned fingerprint is not a full one: it has "
						+ "40 or 64 hexadecimal digits, spaces allowed; a key ID is too short to name a key");
			}
			return digits;
		}
	}
}
