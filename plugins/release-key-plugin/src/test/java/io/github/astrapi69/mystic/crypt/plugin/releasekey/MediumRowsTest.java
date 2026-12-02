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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.gnupg.MediumKey;
import io.github.astrapi69.mystic.crypt.gnupg.MediumSecret;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;

/**
 * {@link MediumRows} turns the keys of an offline medium into the rows of the table. The key here
 * has the release key's shape.
 */
class MediumRowsTest
{

	private static final LocalDate TODAY = LocalDate.parse("2026-12-01");

	private static final String KEY_ID = "D8C403518C49CA75";

	private static final String FINGERPRINT = "5B2FA6B11E298BC09287F423D8C403518C49CA75";

	@Test
	@DisplayName("one row per key, in the table's columns")
	void of_writesOneRowPerKey()
	{
		MediumKey complete = new MediumKey(KEY_ID, FINGERPRINT, MediumSecret.PRIMARY, true,
			RevocationCertificate.VALID, Instant.parse("2028-10-09T09:22:23Z"));
		MediumKey publicOnly = new MediumKey("9FCF7C9710E2BD8D",
			"6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D", MediumSecret.NONE, true,
			RevocationCertificate.ABSENT, null);

		List<List<String>> rows = MediumRows.of(List.of(complete, publicOnly), TODAY);

		assertEquals(List.of(
			List.of(KEY_ID, "5B2F A6B1 1E29 8BC0 9287 F423 D8C4 0351 8C49 CA75", "primary key",
				"present", "valid", "2028-10-09"),
			List.of("9FCF7C9710E2BD8D", "6D67 F844 2A6F CC96 BD7C 1B5E 9FCF 7C97 10E2 BD8D",
				"no copy", "present", "absent", "never")),
			rows);
		assertEquals(List.of("key id", "fingerprint", "secret copy", "public copy",
			"revocation certificate", "expires"), MediumRows.COLUMNS);
	}

	@ParameterizedTest(name = "{0}: {1}")
	@CsvSource({ "PRIMARY, primary key", "STUB, stub only", "NONE, no copy",
			"UNREADABLE, unreadable" })
	@DisplayName("the secret copy says what it holds for the primary key")
	void of_namesWhatTheSecretCopyHolds(final MediumSecret secret, final String shown)
	{
		MediumKey key = new MediumKey(KEY_ID, FINGERPRINT, secret, true,
			RevocationCertificate.VALID, null);

		assertEquals(shown, MediumRows.of(List.of(key), TODAY).get(0).get(2));
	}

	@ParameterizedTest(name = "public copy there: {0}, revocation certificate {1}: {2}, {3}")
	@CsvSource({ "true, VALID, present, valid", "false, ABSENT, missing, absent",
			"false, NOT_VALID, missing, not valid" })
	@DisplayName("the public copy and the revocation certificate say whether they are there")
	void of_namesThePublicCopyAndTheRevocationCertificate(final boolean publicCopy,
		final RevocationCertificate certificate, final String shownCopy,
		final String shownCertificate)
	{
		MediumKey key = new MediumKey(KEY_ID, FINGERPRINT, MediumSecret.PRIMARY, publicCopy,
			certificate, null);

		List<String> row = MediumRows.of(List.of(key), TODAY).get(0);

		assertEquals(shownCopy, row.get(3));
		assertEquals(shownCertificate, row.get(4));
	}

	@ParameterizedTest(name = "expires {0}, today 2026-12-01: {1}")
	@CsvSource({ "2028-10-09T09:22:23Z, 2028-10-09", "2026-12-01T23:59:59Z, 2026-12-01",
			"2026-11-30T23:59:59Z, expired 2026-11-30" })
	@DisplayName("a key that expired says so; one that expires today still counts as valid")
	void of_saysWhenTheKeyExpired(final Instant expires, final String shown)
	{
		MediumKey key = new MediumKey(KEY_ID, FINGERPRINT, MediumSecret.PRIMARY, true,
			RevocationCertificate.VALID, expires);

		assertEquals(shown, MediumRows.of(List.of(key), TODAY).get(0).get(5));
	}

	@Test
	@DisplayName("copies nothing could be read from name no fingerprint, and their expiry is unknown, not never")
	void of_aKeyNothingCouldBeReadOf_saysUnreadableAndUnknown()
	{
		MediumKey unreadable = new MediumKey(KEY_ID, "", MediumSecret.UNREADABLE, false,
			RevocationCertificate.NOT_VALID, null);

		assertEquals(
			List.of(KEY_ID, "(unreadable)", "unreadable", "missing", "not valid", "unknown"),
			MediumRows.of(List.of(unreadable), TODAY).get(0));
	}
}
