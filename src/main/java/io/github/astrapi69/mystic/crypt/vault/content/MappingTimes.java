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

import java.time.Instant;
import java.time.OffsetDateTime;

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/** Times on the way into the 9.0 document: cut to milliseconds, refused outside the years. */
final class MappingTimes
{

	private MappingTimes()
	{
	}

	/**
	 * Cuts the time to milliseconds and checks that the document can hold it.
	 *
	 * @param instant
	 *            the time, null when unset
	 * @param where
	 *            names the member in a refusal
	 * @return the time, or null when unset
	 */
	static Instant checked(final Instant instant, final String where)
	{
		if (instant == null)
		{
			return null;
		}
		try
		{
			VaultTimes.format(instant, where);
		}
		catch (JsonFormatException e)
		{
			throw new VaultMappingException(e.getMessage(), e);
		}
		return VaultTimes.truncate(instant);
	}

	static Instant checked(final OffsetDateTime time, final String where)
	{
		return time == null ? null : checked(time.toInstant(), where);
	}
}
