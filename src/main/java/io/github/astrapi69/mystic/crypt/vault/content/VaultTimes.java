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

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * The text form of a time in the 9.0 vault content (docs/vault-content-9.0.md, section 2, "What a
 * time is"): RFC 3339, UTC, millisecond precision, the letter Z and nothing else, for example
 * {@code 2026-11-10T14:02:00.000Z}. The text must also be a real calendar date and clock time of
 * the years 0001 to 9999, with a second of 00 to 59.
 */
public final class VaultTimes
{

	private static final Pattern FORM = Pattern
		.compile("([0-9]{4})-([0-9]{2})-([0-9]{2})T([0-9]{2}):([0-9]{2}):([0-9]{2})\\.([0-9]{3})Z");

	private static final int NANOS_PER_MILLI = 1_000_000;

	private static final int FIRST_YEAR = 1;

	private static final int LAST_YEAR = 9999;

	private VaultTimes()
	{
	}

	/**
	 * Cuts an instant to milliseconds by truncation, toward the earlier instant, never by rounding
	 * up: a rounded-up modification time could lie after the moment it was taken.
	 *
	 * @param instant
	 *            the instant
	 * @return the instant with a precision of milliseconds
	 */
	public static Instant truncate(final Instant instant)
	{
		return instant.truncatedTo(ChronoUnit.MILLIS);
	}

	/**
	 * Reads a time from its text form.
	 *
	 * @param text
	 *            the text
	 * @param path
	 *            where the text stands, named in the refusal
	 * @return the instant
	 * @throws JsonFormatException
	 *             if the text is not of the form, or is no real date and time of the years 0001 to
	 *             9999
	 */
	public static Instant parse(final String text, final String path)
	{
		Matcher matcher = FORM.matcher(text);
		if (!matcher.matches())
		{
			throw new JsonFormatException("the time at " + path
				+ " is not of the form 2026-11-10T14:02:00.000Z (RFC 3339, UTC, milliseconds, Z)");
		}
		int year = Integer.parseInt(matcher.group(1));
		if (year < FIRST_YEAR)
		{
			throw new JsonFormatException(
				"the time at " + path + " is in year 0000; the years 0001 to 9999 are admitted");
		}
		try
		{
			LocalDateTime dateTime = LocalDateTime.of(year, Integer.parseInt(matcher.group(2)),
				Integer.parseInt(matcher.group(3)), Integer.parseInt(matcher.group(4)),
				Integer.parseInt(matcher.group(5)), Integer.parseInt(matcher.group(6)),
				Integer.parseInt(matcher.group(7)) * NANOS_PER_MILLI);
			return dateTime.toInstant(ZoneOffset.UTC);
		}
		catch (DateTimeException e)
		{
			throw new JsonFormatException("the time at " + path
				+ " is not a real calendar date and clock time (second 60 is refused too)", e);
		}
	}

	/**
	 * Writes an instant in the text form, cut to milliseconds by truncation.
	 *
	 * @param instant
	 *            the instant
	 * @param path
	 *            where the time belongs, named in the refusal
	 * @return the text
	 * @throws JsonFormatException
	 *             if the instant is outside the years 0001 to 9999
	 */
	public static String format(final Instant instant, final String path)
	{
		LocalDateTime dateTime;
		try
		{
			dateTime = LocalDateTime.ofInstant(truncate(instant), ZoneOffset.UTC);
		}
		catch (DateTimeException e)
		{
			throw new JsonFormatException(
				"the time at " + path + " is outside the years 0001 to 9999", e);
		}
		if (dateTime.getYear() < FIRST_YEAR || dateTime.getYear() > LAST_YEAR)
		{
			throw new JsonFormatException(
				"the time at " + path + " is outside the years 0001 to 9999");
		}
		return String.format(Locale.ROOT, "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ", dateTime.getYear(),
			dateTime.getMonthValue(), dateTime.getDayOfMonth(), dateTime.getHour(),
			dateTime.getMinute(), dateTime.getSecond(), dateTime.getNano() / NANOS_PER_MILLI);
	}
}
