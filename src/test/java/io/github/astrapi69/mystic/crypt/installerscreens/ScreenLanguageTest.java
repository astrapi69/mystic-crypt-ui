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
package io.github.astrapi69.mystic.crypt.installerscreens;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.installerscreens.agent.ScreenLanguage;

/**
 * What the installer screenshot run expects of a language: the file names, the language dialog's
 * choice and, for German, the page titles IzPack 5.2.7 shows
 */
class ScreenLanguageTest
{

	@ParameterizedTest(name = "{0}: file name of page 2 is {1}")
	@CsvSource({ "eng,02-HTMLInfoPanel.png", "deu,deu-02-HTMLInfoPanel.png" })
	@DisplayName("English keeps the plain file name, another language carries its iso3 in front")
	void fileName_carriesTheLanguage_exceptForEnglish(final String iso3, final String fileName)
	{
		ScreenLanguage language = ScreenLanguage.of(iso3);

		assertEquals(fileName, language.fileName(2, "HTMLInfoPanel"));
		assertEquals("HTMLInfoPanel", ScreenLanguage.pageOf(fileName));
	}

	@ParameterizedTest
	@CsvSource({ "01-LanguageDialog.png,LanguageDialog",
			"deu-03-TargetPanel-createdir.png,TargetPanel-createdir",
			"deu-12-FinishPanel.png,FinishPanel" })
	@DisplayName("pageOf reads the page from a name with or without the language")
	void pageOf_readsBothShapes(final String fileName, final String page)
	{
		assertEquals(page, ScreenLanguage.pageOf(fileName));
	}

	@ParameterizedTest
	@CsvSource({ "pages.txt", "plan.txt", "deu-HTMLInfoPanel.png", "1-HelloPanel.jpg" })
	void pageOf_refusesAName_thatIsNoScreenshotFile(final String fileName)
	{
		assertThrows(IllegalArgumentException.class, () -> ScreenLanguage.pageOf(fileName));
	}

	@Test
	void of_refusesALanguage_theRunDoesNotKnow()
	{
		assertThrows(IllegalArgumentException.class, () -> ScreenLanguage.of("fra"));
		assertThrows(IllegalArgumentException.class, () -> ScreenLanguage.of(""));
	}

	@ParameterizedTest(name = "{0} is the title of {1}")
	@CsvSource({ "Willkommen,HelloPanel", "Informationen,HTMLInfoPanel",
			"Lizenzvereinbarungen,LicencePanel", "Installationspfad,TargetPanel",
			"Auswahl Installationspakete,PacksPanel", "Installation,InstallPanel",
			"Verknüpfungen,ShortcutPanel", "Installation abgeschlossen,FinishPanel" })
	@DisplayName("the German titles are those of IzPack 5.2.7's langpacks/installer/deu.xml")
	void headline_isTheGermanTitle(final String title, final String page)
	{
		assertEquals(title, ScreenLanguage.of("deu").headline(page));
	}

	@Test
	@DisplayName("English is not checked, so an English run behaves as before")
	void headline_isNullForEnglish()
	{
		assertNull(ScreenLanguage.of("eng").headline("HelloPanel"));
		assertNull(ScreenLanguage.of("eng").nextButtonText());
		assertNull(ScreenLanguage.of("eng").infoPageMarker());
	}

	@Test
	@DisplayName("a page with no German title known fails closed instead of going unchecked")
	void headline_refusesAnUnknownPageForGerman()
	{
		assertThrows(IllegalArgumentException.class,
			() -> ScreenLanguage.of("deu").headline("SomeNewPanel"));
	}

	@Test
	void germanButtons_areThoseOfThePack()
	{
		assertEquals("Weiter", ScreenLanguage.of("deu").nextButtonText());
		assertEquals("Beenden", ScreenLanguage.of("deu").quitButtonText());
	}

	@Test
	@DisplayName("the language dialog's choice is the item of the language's iso3, nothing else")
	void isChoice_acceptsOnlyTheIso3OfTheLanguage()
	{
		ScreenLanguage german = ScreenLanguage.of("deu");

		assertTrue(german.isChoice("deu"));
		assertFalse(german.isChoice("eng"));
		assertFalse(german.isChoice(null));
		assertFalse(german.isChoice("deutsch"));
	}

	@Test
	@DisplayName("the marker the info page must show in German is in the German page of the installer")
	void infoPageMarker_isInTheGermanInfoPage() throws IOException
	{
		String page = Files.readString(Path.of("src/main/izpack/installation_de.html"),
			StandardCharsets.UTF_8);

		assertTrue(page.contains(ScreenLanguage.of("deu").infoPageMarker()));
		assertFalse(
			Files.readString(Path.of("src/main/izpack/installation.html"), StandardCharsets.UTF_8)
				.contains(ScreenLanguage.of("deu").infoPageMarker()));
	}
}
