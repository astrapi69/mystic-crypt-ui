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
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.areaOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.built;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.container;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.jsonOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;

/**
 * "The first that applies is the verdict": a container with two faults gets the verdict of the one
 * the table lists first, so that a reorder of the checks fails here and not only on a container
 * with a single fault.
 */
class ContainerReaderOrderTest
{

	private static final byte[] HELLO = "hello".getBytes(StandardCharsets.US_ASCII);

	private static final byte[] CUT_PREFIX = { 0, 0, 0 };

	private static byte[] json()
	{
		return jsonOf(built(HELLO).document());
	}

	private static byte[] withBom(final byte[] json)
	{
		byte[] marked = new byte[json.length + 3];
		marked[0] = (byte)0xef;
		marked[1] = (byte)0xbb;
		marked[2] = (byte)0xbf;
		System.arraycopy(json, 0, marked, 3, json.length);
		return marked;
	}

	private static byte[] notUtf8(final byte[] json)
	{
		byte[] broken = Arrays.copyOf(json, json.length + 1);
		broken[json.length] = (byte)0xff;
		return broken;
	}

	private static byte[] cutAttachment()
	{
		return Arrays.copyOf(areaOf(HELLO), 11);
	}

	private static byte[] raw(final int major, final long jsonLength, final byte[] json,
		final byte[] area)
	{
		return container("MCVLT1", major, 0, jsonLength, json, area);
	}

	private record Faults(String name, byte[] bytes, VaultContentLimits limits,
		ContainerVerdict verdict) {
	}

	private static Faults faults(final String name, final byte[] bytes,
		final ContainerVerdict verdict)
	{
		return new Faults(name, bytes, LIMITS, verdict);
	}

	static Stream<Arguments> pairs()
	{
		byte[] json = json();
		byte[] tooBig = new byte[0];
		return Stream.of(faults("a wrong magic and a newer major",
			container("MCRDB2", 10, 0, json.length, json, tooBig), ContainerVerdict.WRONG_MAGIC),
			faults("a newer major and a JSON past the end", raw(10, json.length + 4L, json, tooBig),
				ContainerVerdict.NEWER_MAJOR),
			faults("a JSON past the end and a byte order mark",
				raw(9, json.length + 3L + 4, withBom(json), tooBig),
				ContainerVerdict.JSON_PAST_THE_END),
			faults("a truncated area and a byte order mark",
				raw(9, json.length + 3L, withBom(json), CUT_PREFIX),
				ContainerVerdict.JSON_WITH_BOM),
			faults("a truncated area and a JSON that is not UTF-8",
				raw(9, json.length + 1L, notUtf8(json), CUT_PREFIX),
				ContainerVerdict.JSON_NOT_UTF8),
			faults("a truncated area and an index that names a whole attachment",
				raw(9, json.length, json, cutAttachment()), ContainerVerdict.TRUNCATED_ATTACHMENT),
			faults("an index mismatch and a wrong digest",
				raw(9, json.length, json, areaOf("jell".getBytes(StandardCharsets.US_ASCII))),
				ContainerVerdict.INDEX_MISMATCH),
			faults("a document the content layer refuses and an index mismatch",
				raw(9, 2, "{}".getBytes(StandardCharsets.UTF_8), areaOf(HELLO)),
				ContainerVerdict.CONTENT_REFUSED),
			new Faults("the JSON byte limit and a truncated area",
				raw(9, json.length, json, cutAttachment()),
				LIMITS.toBuilder().maxDocumentBytes(json.length - 1L).build(),
				ContainerVerdict.CONTENT_REFUSED))
			.map(pair -> Arguments.of(pair.name(), pair));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("pairs")
	@DisplayName("a container with two faults gets the verdict the table lists first")
	void read_twoFaults_getsTheEarlierVerdict(final String name, final Faults faults)
	{
		ContainerFormatException refusal = assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(faults.bytes(), faults.limits()));

		assertEquals(faults.verdict(), refusal.verdict());
	}
}
