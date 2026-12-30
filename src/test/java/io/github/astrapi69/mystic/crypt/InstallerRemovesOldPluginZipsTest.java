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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/**
 * An update puts the new version of a plugin beside the old one, since the version is part of the
 * file name (#1614), so the installer removes the old zip with its signature. IzPack does that with
 * the {@code updatecheck} of a pack: after the pack is installed it deletes the files that match an
 * include and that this installation did not write.
 * <p>
 * The includes name the plugins one by one. Whatever else somebody has put into the folder stays.
 */
class InstallerRemovesOldPluginZipsTest
{

	private static final Path INSTALL_XML = Path.of("src/main/izpack/install.xml");
	private static final String INSTALL_PATH = "${INSTALL_PATH}/";
	private static final String PLUGINS_PACK = "//pack[@id='plugins']";

	@Test
	@DisplayName("every plugin zip the installer packs, and its signature, is removed in every other version")
	void everyPackedPluginZip_isRemovedInItsOtherVersions() throws Exception
	{
		List<String> packed = inTheInstaller(PLUGINS_PACK + "/singlefile/@target").stream()
			.map(target -> target.substring(INSTALL_PATH.length()))
			.map(target -> target.replaceFirst("@\\{[a-z-]+\\.version}", "*")).toList();
		List<String> removed = inTheInstaller(PLUGINS_PACK + "/updatecheck/include/@name");

		assertFalse(packed.isEmpty(), "the installer packs plugin zips");
		assertEquals(List.of(), packed.stream().filter(name -> !removed.contains(name)).toList(),
			"packed, and left behind by the next update");
	}

	@Test
	@DisplayName("the update removes nothing but zips of the application's own plugins and their signatures")
	void theUpdateRemovesNothingElse() throws Exception
	{
		assertAll(
			() -> assertEquals(List.of(),
				inTheInstaller("//updatecheck/include/@name").stream()
					.filter(name -> !name.matches("plugins/[a-z-]+-plugin-\\*\\.zip(\\.asc)?"))
					.toList(),
				"includes that match more than the zips of one plugin"),
			() -> assertEquals(List.of("plugins"), inTheInstaller("//pack[updatecheck]/@id"),
				"the packs that remove files"));
	}

	private static List<String> inTheInstaller(final String expression) throws Exception
	{
		Document installer = DocumentBuilderFactory.newInstance().newDocumentBuilder()
			.parse(INSTALL_XML.toFile());
		XPath xPath = XPathFactory.newInstance().newXPath();
		NodeList nodes = (NodeList)xPath.evaluate(expression, installer, XPathConstants.NODESET);
		return IntStream.range(0, nodes.getLength())
			.mapToObj(index -> nodes.item(index).getNodeValue()).toList();
	}
}
