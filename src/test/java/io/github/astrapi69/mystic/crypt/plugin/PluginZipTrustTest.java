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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.bouncycastle.bcpg.ArmoredInputStream;
import org.bouncycastle.bcpg.sig.RevocationReasonTags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureKind;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipVerdict.Outcome;

/**
 * What {@link PluginZipTrust} makes of a plugin zip and its detached signature, with keys made at
 * run time and a zip written in the test (#1093): every case that is not a valid signature of the
 * pinned key must come back as a verdict that is not trusted
 */
class PluginZipTrustTest
{

	@TempDir
	Path directory;

	private OpenPGPKey trustedKey;

	private PluginTrustSet trust;

	private byte[] zipBytes;

	private Path zip;

	@BeforeEach
	void makeTheKeyAndTheZip() throws Exception
	{
		trustedKey = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("plugins <plugins@example.invalid>");
		trust = trustSetOf(trustedKey);
		zipBytes = aPluginZip();
		zip = directory.resolve("demo-plugin-1.0.0.zip");
		Files.write(zip, zipBytes);
	}

	@Test
	@DisplayName("a zip signed by the pinned key of a trusted certificate is trusted, with both fingerprints and its SHA-256")
	void judge_signedByTheTrustedKey_isTrusted() throws Exception
	{
		sign(trustedKey, zipBytes);

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.SIGNED_BY_TRUSTED_KEY, verdict.outcome());
		assertTrue(verdict.trusted());
		assertEquals(ThrowawayOpenPgpKeys.fingerprintOf(trustedKey),
			verdict.primaryKeyFingerprint());
		assertEquals(ThrowawayOpenPgpKeys.signingFingerprintOf(trustedKey),
			verdict.signingKeyFingerprint());
		assertEquals(List.of("plugins <plugins@example.invalid>"), verdict.userIds());
		assertEquals("", verdict.reason());
		assertEquals(sha256Of(zipBytes), verdict.sha256());
		assertEquals(zip, verdict.zip());
	}

	@Test
	@DisplayName("a zip without a .asc beside it is named as having no signature, and is not trusted")
	void judge_noSignatureFile_isNotTrusted() throws Exception
	{
		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.NO_SIGNATURE_FILE, verdict.outcome());
		assertFalse(verdict.trusted());
		assertEquals(sha256Of(zipBytes), verdict.sha256());
		assertEquals("", verdict.signingKeyFingerprint());
	}

	@Test
	@DisplayName("a signature by a key that is not in the trust set does not verify, and the reason is the library's")
	void judge_signedByAnUntrustedKey_isNotValid() throws Exception
	{
		OpenPGPKey stranger = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("stranger <s@example.invalid>");
		sign(stranger, zipBytes);

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome());
		assertFalse(verdict.trusted());
		assertTrue(verdict.reason().contains("none of the given ones"), verdict.reason());
		assertEquals("", verdict.signingKeyFingerprint());
	}

	@Test
	@DisplayName("a zip changed after it was signed does not verify, and the verdict names no signer, since nothing verified")
	void judge_tamperedZip_isNotValid() throws Exception
	{
		sign(trustedKey, zipBytes);
		Files.write(zip, aPluginZip("a changed description"));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome());
		assertTrue(verdict.reason().contains("does not match the file"), verdict.reason());
		assertEquals("", verdict.primaryKeyFingerprint());
		assertEquals("", verdict.signingKeyFingerprint());
		assertEquals(List.of(), verdict.userIds());
		assertEquals(sha256Of(Files.readAllBytes(zip)), verdict.sha256());
	}

	@Test
	@DisplayName("a pin counts only beside its own certificate: another entry that pins this certificate's signing key does not make its signature trusted")
	void judge_pinBesideAnotherCertificate_isNotTrusted() throws Exception
	{
		sign(trustedKey, zipBytes);
		OpenPGPKey other = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("other <other@example.invalid>");
		PluginTrustSet crossed = PluginTrustSet.of(
			new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(trustedKey),
				ThrowawayOpenPgpKeys.fingerprintOf(trustedKey)),
			new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(other),
				ThrowawayOpenPgpKeys.signingFingerprintOf(trustedKey)));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, crossed);

		assertEquals(Outcome.SIGNING_KEY_NOT_PINNED, verdict.outcome());
		assertFalse(verdict.trusted());
	}

	@Test
	@DisplayName("of two signatures, the one by the pinned key of a trusted certificate counts, though the first is valid and by a key that is not pinned")
	void judge_secondSignatureByAPinnedKey_isTrusted() throws Exception
	{
		OpenPGPKey second = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("second <second@example.invalid>");
		Files
			.writeString(
				PluginZipTrust.signatureOf(zip), ThrowawayOpenPgpKeys.sign(trustedKey, zipBytes)
					+ "\n" + ThrowawayOpenPgpKeys.sign(second, zipBytes),
				StandardCharsets.US_ASCII);
		PluginTrustSet both = PluginTrustSet.of(
			new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(trustedKey),
				ThrowawayOpenPgpKeys.fingerprintOf(trustedKey)),
			new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(second),
				ThrowawayOpenPgpKeys.signingFingerprintOf(second)));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, both);

		assertEquals(Outcome.SIGNED_BY_TRUSTED_KEY, verdict.outcome(), verdict.reason());
		assertEquals(ThrowawayOpenPgpKeys.signingFingerprintOf(second),
			verdict.signingKeyFingerprint());
	}

	@Test
	@DisplayName("a trusted certificate that cannot be read is named as such, not by the temporary file the check wrote it to")
	void judge_unreadableCertificate_reasonNamesNoTemporaryFile() throws Exception
	{
		sign(trustedKey, zipBytes);
		PluginTrustSet unreadable = PluginTrustSet.of(new PluginTrustSet.Key(
			"this is no certificate", ThrowawayOpenPgpKeys.signingFingerprintOf(trustedKey)));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, unreadable);

		assertEquals(Outcome.CANNOT_BE_CHECKED, verdict.outcome());
		assertFalse(verdict.reason().contains("plugin-trust-"), verdict.reason());
		assertTrue(verdict.reason().contains("the trusted certificate"), verdict.reason());
	}

	@ParameterizedTest(name = "when no entry is pinned, {0}")
	@MethodSource("trustSetsWhoseTellingAnswerIsNotTheFirst")
	void judge_noEntryPinned_theMostTellingAnswerDecides(final String description,
		final TrustSetMaker trustSetMaker, final boolean tampered, final Outcome expectedOutcome,
		final String expectedReasonPart) throws Exception
	{
		OpenPGPKey stranger = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("stranger <s@example.invalid>");
		sign(trustedKey, zipBytes);
		if (tampered)
		{
			Files.write(zip, aPluginZip("a changed description"));
		}

		PluginZipVerdict verdict = PluginZipTrust.judge(zip,
			trustSetMaker.of(trustedKey, stranger));

		assertEquals(expectedOutcome, verdict.outcome(), verdict.reason());
		assertTrue(verdict.reason().contains(expectedReasonPart), verdict.reason());
	}

	static Stream<Arguments> trustSetsWhoseTellingAnswerIsNotTheFirst()
	{
		return Stream.of(Arguments.of(
			"a valid signature by a key that is not pinned outweighs a certificate that cannot be read",
			(TrustSetMaker)(trusted, stranger) -> PluginTrustSet.of(unreadableEntry(),
				entryPinnedToThePrimaryOf(trusted)),
			false, Outcome.SIGNING_KEY_NOT_PINNED, "not the pinned signing key"),
			Arguments.of(
				"a signature by a trusted key that does not verify outweighs a certificate that cannot be read",
				(TrustSetMaker)(trusted, stranger) -> PluginTrustSet.of(unreadableEntry(),
					pinnedEntryOf(trusted)),
				true, Outcome.SIGNATURE_NOT_VALID, "does not match the file"),
			Arguments.of(
				"a signature by a trusted key that does not verify outweighs a signature by none of the keys",
				(TrustSetMaker)(trusted, stranger) -> PluginTrustSet.of(pinnedEntryOf(stranger),
					pinnedEntryOf(trusted)),
				true, Outcome.SIGNATURE_NOT_VALID, "does not match the file"),
			Arguments.of("a check that could not be made outweighs a signature by none of the keys",
				(TrustSetMaker)(trusted, stranger) -> PluginTrustSet.of(pinnedEntryOf(stranger),
					unreadableEntry()),
				false, Outcome.CANNOT_BE_CHECKED, "the trusted certificate"));
	}

	@Test
	@DisplayName("a signature cut short at any length, or with any one byte inverted, gives a verdict, never an exception")
	void judge_damagedSignature_givesAVerdictNeverAnException() throws Exception
	{
		byte[] signatureBytes = dearmored(ThrowawayOpenPgpKeys.sign(trustedKey, zipBytes));
		List<String> escaped = new ArrayList<>();
		for (int length = 0; length < signatureBytes.length; length++)
		{
			escaped.add(
				escapedWith(Arrays.copyOf(signatureBytes, length), "cut to " + length + " bytes"));
		}
		for (int index = 0; index < signatureBytes.length; index++)
		{
			byte[] changed = signatureBytes.clone();
			changed[index] = (byte)~changed[index];
			escaped.add(escapedWith(changed, "byte " + index + " inverted"));
		}

		assertEquals(List.of(), escaped.stream().filter(damage -> !damage.isEmpty()).toList(),
			"of " + signatureBytes.length + " bytes, these damaged signatures threw");
	}

	/**
	 * Judges the zip with the given signature bytes
	 *
	 * @return empty when a verdict came back, else the damage and the exception it threw
	 */
	private String escapedWith(final byte[] signatureBytes, final String damage) throws IOException
	{
		Files.write(PluginZipTrust.signatureOf(zip), signatureBytes);
		try
		{
			PluginZipTrust.judge(zip, trust);
			return "";
		}
		catch (IOException | RuntimeException escapedException)
		{
			return damage + ": " + escapedException;
		}
	}

	@Test
	@DisplayName("a signature of another zip does not verify for this one")
	void judge_signatureOfAnotherZip_isNotValid() throws Exception
	{
		sign(trustedKey, aPluginZip("another plugin"));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome());
		assertFalse(verdict.trusted());
	}

	@Test
	@DisplayName("a valid signature by another subkey than the pinned one is refused, whatever its primary key")
	void judge_validButNotThePinnedSigningKey_isNotTrusted() throws Exception
	{
		sign(trustedKey, zipBytes);
		String primaryFingerprint = ThrowawayOpenPgpKeys.fingerprintOf(trustedKey);
		PluginTrustSet pinnedToThePrimary = PluginTrustSet.of(new PluginTrustSet.Key(
			ThrowawayOpenPgpKeys.publicKeyOf(trustedKey), primaryFingerprint));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, pinnedToThePrimary);

		assertEquals(Outcome.SIGNING_KEY_NOT_PINNED, verdict.outcome());
		assertFalse(verdict.trusted());
		assertEquals(ThrowawayOpenPgpKeys.signingFingerprintOf(trustedKey),
			verdict.signingKeyFingerprint());
		assertTrue(verdict.reason().contains("not the pinned signing key"), verdict.reason());
	}

	@Test
	@DisplayName("an empty trust set trusts nothing, even a zip with a signature file")
	void judge_emptyTrustSet_cannotBeChecked() throws Exception
	{
		sign(trustedKey, zipBytes);

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, PluginTrustSet.EMPTY);

		assertEquals(Outcome.CANNOT_BE_CHECKED, verdict.outcome());
		assertFalse(verdict.trusted());
	}

	@ParameterizedTest(name = "a signature file that is {0} cannot be checked and is not trusted")
	@MethodSource("signatureFilesThatAreNoSignature")
	void judge_unusableSignatureFile_cannotBeChecked(final String description, final byte[] content)
		throws Exception
	{
		Files.write(PluginZipTrust.signatureOf(zip), content);

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertEquals(Outcome.CANNOT_BE_CHECKED, verdict.outcome(), description);
		assertFalse(verdict.trusted());
		assertFalse(verdict.reason().isEmpty());
		assertEquals(sha256Of(zipBytes), verdict.sha256());
	}

	static Stream<Arguments> signatureFilesThatAreNoSignature()
	{
		return Stream.of(Arguments.of("empty", new byte[0]),
			Arguments.of("plain text",
				"this is not a signature".getBytes(StandardCharsets.US_ASCII)),
			Arguments.of("an armor with nothing in it",
				"-----BEGIN PGP SIGNATURE-----\n\n-----END PGP SIGNATURE-----\n"
					.getBytes(StandardCharsets.US_ASCII)),
			Arguments.of("larger than the library reads", new byte[1024 * 1024 + 1]));
	}

	@ParameterizedTest(name = "a zip signed an hour before {0} is not trusted, and the reason is the library's")
	@MethodSource("revocationsThatCountForEverySignature")
	void judge_signedBeforeARevocationThatCountsForEverySignature_isNotTrusted(
		final String description, final Revocation revocation, final String expectedReason)
		throws Exception
	{
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		OpenPGPKey revokedKey = revocation.of(trustedKey, now.minus(1, ChronoUnit.HOURS));
		signAt(revokedKey, zipBytes, now.minus(2, ChronoUnit.HOURS));

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trustSetOf(revokedKey));

		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome(), description);
		assertFalse(verdict.trusted());
		assertEquals(expectedReason, verdict.reason());
	}

	static Stream<Arguments> revocationsThatCountForEverySignature()
	{
		return Stream.of(
			Arguments.of("its signing subkey was revoked as compromised",
				(Revocation)(key, at) -> ThrowawayOpenPgpKeys.withRevokedSigningSubkey(key,
					RevocationReasonTags.KEY_COMPROMISED, at),
				"the subkey that signed is revoked"),
			Arguments.of("its primary key was revoked as compromised",
				(Revocation)(key, at) -> ThrowawayOpenPgpKeys.revoked(key,
					RevocationReasonTags.KEY_COMPROMISED, at),
				"the signer's primary key is revoked"),
			Arguments.of("its primary key was revoked without a reason",
				(Revocation)ThrowawayOpenPgpKeys::revokedWithoutAReason,
				"the signer's primary key is revoked"));
	}

	@ParameterizedTest(name = "a key {0} keeps the zip it signed before trusted, and not one it signed after")
	@MethodSource("revocationsThatCountFromTheirTimeOn")
	void judge_revokedFromThenOn_trustsWhatItSignedBefore_notAfter(final String description,
		final Revocation revocation, final String expectedReason) throws Exception
	{
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		OpenPGPKey revokedKey = revocation.of(trustedKey, now.minus(1, ChronoUnit.HOURS));
		PluginTrustSet revokedTrust = trustSetOf(revokedKey);

		signAt(revokedKey, zipBytes, now.minus(2, ChronoUnit.HOURS));
		PluginZipVerdict before = PluginZipTrust.judge(zip, revokedTrust);
		signAt(revokedKey, zipBytes, now.minus(30, ChronoUnit.MINUTES));
		PluginZipVerdict after = PluginZipTrust.judge(zip, revokedTrust);

		assertEquals(Outcome.SIGNED_BY_TRUSTED_KEY, before.outcome(), before.reason());
		assertTrue(before.trusted());
		assertEquals(Outcome.SIGNATURE_NOT_VALID, after.outcome(), description);
		assertFalse(after.trusted());
		assertEquals(expectedReason, after.reason());
	}

	static Stream<Arguments> revocationsThatCountFromTheirTimeOn()
	{
		return Stream.of(
			Arguments.of("whose primary key was superseded",
				(Revocation)(key, at) -> ThrowawayOpenPgpKeys.revoked(key,
					RevocationReasonTags.KEY_SUPERSEDED, at),
				"the signer's primary key is revoked"),
			Arguments.of("whose primary key was retired",
				(Revocation)(key, at) -> ThrowawayOpenPgpKeys.revoked(key,
					RevocationReasonTags.KEY_RETIRED, at),
				"the signer's primary key is revoked"),
			Arguments.of("whose signing subkey was superseded",
				(Revocation)(key, at) -> ThrowawayOpenPgpKeys.withRevokedSigningSubkey(key,
					RevocationReasonTags.KEY_SUPERSEDED, at),
				"the subkey that signed is revoked"),
			Arguments.of(
				"whose signing subkey was retired", (Revocation)(key, at) -> ThrowawayOpenPgpKeys
					.withRevokedSigningSubkey(key, RevocationReasonTags.KEY_RETIRED, at),
				"the subkey that signed is revoked"));
	}

	@Test
	@DisplayName("a signing subkey that expired keeps the zip it signed before trusted, and not one it signed after")
	void judge_signingSubkeyExpired_trustsWhatItSignedBefore_notAfter() throws Exception
	{
		Instant made = Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(10, ChronoUnit.DAYS);
		OpenPGPKey expiringKey = ThrowawayOpenPgpKeys.ed25519WithExpiringSigningSubkey(
			"plugins <plugins@example.invalid>", made, ChronoUnit.DAYS.getDuration().toSeconds());
		PluginTrustSet expiringTrust = trustSetOf(expiringKey);

		signAt(expiringKey, zipBytes, made.plus(1, ChronoUnit.HOURS));
		PluginZipVerdict before = PluginZipTrust.judge(zip, expiringTrust);
		signAt(expiringKey, zipBytes, made.plus(2, ChronoUnit.DAYS));
		PluginZipVerdict after = PluginZipTrust.judge(zip, expiringTrust);

		assertEquals(Outcome.SIGNED_BY_TRUSTED_KEY, before.outcome(), before.reason());
		assertTrue(before.trusted());
		assertEquals(Outcome.SIGNATURE_NOT_VALID, after.outcome());
		assertFalse(after.trusted());
		assertEquals("the subkey that signed had expired on " + made.plus(1, ChronoUnit.DAYS)
			+ ", before the signature was made", after.reason());
	}

	@Test
	@DisplayName("a zip that is not a file is no verdict at all but an error")
	void judge_missingZip_throws()
	{
		assertThrows(IOException.class,
			() -> PluginZipTrust.judge(directory.resolve("absent.zip"), trust));
	}

	@Test
	@DisplayName("a valid text signature by the pinned key is not trusted, since it does not cover line endings")
	void judge_textSignatureByThePinnedKey_isNotTrusted() throws Exception
	{
		byte[] withoutLineEnding = "a file that holds no line ending at all"
			.getBytes(StandardCharsets.US_ASCII);
		Files.write(zip, withoutLineEnding);
		Files.writeString(
			PluginZipTrust.signatureOf(zip), ThrowawayOpenPgpKeys.signTextAt(trustedKey,
				withoutLineEnding, Instant.now().minus(1, ChronoUnit.MINUTES)),
			StandardCharsets.US_ASCII);
		Path keyFile = Files.writeString(directory.resolve("trusted-key.asc"),
			ThrowawayOpenPgpKeys.publicKeyOf(trustedKey), StandardCharsets.US_ASCII);
		OpenPgpSignatureCheck library = OpenPgpSignatures.verifyDetached(zip,
			PluginZipTrust.signatureOf(zip), keyFile);
		assertTrue(library.valid(),
			"the library takes the signature as valid: " + library.reason());
		assertEquals(OpenPgpSignatureKind.TEXT, library.kind());

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, trust);

		assertFalse(verdict.trusted(), "a text signature is no proof of the bytes: " + verdict);
		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome());
		assertTrue(verdict.reason().contains("line ending"), verdict.reason());
	}

	@Test
	@DisplayName("the signature of a zip is its name with .asc")
	void signatureOf_isTheNameWithAsc()
	{
		assertEquals(directory.resolve("demo-plugin-1.0.0.zip.asc"),
			PluginZipTrust.signatureOf(zip));
	}

	@Test
	@DisplayName("a path without a file name, such as a root, has no signature beside it")
	void signatureOf_pathWithoutAFileName_isRefused()
	{
		assertThrows(IllegalArgumentException.class,
			() -> PluginZipTrust.signatureOf(directory.getRoot()));
	}

	@Test
	@DisplayName("a pinned fingerprint of letters that turn into hex digits only in upper case is refused: the ligature ff becomes FF")
	void key_fingerprintOfLettersOutsideAscii_isRefused()
	{
		assertThrows(IllegalArgumentException.class,
			() -> new PluginTrustSet.Key("-----BEGIN PGP PUBLIC KEY BLOCK-----", "ﬀ".repeat(20)));
	}

	@ParameterizedTest(name = "the pinned fingerprint \"{0}\" is not a full one")
	@ValueSource(strings = { "", "9FCF7C9710E2BD8D", "ZZZZ", "0x1234",
			"5B2FA6B11E298BC09287F423D8C403518C49CA7" })
	void key_shortOrMalformedFingerprint_isRefused(final String fingerprint)
	{
		assertThrows(IllegalArgumentException.class,
			() -> new PluginTrustSet.Key("-----BEGIN PGP PUBLIC KEY BLOCK-----", fingerprint));
	}

	@Test
	@DisplayName("a pinned fingerprint is taken as gpg prints it: spaces and lower case are removed")
	void key_fingerprintAsGpgPrintsIt_isNormalized()
	{
		PluginTrustSet.Key key = new PluginTrustSet.Key("-----BEGIN PGP PUBLIC KEY BLOCK-----",
			"0x5b2f a6b1 1e29 8bc0 9287  f423 d8c4 0351 8c49 ca75");

		assertEquals("5B2FA6B11E298BC09287F423D8C403518C49CA75", key.signingKeyFingerprint());
	}

	@Test
	@DisplayName("a blank certificate is refused")
	void key_blankCertificate_isRefused()
	{
		assertThrows(IllegalArgumentException.class,
			() -> new PluginTrustSet.Key("  ", "5B2FA6B11E298BC09287F423D8C403518C49CA75"));
	}

	private PluginTrustSet trustSetOf(final OpenPGPKey key) throws IOException
	{
		return PluginTrustSet.of(new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(key),
			ThrowawayOpenPgpKeys.signingFingerprintOf(key)));
	}

	private void sign(final OpenPGPKey key, final byte[] signedBytes) throws Exception
	{
		Files.writeString(PluginZipTrust.signatureOf(zip),
			ThrowawayOpenPgpKeys.sign(key, signedBytes), StandardCharsets.US_ASCII);
	}

	private void signAt(final OpenPGPKey key, final byte[] signedBytes, final Instant created)
		throws Exception
	{
		Files.writeString(PluginZipTrust.signatureOf(zip),
			ThrowawayOpenPgpKeys.signAt(key, signedBytes, created), StandardCharsets.US_ASCII);
	}

	/** A revocation of a key at a given time, as the cases of a parameterized test give it */
	@FunctionalInterface
	interface Revocation
	{
		OpenPGPKey of(OpenPGPKey key, Instant revokedAt) throws PGPException;
	}

	/**
	 * A trust set built from the trusted key and a stranger, as the cases of a parameterized test
	 * give it
	 */
	@FunctionalInterface
	interface TrustSetMaker
	{
		PluginTrustSet of(OpenPGPKey trusted, OpenPGPKey stranger) throws IOException;
	}

	private static PluginTrustSet.Key pinnedEntryOf(final OpenPGPKey key) throws IOException
	{
		return new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(key),
			ThrowawayOpenPgpKeys.signingFingerprintOf(key));
	}

	private static PluginTrustSet.Key entryPinnedToThePrimaryOf(final OpenPGPKey key)
		throws IOException
	{
		return new PluginTrustSet.Key(ThrowawayOpenPgpKeys.publicKeyOf(key),
			ThrowawayOpenPgpKeys.fingerprintOf(key));
	}

	private static PluginTrustSet.Key unreadableEntry()
	{
		return new PluginTrustSet.Key("this is no certificate", "0".repeat(40));
	}

	private static byte[] dearmored(final String armored) throws IOException
	{
		try (ArmoredInputStream in = new ArmoredInputStream(
			new ByteArrayInputStream(armored.getBytes(StandardCharsets.US_ASCII))))
		{
			return in.readAllBytes();
		}
	}

	private static byte[] aPluginZip() throws IOException
	{
		return aPluginZip("a demo plugin");
	}

	private static byte[] aPluginZip(final String description) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream out = new ZipOutputStream(bytes))
		{
			out.putNextEntry(new ZipEntry("plugin.properties"));
			out.write(("plugin.id=demo-plugin\nplugin.version=1.0.0\nplugin.description="
				+ description + "\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return bytes.toByteArray();
	}

	private static String sha256Of(final byte[] content) throws Exception
	{
		return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
	}
}
