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
package io.github.astrapi69.mystic.crypt.installerscreens.agent;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The language a run of the installer screenshots walks the installer in, and what the run expects
 * of it. English is the language the language dialog preselects and is not checked: an English run
 * names its files and behaves as it always did. German is chosen in the language dialog and every
 * page is then checked against the German texts, so a selection that did not take fails the run
 * instead of photographing English pages under a German name.
 *
 * <p>
 * The German page titles and button texts are those of IzPack 5.2.7's own German language pack,
 * {@code com/izforge/izpack/bin/langpacks/installer/deu.xml} in {@code izpack-core-5.2.7.jar} (keys
 * {@code <PanelClass>.headline}, {@code installer.next}, {@code installer.quit}). The language
 * dialog's combo box holds the iso3 codes of the language packs as its items
 * ({@code LanguageDialog} of izpack-installer 5.2.7 selects the default with
 * {@code setSelectedItem(iso3)}).
 */
public final class ScreenLanguage
{

	private static final Pattern FILE_NAME = Pattern
		.compile("^(?:[a-z]{3}-)?(\\d{2,})-(.+)\\.png$");

	private static final Map<String, String> GERMAN_HEADLINES = Map.of("HelloPanel", "Willkommen",
		"HTMLInfoPanel", "Informationen", "LicencePanel", "Lizenzvereinbarungen", "TargetPanel",
		"Installationspfad", "PacksPanel", "Auswahl Installationspakete", "InstallPanel",
		"Installation", "ShortcutPanel", "Verknüpfungen", "FinishPanel",
		"Installation abgeschlossen");

	/** A word of the first heading of {@code installation_de.html} that the English page lacks. */
	private static final String GERMAN_INFO_PAGE_MARKER = "Voraussetzung";

	private final String iso3;

	private ScreenLanguage(final String iso3)
	{
		this.iso3 = iso3;
	}

	/**
	 * The language of an iso3 code
	 *
	 * @param iso3
	 *            {@code eng} or {@code deu}
	 * @return the language
	 * @throws IllegalArgumentException
	 *             for any other code
	 */
	public static ScreenLanguage of(final String iso3)
	{
		if ("eng".equals(iso3) || "deu".equals(iso3))
		{
			return new ScreenLanguage(iso3);
		}
		throw new IllegalArgumentException(
			"the installer screenshot run knows the languages eng and deu, not '" + iso3 + "'");
	}

	/**
	 * The page a screenshot file belongs to
	 *
	 * @param fileName
	 *            a name made by {@link #fileName(int, String)}, with or without a language in front
	 * @return the page's name
	 * @throws IllegalArgumentException
	 *             if the name is no screenshot file name
	 */
	public static String pageOf(final String fileName)
	{
		Matcher matcher = FILE_NAME.matcher(fileName);
		if (!matcher.matches())
		{
			throw new IllegalArgumentException("not a screenshot file name: " + fileName);
		}
		return matcher.group(2);
	}

	/**
	 * The iso3 code of the language
	 *
	 * @return {@code eng} or {@code deu}
	 */
	public String iso3()
	{
		return iso3;
	}

	/**
	 * The file name of a page's screenshot: the plain {@code NN-page.png} in English, in another
	 * language the iso3 code in front, {@code deu-NN-page.png}
	 *
	 * @param number
	 *            the position of the page, from 1
	 * @param page
	 *            the page's name
	 * @return the file name
	 */
	public String fileName(final int number, final String page)
	{
		String prefix = isGerman() ? iso3 + "-" : "";
		return prefix + String.format(Locale.ROOT, "%02d-%s.png", number, page);
	}

	/**
	 * Whether an item of the language dialog's combo box is this language
	 *
	 * @param item
	 *            the item, which IzPack fills with the iso3 codes of the language packs
	 * @return true if it is this language's code
	 */
	public boolean isChoice(final Object item)
	{
		return item != null && iso3.equals(item.toString());
	}

	/**
	 * The title a page shows, from IzPack's language pack
	 *
	 * @param page
	 *            the page's name, the simple class name of its panel
	 * @return the title, or null for English, which is not checked
	 * @throws IllegalArgumentException
	 *             if no German title is known for the page, so a new panel cannot go unchecked
	 */
	public String headline(final String page)
	{
		if (!isGerman())
		{
			return null;
		}
		String headline = GERMAN_HEADLINES.get(page);
		if (headline == null)
		{
			throw new IllegalArgumentException("no German title is known for the page " + page
				+ ", add it from IzPack's langpacks/installer/deu.xml");
		}
		return headline;
	}

	/**
	 * The text of the Next button
	 *
	 * @return the German text, null for English, which is not checked
	 */
	public String nextButtonText()
	{
		return isGerman() ? "Weiter" : null;
	}

	/**
	 * The text of the button that ends the installer on the last page ({@code FinishPanel.done})
	 *
	 * @return the German text, null for English, which is not checked
	 */
	public String quitButtonText()
	{
		return isGerman() ? "Fertig" : null;
	}

	/**
	 * A word the info page shows in this language and the English page does not
	 *
	 * @return the word, null for English, which is not checked
	 */
	public String infoPageMarker()
	{
		return isGerman() ? GERMAN_INFO_PAGE_MARKER : null;
	}

	private boolean isGerman()
	{
		return "deu".equals(iso3);
	}
}
