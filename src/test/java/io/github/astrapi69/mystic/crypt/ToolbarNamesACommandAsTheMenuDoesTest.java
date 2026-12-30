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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A button of the toolbar has no text, so its tooltip is its name. Where the File menu offers the
 * same command, both say the same name in every language, or a reader takes them for two commands
 * (#1611). The menu ends a name with three dots where a dialog follows; the tooltip does not.
 */
class ToolbarNamesACommandAsTheMenuDoesTest
{

	private static final Path BUNDLES = Path.of("src/main/resources/ui");

	/**
	 * The key of each tooltip of the toolbar, and the key of the menu item with the same command
	 */
	private static final Map<String, String> MENU_ITEM_OF_THE_TOOLTIP = new TreeMap<>(
		Map.of("global.toolbar.tooltip.new.database", MenuId.NEW_DATABASE.propertiesKey(),
			"global.toolbar.tooltip.save", MenuId.SAVE_APPLICATION_FILE.propertiesKey()));

	@Test
	@DisplayName("the English toolbar calls 'New Database...' of the File menu 'New application'")
	void theTooltip_namesTheCommandAsTheMenuDoes() throws IOException
	{
		List<Path> languages = languages();
		List<String> different = new ArrayList<>();
		for (Path language : languages)
		{
			Properties texts = textsOf(language);
			MENU_ITEM_OF_THE_TOOLTIP.forEach((tooltipKey, menuKey) -> {
				String tooltip = texts.getProperty(tooltipKey);
				String menuItem = texts.getProperty(menuKey);
				if (!withoutDots(menuItem).equals(tooltip))
				{
					different.add(language.getFileName() + ": the toolbar says '" + tooltip
						+ "', the menu '" + menuItem + "'");
				}
			});
		}

		assertTrue(languages.size() >= 2, "the English and the German texts, found: " + languages);
		assertEquals(List.of(
			"messages.properties: the toolbar says 'New application', the menu 'New Database...'"),
			different);
	}

	private static String withoutDots(final String menuText)
	{
		return menuText.endsWith("...") ? menuText.substring(0, menuText.length() - 3) : menuText;
	}

	private static List<Path> languages() throws IOException
	{
		try (Stream<Path> files = Files.list(BUNDLES))
		{
			return files
				.filter(file -> file.getFileName().toString().matches("messages.*\\.properties"))
				.sorted().toList();
		}
	}

	private static Properties textsOf(final Path bundle) throws IOException
	{
		Properties texts = new Properties();
		try (Reader reader = Files.newBufferedReader(bundle, StandardCharsets.UTF_8))
		{
			texts.load(reader);
		}
		return texts;
	}
}
