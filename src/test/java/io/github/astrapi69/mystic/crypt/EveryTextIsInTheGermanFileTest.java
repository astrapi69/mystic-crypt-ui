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

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Every text of the application and of the plugins it ships is in the German file as well (#150).
 * The files are read as they are, not through a {@link java.util.ResourceBundle}, which fills a key
 * missing from the German file from the English one: the window would show one English text among
 * the German ones and nothing would say so.
 */
class EveryTextIsInTheGermanFileTest
{

	/** Development tooling the installer does not ship (architecture.md), so it stays English */
	private static final Path NOT_SHIPPED = Path.of("plugins/menu-designer-plugin");

	/**
	 * Texts that take other values in German on purpose: the library's own sentence is English, so
	 * the German refusal says it again instead of quoting it
	 */
	private static final Set<String> TAKES_OTHER_VALUES_IN_GERMAN = Set
		.of("passwordhash.refusal.too.long");

	/** A place a value is put into, {@code {0}} or {@code {0,number}} */
	private static final Pattern PLACE = Pattern.compile("\\{(\\d+)[^}]*}");

	@Test
	@DisplayName("the scan finds the host's texts and those of every shipped plugin")
	void theScanFindsTheHostAndEveryShippedPlugin() throws IOException
	{
		List<Path> bundles = englishBundles();
		List<Path> withoutTexts = pluginDirectories().stream()
			.filter(plugin -> bundles.stream().noneMatch(bundle -> bundle.startsWith(plugin)))
			.toList();

		assertTrue(bundles.contains(Path.of("src/main/resources/ui/messages.properties")),
			"the host's texts are not among the files found: " + bundles);
		assertEquals(List.of(), withoutTexts, "plugins the scan found no texts of");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("englishBundles")
	@DisplayName("the German file holds the keys of the English one, and each text takes the same values")
	void theGermanFileHoldsEveryText(final Path english) throws IOException
	{
		Path german = english.resolveSibling("messages_de.properties");
		assertTrue(Files.isRegularFile(german), "there is no " + german);

		Map<String, String> englishTexts = textsOf(english);
		Map<String, String> germanTexts = textsOf(german);

		assertFalse(englishTexts.isEmpty(), "no text was read from " + english);
		assertAll(
			() -> assertEquals(List.of(), keysOnlyIn(englishTexts, germanTexts),
				"missing from " + german),
			() -> assertEquals(List.of(), keysOnlyIn(germanTexts, englishTexts),
				"missing from " + english),
			() -> assertEquals(
				englishTexts.keySet().stream().filter(TAKES_OTHER_VALUES_IN_GERMAN::contains)
					.toList(),
				takingOtherValues(englishTexts, germanTexts),
				"texts of " + german + " that take other values than the English ones"));
	}

	private static List<String> keysOnlyIn(final Map<String, String> texts,
		final Map<String, String> others)
	{
		return texts.keySet().stream().filter(key -> !others.containsKey(key)).toList();
	}

	private static List<String> takingOtherValues(final Map<String, String> englishTexts,
		final Map<String, String> germanTexts)
	{
		return englishTexts.keySet().stream().filter(germanTexts::containsKey)
			.filter(key -> !placesOf(englishTexts.get(key)).equals(placesOf(germanTexts.get(key))))
			.toList();
	}

	private static Set<String> placesOf(final String text)
	{
		return PLACE.matcher(text).results().map(place -> place.group(1))
			.collect(Collectors.toCollection(TreeSet::new));
	}

	private static Map<String, String> textsOf(final Path bundle) throws IOException
	{
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(bundle, StandardCharsets.UTF_8))
		{
			properties.load(reader);
		}
		Map<String, String> texts = new TreeMap<>();
		properties.stringPropertyNames()
			.forEach(key -> texts.put(key, properties.getProperty(key)));
		return texts;
	}

	private static List<Path> englishBundles() throws IOException
	{
		List<Path> roots = new ArrayList<>(
			List.of(Path.of("src/main/resources"), Path.of("plugin-api/src/main/resources")));
		pluginDirectories().forEach(plugin -> roots.add(plugin.resolve("src/main/resources")));
		List<Path> bundles = new ArrayList<>();
		for (Path root : roots)
		{
			try (Stream<Path> files = Files.walk(root))
			{
				files.filter(file -> file.endsWith("messages.properties")).forEach(bundles::add);
			}
		}
		return bundles;
	}

	private static List<Path> pluginDirectories() throws IOException
	{
		try (Stream<Path> plugins = Files.list(Path.of("plugins")))
		{
			return plugins.filter(plugin -> Files.isDirectory(plugin.resolve("src/main/resources")))
				.filter(plugin -> !plugin.equals(NOT_SHIPPED)).sorted().toList();
		}
	}
}
