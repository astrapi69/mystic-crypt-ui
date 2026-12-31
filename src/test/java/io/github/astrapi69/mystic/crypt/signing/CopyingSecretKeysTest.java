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
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.OpenPGPKey.OpenPGPSecretKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;

/**
 * Secret keys copied through the hardened child, the real one: this JVM's java starts the
 * application with {@code --cli release-key copy-secret}. The key is a throwaway made here at run
 * time, and both passphrases are made up per run (#642)
 */
class CopyingSecretKeysTest
{

	@TempDir
	Path directory;

	private final String passphrase = TestPasswords.throwaway();

	private final String copyPassphrase = TestPasswords.throwaway();

	private Path keyFile;

	private Path copyFile;

	private String primaryKey;

	private String signingSubkey;

	@BeforeEach
	void writeAThrowawayKey() throws IOException, PGPException
	{
		OpenPGPKey key = new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId("Throwaway <throwaway@example.invalid>").build(passphrase.toCharArray());
		keyFile = Files.writeString(directory.resolve("release-key-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		copyFile = directory.resolve("ci-subkey.asc");
		primaryKey = HexFormat.of().withUpperCase().formatHex(key.getFingerprint());
		signingSubkey = key.getSigningKeys().stream().filter(signing -> !signing.isPrimaryKey())
			.map(CopyingSecretKeysTest::fingerprintOf).findFirst().orElseThrow();
	}

	private static String fingerprintOf(final OpenPGPComponentKey key)
	{
		return HexFormat.of().withUpperCase().formatHex(key.getKeyIdentifier().getFingerprint());
	}

	private OpenPgpKeyMaintenanceAnswer copy(final List<String> fingerprints, final char[] opening,
		final char[] ofTheCopy) throws IOException
	{
		return new KeyMaintenanceForPlugins().copySecretKeys(
			new OpenPgpKeyCopyRequest(keyFile, null, fingerprints, copyFile), opening, ofTheCopy);
	}

	private static OpenPGPSecretKey secretKeyOf(final OpenPGPKey key, final String fingerprint)
	{
		return key.getSecretKeys().values().stream()
			.filter(secretKey -> fingerprintOf(secretKey).equals(fingerprint)).findFirst()
			.orElseThrow();
	}

	@Test
	@DisplayName("a copy of the subkey alone opens with its own passphrase only and holds no secret part of the primary key")
	void theSubkeyAloneWithAPassphraseOfItsOwn() throws IOException, PGPException
	{
		byte[] before = Files.readAllBytes(keyFile);
		char[] opening = passphrase.toCharArray();
		char[] ofTheCopy = copyPassphrase.toCharArray();

		OpenPgpKeyMaintenanceAnswer answer = copy(List.of(signingSubkey), opening, ofTheCopy);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("copied: " + copyFile), answer.toString());
		assertArrayEquals(new char[opening.length], opening, "the opening passphrase");
		assertArrayEquals(new char[ofTheCopy.length], ofTheCopy, "the passphrase of the copy");
		OpenPGPKey written = new BcOpenPGPApi().readKeyOrCertificate()
			.parseKey(Files.readString(copyFile, StandardCharsets.US_ASCII));
		assertTrue(secretKeyOf(written, primaryKey).getPGPSecretKey().isPrivateKeyEmpty(),
			"only a stub of the primary key");
		OpenPGPSecretKey copied = secretKeyOf(written, signingSubkey);
		assertFalse(copied.getPGPSecretKey().isPrivateKeyEmpty(), "the subkey's secret part");
		assertTrue(copied.isPassphraseCorrect(copyPassphrase.toCharArray()),
			"the passphrase of the copy opens it");
		assertFalse(copied.isPassphraseCorrect(passphrase.toCharArray()),
			"the passphrase of the key does not");
		assertArrayEquals(before, Files.readAllBytes(keyFile), "the key's own file");
	}

	@Test
	@DisplayName("a copy of the primary key and its subkey holds the secret parts of both")
	void theWholeKeyWithTheSamePassphrase() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = copy(List.of(primaryKey, signingSubkey),
			passphrase.toCharArray(), passphrase.toCharArray());

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		OpenPGPKey written = new BcOpenPGPApi().readKeyOrCertificate()
			.parseKey(Files.readString(copyFile, StandardCharsets.US_ASCII));
		for (String fingerprint : List.of(primaryKey, signingSubkey))
		{
			OpenPGPSecretKey copied = secretKeyOf(written, fingerprint);
			assertFalse(copied.getPGPSecretKey().isPrivateKeyEmpty(), fingerprint);
			assertTrue(copied.isPassphraseCorrect(passphrase.toCharArray()), fingerprint);
		}
	}

	@Test
	@DisplayName("the subkey of a copy signs with the passphrase of the copy, and with no other one")
	void theCopySignsWithItsOwnPassphrase() throws IOException
	{
		copy(List.of(signingSubkey), passphrase.toCharArray(), copyPassphrase.toCharArray());
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins();

		OpenPgpKeyMaintenanceAnswer signed = keyMaintenance.tryToSign(copyFile, signingSubkey,
			copyPassphrase.toCharArray());
		OpenPgpKeyMaintenanceAnswer refused = keyMaintenance.tryToSign(copyFile, signingSubkey,
			passphrase.toCharArray());

		assertEquals(Outcome.DONE, signed.outcome(), signed.toString());
		assertEquals(Outcome.REFUSED, refused.outcome(), refused.toString());
	}

	@Test
	@DisplayName("a wrong passphrase is refused, and no copy is written")
	void aWrongPassphraseCopiesNothing() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = copy(List.of(signingSubkey),
			TestPasswords.throwawayChars(), copyPassphrase.toCharArray());

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertFalse(Files.exists(copyFile), "nothing is written");
	}

	@Test
	@DisplayName("a file that is there is not overwritten")
	void aFileThatIsThereStays() throws IOException
	{
		Files.writeString(copyFile, "an earlier copy");

		OpenPgpKeyMaintenanceAnswer answer = copy(List.of(signingSubkey), passphrase.toCharArray(),
			copyPassphrase.toCharArray());

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("an earlier copy", Files.readString(copyFile));
	}
}
