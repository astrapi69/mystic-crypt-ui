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
package io.github.astrapi69.mystic.crypt.vault.json;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests how a key stands in a path or a shape, the one rule {@link StrictJsonReader} and
 * {@link SecretScanner} share.
 */
class PathKeysTest
{

	@ParameterizedTest(name = "{0} is shown as {1}")
	@CsvSource(delimiter = '|', value = { "title|title", "a.b|a\\.b", "a[]|a\\[\\]",
			"back\\slash|back\\\\slash", "''|''" })
	void shown_escapesTheCharactersThatStructureAPath(final String key, final String expected)
	{
		assertEquals(expected, PathKeys.shown(key));
	}

	@ParameterizedTest(name = "a key of {0} characters is shown whole")
	@CsvSource({ "1", "63", "64" })
	void shown_keepsAKeyUpToTheLimit(final int length)
	{
		String key = "k".repeat(length);

		assertEquals(key, PathKeys.shown(key));
	}

	@ParameterizedTest(name = "a key of {0} characters is shown as {1}")
	@CsvSource({ "65, kkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkk...65",
			"10000, kkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkk...10000" })
	void shown_cutsAKeyLongerThanTheLimit(final int length, final String expected)
	{
		assertEquals(expected, PathKeys.shown("k".repeat(length)));
	}

	@ParameterizedTest(name = "a cut key escapes its head: {0}")
	@CsvSource({ "65", "100" })
	void shown_escapesTheHeadOfACutKey(final int length)
	{
		String key = ".".repeat(length);

		assertEquals("\\.".repeat(32) + "..." + length, PathKeys.shown(key));
	}

	@ParameterizedTest(name = "{0} is escaped whole as {1}")
	@CsvSource(delimiter = '|', value = { "a.b|a\\.b", "x]|x\\]" })
	void escaped_neverCuts(final String key, final String expected)
	{
		String longKey = key + "z".repeat(100);

		assertEquals(expected + "z".repeat(100), PathKeys.escaped(longKey));
	}
}
