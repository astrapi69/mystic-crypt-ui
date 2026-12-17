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

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * The parts of IzPack's {@code install.xml} the screenshot run depends on: the language packs and
 * the panels in their order, each with the operating systems it is limited to
 */
final class InstallDescription
{

	private final int languagePackCount;
	private final Set<String> languagePackCodes;
	private final List<Panel> panels;

	private InstallDescription(final int languagePackCount, final Set<String> languagePackCodes,
		final List<Panel> panels)
	{
		this.languagePackCount = languagePackCount;
		this.languagePackCodes = languagePackCodes;
		this.panels = panels;
	}

	/**
	 * One panel of the installer
	 *
	 * @param name
	 *            the class name without its package, which is also the name of the panel's class in
	 *            IzPack
	 * @param operatingSystems
	 *            the {@code os} elements of the panel, empty when it runs everywhere
	 */
	record Panel(String name, List<OperatingSystem> operatingSystems) {

		/**
		 * Whether the installer shows this panel on Linux: it carries no {@code os} element, or one
		 * that names the {@code unix} family or Linux
		 *
		 * @return true if the panel appears on Linux
		 */
		boolean runsOnLinux()
		{
			return operatingSystems.isEmpty()
				|| operatingSystems.stream().anyMatch(OperatingSystem::includesLinux);
		}
	}

	/**
	 * One {@code <os family="..." name="..."/>} element
	 *
	 * @param family
	 *            the family attribute, empty when absent
	 * @param name
	 *            the name attribute, empty when absent
	 */
	record OperatingSystem(String family, String name) {

		boolean includesLinux()
		{
			String familyValue = family.toLowerCase(Locale.ROOT);
			String nameValue = name.toLowerCase(Locale.ROOT);
			boolean familyFits = familyValue.isEmpty() || "unix".equals(familyValue);
			boolean nameFits = nameValue.isEmpty() || "linux".equals(nameValue);
			return familyFits && nameFits;
		}
	}

	/**
	 * Reads an {@code install.xml}
	 *
	 * @param installXml
	 *            the file
	 * @return what the run needs of it
	 * @throws IOException
	 *             if it cannot be read, is no XML, or has a panel with a {@code condition}, whose
	 *             outcome on Linux is not decided here
	 */
	static InstallDescription read(final Path installXml) throws IOException
	{
		Document document = parse(installXml);
		NodeList languagePackElements = document.getElementsByTagName("langpack");
		int languagePacks = languagePackElements.getLength();
		Set<String> languagePackCodes = new HashSet<>();
		for (int index = 0; index < languagePacks; index++)
		{
			languagePackCodes.add(((Element)languagePackElements.item(index)).getAttribute("iso3"));
		}
		List<Panel> panels = new ArrayList<>();
		NodeList panelsElements = document.getElementsByTagName("panels");
		if (panelsElements.getLength() != 1)
		{
			throw new IOException(installXml + " has " + panelsElements.getLength()
				+ " panels elements, one is expected");
		}
		for (Element panel : childElements(panelsElements.item(0), "panel"))
		{
			panels.add(readPanel(installXml, panel));
		}
		if (panels.isEmpty())
		{
			throw new IOException(installXml + " declares no panel");
		}
		return new InstallDescription(languagePacks, languagePackCodes, panels);
	}

	private static Panel readPanel(final Path installXml, final Element panel) throws IOException
	{
		if (panel.hasAttribute("condition"))
		{
			throw new IOException(installXml + ": the panel " + panel.getAttribute("classname")
				+ " has a condition, which the screenshot run cannot decide for Linux");
		}
		String className = panel.getAttribute("classname");
		if (className.isBlank())
		{
			throw new IOException(installXml + " has a panel without a classname");
		}
		List<OperatingSystem> systems = new ArrayList<>();
		for (Element system : childElements(panel, "os"))
		{
			systems.add(
				new OperatingSystem(system.getAttribute("family"), system.getAttribute("name")));
		}
		return new Panel(className.substring(className.lastIndexOf('.') + 1), systems);
	}

	private static List<Element> childElements(final Node parent, final String name)
	{
		List<Element> elements = new ArrayList<>();
		for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling())
		{
			if (child instanceof Element element && name.equals(element.getTagName()))
			{
				elements.add(element);
			}
		}
		return elements;
	}

	private static Document parse(final Path installXml) throws IOException
	{
		try
		{
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			return factory.newDocumentBuilder().parse(installXml.toFile());
		}
		catch (ParserConfigurationException | SAXException e)
		{
			throw new IOException("cannot read " + installXml + ": " + e.getMessage(), e);
		}
	}

	/**
	 * The number of {@code langpack} elements, which decides whether IzPack shows its language
	 * dialog: {@code LanguageDialog.initLangPack} of izpack-installer 5.2.7 propagates the one
	 * language of a single pack without a dialog and shows the dialog for more than one
	 *
	 * @return the number of language packs
	 */
	int languagePackCount()
	{
		return languagePackCount;
	}

	/**
	 * Whether {@code install.xml} has a language pack of the language
	 *
	 * @param iso3
	 *            the language's iso3 code, as the {@code iso3} attribute of {@code langpack}
	 * @return true if there is one
	 */
	boolean hasLanguagePack(final String iso3)
	{
		return languagePackCodes.contains(iso3);
	}

	/**
	 * The panels in the order {@code install.xml} declares them
	 *
	 * @return the panels
	 */
	List<Panel> panels()
	{
		return panels;
	}
}
