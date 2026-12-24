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
package io.github.astrapi69.mystic.crypt.vault.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * The text form of a time (docs/vault-content-9.0.md, section 2): RFC 3339, UTC, milliseconds, Z,
 * and a real calendar date and clock time of the years 0001 to 9999.
 */
class VaultTimesTest
{

	@ParameterizedTest(name = "{0}")
	@DisplayName("a time of the form is read and written back as the same text")
	@CsvSource(delimiter = '|', value = { "an ordinary time|2026-11-10T14:02:00.000Z",
			"the first instant of year 0001|0001-01-01T00:00:00.000Z",
			"the last instant of year 9999|9999-12-31T23:59:59.999Z",
			"a leap day|2024-02-29T12:00:00.000Z", "the epoch|1970-01-01T00:00:00.000Z",
			"before the epoch|1969-12-31T23:59:59.999Z" })
	void parse_formatOfTheForm_roundTrips(final String name, final String text)
	{
		assertEquals(text, VaultTimes.format(VaultTimes.parse(text, "$.t"), "$.t"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a text that is not a real time of the form is refused, naming the path")
	@CsvSource(delimiter = '|', value = { "no milliseconds|2026-11-10T14:02:00Z",
			"two digits of milliseconds|2026-11-10T14:02:00.00Z",
			"a numeric offset|2026-11-10T14:02:00.000+01:00",
			"a lowercase z|2026-11-10T14:02:00.000z", "a space for the T|2026-11-10 14:02:00.000Z",
			"month 13|2026-13-10T14:02:00.000Z", "month 00|2026-00-10T14:02:00.000Z",
			"february 30|2026-02-30T14:02:00.000Z",
			"february 29 of a common year|2023-02-29T14:02:00.000Z",
			"day 32|2026-01-32T14:02:00.000Z", "hour 24|2026-11-10T24:00:00.000Z",
			"minute 60|2026-11-10T14:60:00.000Z",
			"second 60, a leap second|2026-06-30T23:59:60.000Z",
			"year 0000|0000-06-01T00:00:00.000Z" })
	void parse_notARealTime_isRefused(final String name, final String text)
	{
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultTimes.parse(text, "$.where"));
		assertTrue(refusal.getMessage().contains("$.where"), refusal.getMessage());
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a time is cut to milliseconds toward the earlier instant")
	@CsvSource(delimiter = '|', value = {
			"nanoseconds|2026-12-01T10:00:00.999999999Z|2026-12-01T10:00:00.999Z",
			"one nanosecond|2026-12-01T10:00:00.000000001Z|2026-12-01T10:00:00.000Z",
			"before the epoch|1969-12-31T23:59:59.9999Z|1969-12-31T23:59:59.999Z" })
	void format_subMillisecondPrecision_isTruncatedNeverRoundedUp(final String name,
		final String instant, final String expected)
	{
		assertEquals(expected, VaultTimes.format(Instant.parse(instant), "$.t"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("an instant outside the years 0001 to 9999 is refused, never clamped")
	@ValueSource(strings = { "+10000-01-01T00:00:00Z", "0000-12-31T23:59:59Z",
			"-0001-06-01T00:00:00Z" })
	void format_outsideTheYears_isRefused(final String instant)
	{
		assertThrows(JsonFormatException.class,
			() -> VaultTimes.format(Instant.parse(instant), "$.t"));
	}

	@Test
	@DisplayName("a trailing line break is refused, since the form has one spelling per instant")
	void parse_trailingLineBreak_isRefused()
	{
		assertThrows(JsonFormatException.class,
			() -> VaultTimes.parse("2026-11-10T14:02:00.000Z\n", "$.t"));
	}

	@Test
	@DisplayName("the largest and smallest instants are refused, not clamped")
	void format_extremeInstants_areRefused()
	{
		assertThrows(JsonFormatException.class, () -> VaultTimes.format(Instant.MAX, "$.t"));
		assertThrows(JsonFormatException.class, () -> VaultTimes.format(Instant.MIN, "$.t"));
	}
}
