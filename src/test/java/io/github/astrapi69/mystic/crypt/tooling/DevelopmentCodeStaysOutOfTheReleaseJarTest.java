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
package io.github.astrapi69.mystic.crypt.tooling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The development binding of the plugin trust is a build-time one (#1093): the source set that lets
 * a development build trust a throwaway key is packed only where the version is a development
 * version. Every mention of that source set in the packaging script must sit inside the condition
 * that keeps it out of a release jar, so that a later edit cannot pack it into one unnoticed.
 */
class DevelopmentCodeStaysOutOfTheReleaseJarTest
{

	private static final Pattern DEVELOPMENT_OUTPUT = Pattern
		.compile("sourceSets\\.development\\.output");

	@Test
	@DisplayName("every use of the development source set in the packaging script is inside the not-a-release condition")
	void packagingScript_packsTheDevelopmentSourceSetOnlyForADevelopmentVersion() throws IOException
	{
		List<String> lines = Files.readAllLines(Path.of("gradle/packaging.gradle"));
		int mentions = 0;
		for (int index = 0; index < lines.size(); index++)
		{
			if (DEVELOPMENT_OUTPUT.matcher(lines.get(index)).find())
			{
				mentions++;
				assertTrue(isInsideTheDevelopmentVersionCondition(lines, index),
					"line " + (index + 1) + " packs the development source set outside"
						+ " 'if (!releaseVersion)': " + lines.get(index).strip());
			}
		}
		assertEquals(2, mentions,
			"the jar and the merged service files are the two places that pack it");
	}

	@Test
	@DisplayName("no other script packs the development source set into a jar")
	void otherScripts_doNotPackTheDevelopmentSourceSet() throws IOException
	{
		try (Stream<Path> scripts = Files.list(Path.of("gradle")))
		{
			List<String> packing = scripts.filter(file -> file.toString().endsWith(".gradle"))
				.filter(
					file -> !file.endsWith("packaging.gradle") && !file.endsWith("testing.gradle")
						&& !file.endsWith("development-binding.gradle"))
				.filter(file -> mentionsTheDevelopmentSourceSet(file)).map(Path::toString)
				.collect(Collectors.toList());

			assertEquals(List.of(), packing);
		}
	}

	private static boolean mentionsTheDevelopmentSourceSet(final Path file)
	{
		try
		{
			return Files.readString(file).contains("sourceSets.development");
		}
		catch (IOException unreadable)
		{
			throw new IllegalStateException(file + " cannot be read", unreadable);
		}
	}

	/**
	 * Whether the nearest line above that opens a block is {@code if (!releaseVersion) {}, read by
	 * indentation: the lines of the block are indented deeper than the condition
	 */
	private static boolean isInsideTheDevelopmentVersionCondition(final List<String> lines,
		final int index)
	{
		int indentation = indentationOf(lines.get(index));
		for (int above = index - 1; above >= 0; above--)
		{
			String line = lines.get(above);
			if (line.isBlank())
			{
				continue;
			}
			Matcher condition = Pattern.compile("^(\\s*)if \\(!releaseVersion\\) \\{")
				.matcher(line);
			if (condition.find() && condition.group(1).length() < indentation)
			{
				return true;
			}
			if (indentationOf(line) == 0)
			{
				return false;
			}
		}
		return false;
	}

	private static int indentationOf(final String line)
	{
		int indentation = 0;
		while (indentation < line.length() && line.charAt(indentation) == ' ')
		{
			indentation++;
		}
		return indentation;
	}
}
