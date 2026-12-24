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
package io.github.astrapi69.mystic.crypt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The installer's information page is a page of its own, written for someone installing, and it
 * says what the installer does (#640).
 * <p>
 * It used to be the repository's README, shown as raw Markdown: badges, a table of contents,
 * building from source, contributing, donations. The page names the requirement the installer
 * checks and every place its packs write to; this test reads both sides from the files the
 * installer is built from, so the page cannot fall behind {@code install.xml} unnoticed.
 */
class InstallerInformationPageTest
{

	private static final Path INSTALL_XML = Path.of("src/main/izpack/install.xml");

	private static final Path PAGE = Path.of("src/main/izpack/installation.html");

	private static final Path PAGE_DE = Path.of("src/main/izpack/installation_de.html");

	@Test
	@DisplayName("the information panel shows the installation page, and the README is no resource of the installer")
	void informationPanel_showsTheInstallationPage_notTheReadme() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertTrue(
			installXml.contains(
				"<res src=\"../src/main/izpack/installation.html\" id=\"HTMLInfoPanel.info\" />"),
			"the HTMLInfoPanel does not show src/main/izpack/installation.html");
		assertTrue(Files.isRegularFile(PAGE), PAGE + " is missing");
		assertFalse(installXml.contains("README.md"),
			"install.xml still uses README.md, which is written for the repository");
	}

	@Test
	@DisplayName("the page names the Java version the installer checks")
	void informationPage_namesTheCheckedJavaVersion() throws IOException
	{
		Properties properties = new Properties();
		try (var reader = Files.newBufferedReader(Path.of("gradle.properties")))
		{
			properties.load(reader);
		}
		String javaVersion = properties.getProperty("projectSourceCompatibility");

		assertTrue(page().contains("Java " + javaVersion + " or later"),
			"the page does not name Java " + javaVersion
				+ ", which the installer checks (<javaversion>@{app.java.version}</javaversion>)");
	}

	@ParameterizedTest(name = "install.xml writes to {0}, and the page names {1}")
	@CsvSource({ "${USER_HOME}/.local/share/applications/, ~/.local/share/applications/",
			"${USER_HOME}/.config/mystic-crypt-ui/plugins/, ~/.config/mystic-crypt-ui/plugins",
			"${INSTALL_PATH}/legal/lethenon-plugin, legal/lethenon-plugin",
			"resources/main/doc/start.sh, start.sh", "resources/main/doc/start.bat, start.bat",
			"resources/main/doc/mystic-crypt\", mystic-crypt</code>",
			"resources/main/doc/mystic-crypt.bat, mystic-crypt.bat",
			"src=\"../CHANGELOG.md\", CHANGELOG.md", "src=\"../LICENSE\" targetdir, LICENSE",
			"src=\"../src/main/izpack/installation.html\" targetdir, installation.html" })
	void informationPage_namesWhereThePacksWrite(final String inInstallXml, final String onThePage)
		throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertTrue(installXml.contains(inInstallXml),
			"install.xml no longer contains '" + inInstallXml + "': update this test and the page");
		assertTrue(page().contains(onThePage),
			"the page does not name '" + onThePage + "', which install.xml installs");
	}

	@ParameterizedTest(name = "{0} lists as many plugins as the plugins pack installs")
	@CsvSource({ "src/main/izpack/installation.html, Plugins menu:",
			"src/main/izpack/installation_de.html, Plugins-Menü:" })
	@DisplayName("every information page lists as many plugins as the plugins pack installs")
	void informationPage_listsAsManyPluginsAsThePackInstalls(final String pagePath,
		final String marker) throws IOException
	{
		List<String> listed = pluginsOnThePage(Path.of(pagePath), marker);

		assertEquals(packedPluginCount(), listed.size(),
			pagePath + " lists " + listed.size() + " plugins, " + listed
				+ ", and the plugins pack of install.xml installs " + packedPluginCount()
				+ ": a plugin added to or removed from the pack goes on every page with it");
	}

	@Test
	@DisplayName("the German page names the Java version the installer checks")
	void germanInformationPage_namesTheCheckedJavaVersion() throws IOException
	{
		Properties properties = new Properties();
		try (var reader = Files.newBufferedReader(Path.of("gradle.properties")))
		{
			properties.load(reader);
		}
		String javaVersion = properties.getProperty("projectSourceCompatibility");

		assertTrue(
			Files.readString(PAGE_DE, StandardCharsets.UTF_8)
				.contains("Java " + javaVersion + " oder neuer"),
			"the German page does not name Java " + javaVersion + ", which the installer checks");
	}

	@Test
	@DisplayName("every language pack of the installer has its information page")
	void everyLanguagePack_hasItsInformationPage() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);
		Matcher langpacks = Pattern.compile("<langpack iso3=\"([a-z]{3})\"").matcher(installXml);
		List<String> iso3Codes = new ArrayList<>();
		while (langpacks.find())
		{
			iso3Codes.add(langpacks.group(1));
		}

		assertTrue(iso3Codes.contains("eng") && iso3Codes.contains("deu"),
			"install.xml offers " + iso3Codes + ", English and German are expected");
		for (String iso3 : iso3Codes)
		{
			String resourceId = "eng".equals(iso3)
				? "HTMLInfoPanel.info"
				: "HTMLInfoPanel.info_" + iso3;
			Matcher resource = Pattern.compile("<res src=\"\\.\\./(src/main/izpack/[^\"]+)\" id=\""
				+ Pattern.quote(resourceId) + "\"").matcher(installXml);
			assertTrue(resource.find(), "the language pack '" + iso3
				+ "' has no information page: install.xml has no resource '" + resourceId + "'");
			assertTrue(Files.isRegularFile(Path.of(resource.group(1))),
				resource.group(1) + " is missing, the page of the language pack '" + iso3 + "'");
		}
	}

	@Test
	@DisplayName("the language selection shows the application icon")
	void languageSelection_showsTheApplicationIcon() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);

		assertTrue(installXml.contains("mystic-crypt-ui-256.png\" id=\"installer.langsel.img\""),
			"install.xml has no resource installer.langsel.img: the language selection, which two "
				+ "language packs make appear, shows no icon");
	}

	@Test
	@DisplayName("the page names the same plugins as the description of the plugins pack")
	void informationPage_namesTheSamePluginsAsThePackDescription() throws IOException
	{
		List<String> onThePage = pluginsOnThePage().stream()
			.map(InstallerInformationPageTest::normalized).sorted().toList();
		List<String> inThePack = Stream.of(packDescriptionList().split(",| and ")).map(String::trim)
			.filter(part -> !part.isEmpty()).map(InstallerInformationPageTest::normalized).sorted()
			.toList();

		assertEquals(inThePack, onThePage,
			"the page and the description of the plugins pack in install.xml name different plugins");
	}

	private static List<String> pluginsOnThePage() throws IOException
	{
		return pluginsOnThePage(PAGE, "Plugins menu:");
	}

	/** The plugins a page lists, from the sentence after the marker up to its full stop */
	private static List<String> pluginsOnThePage(final Path pagePath, final String marker)
		throws IOException
	{
		Matcher matcher = Pattern.compile(Pattern.quote(marker) + "(.*?)\\.\\s", Pattern.DOTALL)
			.matcher(Files.readString(pagePath, StandardCharsets.UTF_8));
		assertTrue(matcher.find(), pagePath + " has no sentence '" + marker + " ...'");
		String sentence = matcher.group(1).replaceAll("<[^>]*>", "").replaceAll("\\s+", " ");
		return Stream.of(sentence.split(",| and | und ")).map(String::trim)
			.filter(part -> !part.isEmpty()).toList();
	}

	private static String packDescriptionList() throws IOException
	{
		Matcher matcher = Pattern
			.compile("<pack name=\"plugins\".*?<description>(.*?)</description>", Pattern.DOTALL)
			.matcher(Files.readString(INSTALL_XML, StandardCharsets.UTF_8));
		assertTrue(matcher.find(), "install.xml has a pack named 'plugins'");
		String description = matcher.group(1).replaceAll("\\s+", " ").trim();
		return description.substring(description.indexOf(':') + 1);
	}

	/**
	 * The plugin zips the plugins pack installs; the signature the pack lays down beside each zip
	 * is no plugin of its own
	 */
	private static long packedPluginCount() throws IOException
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);
		String pack = installXml.substring(installXml.indexOf("<pack name=\"plugins\""));
		pack = pack.substring(0, pack.indexOf("</pack>"));
		return Pattern.compile("<singlefile src=\"\\.\\./plugins/[a-z-]+-plugin/[^\"]+\\.zip\"")
			.matcher(pack).results().count();
	}

	/**
	 * One name for a plugin in both texts: lower case, without a leading article or "conversion"
	 */
	private static String normalized(final String name)
	{
		return name.toLowerCase().replaceFirst("^(a|an|the) ", "").replaceFirst(" conversion$", "");
	}

	private static String page() throws IOException
	{
		return Files.readString(PAGE, StandardCharsets.UTF_8);
	}
}
