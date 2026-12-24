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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.installerscreens.agent.ScreenLanguage;

/**
 * The pages the installer screenshot run expects on Linux, read from IzPack's {@code install.xml}
 */
class InstallerPagesTest
{

	@TempDir
	Path directory;

	private Path installXml(final String locale, final String panels) throws IOException
	{
		Path file = directory.resolve("install.xml");
		Files.writeString(file,
			"<izpack:installation xmlns:izpack=\"http://izpack.org/schema/installation\" version=\"5.0\">"
				+ "<locale>" + locale + "</locale><panels>" + panels + "</panels>"
				+ "</izpack:installation>",
			StandardCharsets.UTF_8);
		return file;
	}

	@Test
	@DisplayName("panels in install.xml order, numbered from 01, with the create-directory dialog after the target panel")
	void expectedFileNames_listsPanelsInOrder_withCreateDirectoryDialogAfterTarget()
		throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>",
			"<panel classname=\"HelloPanel\"/><panel classname=\"TargetPanel\"/>"
				+ "<panel classname=\"InstallPanel\"/>");

		assertEquals(List.of("01-HelloPanel.png", "02-TargetPanel.png",
			"03-TargetPanel-createdir.png", "04-InstallPanel.png"),
			InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("a German run names every page with the language in front and keeps the order")
	void expectedFileNames_carryTheLanguage_inGerman() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/><langpack iso3=\"deu\"/>",
			"<panel classname=\"HelloPanel\"/><panel classname=\"TargetPanel\"/>");

		assertEquals(
			List.of("deu-01-LanguageDialog.png", "deu-02-HelloPanel.png", "deu-03-TargetPanel.png",
				"deu-04-TargetPanel-createdir.png"),
			InstallerPages.expectedFileNames(file, ScreenLanguage.of("deu")));
		assertEquals(InstallerPages.expectedFileNames(file),
			InstallerPages.expectedFileNames(file, ScreenLanguage.of("eng")));
	}

	@Test
	@DisplayName("a German run is refused when install.xml has no German language pack")
	void expectedFileNames_refusesGerman_withoutTheGermanLanguagePack() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>", "<panel classname=\"HelloPanel\"/>");

		assertThrows(IOException.class,
			() -> InstallerPages.expectedFileNames(file, ScreenLanguage.of("deu")));
	}

	@Test
	@DisplayName("a single language pack shows no language dialog")
	void expectedFileNames_hasNoLanguageDialog_whenOneLanguagePack() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>", "<panel classname=\"HelloPanel\"/>");

		assertEquals(List.of("01-HelloPanel.png"), InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("more than one language pack puts the language dialog first")
	void expectedFileNames_startsWithLanguageDialog_whenTwoLanguagePacks() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/><langpack iso3=\"deu\"/>",
			"<panel classname=\"HelloPanel\"/>");

		assertEquals(List.of("01-LanguageDialog.png", "02-HelloPanel.png"),
			InstallerPages.expectedFileNames(file));
	}

	@ParameterizedTest(name = "{0} panel limited to {1}: shown on Linux = {2}")
	@CsvSource({ "ShortcutPanel,'<os family=\"windows\"/>',false",
			"MacPanel,'<os family=\"mac\"/>',false", "UnixPanel,'<os family=\"unix\"/>',true",
			"LinuxPanel,'<os name=\"Linux\"/>',true",
			"WindowsName,'<os name=\"Windows 11\"/>',false",
			"Both,'<os family=\"windows\"/><os family=\"unix\"/>',true" })
	@DisplayName("a panel limited to operating systems is expected only where Linux is among them")
	void expectedFileNames_followsTheOperatingSystemsOfAPanel(final String panel,
		final String systems, final boolean shown) throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>", "<panel classname=\"HelloPanel\"/>"
			+ "<panel classname=\"" + panel + "\">" + systems + "</panel>");

		List<String> names = InstallerPages.expectedFileNames(file);

		assertEquals(shown, names.contains("02-" + panel + ".png"), names.toString());
		assertEquals(shown ? 2 : 1, names.size());
	}

	@Test
	@DisplayName("a class name with its package is reduced to the class")
	void expectedFileNames_usesTheSimpleClassName() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>",
			"<panel classname=\"com.izforge.izpack.panels.hello.HelloPanel\"/>");

		assertEquals(List.of("01-HelloPanel.png"), InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("a panel with a condition is refused, its outcome on Linux is not decided here")
	void expectedFileNames_refusesAPanelWithACondition() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>",
			"<panel classname=\"HelloPanel\" condition=\"someCondition\"/>");

		assertThrows(IOException.class, () -> InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("an install.xml without panels is refused, an empty expectation would be green")
	void expectedFileNames_refusesNoPanels() throws IOException
	{
		Path file = installXml("<langpack iso3=\"eng\"/>", "");

		assertThrows(IOException.class, () -> InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("a file that is no XML is refused")
	void expectedFileNames_refusesBrokenXml() throws IOException
	{
		Path file = directory.resolve("broken.xml");
		Files.writeString(file, "<panels><panel", StandardCharsets.UTF_8);

		assertThrows(IOException.class, () -> InstallerPages.expectedFileNames(file));
	}

	@Test
	@DisplayName("the install.xml of this repository gives a list that starts at the hello panel and ends at the finish panel")
	void expectedFileNames_readsTheInstallXmlOfTheRepository() throws IOException
	{
		List<String> names = InstallerPages
			.expectedFileNames(Path.of("src/main/izpack/install.xml"));

		assertTrue(names.size() >= 2, names.toString());
		assertTrue(names.stream().anyMatch(name -> name.endsWith("-HelloPanel.png")),
			names.toString());
		assertTrue(names.get(names.size() - 1).endsWith("-FinishPanel.png"), names.toString());
	}

	@ParameterizedTest
	@CsvSource({ "1,HelloPanel,01-HelloPanel.png",
			"9,TargetPanel-createdir,09-TargetPanel-createdir.png",
			"12,FinishPanel,12-FinishPanel.png" })
	@DisplayName("a file name carries the two-digit position and the page, and gives the page back")
	void fileName_andPageOf_areInverse(final int number, final String page, final String fileName)
	{
		assertEquals(fileName, InstallerPages.fileName(number, page));
		assertEquals(page, InstallerPages.pageOf(fileName));
	}

	@Test
	void pageOf_refusesAName_thatIsNoScreenshotFile()
	{
		assertThrows(IllegalArgumentException.class, () -> InstallerPages.pageOf("pages.txt"));
	}

	@Test
	void difference_isEmpty_whenTheListsAreEqual()
	{
		assertEquals("", InstallerPages.difference(List.of("01-A.png", "02-B.png"),
			List.of("01-A.png", "02-B.png")));
	}

	@Test
	void difference_namesTheMissingAndTheUnexpectedPage()
	{
		String difference = InstallerPages.difference(List.of("01-A.png", "02-B.png"),
			List.of("01-A.png", "03-C.png"));

		assertFalse(difference.isEmpty());
		assertTrue(difference.contains("missing [02-B.png]"), difference);
		assertTrue(difference.contains("unexpected [03-C.png]"), difference);
	}

	@Test
	void difference_isNotEmpty_whenTheOrderDiffers()
	{
		assertFalse(InstallerPages
			.difference(List.of("01-A.png", "02-B.png"), List.of("02-B.png", "01-A.png"))
			.isEmpty());
	}
}
