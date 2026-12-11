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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPApi;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.SignatureParameters;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;

/**
 * OpenPGP keys and detached signatures for the tests, made at run time with Bouncy Castle and
 * written nowhere but into a test's temporary directory. No key is protected by a passphrase: they
 * sign nothing but the bytes of a test.
 * <p>
 * Copied from the checksum plugin's tests, which is where the same need arose first (#1257): the
 * mystic-crypt library has such a helper in its test sources only, which it does not publish.
 */
final class ThrowawayOpenPgpKeys
{

	private static final OpenPGPApi API = new BcOpenPGPApi();

	private ThrowawayOpenPgpKeys()
	{
	}

	/**
	 * A key in the shape gpg gives a new one: an Ed25519 primary key that certifies and an Ed25519
	 * subkey that signs, made a day ago so that a signature made now is younger than the key
	 *
	 * @param userId
	 *            the user ID of the key
	 * @return the key with its secret parts
	 */
	static OpenPGPKey ed25519WithSigningSubkey(final String userId) throws PGPException
	{
		return API.generateKey(PublicKeyPacket.VERSION_4, aDayAgo())
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId(userId).build();
	}

	/**
	 * An RSA key of 3072 bits that certifies and signs itself and has no subkey, made a day ago
	 *
	 * @param userId
	 *            the user ID of the key
	 * @return the key with its secret parts
	 */
	static OpenPGPKey rsaWithoutSubkey(final String userId) throws PGPException
	{
		return API.generateKey(PublicKeyPacket.VERSION_4, aDayAgo()).singletonRSAKey(3072, userId)
			.build();
	}

	/**
	 * The public part of the key, armored, as a key file holds it
	 *
	 * @param key
	 *            the key
	 * @return the armored public key
	 */
	static String publicKeyOf(final OpenPGPKey key) throws IOException
	{
		return key.toCertificate().toAsciiArmoredString();
	}

	/**
	 * An armored detached signature over the data, made now by the key's signing subkey when it has
	 * one, else by its primary key
	 *
	 * @param key
	 *            the key to sign with
	 * @param data
	 *            what is signed
	 * @return the armored signature
	 */
	static String sign(final OpenPGPKey key, final byte[] data) throws PGPException, IOException
	{
		return API.createDetachedSignature().addSigningKey(key.getSecretKey(signingKeyOf(key)),
			(char[])null, new SignatureParameters.Callback()
			{
				@Override
				public SignatureParameters apply(final SignatureParameters parameters)
				{
					return parameters;
				}
			}).sign(new ByteArrayInputStream(data)).get(0).toAsciiArmoredString();
	}

	/**
	 * The full fingerprint of the key's primary key in upper case hex, as the library gives it
	 *
	 * @param key
	 *            the key
	 * @return the fingerprint
	 */
	static String fingerprintOf(final OpenPGPKey key)
	{
		return HexFormat.of().withUpperCase().formatHex(key.getFingerprint());
	}

	/**
	 * The full fingerprint of the key that {@link #sign} signs with, in upper case hex
	 *
	 * @param key
	 *            the key
	 * @return the fingerprint of its signing key
	 */
	static String signingFingerprintOf(final OpenPGPKey key)
	{
		return HexFormat.of().withUpperCase()
			.formatHex(signingKeyOf(key).getPGPPublicKey().getFingerprint());
	}

	/** The subkey that signs when there is one, the primary key otherwise */
	private static OpenPGPComponentKey signingKeyOf(final OpenPGPKey key)
	{
		List<OpenPGPComponentKey> signingKeys = key.getSigningKeys();
		return signingKeys.get(signingKeys.size() - 1);
	}

	private static Date aDayAgo()
	{
		return Date.from(Instant.now().minus(1, ChronoUnit.DAYS));
	}
}
