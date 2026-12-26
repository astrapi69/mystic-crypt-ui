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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The release key plugin speaks English and German (#150). Both files are read as they are, not
 * through a {@link java.util.ResourceBundle}, which would fill a key missing from the German file
 * from the English one, and {@link ReleaseKeyMessages} would show the default written next to the
 * lookup: either way nothing would say that a text is missing.
 */
class ReleaseKeyBundlesTest
{

	/** The plugin's main sources, relative to the plugin build's directory the tests run in */
	private static final Path MAIN_SOURCES = Path.of("src/main/java");

	/** A lookup with a literal key, on one line or with the key on the next */
	private static final Pattern LOOKUP = Pattern
		.compile("ReleaseKeyMessages\\s*\\.\\s*getString\\(\\s*\"([^\"]+)\"");

	/** What String.format replaces */
	private static final Pattern PLACEHOLDER = Pattern.compile("%[a-z]");

	@Test
	@DisplayName("every key the plugin's sources ask for is in the English and in the German file, and no other")
	void bothFilesHoldTheKeysTheSourcesAskFor() throws IOException
	{
		Set<String> asked = keysTheSourcesAskFor();

		assertTrue(asked.size() > 10, "the sources were read: " + asked.size() + " keys found");
		assertEquals(asked, keysOf("releasekey/messages.properties"));
		assertEquals(asked, keysOf("releasekey/messages_de.properties"));
	}

	@Test
	@DisplayName("a German text takes the same values in the same order as the English one")
	void bothTextsOfAKeyTakeTheSameValues() throws IOException
	{
		Properties english = read("releasekey/messages.properties");
		Properties german = read("releasekey/messages_de.properties");

		assertEquals(List.of(),
			new TreeSet<>(english.stringPropertyNames()).stream()
				.filter(key -> !placeholdersOf(english.getProperty(key))
					.equals(placeholdersOf(german.getProperty(key, ""))))
				.toList(),
			"String.format throws, or puts a value in the wrong place, for these keys");
	}

	private static List<String> placeholdersOf(final String text)
	{
		return PLACEHOLDER.matcher(text).results().map(MatchResult::group).toList();
	}

	private static Set<String> keysTheSourcesAskFor() throws IOException
	{
		assertTrue(Files.isDirectory(MAIN_SOURCES),
			"the plugin's sources are not where the test looks: " + MAIN_SOURCES.toAbsolutePath());
		Set<String> keys = new TreeSet<>();
		try (Stream<Path> files = Files.walk(MAIN_SOURCES))
		{
			for (Path source : files.filter(path -> path.toString().endsWith(".java")).toList())
			{
				Matcher lookup = LOOKUP.matcher(Files.readString(source));
				while (lookup.find())
				{
					keys.add(lookup.group(1));
				}
			}
		}
		return keys;
	}

	private static Set<String> keysOf(final String resource) throws IOException
	{
		return new TreeSet<>(read(resource).stringPropertyNames());
	}

	private static Properties read(final String resource) throws IOException
	{
		Properties properties = new Properties();
		try (InputStream in = ReleaseKeyBundlesTest.class.getClassLoader()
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
