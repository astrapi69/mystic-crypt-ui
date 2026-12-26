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
package io.github.astrapi69.mystic.crypt.plugin.password;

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
import java.text.MessageFormat;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The password hash plugin speaks English and German (#150). Both files are read as they are, not
 * through a {@link java.util.ResourceBundle}, which would fill a key missing from the German file
 * from the English one, and {@link PasswordHashMessages} would show the default written next to the
 * lookup: either way nothing would say that a text is missing.
 */
class PasswordHashBundlesTest
{

	/** The plugin's main sources, relative to the plugin build's directory the tests run in */
	private static final Path MAIN_SOURCES = Path.of("src/main/java");

	/** A lookup with a literal key, on one line or with the key on the next */
	private static final Pattern LOOKUP = Pattern
		.compile("PasswordHashMessages\\s*\\.\\s*(?:getString|format)\\(\\s*\"([^\"]+)\"");

	@Test
	@DisplayName("every key the plugin's sources ask for is in the English and in the German file, and no other")
	void bothFilesHoldTheKeysTheSourcesAskFor() throws IOException
	{
		Set<String> asked = keysTheSourcesAskFor();

		assertTrue(asked.size() > 10, "the sources were read: " + asked.size() + " keys found");
		assertEquals(asked, keysOf("passwordhash/messages.properties"));
		assertEquals(asked, keysOf("passwordhash/messages_de.properties"));
	}

	@Test
	@DisplayName("a refusal of a password bcrypt would cut off is a German sentence, not half an English one")
	void theGermanRefusalOfALongPasswordQuotesNoEnglish() throws IOException
	{
		String pattern = read("passwordhash/messages_de.properties")
			.getProperty("passwordhash.refusal.too.long");

		assertEquals(
			"bcrypt liest nur die ersten 72 Bytes eines Passworts, und dieses ist länger - nimm "
				+ "Argon2id oder scrypt für ein so langes Passwort",
			MessageFormat.format(pattern, "what the library says", PasswordHashSupport.ARGON2ID,
				PasswordHashSupport.SCRYPT, "72"));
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
		try (InputStream in = PasswordHashBundlesTest.class.getClassLoader()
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
