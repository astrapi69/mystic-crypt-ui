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

import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.LIMITS;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.built;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.container;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.jsonOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.management.ManagementFactory;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A hostile blob area of zero-length attachments must end in a format refusal, not in an object per
 * eight bytes: the walk of the area allocates nothing that grows with it (docs/vault-content-9.0.md
 * 2.7, "could make the reader allocate without bound").
 */
class ContainerReaderAllocationTest
{

	private static final int PREFIXES = 1_000_000;

	@Test
	@DisplayName("a million zero-length prefixes are refused as an index mismatch, allocating less than the container holds")
	void read_zeroLengthPrefixes_allocateLessThanTheContainer()
	{
		com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean)ManagementFactory
			.getThreadMXBean();
		assumeTrue(threads.isThreadAllocatedMemorySupported());
		byte[] json = jsonOf(built().document());
		byte[] area = new byte[PREFIXES * 8];
		byte[] bytes = container("MCVLT1", 9, 0, json.length, json, area);
		assertThrows(ContainerFormatException.class, () -> ContainerReader.read(bytes, LIMITS));

		long before = threads.getCurrentThreadAllocatedBytes();
		ContainerFormatException refusal = assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(bytes, LIMITS));
		long allocated = threads.getCurrentThreadAllocatedBytes() - before;

		assertEquals(ContainerVerdict.INDEX_MISMATCH, refusal.verdict());
		assertTrue(allocated < bytes.length,
			"the read allocated " + allocated + " bytes for a container of " + bytes.length);
	}
}
