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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureCheck;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatureKind;
import io.github.astrapi69.mystic.crypt.plugin.checksum.SignatureCheckAnswer.ExpectedFingerprint;

/**
 * The OpenPGP signature check of the checksum plugin (#1257), against keys and signatures made at
 * run time: an Ed25519 key that signs with a subkey, as gpg makes a new key, and an RSA key that
 * signs with its primary key.
 * <p>
 * Whether a signature is valid is the library's judgement, tested there; what is tested here is
 * what the plugin adds to it: the words of the answer, which say "signed by this key" and never
 * "trusted", the refusal of a secret key, the comparison with a fingerprint the user expects, and
 * the signature found beside the file.
 */
class SignatureCheckSupportTest
{

	private static final byte[] SIGNED_CONTENT = "the release, as it was signed\n"
		.getBytes(StandardCharsets.UTF_8);

	private static final String ALICE = "Alice <alice@example.org>";

	/** A fingerprint in the library's form, for a check built without a key */
	private static final String A_FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static OpenPGPKey alice;

	private static OpenPGPKey bob;

	private static OpenPGPKey carol;

	@TempDir
	Path directory;

	@BeforeAll
	static void makeTheKeys() throws Exception
	{
		alice = ThrowawayOpenPgpKeys.ed25519WithSigningSubkey(ALICE);
		bob = ThrowawayOpenPgpKeys.rsaWithoutSubkey("Bob <bob@example.org>");
		carol = ThrowawayOpenPgpKeys.ed25519WithSigningSubkey("Carol <carol@example.org>");
	}

	@Test
	@DisplayName("a valid signature by a subkey names the primary key, the subkey, the user ID, the time and the kind")
	void aValidSignatureByASubkeyNamesTheSigner() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertTrue(answer.check().valid(), answer.check().reason());
		assertTrue(answer.check().signedBySubkey(), "gpg's shape signs with the subkey");
		assertEquals("the signature is valid: the file is signed by the key below",
			answer.verdict());
		String details = answer.details();
		assertTrue(
			details.contains("Primary key: "
				+ SignatureCheckSupport.grouped(ThrowawayOpenPgpKeys.fingerprintOf(alice))),
			details);
		assertTrue(
			details.contains("Signing subkey: "
				+ SignatureCheckSupport.grouped(ThrowawayOpenPgpKeys.signingFingerprintOf(alice))),
			details);
		assertTrue(details.contains("User ID: " + ALICE), details);
		assertTrue(
			details.contains(
				"Made at: " + answer.check().created() + " (the time the signature states)"),
			details);
		assertTrue(details.contains("Kind: a binary signature"), details);
		assertFalse(details.toLowerCase().contains("trusted"),
			"valid says signed by this key, never that the key is to be trusted: " + details);
	}

	@Test
	@DisplayName("a valid signature by an RSA primary key names no subkey")
	void aValidSignatureByAPrimaryKeyNamesNoSubkey() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(bob, SIGNED_CONTENT));
		Path keys = write("bob.asc", ThrowawayOpenPgpKeys.publicKeyOf(bob));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertTrue(answer.check().valid(), answer.check().reason());
		assertFalse(answer.check().signedBySubkey());
		assertTrue(
			answer.details()
				.contains("Primary key: "
					+ SignatureCheckSupport.grouped(ThrowawayOpenPgpKeys.fingerprintOf(bob))),
			answer.details());
		assertFalse(answer.details().contains("Signing subkey:"), answer.details());
	}

	@Test
	@DisplayName("a file that changed after it was signed is not valid, with the library's reason")
	void aChangedFileIsNotValid() throws Exception
	{
		Path file = write("release.bin", "the release, changed afterwards\n");
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertFalse(answer.check().valid());
		assertEquals("the signature is NOT valid: " + answer.check().reason(), answer.verdict());
	}

	@Test
	@DisplayName("a signature by a key that is none of the given ones is not valid")
	void aSignatureByAnotherKeyIsNotValid() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("carol.asc", ThrowawayOpenPgpKeys.publicKeyOf(carol));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertFalse(answer.check().valid());
		assertTrue(answer.verdict().startsWith("the signature is NOT valid: "), answer.verdict());
		assertFalse(answer.details().contains("Primary key:"),
			"a signer that is none of the given keys is not named as one: " + answer.details());
	}

	@Test
	@DisplayName("a KEYS file with several keys and text between them finds the one that signed")
	void aKeysFileWithSeveralKeysFindsTheSigner() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("KEYS",
			"This file holds the keys of the release managers.\n\npub   carol\n"
				+ ThrowawayOpenPgpKeys.publicKeyOf(carol) + "\npub   bob\n"
				+ ThrowawayOpenPgpKeys.publicKeyOf(bob) + "\npub   alice\n"
				+ ThrowawayOpenPgpKeys.publicKeyOf(alice));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertTrue(answer.check().valid(), answer.check().reason());
		assertEquals(ThrowawayOpenPgpKeys.fingerprintOf(alice),
			answer.check().primaryKeyFingerprint());
	}

	@Test
	@DisplayName("a key file that holds an armored secret key is refused before anything is checked")
	void anArmoredSecretKeyIsRefused() throws Exception
	{
		String armoredSecretKey = alice.toAsciiArmoredString();
		assertTrue(armoredSecretKey.contains("-----BEGIN PGP PRIVATE KEY BLOCK-----"),
			"the test needs a secret key in its armor");
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice-secret.asc", armoredSecretKey);

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> SignatureCheckSupport.check(file.toString(), signature.toString(),
				keys.toString(), ""));

		assertEquals(keys + " holds a secret key; a check needs only the public key of the "
			+ "signer, choose that one", refusal.getMessage());
	}

	@Test
	@DisplayName("a key file that holds a binary secret key is refused before anything is checked")
	void aBinarySecretKeyIsRefused() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice-secret.gpg", alice.getPGPSecretKeyRing().getEncoded());

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> SignatureCheckSupport.check(file.toString(), signature.toString(),
				keys.toString(), ""));

		assertTrue(refusal.getMessage().endsWith(" holds a secret key; a check needs only the "
			+ "public key of the signer, choose that one"), refusal.getMessage());
	}

	static Stream<Arguments> expectedFingerprintsOfTheSigner()
	{
		return Stream.of(
			Arguments.of("the primary key's, as the library gives it",
				(FingerprintOf)ThrowawayOpenPgpKeys::fingerprintOf),
			Arguments.of("the primary key's, grouped in fours and in lower case",
				(FingerprintOf)key -> SignatureCheckSupport
					.grouped(ThrowawayOpenPgpKeys.fingerprintOf(key)).toLowerCase()),
			Arguments.of("the primary key's, with 0x in front",
				(FingerprintOf)key -> "0x" + ThrowawayOpenPgpKeys.fingerprintOf(key)),
			Arguments.of("the signing subkey's",
				(FingerprintOf)ThrowawayOpenPgpKeys::signingFingerprintOf));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("expectedFingerprintsOfTheSigner")
	@DisplayName("an expected fingerprint of the key that signed matches")
	void anExpectedFingerprintOfTheSignerMatches(final String description,
		final FingerprintOf expected) throws Exception
	{
		SignatureCheckAnswer answer = checkAlicesSignature(expected.of(alice));

		assertEquals(ExpectedFingerprint.MATCHES, answer.expected());
		assertEquals("the signature is valid and made by the key with the expected fingerprint",
			answer.verdict());
		assertTrue(answer.details().contains("Expected fingerprint: matches"), answer.details());
	}

	@Test
	@DisplayName("an expected fingerprint of another key does not match, although the signature is valid")
	void anExpectedFingerprintOfAnotherKeyDoesNotMatch() throws Exception
	{
		SignatureCheckAnswer answer = checkAlicesSignature(
			ThrowawayOpenPgpKeys.fingerprintOf(carol));

		assertTrue(answer.check().valid(), answer.check().reason());
		assertEquals(ExpectedFingerprint.DOES_NOT_MATCH, answer.expected());
		assertEquals("the signature is valid, but the key that made it does NOT have the "
			+ "expected fingerprint", answer.verdict());
		assertTrue(answer.details().contains("Expected fingerprint: does NOT match"),
			answer.details());
	}

	@Test
	@DisplayName("without an expected fingerprint nothing is compared")
	void withoutAnExpectedFingerprintNothingIsCompared() throws Exception
	{
		SignatureCheckAnswer answer = checkAlicesSignature("   ");

		assertEquals(ExpectedFingerprint.NOT_GIVEN, answer.expected());
		assertFalse(answer.details().contains("Expected fingerprint"), answer.details());
	}

	static Stream<Arguments> fingerprintsThatAreNotFull()
	{
		return Stream.of(Arguments.of("a long key ID, 16 digits", "9FCF7C9710E2BD8D"),
			Arguments.of("one digit short of 40", "6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8"),
			Arguments.of("one digit over 40", "6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D0"),
			Arguments.of("one digit short of 64",
				"6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D6D67F8442A6FCC96BD7C1B5"),
			Arguments.of("a letter that is no hex digit",
				"6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8G"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("fingerprintsThatAreNotFull")
	@DisplayName("an expected fingerprint that is not a full one is refused before the check")
	void anExpectedFingerprintThatIsNotFullIsRefused(final String description,
		final String expected)
	{
		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> checkAlicesSignature(expected));

		assertEquals(
			"the expected fingerprint is not a full one: it has 40 or 64 hexadecimal "
				+ "digits, spaces allowed; a key ID is too short to name a key",
			refusal.getMessage());
	}

	static Stream<Arguments> fullFingerprints()
	{
		return Stream.of(Arguments.of("", ""), Arguments.of("  ", ""),
			Arguments.of("5B2F A6B1 1E29 8BC0 9287  F423 D8C4 0351 8C49 CA75",
				"5B2FA6B11E298BC09287F423D8C403518C49CA75"),
			Arguments.of("0x5b2fa6b11e298bc09287f423d8c403518c49ca75",
				"5B2FA6B11E298BC09287F423D8C403518C49CA75"),
			Arguments.of("6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D6D67F8442A6FCC96BD7C1B5E",
				"6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D6D67F8442A6FCC96BD7C1B5E"));
	}

	@ParameterizedTest(name = "\"{0}\"")
	@MethodSource("fullFingerprints")
	@DisplayName("a full fingerprint is taken without spaces, without 0x and in upper case; a blank one is none")
	void aFullFingerprintIsNormalized(final String typed, final String normalized)
	{
		assertEquals(normalized, SignatureCheckSupport.normalizedFingerprint(typed));
	}

	static Stream<Arguments> somethingNotChosen()
	{
		return Stream.of(
			Arguments.of("no file", "", "release.bin.asc", "alice.asc",
				"choose the file that was signed"),
			Arguments.of("no key file", "release.bin", "release.bin.asc", " ",
				"choose the public key of the signer, or a KEYS file"),
			Arguments.of("no signature and none beside the file", "unsigned.bin", "", "alice.asc",
				"choose the signature: there is no .asc or .sig beside the file"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("somethingNotChosen")
	@DisplayName("what is not chosen is named before anything is read")
	void whatIsNotChosenIsNamed(final String description, final String file, final String signature,
		final String keys, final String message) throws Exception
	{
		write("release.bin", SIGNED_CONTENT);
		write("unsigned.bin", SIGNED_CONTENT);
		write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> SignatureCheckSupport.check(pathIn(file), pathIn(signature), pathIn(keys), ""));

		assertEquals(message, refusal.getMessage());
	}

	@Test
	@DisplayName("without a signature the one beside the file is checked")
	void withoutASignatureTheOneBesideTheFileIsChecked() throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(), "",
			keys.toString(), "");

		assertTrue(answer.check().valid(), answer.check().reason());
	}

	static Stream<Arguments> signaturesBesideTheFile()
	{
		return Stream.of(
			Arguments.of("an .asc", new String[] { "release.bin.asc" }, "release.bin.asc"),
			Arguments.of("a .sig", new String[] { "release.bin.sig" }, "release.bin.sig"),
			Arguments.of("both, the .asc first",
				new String[] { "release.bin.sig", "release.bin.asc" }, "release.bin.asc"),
			Arguments.of("none", new String[0], null));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signaturesBesideTheFile")
	@DisplayName("the signature beside a file is its name with .asc, else with .sig")
	void theSignatureBesideAFileIsFound(final String description, final String[] present,
		final String expected) throws IOException
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		for (String name : present)
		{
			write(name, "a signature");
		}

		Path beside = SignatureCheckSupport.signatureBeside(file);

		if (expected == null)
		{
			assertNull(beside);
		}
		else
		{
			assertEquals(directory.resolve(expected), beside);
		}
	}

	@Test
	@DisplayName("a file that is not there is not checked, and the answer says why")
	void aFileThatIsNotThereIsNotChecked() throws Exception
	{
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));

		IOException notChecked = assertThrows(IOException.class,
			() -> SignatureCheckSupport.check(directory.resolve("gone.bin").toString(),
				signature.toString(), keys.toString(), ""));

		assertTrue(notChecked.getMessage().contains("gone.bin"), notChecked.getMessage());
	}

	@Test
	@DisplayName("a user ID with control and direction characters is shown with a question mark for each")
	void aUserIdWithControlCharactersIsShownPrintable() throws Exception
	{
		OpenPGPKey mallory = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("Mallory \u202Egro.elpmaxe@yrollam\u202C\nUser ID: Alice");
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc",
			ThrowawayOpenPgpKeys.sign(mallory, SIGNED_CONTENT));
		Path keys = write("mallory.asc", ThrowawayOpenPgpKeys.publicKeyOf(mallory));

		SignatureCheckAnswer answer = SignatureCheckSupport.check(file.toString(),
			signature.toString(), keys.toString(), "");

		assertTrue(answer.check().valid(), answer.check().reason());
		assertTrue(
			answer.details().contains("User ID: Mallory ?gro.elpmaxe@yrollam??User ID: Alice"),
			"a user ID cannot start a line of its own or turn its text around: "
				+ answer.details());
	}

	static Stream<Arguments> unprintableCharacters()
	{
		return Stream.of(Arguments.of("a line feed", "a\nb", "a?b"),
			Arguments.of("a carriage return", "a\rb", "a?b"),
			Arguments.of("an escape", "a\u001Bb", "a?b"),
			Arguments.of("a delete", "a\u007Fb", "a?b"),
			Arguments.of("a C1 control", "a\u009Bb", "a?b"),
			Arguments.of("a right-to-left override", "a\u202Eb", "a?b"),
			Arguments.of("a line separator", "a\u2028b", "a?b"),
			Arguments.of("a paragraph separator", "a\u2029b", "a?b"),
			Arguments.of("a format character outside the basic plane", "a\uDB40\uDC01b", "a?b"),
			Arguments.of("plain text with umlauts", "Jürgen Müller", "Jürgen Müller"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("unprintableCharacters")
	@DisplayName("a user ID and a reason are shown on one line, as the library's command shows them")
	void textIsShownPrintable(final String description, final String text, final String printable)
	{
		OpenPgpSignatureCheck signedByTheKey = new OpenPgpSignatureCheck(true, "",
			OpenPgpSignatureKind.BINARY, A_FINGERPRINT, A_FINGERPRINT, List.of(text),
			Instant.EPOCH);
		OpenPgpSignatureCheck notValid = new OpenPgpSignatureCheck(false, text,
			OpenPgpSignatureKind.BINARY, "", "", List.of(), Instant.EPOCH);

		List<String> details = new SignatureCheckAnswer(signedByTheKey,
			ExpectedFingerprint.NOT_GIVEN, Path.of("file.asc")).details().lines().toList();
		String verdict = new SignatureCheckAnswer(notValid, ExpectedFingerprint.NOT_GIVEN,
			Path.of("file.asc")).verdict();

		assertTrue(details.stream().anyMatch(line -> line.endsWith(": " + printable)),
			"the user ID line: " + String.join(" | ", details));
		assertTrue(verdict.endsWith(": " + printable), "the verdict: " + verdict);
	}

	@ParameterizedTest
	@EnumSource(OpenPgpSignatureKind.class)
	@DisplayName("the kind of a signature is named in the library's words")
	void theKindIsNamedInTheLibrarysWords(final OpenPgpSignatureKind kind)
	{
		assertEquals(kind.inWords(), SignatureCheckSupport.inWords(kind));
	}

	@Test
	@DisplayName("a fingerprint is shown in groups of four, as gpg shows it")
	void aFingerprintIsShownInGroupsOfFour()
	{
		assertEquals("5B2F A6B1 1E29 8BC0 9287 F423 D8C4 0351 8C49 CA75",
			SignatureCheckSupport.grouped("5B2FA6B11E298BC09287F423D8C403518C49CA75"));
	}

	private SignatureCheckAnswer checkAlicesSignature(final String expectedFingerprint)
		throws Exception
	{
		Path file = write("release.bin", SIGNED_CONTENT);
		Path signature = write("release.bin.asc", ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = write("alice.asc", ThrowawayOpenPgpKeys.publicKeyOf(alice));
		return SignatureCheckSupport.check(file.toString(), signature.toString(), keys.toString(),
			expectedFingerprint);
	}

	private String pathIn(final String name)
	{
		return name.isBlank() ? name : directory.resolve(name).toString();
	}

	private Path write(final String name, final String text) throws IOException
	{
		return write(name, text.getBytes(StandardCharsets.UTF_8));
	}

	private Path write(final String name, final byte[] bytes) throws IOException
	{
		return Files.write(directory.resolve(name), bytes);
	}

	/** Which fingerprint of a key a case expects */
	@FunctionalInterface
	interface FingerprintOf
	{
		String of(OpenPGPKey key);
	}
}
