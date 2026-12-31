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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;

import org.bouncycastle.bcpg.ArmoredInputStream;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPPublicKey;
import org.bouncycastle.openpgp.PGPSignature;
import org.bouncycastle.openpgp.PGPSignatureList;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.bouncycastle.openpgp.bc.BcPGPObjectFactory;
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;

/**
 * A revocation certificate made through the hardened child, the real one: this JVM's java starts
 * the application with {@code --cli release-key revocation-certificate}. The key is a throwaway
 * made here at run time, and its passphrase is made up per run (#642)
 */
class MakingARevocationCertificateTest
{

	@TempDir
	Path directory;

	private final String passphrase = TestPasswords.throwaway();

	private Path keyFile;

	private Path certificateFile;

	private PGPPublicKey primaryKey;

	private String fingerprint;

	@BeforeEach
	void writeAThrowawayKey() throws IOException, PGPException
	{
		OpenPGPKey key = new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId("Throwaway <throwaway@example.invalid>").build(passphrase.toCharArray());
		keyFile = Files.writeString(directory.resolve("release-key-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		certificateFile = directory.resolve("release-key-revoke.asc");
		primaryKey = key.getPrimaryKey().getPGPPublicKey();
		fingerprint = HexFormat.of().withUpperCase().formatHex(primaryKey.getFingerprint());
	}

	private OpenPgpKeyMaintenanceAnswer make(final char[] typed) throws IOException
	{
		return new KeyMaintenanceForPlugins().makeRevocationCertificate(
			new OpenPgpRevocationCertificateRequest(keyFile, fingerprint, certificateFile), typed);
	}

	/** The one signature in the file, once the colon before its first line is gone */
	private PGPSignature revocationInTheFile() throws IOException
	{
		String text = Files.readString(certificateFile, StandardCharsets.US_ASCII);
		assertTrue(text.contains("\n:-----BEGIN "),
			"a colon keeps it from being imported: " + text);
		byte[] block = text.substring(text.indexOf(":-----BEGIN ") + 1)
			.getBytes(StandardCharsets.US_ASCII);
		PGPSignatureList signatures = (PGPSignatureList)new BcPGPObjectFactory(
			new ArmoredInputStream(new ByteArrayInputStream(block))).nextObject();
		assertEquals(1, signatures.size());
		return signatures.get(0);
	}

	@Test
	@DisplayName("the certificate revokes the primary key, and the file it is read from stays")
	void theCertificateRevokesTheKey() throws IOException, PGPException
	{
		byte[] keyBefore = Files.readAllBytes(keyFile);
		char[] typed = passphrase.toCharArray();

		OpenPgpKeyMaintenanceAnswer answer = make(typed);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("written: " + certificateFile), answer.toString());
		assertTrue(answer.detail().contains(fingerprint), answer.toString());
		assertArrayEquals(new char[typed.length], typed);
		PGPSignature revocation = revocationInTheFile();
		assertEquals(PGPSignature.KEY_REVOCATION, revocation.getSignatureType());
		revocation.init(new BcPGPContentVerifierBuilderProvider(), primaryKey);
		assertTrue(revocation.verifyCertification(primaryKey), "signed by the key itself");
		assertArrayEquals(keyBefore, Files.readAllBytes(keyFile));
	}

	@Test
	@DisplayName("a wrong passphrase is refused, and nothing is written")
	void aWrongPassphraseMakesNoCertificate() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = make(TestPasswords.throwawayChars());

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertFalse(Files.exists(certificateFile), "nothing is written");
	}

	@Test
	@DisplayName("a file that is there is not overwritten")
	void aFileThatIsThereStays() throws IOException
	{
		Files.writeString(certificateFile, "an earlier certificate");

		OpenPgpKeyMaintenanceAnswer answer = make(passphrase.toCharArray());

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("an earlier certificate", Files.readString(certificateFile));
	}
}
