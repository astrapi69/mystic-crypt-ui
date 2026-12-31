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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * What a plugin asks to be made of a key reaches the hardened child as a command of the library,
 * and how it ended reaches the plugin (#642). That a subkey is made is
 * {@link MakingASigningSubkeyTest}'s
 */
class KeyMaintenanceForPluginsTest
{

	private static final Path PRIMARY_KEY = Path.of("/media/stick/release-key-primary-secret.asc");

	private static final Path SUBKEY = Path.of("/media/stick/release-key-signing-secret.asc");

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
			(task, passphrase) -> {
				assertEquals(
					new ChildTask(
						List.of("release-key", "add-subkey", "--secret-key", PRIMARY_KEY.toString(),
							"--key", FINGERPRINT, "--out", SUBKEY.toString(), "--expires",
							"2028-12-31", "--algorithm", named, "--passphrase-stdin"),
						Duration.ofMinutes(2)),
					task);
				assertSame(typed, passphrase,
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
			(task, passphrase) -> answer);

		assertEquals(new OpenPgpKeyMaintenanceAnswer(told, "why", notes), keyMaintenance
			.makeSigningSubkey(askedWith(Algorithm.RSA4096), TestPasswords.throwawayChars()));
	}

	@Test
	@DisplayName("a child that could not be started is told to the plugin as it is")
	void makeSigningSubkey_passesOnThatTheChildCouldNotBeStarted()
	{
		IOException notStarted = new IOException("no java there");
		KeyMaintenanceForPlugins keyMaintenance = new KeyMaintenanceForPlugins(
			(task, passphrase) -> {
				throw notStarted;
			});

		assertSame(notStarted, assertThrows(IOException.class, () -> keyMaintenance
			.makeSigningSubkey(askedWith(Algorithm.RSA4096), TestPasswords.throwawayChars())));
	}
}
