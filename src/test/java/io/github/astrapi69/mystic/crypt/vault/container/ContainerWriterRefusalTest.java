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
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.uuid;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;

/**
 * The writer refuses a document whose index does not agree with the blobs, instead of writing a
 * container its own reader would refuse.
 */
class ContainerWriterRefusalTest
{

	private static final byte[] HELLO = "hello".getBytes(StandardCharsets.US_ASCII);

	private static final byte[] OTHER = { 1, 2, 3 };

	private record Change(Function<VaultDocument, VaultDocument> document,
		Function<Map<String, byte[]>, Map<String, byte[]>> blobs) {
	}

	private static Function<VaultDocument, VaultDocument> index(
		final Function<List<AttachmentInfo>, List<AttachmentInfo>> change)
	{
		return document -> document.toBuilder().attachments(change.apply(document.attachments()))
			.build();
	}

	private static List<AttachmentInfo> replace(final List<AttachmentInfo> index, final int at,
		final AttachmentInfo with)
	{
		List<AttachmentInfo> changed = new ArrayList<>(index);
		changed.set(at, with);
		return changed;
	}

	static Stream<Arguments> disagreements()
	{
		Function<VaultDocument, VaultDocument> same = document -> document;
		Function<Map<String, byte[]>, Map<String, byte[]>> sameBlobs = blobs -> blobs;
		return Stream
			.of(Arguments.of("a blob that was not given", new Change(same, blobs -> without(blobs)),
				ContainerVerdict.INDEX_MISMATCH),
				Arguments.of("a blob the index does not name",
					new Change(same, blobs -> withExtra(blobs)), ContainerVerdict.INDEX_MISMATCH),
				Arguments
					.of("an offset that is not the running sum",
						new Change(index(
							list -> replace(list, 1, list.get(1).toBuilder().offset(14).build())),
							sameBlobs),
						ContainerVerdict.INDEX_MISMATCH),
				Arguments.of("a length that is not the blob's",
					new Change(
						index(list -> replace(list, 0, list.get(0).toBuilder().length(4).build())),
						sameBlobs),
					ContainerVerdict.INDEX_MISMATCH),
				Arguments.of("a SHA-256 that is not the bytes'",
					new Change(index(list -> replace(list, 1,
						list.get(1).toBuilder().sha256("1".repeat(64)).build())), sameBlobs),
					ContainerVerdict.CHECKSUM_MISMATCH),
				Arguments.of("a blob whose bytes changed after the index was made",
					new Change(same, blobs -> changed(blobs)), ContainerVerdict.CHECKSUM_MISMATCH));
	}

	private static Map<String, byte[]> without(final Map<String, byte[]> blobs)
	{
		Map<String, byte[]> copy = new LinkedHashMap<>(blobs);
		copy.remove(uuid(201));
		return copy;
	}

	private static Map<String, byte[]> withExtra(final Map<String, byte[]> blobs)
	{
		Map<String, byte[]> copy = new LinkedHashMap<>(blobs);
		copy.put(uuid(999), new byte[] { 9 });
		return copy;
	}

	private static Map<String, byte[]> changed(final Map<String, byte[]> blobs)
	{
		Map<String, byte[]> copy = new LinkedHashMap<>(blobs);
		copy.put(uuid(200), "jello".getBytes(StandardCharsets.US_ASCII));
		return copy;
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("disagreements")
	@DisplayName("an index that does not agree with the blobs is refused by the writer")
	void write_indexAgainstBlobs_isRefusedWhenTheyDisagree(final String name, final Change change,
		final ContainerVerdict verdict)
	{
		ContainerFixtures.Built built = built(HELLO, OTHER);
		VaultDocument document = change.document().apply(built.document());
		Map<String, byte[]> blobs = change.blobs().apply(built.blobs());

		ContainerFormatException refusal = assertThrows(ContainerFormatException.class,
			() -> ContainerWriter.write(document, blobs, LIMITS));

		assertEquals(verdict, refusal.verdict());
	}
}
