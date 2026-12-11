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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The lines the release smoke's round trip is judged by (#1004): the agent reports what it reads
 * and the test expects what it typed, both through {@link RoundTripData}, so these tests pin that
 * two different facts never give the same line and that a password never appears in one
 */
class RoundTripDataTest
{

	static Stream<Arguments> textsAndTheirLines()
	{
		return Stream.of(Arguments.of("plain text stays", "Bank entry 1", "Bank entry 1"),
			Arguments.of("a line feed is written as backslash n", "one\ntwo", "one\\ntwo"),
			Arguments.of("a carriage return is written as backslash r", "one\rtwo", "one\\rtwo"),
			Arguments.of("a backslash is doubled", "a\\b", "a\\\\b"),
			Arguments.of("a backslash n typed as two characters differs from a line feed",
				"one\\ntwo", "one\\\\ntwo"),
			Arguments.of("an empty text stays empty", "", ""),
			Arguments.of("characters outside ASCII stay", "Grüße, ß, €", "Grüße, ß, €"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("textsAndTheirLines")
	void oneLine_writesTheTextOnOneLine(final String name, final String text, final String expected)
	{
		assertEquals(expected, RoundTripData.oneLine(text));
	}

	@Test
	@DisplayName("a line feed and a backslash followed by n give different lines")
	void oneLine_keepsTwoDifferentTextsApart()
	{
		assertNotEquals(RoundTripData.oneLine("a\nb"), RoundTripData.oneLine("a\\nb"));
	}

	@Test
	@DisplayName("an entry's line carries the SHA-256 of the password and never the password")
	void entryLine_carriesTheHashOfThePassword()
	{
		String password = TestPasswords.throwaway();
		String line = RoundTripData.entryLine("Bank", "t", "u", password, "url", "notes");

		assertFalse(line.contains(password), line);
		assertEquals("entry Bank | title=t | user=u | password.sha256="
			+ RoundTripData.sha256Hex(password.getBytes(java.nio.charset.StandardCharsets.UTF_8))
			+ " | url=url | notes=notes", line);
	}

	@Test
	@DisplayName("two entries that differ in one field give different lines")
	void entryLine_differsWhenAFieldDiffers()
	{
		String reference = RoundTripData.entryLine("Bank", "t", "u", "p", "url", "notes");

		assertNotEquals(reference, RoundTripData.entryLine("Mail", "t", "u", "p", "url", "notes"));
		assertNotEquals(reference, RoundTripData.entryLine("Bank", "x", "u", "p", "url", "notes"));
		assertNotEquals(reference, RoundTripData.entryLine("Bank", "t", "x", "p", "url", "notes"));
		assertNotEquals(reference, RoundTripData.entryLine("Bank", "t", "u", "x", "url", "notes"));
		assertNotEquals(reference, RoundTripData.entryLine("Bank", "t", "u", "p", "x", "notes"));
		assertNotEquals(reference, RoundTripData.entryLine("Bank", "t", "u", "p", "url", "x"));
	}

	@Test
	@DisplayName("the binary attachment holds every byte value once, in order")
	void binaryContent_holdsEveryByteValueOnce()
	{
		byte[] content = RoundTripData.binaryContent();

		assertEquals(256, content.length);
		for (int index = 0; index < content.length; index++)
		{
			assertEquals(index, content[index] & 0xff);
		}
	}
}
