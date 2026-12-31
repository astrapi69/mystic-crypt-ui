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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.SignatureParameters;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;

/**
 * A subkey given a later expiry through the hardened child, the real one: this JVM's java starts
 * the application with {@code --cli release-key extend-subkey}. The key is a throwaway made here at
 * run time, and its passphrase is made up per run (#642)
 */
class ExtendingASubkeyTest
{

	/** Later than the subkey expires, which is in a month */
	private static final LocalDate NEW_DAY = LocalDate.now(ZoneOffset.UTC).plusYears(2);

	@TempDir
	Path directory;

	private final String passphrase = TestPasswords.throwaway();

	private Path keyFile;

	private Path certificateFile;

	private Path extendedFile;

	private String subkey;

	@BeforeEach
	void writeAThrowawayKeyWithAnExpiringSubkey() throws IOException, PGPException
	{
		OpenPGPKey key = new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(30, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair(),
				SignatureParameters.Callback.Util.modifyHashedSubpackets(subpackets -> {
					subpackets.setKeyExpirationTime(false, Duration.ofDays(60).toSeconds());
					return subpackets;
				}), null)
			.addUserId("Throwaway <throwaway@example.invalid>").build(passphrase.toCharArray());
		keyFile = Files.writeString(directory.resolve("release-key-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		certificateFile = Files.writeString(directory.resolve("release-key-public.asc"),
			key.toCertificate().toAsciiArmoredString(), StandardCharsets.US_ASCII);
		extendedFile = directory.resolve("release-key-extended-public.asc");
		subkey = HexFormat.of().withUpperCase()
			.formatHex(subkeyOf(key).getKeyIdentifier().getFingerprint());
	}

	private static OpenPGPComponentKey subkeyOf(final OpenPGPCertificate key)
	{
		return key.getKeys().stream().filter(component -> !component.isPrimaryKey()).findFirst()
			.orElseThrow();
	}

	private OpenPgpKeyMaintenanceAnswer extend(final char[] typed) throws IOException
	{
		return new KeyMaintenanceForPlugins().extendSubkey(new OpenPgpSubkeyExtensionRequest(
			keyFile, certificateFile, subkey, NEW_DAY, extendedFile), typed);
	}

	@Test
	@DisplayName("the subkey expires on the new day in a new file with public keys only, and the files read stay")
	void theSubkeyExpiresLater() throws IOException
	{
		byte[] keyBefore = Files.readAllBytes(keyFile);
		byte[] certificateBefore = Files.readAllBytes(certificateFile);
		char[] typed = passphrase.toCharArray();

		OpenPgpKeyMaintenanceAnswer answer = extend(typed);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("extended: " + extendedFile), answer.toString());
		assertTrue(answer.detail().contains(subkey), answer.toString());
		assertArrayEquals(new char[typed.length], typed);
		OpenPGPCertificate written = new BcOpenPGPApi().readKeyOrCertificate()
			.parseCertificateOrKey(Files.readString(extendedFile, StandardCharsets.US_ASCII));
		assertFalse(written instanceof OpenPGPKey, "nothing secret is written");
		assertEquals(NEW_DAY.atStartOfDay(ZoneOffset.UTC).toInstant(),
			subkeyOf(written).getKeyExpirationDateAt(new Date()).toInstant());
		assertArrayEquals(keyBefore, Files.readAllBytes(keyFile));
		assertArrayEquals(certificateBefore, Files.readAllBytes(certificateFile));
	}

	@Test
	@DisplayName("a wrong passphrase is refused, and nothing is written")
	void aWrongPassphraseExtendsNothing() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = extend(TestPasswords.throwawayChars());

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertFalse(Files.exists(extendedFile), "nothing is written");
	}

	@Test
	@DisplayName("a file that is there is not overwritten")
	void aFileThatIsThereStays() throws IOException
	{
		Files.writeString(extendedFile, "an earlier public key");

		OpenPgpKeyMaintenanceAnswer answer = extend(passphrase.toCharArray());

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("an earlier public key", Files.readString(extendedFile));
	}

	@Test
	@DisplayName("a copy of the secret keys names the new day when it is made with the new public key, and the old one without it")
	void aCopyMadeWithTheNewPublicKeyNamesTheNewDay() throws IOException
	{
		assertEquals(Outcome.DONE, extend(passphrase.toCharArray()).outcome());

		assertEquals(NEW_DAY.atStartOfDay(ZoneOffset.UTC).toInstant(),
			expiryInACopyMadeWith(extendedFile, directory.resolve("with.asc")));
		assertEquals(expiryInACopyMadeWith(certificateFile, directory.resolve("with-the-old.asc")),
			expiryInACopyMadeWith(null, directory.resolve("without.asc")));
	}

	private Instant expiryInACopyMadeWith(final Path publicKey, final Path copy) throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = new KeyMaintenanceForPlugins().copySecretKeys(
			new OpenPgpKeyCopyRequest(keyFile, publicKey, List.of(subkey), copy),
			passphrase.toCharArray(), passphrase.toCharArray());
		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		return subkeyOf(new BcOpenPGPApi().readKeyOrCertificate()
			.parseKey(Files.readString(copy, StandardCharsets.US_ASCII)))
				.getKeyExpirationDateAt(new Date()).toInstant();
	}
}
