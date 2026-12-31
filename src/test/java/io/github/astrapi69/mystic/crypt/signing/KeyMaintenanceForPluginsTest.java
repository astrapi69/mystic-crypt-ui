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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer;
import io.github.astrapi69.mystic.crypt.hardened.ChildTask;
import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest.Reason;

/**
 * What a plugin asks to be made of a key reaches the hardened child as a command of the library,
 * and how it ended reaches the plugin (#642). That a subkey is made is
 * {@link MakingASigningSubkeyTest}'s, that keys are copied {@link CopyingSecretKeysTest}'s, that a
 * subkey gets a later expiry {@link ExtendingASubkeyTest}'s, and that one is revoked
 * {@link RevokingASubkeyTest}'s
 */
class KeyMaintenanceForPluginsTest
{

	private static final Path PRIMARY_KEY = Path.of("/media/stick/release-key-primary-secret.asc");

	private static final Path SUBKEY = Path.of("/media/stick/release-key-signing-secret.asc");

	private static final Path COPY = Path.of("/media/other-stick/release-key-secret.asc");

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static OpenPgpSubkeyRequest askedWith(final Algorithm algorithm)
	{
		return new OpenPgpSubkeyRequest(PRIMARY_KEY, FINGERPRINT, algorithm,
			LocalDate.of(2028, 12, 31), SUBKEY);
	}

	private static Hardening hardeningWith(final boolean memoryLocked)
	{
		return new Hardening(true, true, true, true, true, true, memoryLocked,
			memoryLocked ? 0 : 12);
	}

	@ParameterizedTest(name = "{0} is the library''s {1}")
	@CsvSource({ "RSA4096, rsa4096", "ED25519, ed25519" })
	@DisplayName("the library is asked for the subkey, with the passphrase on standard input and in no argument")
	void makeSigningSubkey_runsAddSubkey(final Algorithm algorithm, final String named)
		throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(
					new ChildTask(
						List.of("release-key", "add-subkey", "--secret-key", PRIMARY_KEY.toString(),
							"--key", FINGERPRINT, "--out", SUBKEY.toString(), "--expires",
							"2028-12-31", "--algorithm", named, "--passphrase-stdin"),
						Duration.ofMinutes(2)),
					task);
				assertEquals(1, passphrases.length, "the command reads one line");
				assertSame(typed, passphrases[0],
					"the plugin's own array is overwritten, so it has to be the one that is used");
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "made", Optional.empty());
			});

		assertEquals(new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE,
			"made", List.of()), keyMaintenance.makeSigningSubkey(askedWith(algorithm), typed));
	}

	static Stream<Arguments> answers()
	{
		String notLocked = "the memory could not be locked (errno 12), so the passphrase may be "
			+ "swapped out to disk";
		String readable = "other accounts can read the file of the primary key";
		return Stream.of(
			Arguments.of("made, with every protection",
				new ChildAnswer(ChildAnswer.Outcome.DONE, "why", Optional.of(hardeningWith(true))),
				OpenPgpKeyMaintenanceAnswer.Outcome.DONE, List.of()),
			Arguments.of("made, with a memory that is not locked and a remark of the command",
				new ChildAnswer(ChildAnswer.Outcome.DONE, "why", Optional.of(hardeningWith(false)),
					List.of(readable)),
				OpenPgpKeyMaintenanceAnswer.Outcome.DONE, List.of(readable, notLocked)),
			Arguments.of("refused",
				new ChildAnswer(ChildAnswer.Outcome.REFUSED, "why",
					Optional.of(hardeningWith(true))),
				OpenPgpKeyMaintenanceAnswer.Outcome.REFUSED, List.of()),
			Arguments.of("failed before the child reported",
				new ChildAnswer(ChildAnswer.Outcome.FAILED, "why", Optional.empty()),
				OpenPgpKeyMaintenanceAnswer.Outcome.FAILED, List.of()),
			Arguments.of("not hardened",
				new ChildAnswer(ChildAnswer.Outcome.NOT_HARDENED, "why",
					Optional.of(hardeningWith(true))),
				OpenPgpKeyMaintenanceAnswer.Outcome.NOT_HARDENED, List.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("answers")
	void makeSigningSubkey_tellsThePluginHowItEnded(final String description,
		final ChildAnswer answer, final OpenPgpKeyMaintenanceAnswer.Outcome told,
		final List<String> notes) throws IOException
	{
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> answer);

		assertEquals(new OpenPgpKeyMaintenanceAnswer(told, "why", notes), keyMaintenance
			.makeSigningSubkey(askedWith(Algorithm.RSA4096), TestPasswords.throwawayChars()));
	}

	@Test
	@DisplayName("the library is asked for the later expiry, with the passphrase on standard input and in no argument")
	void extendSubkey_runsExtendSubkey() throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		Path publicKey = Path.of("/tmp/public-key.gpg");
		Path extended = Path.of("/media/stick/release-key-extended-public.asc");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(new ChildTask(
					List.of("release-key", "extend-subkey", "--secret-key", PRIMARY_KEY.toString(),
						"--certificate", publicKey.toString(), "--subkey", FINGERPRINT, "--expires",
						"2030-10-09", "--out", extended.toString(), "--passphrase-stdin"),
					Duration.ofMinutes(2)), task);
				assertEquals(1, passphrases.length, "the command reads one line");
				assertSame(typed, passphrases[0]);
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "extended", Optional.empty());
			});

		assertEquals(
			new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE, "extended",
				List.of()),
			keyMaintenance.extendSubkey(new OpenPgpSubkeyExtensionRequest(PRIMARY_KEY, publicKey,
				FINGERPRINT, LocalDate.of(2030, 10, 9), extended), typed));
	}

	@ParameterizedTest(name = "{0} is the library''s {1}")
	@CsvSource({ "SUPERSEDED, superseded", "COMPROMISED, compromised" })
	@DisplayName("the library is asked for the revocation and its reason, with the passphrase on standard input and in no argument")
	void revokeSubkey_runsRevokeSubkey(final Reason reason, final String inTheCommand)
		throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		Path publicKey = Path.of("/tmp/public-key.gpg");
		Path revoked = Path.of("/media/stick/release-key-revoked-public.asc");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(new ChildTask(
					List.of("release-key", "revoke-subkey", "--secret-key", PRIMARY_KEY.toString(),
						"--certificate", publicKey.toString(), "--subkey", FINGERPRINT, "--reason",
						inTheCommand, "--out", revoked.toString(), "--passphrase-stdin"),
					Duration.ofMinutes(2)), task);
				assertEquals(1, passphrases.length, "the command reads one line");
				assertSame(typed, passphrases[0]);
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "revoked", Optional.empty());
			});

		assertEquals(
			new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE, "revoked",
				List.of()),
			keyMaintenance.revokeSubkey(new OpenPgpSubkeyRevocationRequest(PRIMARY_KEY, publicKey,
				FINGERPRINT, reason, revoked), typed));
	}

	@Test
	@DisplayName("the library is asked for the revocation certificate of the primary key")
	void makeRevocationCertificate_runsRevocationCertificate() throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		Path certificate = Path.of("/media/other-stick/release-key-revoke.asc");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(
					new ChildTask(List.of("release-key", "revocation-certificate", "--secret-key",
						PRIMARY_KEY.toString(), "--key", FINGERPRINT, "--out",
						certificate.toString(), "--passphrase-stdin"), Duration.ofMinutes(2)),
					task);
				assertEquals(1, passphrases.length, "the command reads one line");
				assertSame(typed, passphrases[0]);
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "written", Optional.empty());
			});

		assertEquals(
			new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE, "written",
				List.of()),
			keyMaintenance.makeRevocationCertificate(
				new OpenPgpRevocationCertificateRequest(PRIMARY_KEY, FINGERPRINT, certificate),
				typed));
	}

	@Test
	@DisplayName("the library is asked for a copy of the named keys, with the passphrase of the copy as the second line")
	void copySecretKeys_runsCopySecret() throws IOException
	{
		char[] opening = TestPasswords.throwawayChars();
		char[] ofTheCopy = TestPasswords.throwawayChars();
		String subkey = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(new ChildTask(List.of("release-key", "copy-secret", "--secret-key",
					PRIMARY_KEY.toString(), "--out", COPY.toString(), "--key", FINGERPRINT, "--key",
					subkey, "--passphrase-stdin"), Duration.ofMinutes(2)), task);
				assertEquals(2, passphrases.length, "the command reads two lines");
				assertSame(opening, passphrases[0], "the first line opens the keys");
				assertSame(ofTheCopy, passphrases[1], "the second one protects the copy");
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "copied", Optional.empty());
			});

		assertEquals(
			new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE, "copied",
				List.of()),
			keyMaintenance.copySecretKeys(
				new OpenPgpKeyCopyRequest(PRIMARY_KEY, null, List.of(FINGERPRINT, subkey), COPY),
				opening, ofTheCopy));
	}

	@Test
	@DisplayName("the public key a copy takes over is handed to the library")
	void copySecretKeys_handsThePublicKeyOver() throws IOException
	{
		Path publicKey = Path.of("release-key-public.asc");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				assertEquals(List.of("release-key", "copy-secret", "--secret-key",
					PRIMARY_KEY.toString(), "--out", COPY.toString(), "--certificate",
					publicKey.toString(), "--key", FINGERPRINT, "--passphrase-stdin"),
					task.command());
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "copied", Optional.empty());
			});

		assertEquals(OpenPgpKeyMaintenanceAnswer.Outcome.DONE,
			keyMaintenance.copySecretKeys(
				new OpenPgpKeyCopyRequest(PRIMARY_KEY, publicKey, List.of(FINGERPRINT), COPY),
				TestPasswords.throwawayChars(), TestPasswords.throwawayChars()).outcome());
	}

	@Test
	@DisplayName("a copy without a passphrase is refused before a child is started")
	void copySecretKeys_refusesAnEmptyPassphraseOfTheCopy() throws IOException
	{
		char[] opening = TestPasswords.throwawayChars();
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> fail("no child is started"));

		OpenPgpKeyMaintenanceAnswer answer = keyMaintenance.copySecretKeys(
			new OpenPgpKeyCopyRequest(PRIMARY_KEY, null, List.of(FINGERPRINT), COPY), opening,
			new char[0]);

		assertEquals(OpenPgpKeyMaintenanceAnswer.Outcome.REFUSED, answer.outcome());
		assertTrue(answer.detail().contains("a passphrase of the copy is required"),
			answer.toString());
		assertArrayEquals(new char[opening.length], opening);
	}

	@Test
	@DisplayName("the library is asked for a signature over a probe, and nothing of it stays")
	void tryToSign_signsAProbeAndLeavesNothing() throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		AtomicReference<Path> probe = new AtomicReference<>();
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				probe.set(Path.of(task.command().get(2)));
				Path signature = probe.get().resolveSibling("probe.txt.asc");
				assertEquals(new ChildTask(List.of("sign-openpgp", "--in", probe.get().toString(),
					"--secret-key", COPY.toString(), "--key", FINGERPRINT, "--signature",
					signature.toString(), "--passphrase-stdin"), Duration.ofMinutes(2)), task);
				assertEquals(1, passphrases.length, "the command reads one line");
				assertSame(typed, passphrases[0]);
				assertTrue(Files.isRegularFile(probe.get()), "there is something to sign");
				Files.writeString(signature, "a signature");
				return new ChildAnswer(ChildAnswer.Outcome.DONE, "signed", Optional.empty());
			});

		assertEquals(new OpenPgpKeyMaintenanceAnswer(OpenPgpKeyMaintenanceAnswer.Outcome.DONE,
			"signed", List.of()), keyMaintenance.tryToSign(COPY, FINGERPRINT, typed));

		assertFalse(Files.exists(probe.get().getParent()), "the folder of the probe is gone");
		assertArrayEquals(new char[typed.length], typed);
	}

	@Test
	@DisplayName("a request that names no key to copy is no request")
	void aCopyOfNoKeyCannotBeAskedFor()
	{
		assertThrows(IllegalArgumentException.class,
			() -> new OpenPgpKeyCopyRequest(PRIMARY_KEY, null, List.of(), COPY));
	}

	@Test
	@DisplayName("a child that could not be started is told to the plugin as it is")
	void makeSigningSubkey_passesOnThatTheChildCouldNotBeStarted()
	{
		IOException notStarted = new IOException("no java there");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrases) -> {
				throw notStarted;
			});

		assertSame(notStarted, assertThrows(IOException.class, () -> keyMaintenance
			.makeSigningSubkey(askedWith(Algorithm.RSA4096), TestPasswords.throwawayChars())));
	}
}
