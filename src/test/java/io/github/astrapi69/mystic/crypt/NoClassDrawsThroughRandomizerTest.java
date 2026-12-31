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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.panel.pw.GeneratePasswordExtensions;

/**
 * Nothing of the application draws through randomizer, a library for test data (#658)
 */
class NoClassDrawsThroughRandomizerTest
{

	@Test
	@DisplayName("no class of the application refers to randomizer")
	void noMainClass_refersToRandomizer() throws IOException, URISyntaxException
	{
		Path classes = Path.of(GeneratePasswordExtensions.class.getProtectionDomain()
			.getCodeSource().getLocation().toURI());
		List<Path> looked;
		try (Stream<Path> files = Files.walk(classes))
		{
			looked = files.filter(file -> file.toString().endsWith(".class")).toList();
		}

		List<Path> refersToIt = looked.stream()
			.filter(NoClassDrawsThroughRandomizerTest::refersToRandomizer).toList();

		assertFalse(looked.isEmpty(), "no class found in " + classes);
		assertTrue(refersToIt.isEmpty(),
			"randomizer is for test data; these classes still use it: " + refersToIt);
	}

	private static boolean refersToRandomizer(final Path classFile)
	{
		try
		{
			return new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1)
				.contains("io/github/astrapi69/random/");
		}
		catch (IOException unreadable)
		{
			throw new IllegalStateException("cannot read " + classFile, unreadable);
		}
	}
}
