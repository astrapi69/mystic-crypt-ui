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
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The German texts of the application, its plugins and its installer address the user with du
 * (#1413). A formal Sie or Ihr is recognized by where it stands: written with a capital letter
 * inside a sentence it can only be the address, and a text that begins with Ihr has nothing it
 * could refer back to. After the end of a sentence both are also the ordinary "it" or "they" ("Die
 * Datei ist nicht da. Sie wurde verschoben."), and a text that begins with Sie may be put behind
 * another one, so neither is judged here.
 */
class GermanTextsSayDuTest
{

	/** A tag, or a line break as {@link String#format} writes it: it separates words, no more */
	private static final Pattern SEPARATOR = Pattern.compile("<[^>]*>|%n|\\s+");

	/** Ihr at the beginning of a text, or either word after a word or a comma of the sentence */
	private static final Pattern FORMAL_ADDRESS = Pattern
		.compile("(?:^[(\"]?|[\\p{L}\\p{N},;)\"] [(\"]?)(?:Ihnen|Ihr(?:e|em|en|er|es)?)(?!\\p{L})"
			+ "|[\\p{L}\\p{N},;)\"] [(\"]?Sie(?!\\p{L})");

	/** The name or the description of a pack in the installer's language pack */
	private static final Pattern PACK_TEXT = Pattern.compile("id=\"([^\"]+)\" txt=\"([^\"]*)\"");

	@Test
	@DisplayName("no German text of the application, a plugin or the installer addresses the user with Sie")
	void everyGermanTextSaysDu() throws IOException
	{
		Map<String, String> texts = germanTexts();
		assertTrue(texts.size() > 500,
			"the scan has to find the German texts at all - an empty set is a broken scan, not a "
				+ "clean one; found " + texts.size());

		List<String> formal = texts.entrySet().stream().filter(text -> isFormal(text.getValue()))
			.map(text -> text.getKey() + "=" + text.getValue()).toList();

		assertTrue(formal.isEmpty(), formal.size() + " of " + texts.size()
			+ " German texts address the user with Sie:\n" + String.join("\n", formal));
	}

	@ParameterizedTest(name = "\"{0}\" is formal: {1}")
	@CsvSource(delimiter = '|', textBlock = """
		Ihr Passwort:                                              | true
		Installieren Sie es nur, wenn du es kennst.                | true
		Das Plugin liest alles, auch Ihren Tresor.                 | true
		Installieren?%n%nWählen Sie eine Datei                     | true
		<b>Öffnen</b> Sie die Datei                                | true
		Deine Datei ist nicht da. Sie wurde verschoben.            | false
		Es gibt schon eine Datei {0}. Sie wird nicht überschrieben | false
		<div>Nicht gespeichert.</div><div>Sie bleiben offen.</div> | false
		Du hast eine neue Kette begonnen. Ihr erster Block         | false
		wenn sie dir gehört                                        | false
		Sie wartet neben der Kettendatei.                          | false
		Passwort der Datei:                                        | false
		""")
	void theFormalAddressIsRecognizedByWhereItStands(String text, boolean formal)
	{
		assertEquals(formal, isFormal(text));
	}

	private static boolean isFormal(final String text)
	{
		String sentences = SEPARATOR.matcher(text).replaceAll(" ").strip().replaceAll(" +", " ");
		return FORMAL_ADDRESS.matcher(sentences).find();
	}

	/**
	 * Every German text by the file it stands in and its key: the bundles of the host and of the
	 * plugins, the pack names of the installer and its information page
	 */
	private static Map<String, String> germanTexts() throws IOException
	{
		Map<String, String> texts = new TreeMap<>();
		for (Path bundle : germanBundles())
		{
			Properties properties = new Properties();
			try (Reader reader = Files.newBufferedReader(bundle, StandardCharsets.UTF_8))
			{
				properties.load(reader);
			}
			properties.stringPropertyNames()
				.forEach(key -> texts.put(bundle + ": " + key, properties.getProperty(key)));
		}
		Path packNames = Path.of("src/main/izpack/packsLang_deu.xml");
		PACK_TEXT.matcher(Files.readString(packNames, StandardCharsets.UTF_8)).results()
			.forEach(pack -> texts.put(packNames + ": " + pack.group(1), pack.group(2)));
		Path installerPage = Path.of("src/main/izpack/installation_de.html");
		texts.put(installerPage.toString(),
			Files.readString(installerPage, StandardCharsets.UTF_8));
		return texts;
	}

	private static List<Path> germanBundles() throws IOException
	{
		List<Path> roots = new ArrayList<>(
			List.of(Path.of("src/main/resources"), Path.of("plugin-api/src/main/resources")));
		try (Stream<Path> plugins = Files.list(Path.of("plugins")))
		{
			plugins.map(plugin -> plugin.resolve("src/main/resources")).filter(Files::isDirectory)
				.forEach(roots::add);
		}
		List<Path> bundles = new ArrayList<>();
		for (Path root : roots)
		{
			try (Stream<Path> files = Files.walk(root))
			{
				files.filter(file -> file.getFileName().toString().endsWith("_de.properties"))
					.forEach(bundles::add);
			}
		}
		return bundles;
	}
}
