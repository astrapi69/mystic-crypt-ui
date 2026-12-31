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
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPImplementation;
import org.bouncycastle.openpgp.api.OpenPGPKeyReader;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPImplementation;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;

/**
 * The subkeys of a release key that sign and can be revoked, and the line that says what was read.
 * Nothing secret is read
 *
 * @param keys
 *            the subkeys to choose from; an expired one is among them, since a revocation says more
 *            than an expiry that can be extended
 * @param signing
 *            the fingerprints of those that can sign now
 * @param message
 *            how many there are, or why there is none; empty when no release key is chosen
 */
public record SigningSubkeys(List<SigningKey> keys, Set<String> signing, String message) {

	/** The letter gpg marks a key for signing with */
	private static final String SIGNS = "S";

	private static final HexFormat UPPER_CASE_HEX = HexFormat.of().withUpperCase();

	/**
	 * Copies both, so a reading cannot change after it was made
	 *
	 * @param keys
	 *            the subkeys to choose from
	 * @param signing
	 *            the fingerprints of those that can sign now
	 * @param message
	 *            the line about them
	 */
	public SigningSubkeys {
		keys = List.copyOf(keys);
		signing = Set.copyOf(signing);
	}

	/**
	 * Reads the subkeys of a release key that sign and are not revoked
	 *
	 * @param home
	 *            the GnuPG home that knows the release key
	 * @param primaryKey
	 *            its primary key, null when none is chosen
	 * @return what to show
	 */
	static SigningSubkeys of(final Path home, final SigningKey primaryKey)
	{
		return of(home, primaryKey, RevocationReason.REPLACED);
	}

	/**
	 * Reads the subkeys of a release key that sign and can be revoked for a reason
	 *
	 * @param home
	 *            the GnuPG home that knows the release key
	 * @param primaryKey
	 *            its primary key, null when none is chosen
	 * @param reason
	 *            why one of them is to be revoked
	 * @return what to show
	 */
	static SigningSubkeys of(final Path home, final SigningKey primaryKey,
		final RevocationReason reason)
	{
		if (primaryKey == null)
		{
			return noneBecause("");
		}
		try
		{
			return read(home, primaryKey.fingerprint(), reason);
		}
		// a key box that is damaged or being written ends in an unchecked one (mystic-crypt#440)
		catch (IOException | RuntimeException exception)
		{
			return noneBecause(KeyAnswerText.unreadable(home, exception));
		}
	}

	private static SigningSubkeys noneBecause(final String message)
	{
		return new SigningSubkeys(List.of(), Set.of(), message);
	}

	private static SigningSubkeys read(final Path home, final String primaryKey,
		final RevocationReason reason) throws IOException
	{
		KeyRingState ring = PrimaryKeys.keyRingOf(home, primaryKey);
		OpenPGPImplementation implementation = new BcOpenPGPImplementation();
		OpenPGPCertificate certificate = new OpenPGPKeyReader(implementation,
			implementation.policy()).parseCertificate(PrimaryKeys.certificateOf(home, primaryKey));
		List<SigningKey> keys = ring.keys().stream()
			.filter(key -> !key.primary() && key.usage().contains(SIGNS) && reason.saysMoreOf(key))
			.map(key -> SigningKey.of(ring, key)).toList();
		return new SigningSubkeys(keys,
			fingerprintsOf(
				certificate.getSigningKeys(new Date()).stream().filter(key -> !key.isPrimaryKey())),
			reason.lineAbout(keys.size()));
	}

	private static Set<String> fingerprintsOf(final Stream<OpenPGPComponentKey> keys)
	{
		return keys.map(key -> UPPER_CASE_HEX.formatHex(key.getPGPPublicKey().getFingerprint()))
			.collect(Collectors.toSet());
	}

	/**
	 * Whether no other subkey of the release key can sign once this one is revoked
	 *
	 * @param subkey
	 *            the subkey to revoke
	 * @return whether it is the last one that can sign, or none can even now
	 */
	boolean leavesNoneThatSigns(final SigningKey subkey)
	{
		return signing.stream().allMatch(subkey.fingerprint()::equals);
	}
}
