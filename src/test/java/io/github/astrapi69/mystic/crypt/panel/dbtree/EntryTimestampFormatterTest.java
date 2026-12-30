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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.OffsetDateTime;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Checks {@link EntryTimestampFormatter}: a time is shown in the time zone of the computer,
 * whatever offset it is stored with. KeePass stores every time in UTC, and an entry edited here has
 * the offset of the computer it was edited on, so one dialog showed two times that did not compare
 */
class EntryTimestampFormatterTest
{

	private TimeZone zoneOfThisComputer;

	@BeforeEach
	void rememberTheZone()
	{
		zoneOfThisComputer = TimeZone.getDefault();
	}

	@AfterEach
	void restoreTheZone()
	{
		TimeZone.setDefault(zoneOfThisComputer);
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', textBlock = """
		a time of an import, in winter              | Europe/Berlin    | 2024-01-15T10:30Z      | 2024-01-15 11:30 +01:00
		a time of an import, in summer              | Europe/Berlin    | 2024-07-15T10:30Z      | 2024-07-15 12:30 +02:00
		a time that is the day before over there    | America/New_York | 2024-01-15T03:30Z      | 2024-01-14 22:30 -05:00
		a time written on a computer in another zone | Europe/Berlin   | 2024-01-15T10:30-05:00 | 2024-01-15 16:30 +01:00
		a time written on this computer             | Europe/Berlin    | 2024-01-15T10:30+01:00 | 2024-01-15 10:30 +01:00
		a computer whose zone is UTC                | UTC              | 2024-01-15T10:30Z      | 2024-01-15 10:30 +00:00
		""")
	void aTime_isShownInTheZoneOfTheComputer(final String description, final String zone,
		final OffsetDateTime timestamp, final String shown)
	{
		TimeZone.setDefault(TimeZone.getTimeZone(zone));

		assertEquals(shown, EntryTimestampFormatter.format(timestamp), description);
	}

	@Test
	@DisplayName("a time that is not known is shown as nothing")
	void noTime_isShownAsNothing()
	{
		assertEquals("", EntryTimestampFormatter.format(null));
	}
}
