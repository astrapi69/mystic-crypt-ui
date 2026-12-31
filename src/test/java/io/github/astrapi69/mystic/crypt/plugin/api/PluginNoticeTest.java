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
package io.github.astrapi69.mystic.crypt.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@link PluginNotice} is a sentence with something the user can do about it, or none at all */
class PluginNoticeTest
{

	@ParameterizedTest(name = "\"{0}\" with the button \"{1}\"")
	@CsvSource({ "' ', Show", "The key expires, ''" })
	@DisplayName("a notice without a sentence or without a text on its button is none")
	void aNotice_needsASentenceAndAButton(final String text, final String actionName)
	{
		Runnable nothing = () -> {
		};

		assertEquals("a notice needs a sentence and a button",
			assertThrows(IllegalArgumentException.class,
				() -> new PluginNotice(text, actionName, nothing)).getMessage());
	}

	@Test
	@DisplayName("a notice needs something its button does")
	void aNotice_needsAnAction()
	{
		assertThrows(NullPointerException.class,
			() -> new PluginNotice("The key expires", "Show", null));
	}
}
