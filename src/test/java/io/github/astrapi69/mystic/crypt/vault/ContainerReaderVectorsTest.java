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
package io.github.astrapi69.mystic.crypt.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.container.ContainerFormatException;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerReader;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerVerdict;
import io.github.astrapi69.mystic.crypt.vault.container.ReadContainer;
import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;

/**
 * The real reader over the vectors of {@link ContainerLayoutVectorsTest}: it must reach the verdict
 * each vector names, and for an accepted container the blob offsets it names.
 */
class ContainerReaderVectorsTest
{

	private static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	static Stream<ContainerLayoutVectorsTest.Vector> acceptedVectors() throws Exception
	{
		return ContainerLayoutVectorsTest.vectors()
			.filter(vector -> vector.verdict() == ContainerLayoutVectorsTest.Verdict.ACCEPT
				|| vector.verdict() == ContainerLayoutVectorsTest.Verdict.ACCEPT_READ_ONLY);
	}

	static Stream<ContainerLayoutVectorsTest.Vector> refusedVectors() throws Exception
	{
		return ContainerLayoutVectorsTest.vectors()
			.filter(vector -> vector.verdict() != ContainerLayoutVectorsTest.Verdict.ACCEPT
				&& vector.verdict() != ContainerLayoutVectorsTest.Verdict.ACCEPT_READ_ONLY);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("acceptedVectors")
	void read_acceptedVector_givesTheBlobOffsetsAndTheReadOnlyMarkItNames(
		final ContainerLayoutVectorsTest.Vector vector)
	{
		ReadContainer read = ContainerReader.read(vector.bytes(), LIMITS);

		List<Long> offsets = read.document().attachments().stream().map(AttachmentInfo::offset)
			.toList();
		assertEquals(vector.blobOffsets(), offsets, vector.name());
		assertEquals(vector.blobOffsets().size(), read.blobs().size(), vector.name());
		assertEquals(vector.verdict() == ContainerLayoutVectorsTest.Verdict.ACCEPT_READ_ONLY,
			read.readOnly(), vector.name());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedVectors")
	void read_refusedVector_reachesTheVerdictItNames(final ContainerLayoutVectorsTest.Vector vector)
	{
		ContainerFormatException refusal = assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(vector.bytes(), LIMITS), vector.name());

		assertEquals(vector.verdict().name(), refusal.verdict().name(), vector.name());
	}

	@Test
	void everyVerdictOfTheReaderButTheContentOneHasAVector() throws Exception
	{
		List<String> named = ContainerLayoutVectorsTest.vectors()
			.map(vector -> vector.verdict().name()).distinct().toList();

		for (ContainerVerdict verdict : ContainerVerdict.values())
		{
			assertTrue(
				verdict == ContainerVerdict.CONTENT_REFUSED || named.contains(verdict.name()),
				"no vector for " + verdict);
		}
	}
}
