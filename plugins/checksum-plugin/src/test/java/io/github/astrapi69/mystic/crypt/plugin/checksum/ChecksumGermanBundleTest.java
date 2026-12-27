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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The checksum plugin speaks English and German (#150, #1257). The German file is read as it is,
 * not through a {@link ResourceBundle}, which would fill a missing key from the English file and so
 * hide it.
 */
class ChecksumGermanBundleTest
{

	@Test
	@DisplayName("every text of the plugin is in the German file, and nothing else is (#150)")
	void everyTextOfThePluginIsInGerman() throws IOException
	{
		Set<String> english = new TreeSet<>(
			read("checksum/messages.properties").stringPropertyNames());
		Set<String> german = new TreeSet<>(
			read("checksum/messages_de.properties").stringPropertyNames());

		assertTrue(english.size() > 80, "the English texts were found: " + english.size());
		assertEquals(english, german,
			"the German file holds the texts of the plugin, each of them");
	}

	@Test
	@DisplayName("a German text takes the same values as the English one, and formats them")
	void aGermanTextTakesTheSameValues() throws IOException
	{
		Properties english = read("checksum/messages.properties");
		Properties german = read("checksum/messages_de.properties");
		Set<String> withValues = new TreeSet<>(english.stringPropertyNames());
		withValues.removeIf(key -> !english.getProperty(key).contains("{0}"));

		assertTrue(withValues.size() > 10, "the patterns were found: " + withValues.size());
		assertEquals(Set.of(),
			withValues.stream()
				.filter(key -> !MessageFormat.format(german.getProperty(key, ""), "<value>")
					.contains("<value>"))
				.collect(Collectors.toSet()),
			"the German text does not show the value");
	}

	@Test
	@DisplayName("a German user reads the German text")
	void aGermanUserReadsTheGermanText()
	{
		ResourceBundle bundle = ResourceBundle.getBundle("checksum.messages", Locale.GERMAN);

		assertEquals("OpenPGP-Signatur prüfen", bundle.getString("checksum.menu.verify.signature"));
		assertEquals("die Signatur ist gültig: Die Datei ist mit dem Schlüssel unten signiert",
			bundle.getString("checksum.signature.verdict.valid"));
		assertEquals("Prüfsumme und MAC", bundle.getString("checksum.menu.checksum.and.mac"));
	}

	private static Properties read(final String resource) throws IOException
	{
		Properties properties = new Properties();
		try (InputStream in = ChecksumGermanBundleTest.class.getClassLoader()
			.getResourceAsStream(resource))
		{
			assertNotNull(in, resource + " is not on the class path");
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
			{
				properties.load(reader);
			}
		}
		return properties;
	}
}
