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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The installer shows the names and descriptions of its packs in the language the user chose.
 * <p>
 * IzPack 5.2.7 reads them from the resource {@code packsLang.xml_<iso3>} under the key of the
 * pack's {@code id} attribute (the name) and {@code <id>.description} (the description); without
 * such a resource it logs "Cannot find named resource: 'packsLang.xml'" and shows the raw pack
 * names (PackHelper, PacksPanelBase). Both halves are read from the files the installer is built
 * from, so a pack or a language pack added later cannot go without its entry.
 */
class InstallerPackTranslationsTest
{

	private static final Path INSTALL_XML = Path.of("src/main/izpack/install.xml");

	@Test
	@DisplayName("every pack has an id, and every language pack has a name and a description for it")
	void everyPack_hasAnEntryInEveryLanguagePacksFile() throws Exception
	{
		String installXml = Files.readString(INSTALL_XML, StandardCharsets.UTF_8);
		List<Element> packs = packs();
		assertFalse(packs.isEmpty(), "install.xml has packs");

		for (String iso3 : languagePacks(installXml))
		{
			Matcher resource = Pattern.compile(
				"<res src=\"\\.\\./(src/main/izpack/[^\"]+)\" id=\"packsLang\\.xml_" + iso3 + "\"")
				.matcher(installXml);
			assertTrue(resource.find(), "install.xml has no resource 'packsLang.xml_" + iso3
				+ "': the packs page of the language pack '" + iso3 + "' shows the raw pack names");
			Document strings = parse(Path.of(resource.group(1)));
			for (Element pack : packs)
			{
				String packId = pack.getAttribute("id");
				assertFalse(packId.isEmpty(), "the pack '" + pack.getAttribute("name")
					+ "' has no id attribute, the key of its translations");
				String name = text(strings, packId);
				String description = text(strings, packId + ".description");
				assertFalse(name.isEmpty(),
					resource.group(1) + " has no name for the pack id '" + packId + "'");
				assertFalse(description.isEmpty(),
					resource.group(1) + " has no description '" + packId + ".description'");
				if ("eng".equals(iso3))
				{
					assertEquals(descriptionOf(pack), description, "the English description of '"
						+ packId + "' differs from the one in install.xml");
				}
			}
		}
	}

	private static List<String> languagePacks(final String installXml)
	{
		Matcher matcher = Pattern.compile("<langpack iso3=\"([a-z]{3})\"").matcher(installXml);
		List<String> iso3Codes = new ArrayList<>();
		while (matcher.find())
		{
			iso3Codes.add(matcher.group(1));
		}
		assertFalse(iso3Codes.isEmpty(), "install.xml offers language packs");
		return iso3Codes;
	}

	private static List<Element> packs() throws Exception
	{
		NodeList nodes = parse(INSTALL_XML).getElementsByTagName("pack");
		List<Element> packs = new ArrayList<>();
		for (int index = 0; index < nodes.getLength(); index++)
		{
			packs.add((Element)nodes.item(index));
		}
		return packs;
	}

	private static String descriptionOf(final Element pack)
	{
		return pack.getElementsByTagName("description").item(0).getTextContent()
			.replaceAll("\\s+", " ").trim();
	}

	private static String text(final Document strings, final String id)
	{
		NodeList nodes = strings.getElementsByTagName("str");
		for (int index = 0; index < nodes.getLength(); index++)
		{
			Element element = (Element)nodes.item(index);
			if (id.equals(element.getAttribute("id")))
			{
				return element.getAttribute("txt").trim();
			}
		}
		return "";
	}

	private static Document parse(final Path file) throws Exception
	{
		try
		{
			return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file.toFile());
		}
		catch (IOException exception)
		{
			throw new IOException(file + " cannot be read: " + exception.getMessage(), exception);
		}
	}
}
