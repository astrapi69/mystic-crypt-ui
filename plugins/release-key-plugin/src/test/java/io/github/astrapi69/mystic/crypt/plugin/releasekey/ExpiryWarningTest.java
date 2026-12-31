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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;

/** {@link ExpiryWarning} names the release key around the day it expires, and only then */
class ExpiryWarningTest
{

	private static final int DAYS = 60;

	private static final String PRIMARY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String SUBKEY = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";

	private static final String ANOTHER_SUBKEY = "456789ABCDEF0123456789ABCDEF0123456789AB";

	private static KeyState key(final String fingerprint, final String lastDay)
	{
		return new KeyState(fingerprint, PRIMARY.equals(fingerprint), "ed25519", "S",
			Instant.parse("2026-01-01T09:00:00Z"),
			lastDay == null ? null : Instant.parse(lastDay + "T09:22:23Z"), SecretPart.HERE);
	}

	private static StatusReport report(final KeyState... keys)
	{
		return new StatusReport(List.of(new KeyRingState(PRIMARY,
			"Release Test <release@example.org>", List.of(keys), RevocationCertificate.VALID)),
			"read", false);
	}

	private static KeyState revoked(final KeyState key)
	{
		return new KeyState(key.fingerprint(), key.primary(), key.algorithm(), key.usage(),
			key.created(), key.expires(), key.secret(), Instant.parse("2028-08-01T09:00:00Z"),
			false);
	}

	private static Optional<ExpiryWarning> warningOn(final String today, final KeyState... keys)
	{
		return ExpiryWarning.of(report(keys), DAYS, LocalDate.parse(today));
	}

	private static Optional<String> on(final String today, final KeyState... keys)
	{
		return warningOn(today, keys).map(ExpiryWarning::text);
	}

	@ParameterizedTest(name = "on {0}: {1}")
	@CsvSource({ "2028-08-09, ", "2028-08-10, expires", "2028-10-09, expires",
			"2028-10-10, expired", "2028-12-08, expired", "2028-12-09, " })
	@DisplayName("a subkey is named from sixty days before its last day to sixty days after it")
	void aSubkey_isNamedAroundItsLastDay(final String today, final String expected)
	{
		assertEquals(
			Optional.ofNullable(expected).map(word -> "The release key: the subkey "
				+ KeyRows.grouped(SUBKEY) + " " + word + " on 2028-10-09"),
			on(today, key(PRIMARY, null), key(SUBKEY, "2028-10-09")));
	}

	@Test
	@DisplayName("the primary key is named as one")
	void thePrimaryKey_isNamedAsOne()
	{
		assertEquals(
			Optional.of("The release key: the primary key " + KeyRows.grouped(PRIMARY)
				+ " expires on 2028-10-09"),
			on("2028-10-01", key(PRIMARY, "2028-10-09"), key(SUBKEY, "2030-10-09")));
	}

	@Test
	@DisplayName("several keys are one sentence, with the first day")
	void severalKeys_areOneSentence()
	{
		assertEquals(
			Optional.of("The release key: 2 of its keys expire soon or have expired, the first on "
				+ "2028-10-09"),
			on("2028-10-12", key(PRIMARY, "2028-10-20"), key(SUBKEY, "2028-10-09")));
	}

	@Test
	@DisplayName("a key without a last day is never named")
	void aKeyWithoutALastDay_isNeverNamed()
	{
		assertEquals(Optional.empty(), on("2028-10-12", key(PRIMARY, null), key(SUBKEY, null)));
	}

	@Test
	@DisplayName("a revoked subkey is never named, and the one that took its place is")
	void aRevokedSubkey_isNeverNamed()
	{
		KeyState replaced = revoked(key(SUBKEY, "2028-10-09"));

		assertEquals(Optional.empty(), on("2028-10-01", key(PRIMARY, null), replaced));
		assertEquals(
			Optional.of("The release key: the subkey " + KeyRows.grouped(ANOTHER_SUBKEY)
				+ " expires on 2028-10-20"),
			on("2028-10-01", key(PRIMARY, null), replaced, key(ANOTHER_SUBKEY, "2028-10-20")));
	}

	@Test
	@DisplayName("a subkey leads to the steps, and so do several")
	void aSubkey_leadsToTheSteps()
	{
		assertLeadsTo(ReleaseKeyTool.STEPS, "Show the Steps",
			warningOn("2028-10-01", key(PRIMARY, null), key(SUBKEY, "2028-10-09")));
		assertLeadsTo(ReleaseKeyTool.STEPS, "Show the Steps", warningOn("2028-10-01",
			key(PRIMARY, null), key(SUBKEY, "2028-10-09"), key(ANOTHER_SUBKEY, "2028-10-20")));
	}

	@Test
	@DisplayName("the primary key, which no step is for, leads to the state of the key")
	void thePrimaryKey_leadsToTheState()
	{
		assertLeadsTo(ReleaseKeyTool.STATUS, "Show the Key",
			warningOn("2028-10-01", key(PRIMARY, "2028-10-09"), key(SUBKEY, "2028-10-09")));
	}

	private static void assertLeadsTo(final ReleaseKeyTool tool, final String buttonText,
		final Optional<ExpiryWarning> warning)
	{
		assertEquals(tool, warning.orElseThrow().tool());
		assertEquals(buttonText, warning.orElseThrow().buttonText());
	}

	@Test
	@DisplayName("a release key that could not be read is said, since nothing was checked then")
	void aKeyThatCouldNotBeRead_isSaid()
	{
		assertEquals(
			Optional.of(new ExpiryWarning("The release key 0123 is not in /somewhere",
				ReleaseKeyTool.STATUS)),
			ExpiryWarning.of(
				new StatusReport(List.of(), "The release key 0123 is not in /somewhere", true),
				DAYS, LocalDate.parse("2028-10-12")));
	}
}
