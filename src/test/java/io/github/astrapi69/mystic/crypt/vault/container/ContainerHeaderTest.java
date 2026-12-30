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
package io.github.astrapi69.mystic.crypt.vault.container;

import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.built;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.container;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.containerOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What a caller asks about the content of an envelope before it is read: whether it is a container,
 * and which version one names in its header.
 */
class ContainerHeaderTest
{

	@Test
	@DisplayName("what the writer writes is a container of version 9.0")
	void whatTheWriterWrites()
	{
		byte[] written = containerOf(built());

		assertTrue(ContainerReader.isContainer(written));
		assertEquals("9.0", ContainerReader.versionOf(written));
	}

	@Test
	@DisplayName("the six bytes of the magic alone are a container, which the reader then refuses")
	void theMagicAlone_isAContainer()
	{
		assertTrue(ContainerReader.isContainer(ascii("MCVLT1")));
	}

	@ParameterizedTest(name = "\"{0}\" is no container")
	@ValueSource(strings = { "", "M", "MCVLT", "MCVLT2", "mcvlt1", " MCVLT1",
			"<io.github.astrapi69.mystic.crypt.ApplicationModelBean formatVersion=\"1\">" })
	void anotherContent_isNoContainer(final String content)
	{
		assertFalse(ContainerReader.isContainer(ascii(content)));
	}

	@Test
	@DisplayName("an object stream, as the releases before 9.0 put into a key envelope, is no container")
	void anObjectStream_isNoContainer()
	{
		byte[] objectStream = { (byte)0xac, (byte)0xed, 0, 5, 't', 0, 6, 'M', 'C', 'V', 'L', 'T',
				'1' };

		assertFalse(ContainerReader.isContainer(objectStream));
	}

	@ParameterizedTest(name = "{0}.{1}")
	@CsvSource({ "9, 1", "10, 3", "0, 0", "256, 255", "65535, 65535" })
	void theVersion_isThatOfTheHeader(final int major, final int minor)
	{
		byte[] headerAlone = Arrays
			.copyOf(container("MCVLT1", major, minor, 0, new byte[0], new byte[0]), 18);

		assertEquals(major + "." + minor, ContainerReader.versionOf(headerAlone));
	}

	private static byte[] ascii(final String text)
	{
		return text.getBytes(StandardCharsets.US_ASCII);
	}
}
