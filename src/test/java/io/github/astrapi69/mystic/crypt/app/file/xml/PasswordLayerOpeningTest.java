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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A password that opens nothing is asked for its spelling, and nobody can overwrite a String (#866)
 */
class PasswordLayerOpeningTest
{

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "ASCII characters, abc?, true, false",
			"a letter with its accent in one character, \u00e9, true, false",
			"the last character in front of the accents, a\u02ff, true, false",
			"the first accent behind its letter, a\u0300, false, true",
			"a letter behind the accents, \u1ec7, true, true",
			"no character at all, '', true, false" })
	void isInNfc_makesAStringOnlyOfAPasswordThatNfcMayChange(final String name, final String typed,
		final boolean inNfc, final boolean makesAString)
	{
		AtomicBoolean madeAString = new AtomicBoolean();
		CharSequence password = new CharSequence()
		{
			@Override
			public int length()
			{
				return typed.length();
			}

			@Override
			public char charAt(final int index)
			{
				return typed.charAt(index);
			}

			@Override
			public CharSequence subSequence(final int start, final int end)
			{
				return typed.subSequence(start, end);
			}

			@Override
			public String toString()
			{
				madeAString.set(true);
				return typed;
			}
		};

		assertEquals(inNfc, PasswordLayerOpening.isInNfc(password));
		assertEquals(makesAString, madeAString.get(), "a String was made of the password");
	}
}
