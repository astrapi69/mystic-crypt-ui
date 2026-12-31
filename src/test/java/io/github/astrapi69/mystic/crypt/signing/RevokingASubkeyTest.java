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
package io.github.astrapi69.mystic.crypt.signing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest.Reason;

/**
 * A subkey revoked through the hardened child, the real one: this JVM's java starts the application
 * with {@code --cli release-key revoke-subkey}. The key is a throwaway made here at run time, and
 * its passphrase is made up per run (#642)
 */
class RevokingASubkeyTest
{

	@TempDir
	Path directory;

	private final String passphrase = TestPasswords.throwaway();

	private Path keyFile;

	private Path certificateFile;

	private Path revokedFile;

	private String replaced;

	private String current;

	@BeforeEach
	void writeAThrowawayKeyWithTwoSubkeys() throws IOException, PGPException
	{
		OpenPGPKey key = new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId("Throwaway <throwaway@example.invalid>").build(passphrase.toCharArray());
		keyFile = Files.writeString(directory.resolve("release-key-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		certificateFile = Files.writeString(directory.resolve("release-key-public.asc"),
			key.toCertificate().toAsciiArmoredString(), StandardCharsets.US_ASCII);
		revokedFile = directory.resolve("release-key-revoked-public.asc");
		List<String> subkeys = key.getSigningKeys().stream()
			.filter(signing -> !signing.isPrimaryKey()).map(RevokingASubkeyTest::fingerprintOf)
			.toList();
		replaced = subkeys.getFirst();
		current = subkeys.getLast();
	}

	private static String fingerprintOf(final OpenPGPComponentKey key)
	{
		return HexFormat.of().withUpperCase().formatHex(key.getKeyIdentifier().getFingerprint());
	}

	private OpenPgpKeyMaintenanceAnswer revoke(final Reason reason, final char[] typed)
		throws IOException
	{
		return new KeyMaintenanceForPlugins().revokeSubkey(new OpenPgpSubkeyRevocationRequest(
			keyFile, certificateFile, replaced, reason, revokedFile), typed);
	}

	/** Whether nothing the revoked subkey signed counts any more, as the revocation says */
	private static boolean nothingSignedCounts(final OpenPGPCertificate certificate,
		final String subkey)
	{
		PGPSignature revocation = certificate.getKeys().stream()
			.filter(key -> subkey.equals(fingerprintOf(key))).findFirst().orElseThrow()
			.getPGPPublicKey().getSignaturesOfType(PGPSignature.SUBKEY_REVOCATION).next();
		return revocation.isHardRevocation();
	}

	@ParameterizedTest
	@EnumSource(Reason.class)
	@DisplayName("the subkey is revoked for the reason in a new file with public keys only, the other one signs on, and the files read stay")
	void theSubkeyIsRevoked(final Reason reason) throws IOException
	{
		byte[] keyBefore = Files.readAllBytes(keyFile);
		byte[] certificateBefore = Files.readAllBytes(certificateFile);
		char[] typed = passphrase.toCharArray();

		OpenPgpKeyMaintenanceAnswer answer = revoke(reason, typed);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("revoked: " + revokedFile), answer.toString());
		assertTrue(answer.detail().contains(replaced), answer.toString());
		assertArrayEquals(new char[typed.length], typed);
		OpenPGPCertificate written = new BcOpenPGPApi().readKeyOrCertificate()
			.parseCertificateOrKey(Files.readString(revokedFile, StandardCharsets.US_ASCII));
		assertFalse(written instanceof OpenPGPKey, "nothing secret is written");
		assertEquals(List.of(replaced),
			written.getKeys().stream().filter(key -> key.getRevocation() != null)
				.map(RevokingASubkeyTest::fingerprintOf).toList());
		assertEquals(reason == Reason.COMPROMISED, nothingSignedCounts(written, replaced));
		assertTrue(written.getSigningKeys().stream().map(RevokingASubkeyTest::fingerprintOf)
			.toList().contains(current), "the subkey that takes its place signs");
		assertArrayEquals(keyBefore, Files.readAllBytes(keyFile));
		assertArrayEquals(certificateBefore, Files.readAllBytes(certificateFile));
	}

	@Test
	@DisplayName("a wrong passphrase is refused, and nothing is written")
	void aWrongPassphraseRevokesNothing() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = revoke(Reason.SUPERSEDED,
			TestPasswords.throwawayChars());

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertFalse(Files.exists(revokedFile), "nothing is written");
	}

	@Test
	@DisplayName("a file that is there is not overwritten")
	void aFileThatIsThereStays() throws IOException
	{
		Files.writeString(revokedFile, "an earlier revocation");

		OpenPgpKeyMaintenanceAnswer answer = revoke(Reason.SUPERSEDED, passphrase.toCharArray());

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("an earlier revocation", Files.readString(revokedFile));
	}
}
