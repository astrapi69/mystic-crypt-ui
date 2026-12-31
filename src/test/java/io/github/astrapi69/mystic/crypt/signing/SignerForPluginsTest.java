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
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;

/**
 * What a plugin asks to be signed reaches the hardened child as it was asked, and how it ended
 * reaches the plugin (#1092). That a signature is made is {@link HardenedSigningTest}'s
 */
class SignerForPluginsTest
{

	private static final Path FILE = Path.of("/work/notes.txt");

	private static final Path HOME = Path.of("/home/user/.gnupg");

	private static final Path SIGNATURE = Path.of("/work/notes.txt.asc");

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final OpenPgpSigningRequest ASKED = new OpenPgpSigningRequest(FILE, HOME,
		FINGERPRINT, SIGNATURE);

	private static Hardening hardeningWith(final boolean memoryLocked)
	{
		return new Hardening(true, true, true, true, true, true, memoryLocked,
			memoryLocked ? 0 : 12);
	}

	@Test
	@DisplayName("the request and the passphrase reach the hardened child as the plugin gave them")
	void sign_asksForWhatThePluginAskedFor() throws IOException
	{
		char[] typed = TestPasswords.throwawayChars();
		SignerForPlugins signer = new SignerForPlugins((request, passphrase) -> {
			assertEquals(
				new SigningRequest(FILE, KeySource.gnupgHome(HOME), FINGERPRINT, SIGNATURE),
				request);
			assertSame(typed, passphrase,
				"the plugin's own array is overwritten, so it has to be the one that is used");
			return new SigningAnswer(SigningAnswer.Outcome.SIGNED, "signed", Optional.empty());
		});

		assertEquals(
			new OpenPgpSigningAnswer(OpenPgpSigningAnswer.Outcome.SIGNED, "signed", List.of()),
			signer.sign(ASKED, typed));
	}

	static Stream<Arguments> answers()
	{
		return Stream.of(
			Arguments.of("signed, with every protection", SigningAnswer.Outcome.SIGNED,
				Optional.of(hardeningWith(true)), OpenPgpSigningAnswer.Outcome.SIGNED, List.of()),
			Arguments.of("signed, with a memory that is not locked", SigningAnswer.Outcome.SIGNED,
				Optional.of(hardeningWith(false)), OpenPgpSigningAnswer.Outcome.SIGNED,
				List.of("the memory could not be locked (errno 12), so the passphrase may be "
					+ "swapped out to disk")),
			Arguments.of("refused", SigningAnswer.Outcome.REFUSED, Optional.of(hardeningWith(true)),
				OpenPgpSigningAnswer.Outcome.REFUSED, List.of()),
			Arguments.of("failed before the child reported", SigningAnswer.Outcome.FAILED,
				Optional.empty(), OpenPgpSigningAnswer.Outcome.FAILED, List.of()),
			Arguments.of("not hardened", SigningAnswer.Outcome.NOT_HARDENED,
				Optional.of(hardeningWith(true)), OpenPgpSigningAnswer.Outcome.NOT_HARDENED,
				List.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("answers")
	void sign_tellsThePluginHowItEnded(final String description,
		final SigningAnswer.Outcome outcome, final Optional<Hardening> hardening,
		final OpenPgpSigningAnswer.Outcome told, final List<String> notes) throws IOException
	{
		SignerForPlugins signer = new SignerForPlugins(
			(request, passphrase) -> new SigningAnswer(outcome, "the reason", hardening));

		assertEquals(new OpenPgpSigningAnswer(told, "the reason", notes),
			signer.sign(ASKED, TestPasswords.throwawayChars()));
	}

	@Test
	@DisplayName("a child that could not be started is told to the plugin as it is")
	void sign_passesOnThatTheChildCouldNotBeStarted()
	{
		IOException notStarted = new IOException("no java there");
		SignerForPlugins signer = new SignerForPlugins((request, passphrase) -> {
			throw notStarted;
		});

		assertSame(notStarted, assertThrows(IOException.class,
			() -> signer.sign(ASKED, TestPasswords.throwawayChars())));
	}
}
