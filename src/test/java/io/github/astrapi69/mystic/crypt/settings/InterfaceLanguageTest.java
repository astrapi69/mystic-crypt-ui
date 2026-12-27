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
package io.github.astrapi69.mystic.crypt.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The language of the application as a choice (#150): which locale it gives on which system, and
 * what the language tag stored up to 8.14 means
 */
class InterfaceLanguageTest
{

	private final Locale before = Locale.getDefault();

	@AfterEach
	void restoreTheLocale()
	{
		Locale.setDefault(before);
	}

	@ParameterizedTest(name = "{0} on a system that speaks {1} is {2}")
	@DisplayName("a chosen language keeps the country of the system, and the system's own language stays as it is")
	@CsvSource({ "SYSTEM, de-AT, de-AT", "SYSTEM, fr-FR, fr-FR", "ENGLISH, de-DE, en-DE",
			"ENGLISH, en-GB, en-GB", "GERMAN, en-US, de-US", "GERMAN, de-CH, de-CH",
			"GERMAN, el, de", "GERMAN, de-DE-u-nu-latn, de-DE-u-nu-latn" })
	void on_keepsTheCountryOfTheSystem(final InterfaceLanguage language, final String system,
		final String expected)
	{
		assertEquals(Locale.forLanguageTag(expected), language.on(Locale.forLanguageTag(system)));
	}

	@Test
	void speak_makesTheLanguageTheDefaultLocale()
	{
		Locale.setDefault(Locale.US);

		InterfaceLanguage.GERMAN.speak();

		assertEquals(Locale.of("de", "US"), Locale.getDefault());
	}

	@Test
	@DisplayName("the system's language leaves every locale of the system alone, that of the formats included")
	void speak_leavesTheLocalesAlone_whenTheSystemsLanguageIsChosen()
	{
		Locale.setDefault(Locale.US);
		Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);

		InterfaceLanguage.SYSTEM.speak();

		assertSame(Locale.US, Locale.getDefault());
		assertSame(Locale.GERMANY, Locale.getDefault(Locale.Category.FORMAT));
	}

	@ParameterizedTest(name = "\"{0}\" means {1}")
	@DisplayName("a language tag stored up to 8.14 is a choice only when it is not the default every file has")
	@CsvSource(value = { "de, GERMAN", "en, SYSTEM", "fr, SYSTEM", "'', SYSTEM",
			"null, SYSTEM" }, nullValues = "null")
	void ofTheTagUpTo814_takesOverWhatSomebodyChose(final String storedTag,
		final InterfaceLanguage expected)
	{
		assertEquals(expected, InterfaceLanguage.ofTheTagUpTo814(storedTag));
	}
}
