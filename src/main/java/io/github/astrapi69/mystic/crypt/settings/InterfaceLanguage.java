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

import java.util.Locale;

/**
 * The language the application speaks, as the General tab of the settings offers it (#150). It is
 * put in place at the start, before the first text is read: the message bundles of the application
 * and of its plugins are read once per run and follow the default locale, and so do Swing's own
 * texts.
 * <p>
 * The names the settings show are not here but in {@link GeneralSettingsPanel}: json asks an enum's
 * constants for their {@code toString} when it reads the settings, and a translated name there
 * reads the message bundle before the language is chosen
 */
public enum InterfaceLanguage
{

	/** The language of the operating system, as long as nobody chose another */
	SYSTEM(""),

	/** English, whatever the system speaks */
	ENGLISH("en"),

	/** German, whatever the system speaks */
	GERMAN("de");

	private final String languageTag;

	InterfaceLanguage(final String languageTag)
	{
		this.languageTag = languageTag;
	}

	/**
	 * What a settings file means that has no choice of this kind: up to 8.14 the General tab stored
	 * a language tag nothing read (#885), and "en" was its default, so every file has it and it
	 * says nothing. Any other tag somebody chose
	 *
	 * @param storedTag
	 *            the language tag of such a file, may be {@code null}
	 * @return German for "de", the language of the system for everything else
	 */
	static InterfaceLanguage ofTheTagUpTo814(final String storedTag)
	{
		return GERMAN.languageTag.equals(storedTag) ? GERMAN : SYSTEM;
	}

	/**
	 * The locale of this language on a system: the country stays the system's, since dates and
	 * numbers follow it
	 *
	 * @param system
	 *            the locale of the system
	 * @return the locale
	 */
	Locale on(final Locale system)
	{
		return this == SYSTEM || languageTag.equals(system.getLanguage())
			? system
			: Locale.of(languageTag, system.getCountry());
	}

	/**
	 * Makes this the language of the running application. It has to happen before the first text is
	 * read, which is why a choice in the settings takes effect at the next start
	 */
	public void speak()
	{
		Locale system = Locale.getDefault();
		Locale chosen = on(system);
		if (!chosen.equals(system))
		{
			Locale.setDefault(chosen);
		}
	}
}
