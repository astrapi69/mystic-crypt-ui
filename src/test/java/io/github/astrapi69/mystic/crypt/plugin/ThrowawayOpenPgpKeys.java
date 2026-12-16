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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;

import org.bouncycastle.bcpg.ArmoredOutputStream;
import org.bouncycastle.bcpg.HashAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureGenerator;
import org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator;
import org.bouncycastle.openpgp.api.OpenPGPApi;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.SignatureParameters;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder;

/**
 * OpenPGP keys and detached signatures for the tests, made at run time with Bouncy Castle and
 * written nowhere but into a test's temporary directory. No key is protected by a passphrase: they
 * sign nothing but the bytes of a test.
 * <p>
 * Copied from the checksum plugin's tests, which is where the same need arose first (#1257), and
 * for revoked and expiring keys and dated signatures from the mystic-crypt library's own test
 * helper: the library keeps it in its test sources only, which it does not publish.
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
			.formatHex(signingSecretKeyOf(key).getPublicKey().getFingerprint());
	}

	/**
	 * A key in the shape of {@link #ed25519WithSigningSubkey(String)}, made at the given time,
	 * whose signing subkey expires the given number of seconds after it was made
	 *
	 * @param userId
	 *            the user ID of the key
	 * @param created
	 *            when the primary key, the subkey and its binding say they were made
	 * @param subkeyExpiresAfterSeconds
	 *            how long after its creation the subkey expires
	 * @return the key with its secret parts
	 */
	static OpenPGPKey ed25519WithExpiringSigningSubkey(final String userId, final Instant created,
		final long subkeyExpiresAfterSeconds) throws PGPException
	{
		SignatureParameters.Callback binding = new SignatureParameters.Callback()
		{
			@Override
			public SignatureParameters apply(final SignatureParameters parameters)
			{
				return parameters.setSignatureCreationTime(Date.from(created))
					.setHashedSubpacketsFunction(subpackets -> {
						subpackets.setKeyExpirationTime(false, subkeyExpiresAfterSeconds);
						return subpackets;
					});
			}
		};
		SignatureParameters.Callback backSignature = new SignatureParameters.Callback()
		{
			@Override
			public SignatureParameters apply(final SignatureParameters parameters)
			{
				return parameters.setSignatureCreationTime(Date.from(created));
			}
		};
		return API.generateKey(PublicKeyPacket.VERSION_4, Date.from(created))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair(), binding,
				backSignature)
			.addUserId(userId).build();
	}

	/**
	 * The key with a revocation of its primary key
	 *
	 * @param key
	 *            the key to revoke
	 * @param reason
	 *            the reason for revocation, one of
	 *            {@link org.bouncycastle.bcpg.sig.RevocationReasonTags}
	 * @param revokedAt
	 *            when the revocation says it was made
	 * @return the revoked key
	 */
	static OpenPGPKey revoked(final OpenPGPKey key, final byte reason, final Instant revokedAt)
		throws PGPException
	{
		return API.editKey(key).revokeKey(revocationAt(revokedAt, reason)).done();
	}

	/**
	 * The key with a revocation of its primary key that carries no reason for revocation at all
	 *
	 * @param key
	 *            the key to revoke
	 * @param revokedAt
	 *            when the revocation says it was made
	 * @return the revoked key
	 */
	static OpenPGPKey revokedWithoutAReason(final OpenPGPKey key, final Instant revokedAt)
		throws PGPException
	{
		return API.editKey(key).revokeKey(new SignatureParameters.Callback()
		{
			@Override
			public SignatureParameters apply(final SignatureParameters parameters)
			{
				return parameters.setSignatureCreationTime(Date.from(revokedAt));
			}
		}).done();
	}

	/**
	 * The key with a revocation of its signing subkey, its primary key untouched
	 *
	 * @param key
	 *            a key with a signing subkey
	 * @param reason
	 *            the reason for revocation, one of
	 *            {@link org.bouncycastle.bcpg.sig.RevocationReasonTags}
	 * @param revokedAt
	 *            when the revocation says it was made
	 * @return the key with the revoked subkey
	 */
	static OpenPGPKey withRevokedSigningSubkey(final OpenPGPKey key, final byte reason,
		final Instant revokedAt) throws PGPException
	{
		OpenPGPComponentKey subkey = key
			.getKey(signingSecretKeyOf(key).getPublicKey().getKeyIdentifier());
		return API.editKey(key).revokeComponentKey(subkey, revocationAt(revokedAt, reason)).done();
	}

	/**
	 * An armored detached signature over the data that says it was made at the given time: binary,
	 * with SHA-512, never expiring. It is made packet by packet and not through the library's
	 * signing API, so that it can be dated before a revocation or after an expiry, which are the
	 * cases a verifier exists for
	 *
	 * @param key
	 *            the key to sign with; its signing subkey signs when it has one, else its primary
	 *            key, whether or not that key counts at the time
	 * @param data
	 *            what is signed
	 * @param created
	 *            when the signature says it was made
	 * @return the armored signature
	 */
	static String signAt(final OpenPGPKey key, final byte[] data, final Instant created)
		throws PGPException, IOException
	{
		return signAs(PGPSignature.BINARY_DOCUMENT, key, data, created);
	}

	/**
	 * As {@link #signAt}, but a text signature (type 0x01), which covers the text and not its line
	 * endings; the data must hold no line ending, so that it is its own canonical form
	 *
	 * @param key
	 *            the key to sign with
	 * @param data
	 *            what is signed, without a line ending
	 * @param created
	 *            when the signature says it was made
	 * @return the armored signature
	 */
	static String signTextAt(final OpenPGPKey key, final byte[] data, final Instant created)
		throws PGPException, IOException
	{
		return signAs(PGPSignature.CANONICAL_TEXT_DOCUMENT, key, data, created);
	}

	private static String signAs(final int signatureType, final OpenPGPKey key, final byte[] data,
		final Instant created) throws PGPException, IOException
	{
		PGPSecretKey secretKey = signingSecretKeyOf(key);
		PGPPublicKey publicKey = secretKey.getPublicKey();
		PGPSignatureGenerator generator = new PGPSignatureGenerator(
			new BcPGPContentSignerBuilder(publicKey.getAlgorithm(), HashAlgorithmTags.SHA512),
			publicKey);
		generator.init(signatureType, secretKey.extractPrivateKey(null));
		PGPSignatureSubpacketGenerator hashed = new PGPSignatureSubpacketGenerator();
		hashed.setSignatureCreationTime(false, Date.from(created));
		hashed.setIssuerFingerprint(false, publicKey);
		PGPSignatureSubpacketGenerator unhashed = new PGPSignatureSubpacketGenerator();
		unhashed.setIssuerKeyID(false, publicKey.getKeyID());
		generator.setHashedSubpackets(hashed.generate());
		generator.setUnhashedSubpackets(unhashed.generate());
		generator.update(data);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ArmoredOutputStream armor = new ArmoredOutputStream(bytes))
		{
			generator.generate().encode(armor);
		}
		return bytes.toString(StandardCharsets.US_ASCII);
	}

	private static SignatureParameters.Callback revocationAt(final Instant revokedAt,
		final byte reason)
	{
		return new SignatureParameters.Callback()
		{
			@Override
			public SignatureParameters apply(final SignatureParameters parameters)
			{
				return parameters.setSignatureCreationTime(Date.from(revokedAt))
					.setHashedSubpacketsFunction(subpackets -> {
						subpackets.setRevocationReason(false, reason, "");
						return subpackets;
					});
			}
		};
	}

	/** The subkey that signs today when there is one, the primary key otherwise */
	private static OpenPGPComponentKey signingKeyOf(final OpenPGPKey key)
	{
		List<OpenPGPComponentKey> signingKeys = key.getSigningKeys();
		return signingKeys.get(signingKeys.size() - 1);
	}

	/**
	 * The secret subkey that can sign when there is one, the primary key otherwise, whether or not
	 * it is valid today: a revoked or expired key is still the key that signed
	 */
	private static PGPSecretKey signingSecretKeyOf(final OpenPGPKey key)
	{
		for (Iterator<PGPSecretKey> secretKeys = key.getPGPSecretKeyRing()
			.getSecretKeys(); secretKeys.hasNext();)
		{
			PGPSecretKey candidate = secretKeys.next();
			if (!candidate.isMasterKey() && candidate.isSigningKey())
			{
				return candidate;
			}
		}
		return key.getPGPSecretKeyRing().getSecretKey();
	}

	private static Date aDayAgo()
	{
		return Date.from(Instant.now().minus(1, ChronoUnit.DAYS));
	}
}
