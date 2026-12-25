/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

import org.bouncycastle.bcpg.AEADAlgorithmTags;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.bcpg.S2K;
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.PGPSecretKey;
import org.bouncycastle.openpgp.PGPSecretKeyRing;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.bouncycastle.openpgp.operator.bc.BcAEADSecretKeyEncryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyDecryptorBuilder;
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;

/**
 * Signing through the hardened child, the real one: this JVM's java starts the application with
 * {@code --cli sign-openpgp}, and the key is a throwaway made here at run time with Bouncy Castle
 * and protected by a passphrase made up per run (mystic-crypt-ui#1447)
 */
class HardenedSigningTest
{

	/** Argon2 is given its memory as a power of two in KiB: 2^18 KiB are 256 MiB */
	private static final int KIBIBYTES_OF_256_MEBIBYTES_AS_POWER_OF_TWO = 18;

	@TempDir
	Path directory;

	/** The passphrase the throwaway key is protected with */
	private final String passphrase = TestPasswords.throwaway();

	private Path file;

	private Path secretKeyFile;

	private Path publicKeyFile;

	/** The fingerprint of the subkey, the only key of the throwaway that is marked for signing */
	private String fingerprint;

	private String primaryKeyFingerprint;

	@BeforeEach
	void writeAFileAndAThrowawayKey() throws IOException, PGPException
	{
		file = Files.writeString(directory.resolve("notes.txt"), "what is signed\n",
			StandardCharsets.UTF_8);
		OpenPGPKey key = protectedKey("Throwaway <throwaway@example.invalid>");
		secretKeyFile = Files.writeString(directory.resolve("key-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		publicKeyFile = Files.writeString(directory.resolve("key-public.asc"),
			key.toCertificate().toAsciiArmoredString(), StandardCharsets.US_ASCII);
		fingerprint = hexOf(key.getSigningKeys().getFirst().getKeyIdentifier().getFingerprint());
		primaryKeyFingerprint = hexOf(key.getFingerprint());
	}

	private OpenPGPKey protectedKey(final String userId) throws PGPException
	{
		return new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId(userId).build(passphrase.toCharArray());
	}

	private static String hexOf(final byte[] keyFingerprint)
	{
		return HexFormat.of().withUpperCase().formatHex(keyFingerprint);
	}

	private SigningRequest request()
	{
		return requestWithKey(fingerprint);
	}

	private Path signature()
	{
		return directory.resolve("notes.txt.asc");
	}

	@Test
	void theChildSignsTheFileAndTheSignatureVerifiesWithThePublicKey() throws IOException
	{
		SigningAnswer answer = HardenedSigning.sign(request(), passphrase.toCharArray());

		assertEquals(SigningAnswer.Outcome.SIGNED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("signed: "), answer.toString());
		assertTrue(OpenPgpSignatures.verifyDetached(file, signature(), publicKeyFile).valid(),
			"the signature the child wrote is valid for the key");
	}

	@Test
	void aFileWhoseNameHasAnUmlautIsSignedAndNamedInTheAnswer() throws IOException
	{
		assumeTrue(Charset.forName(System.getProperty("sun.jnu.encoding")).newEncoder()
			.canEncode('\u00fc'), "this platform's file names can hold an umlaut");
		Path withUmlaut = Files.writeString(directory.resolve("Pr\u00fcfung.txt"),
			"what is signed\n", StandardCharsets.UTF_8);
		SigningRequest request = new SigningRequest(withUmlaut,
			KeySource.secretKeyFile(secretKeyFile), fingerprint,
			directory.resolve("Pr\u00fcfung.txt.asc"));

		SigningAnswer answer = HardenedSigning.sign(request, passphrase.toCharArray());

		assertEquals(SigningAnswer.Outcome.SIGNED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().contains("Pr\u00fcfung.txt.asc"), answer.toString());
	}

	@Test
	void aKeyWhoseArgon2ProtectionNeeds256MebibytesSigns() throws IOException, PGPException
	{
		Files.writeString(secretKeyFile, protectedWithArgon2(secretKeyFile).toAsciiArmoredString(),
			StandardCharsets.US_ASCII);
		assertEquals(S2K.ARGON_2, signingKeyOf(secretKeyRingOf(secretKeyFile)).getS2K().getType(),
			"the key that signs is the one protected with Argon2");

		SigningAnswer answer = HardenedSigning.sign(request(), passphrase.toCharArray());

		assertEquals(SigningAnswer.Outcome.SIGNED, answer.outcome(), answer.toString());
	}

	/** The key of the file with its signing subkey protected with Argon2 */
	private OpenPGPKey protectedWithArgon2(final Path keyFile) throws IOException, PGPException
	{
		PGPSecretKeyRing secretKeys = secretKeyRingOf(keyFile);
		PGPSecretKey signingKey = signingKeyOf(secretKeys);
		PGPSecretKey withArgon2 = PGPSecretKey.copyWithNewPassword(signingKey,
			new BcPBESecretKeyDecryptorBuilder(new BcPGPDigestCalculatorProvider())
				.build(passphrase.toCharArray()),
			new BcAEADSecretKeyEncryptorBuilder(AEADAlgorithmTags.OCB,
				SymmetricKeyAlgorithmTags.AES_256,
				new S2K.Argon2Params(1, 4, KIBIBYTES_OF_256_MEBIBYTES_AS_POWER_OF_TWO,
					new SecureRandom())).build(passphrase.toCharArray(),
						signingKey.getPublicKey().getPublicKeyPacket()));
		return new OpenPGPKey(PGPSecretKeyRing.insertSecretKey(secretKeys, withArgon2));
	}

	private static PGPSecretKeyRing secretKeyRingOf(final Path keyFile) throws IOException
	{
		return new BcOpenPGPApi().readKeyOrCertificate()
			.parseKey(Files.readString(keyFile, StandardCharsets.US_ASCII)).getPGPSecretKeyRing();
	}

	private PGPSecretKey signingKeyOf(final PGPSecretKeyRing secretKeys)
	{
		return secretKeys.getSecretKey(HexFormat.of().parseHex(fingerprint));
	}

	@Test
	void theAnswerCarriesTheHardeningTheChildReported() throws IOException
	{
		SigningAnswer answer = HardenedSigning.sign(request(), passphrase.toCharArray());

		assertTrue(answer.hardening().isPresent(), answer.toString());
		assertEquals(Optional.empty(), answer.hardening().get().missingProtection(),
			answer.toString());
	}

	@Test
	void thePassphraseIsOverwrittenWithZerosOnceSigned() throws IOException
	{
		char[] given = passphrase.toCharArray();

		SigningAnswer answer = HardenedSigning.sign(request(), given);

		assertEquals(SigningAnswer.Outcome.SIGNED, answer.outcome(), answer.toString());
		assertTrue(zeroFilled(given), "the passphrase was overwritten with zeros");
	}

	@Test
	void thePassphraseIsOverwrittenWithZerosWhenTheChildRefuses() throws IOException
	{
		char[] wrong = TestPasswords.throwawayChars();

		SigningAnswer answer = HardenedSigning.sign(request(), wrong);

		assertEquals(SigningAnswer.Outcome.REFUSED, answer.outcome(), answer.toString());
		assertTrue(zeroFilled(wrong), "the passphrase was overwritten with zeros");
	}

	private static boolean zeroFilled(final char[] characters)
	{
		for (char character : characters)
		{
			if (character != '\0')
			{
				return false;
			}
		}
		return true;
	}

	/**
	 * A case the child does not sign in, with what the answer is
	 *
	 * @param name
	 *            what the case is
	 * @param request
	 *            the request, made from the test's own one
	 * @param passphrase
	 *            the passphrase given, made from the key's one
	 * @param expected
	 *            the outcome
	 * @param reason
	 *            what the answer says, so a case is not passed by another reason than its own
	 */
	record NotSigned(String name, Function<HardenedSigningTest, SigningRequest> request,
		Function<String, String> passphrase, SigningAnswer.Outcome expected, String reason) {
		@Override
		public String toString()
		{
			return name;
		}
	}

	static Stream<NotSigned> notSigned()
	{
		return Stream.of(
			new NotSigned("a wrong passphrase is refused", HardenedSigningTest::request,
				right -> TestPasswords.throwaway(), SigningAnswer.Outcome.REFUSED,
				"the passphrase does not open the secret key"),
			new NotSigned("an empty passphrase is refused", HardenedSigningTest::request,
				right -> "", SigningAnswer.Outcome.REFUSED,
				"the passphrase does not open the secret key"),
			new NotSigned("a fingerprint the key file does not hold is refused",
				test -> test.requestWithKey("0123456789ABCDEF0123456789ABCDEF01234567"),
				right -> right, SigningAnswer.Outcome.REFUSED, "holds no key with the fingerprint"),
			new NotSigned("a primary key that is not marked for signing is refused",
				test -> test.requestWithKey(test.primaryKeyFingerprint), right -> right,
				SigningAnswer.Outcome.REFUSED, "is not marked for signing"),
			new NotSigned("a file that does not exist fails",
				test -> new SigningRequest(test.directory.resolve("missing.txt"),
					KeySource.secretKeyFile(test.secretKeyFile), test.fingerprint,
					test.signature()),
				right -> right, SigningAnswer.Outcome.FAILED, "is not a file"),
			new NotSigned("a passphrase with a line feed is not sent", HardenedSigningTest::request,
				right -> right + "\nsecond line", SigningAnswer.Outcome.FAILED, "line break"),
			new NotSigned("a passphrase that ends with a carriage return is not sent",
				HardenedSigningTest::request, right -> right + "\r", SigningAnswer.Outcome.FAILED,
				"line break"));
	}

	private SigningRequest requestWithKey(final String keyFingerprint)
	{
		return new SigningRequest(file, KeySource.secretKeyFile(secretKeyFile), keyFingerprint,
			signature());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("notSigned")
	void nothingIsSignedAndTheAnswerSaysWhy(final NotSigned notSigned) throws IOException
	{
		SigningAnswer answer = HardenedSigning.sign(notSigned.request().apply(this),
			notSigned.passphrase().apply(passphrase).toCharArray());

		assertEquals(notSigned.expected(), answer.outcome(), answer.toString());
		assertTrue(answer.detail().contains(notSigned.reason()), answer.toString());
		assertFalse(answer.detail().contains("\u001b"),
			"the reason is shown in a window, so it has no colour codes: " + answer);
		assertFalse(Files.exists(signature()), "no signature was written");
	}

	@Test
	void aPassphraseWithALineBreakNeverReachesAChild() throws IOException
	{
		SigningAnswer answer = HardenedSigning.sign(request(),
			(passphrase + "\nsecond line").toCharArray());

		assertEquals(Optional.empty(), answer.hardening(),
			"no child was started, so none reported: " + answer);
		assertTrue(answer.detail().contains("line break"), answer.toString());
	}
}
