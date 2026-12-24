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
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.TIME;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.built;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.containerOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.jsonOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.uuid;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.content.ContentMinorVersion;
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.MappingReport;
import io.github.astrapi69.mystic.crypt.vault.content.Tombstone;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentReader;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentWriter;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * The writer's output through the reader: equal document and equal blobs, the read-only mark of a
 * newer minor, and the canonical example of docs/vault-content-9.0.md inside a container.
 */
class ContainerRoundTripTest
{

	private static final byte[] HELLO = "hello".getBytes(StandardCharsets.US_ASCII);

	static Stream<Arguments> blobSets()
	{
		return Stream.of(Arguments.of("no attachment", new byte[][] { }),
			Arguments.of("one attachment", new byte[][] { HELLO }),
			Arguments.of("one empty attachment", new byte[][] { { } }),
			Arguments.of("an empty attachment between two others",
				new byte[][] { HELLO, { }, { 0, 1, 2, (byte)0xff } }),
			Arguments.of("five attachments",
				new byte[][] { { 1 }, { 2, 2 }, { 3, 3, 3 }, { 4, 4, 4, 4 }, new byte[1000] }));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("blobSets")
	@DisplayName("what the writer writes the reader reads back: the same document, the same blobs")
	void writeThenRead_givesTheSameDocumentAndBlobs(final String name, final byte[][] blobs)
	{
		ContainerFixtures.Built built = built(blobs);

		ReadContainer read = ContainerReader.read(containerOf(built), LIMITS);

		assertEquals(built.document(), read.document());
		assertEquals(new ArrayList<>(built.blobs().keySet()),
			new ArrayList<>(read.blobs().keySet()));
		for (Map.Entry<String, byte[]> blob : built.blobs().entrySet())
		{
			assertArrayEquals(blob.getValue(), read.blobs().get(blob.getKey()));
		}
		assertFalse(read.readOnly());
	}

	@Test
	@DisplayName("the mapper's result is written as it is, document and blobs")
	void writeMappedDocument_isTheSameAsWritingItsParts()
	{
		ContainerFixtures.Built built = built(HELLO, new byte[] { 7 });
		MappedDocument mapped = new MappedDocument(built.document(), built.blobs(),
			new MappingReport(0, 0, 0, 0, 0, 0));

		assertArrayEquals(containerOf(built), ContainerWriter.write(mapped, LIMITS));
	}

	@Test
	@DisplayName("writing twice gives the same bytes")
	void write_twice_givesIdenticalBytes()
	{
		ContainerFixtures.Built built = built(HELLO);

		assertArrayEquals(containerOf(built), containerOf(built));
	}

	@Test
	@DisplayName("the written container is the table: magic, 9, 0, the JSON length, the JSON, the area")
	void write_container_followsTheByteTable()
	{
		ContainerFixtures.Built built = built(HELLO, new byte[] { 1, 2, 3 });
		byte[] json = jsonOf(built.document());

		ByteBuffer bytes = ByteBuffer.wrap(containerOf(built));

		byte[] magic = new byte[6];
		bytes.get(magic);
		assertEquals("MCVLT1", new String(magic, StandardCharsets.US_ASCII));
		assertEquals(9, Short.toUnsignedInt(bytes.getShort()));
		assertEquals(0, Short.toUnsignedInt(bytes.getShort()));
		assertEquals(json.length, bytes.getLong());
		byte[] written = new byte[json.length];
		bytes.get(written);
		assertArrayEquals(json, written);
		assertEquals(8 + 5 + 8 + 3, bytes.remaining());
		assertEquals(5, bytes.getLong());
	}

	@Test
	@DisplayName("the blobs the reader hands out are copies: changing them leaves the container alone")
	void read_blobs_areCopiesOfTheContainer()
	{
		byte[] container = containerOf(built(HELLO));

		ReadContainer read = ContainerReader.read(container, LIMITS);
		byte[] blob = read.blobs().values().iterator().next();
		byte[] before = container.clone();
		Arrays.fill(blob, (byte)0);

		assertArrayEquals(before, container);
		ReadContainer again = ContainerReader.read(container, LIMITS);
		assertNotSame(blob, again.blobs().values().iterator().next());
		assertArrayEquals(HELLO, again.blobs().values().iterator().next());
	}

	static Stream<Arguments> minors()
	{
		return Stream.of(Arguments.of("minor 0", 0, false), Arguments.of("minor 1", 1, true),
			Arguments.of("minor 65535", 65535, true));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("minors")
	@DisplayName("a newer minor of major 9 opens read-only, the same minor does not")
	void read_minor_isReadOnlyWhenNewer(final String name, final int minor, final boolean readOnly)
	{
		byte[] json = jsonOf(built(HELLO).document());
		byte[] container = ContainerFixtures.container(9, minor, json.length, json, HELLO);

		assertEquals(readOnly, ContainerReader.read(container, LIMITS).readOnly());
	}

	@Test
	@DisplayName("a tombstone of an unknown type is kept for a newer minor and refused for the same one")
	void read_unknownTombstoneType_dependsOnTheMinor()
	{
		VaultDocument document = built().document().toBuilder().tombstones(List.of(Tombstone
			.builder().objectType("folder").objectId(uuid(300)).deletionTime(TIME).build()))
			.build();
		// the writer proves the document with the reader's own minor, so the bytes are built here
		byte[] json = unknownTombstoneJson(document);

		ReadContainer newer = ContainerReader
			.read(ContainerFixtures.container(9, 1, json.length, json), LIMITS);
		ContainerFormatException same = assertThrows(ContainerFormatException.class, () -> {
			ContainerReader.read(ContainerFixtures.container(9, 0, json.length, json), LIMITS);
		});

		assertTrue(newer.readOnly());
		assertEquals(ContainerVerdict.CONTENT_REFUSED, same.verdict());
	}

	private static byte[] unknownTombstoneJson(final VaultDocument document)
	{
		return CanonicalJsonWriter.writeUtf8(VaultContentWriter.toJson(document));
	}

	@Test
	@DisplayName("the canonical example of the content specification, with its blob, is written and read back byte for byte")
	void canonicalExample_insideAContainer_roundTrips() throws IOException
	{
		byte[] example = exampleBytes();
		VaultDocument document = VaultContentReader.readUtf8(example, LIMITS,
			ContentMinorVersion.SAME_OR_OLDER);
		String attachmentId = document.attachments().get(0).id();
		Map<String, byte[]> blobs = new LinkedHashMap<>();
		blobs.put(attachmentId, HELLO.clone());

		byte[] container = ContainerWriter.write(document, blobs, LIMITS);
		ReadContainer read = ContainerReader.read(container, LIMITS);

		assertEquals(18 + example.length + 8 + HELLO.length, container.length);
		assertArrayEquals(example, Arrays.copyOfRange(container, 18, 18 + example.length));
		assertArrayEquals(HELLO, read.blobs().get(attachmentId));
		assertEquals(document, read.document());
	}

	private static byte[] exampleBytes() throws IOException
	{
		try (InputStream stream = ContainerRoundTripTest.class
			.getResourceAsStream("/vault/content/canonical-example-9.0.json"))
		{
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8).stripTrailing()
				.getBytes(StandardCharsets.UTF_8);
		}
	}

	@Test
	@DisplayName("the writer reads each blob of the caller's map once, so a map that changes its answer cannot split the check from the copy")
	void write_blobMapThatChangesItsAnswer_isReadOnce()
	{
		ContainerFixtures.Built built = built(HELLO);
		java.util.concurrent.atomic.AtomicInteger gets = new java.util.concurrent.atomic.AtomicInteger();
		Map<String, byte[]> shifting = new LinkedHashMap<>(built.blobs())
		{
			private static final long serialVersionUID = 1L;

			@Override
			public byte[] get(final Object key)
			{
				return gets.incrementAndGet() == 1 ? super.get(key) : new byte[HELLO.length + 9];
			}
		};

		byte[] container = ContainerWriter.write(built.document(), shifting, LIMITS);

		assertEquals(1, gets.get());
		assertArrayEquals(containerOf(built), container);
	}

	@Test
	@DisplayName("a document that the content layer refuses is not written either")
	void write_documentTheContentLayerRefuses_isRefused()
	{
		ContainerFixtures.Built built = built(HELLO);
		VaultDocument unnamed = built.document().toBuilder().entries(List.of()).build();

		assertThrows(JsonFormatException.class,
			() -> ContainerWriter.write(unnamed, built.blobs(), LIMITS));
	}
}
