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
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.containerOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.documentWith;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.jsonOf;
import static io.github.astrapi69.mystic.crypt.vault.container.ContainerFixtures.sha256Hex;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * Every verdict of the reader, in the table's order, with its boundaries, and the order of the
 * attachment limits against the blob bytes.
 */
class ContainerReaderRefusalTest
{

	private static final byte[] HELLO = "hello".getBytes(StandardCharsets.US_ASCII);

	private static ContainerFormatException refused(final byte[] bytes)
	{
		return refused(bytes, LIMITS);
	}

	private static ContainerFormatException refused(final byte[] bytes,
		final VaultContentLimits limits)
	{
		return assertThrows(ContainerFormatException.class,
			() -> ContainerReader.read(bytes, limits));
	}

	private static byte[] validJson()
	{
		return jsonOf(built().document());
	}

	static Stream<Arguments> headerRefusals()
	{
		byte[] json = validJson();
		return Stream.of(
			Arguments.of("an empty container", new byte[0], ContainerVerdict.TRUNCATED_HEADER),
			Arguments.of("17 of the 18 header bytes", Arrays.copyOf(container(json), 17),
				ContainerVerdict.TRUNCATED_HEADER),
			Arguments.of("the magic of the encrypted envelope",
				container("MCRDB2", 9, 0, json.length, json, new byte[0]),
				ContainerVerdict.WRONG_MAGIC),
			Arguments.of("major 10", container(10, 0, json.length, json),
				ContainerVerdict.NEWER_MAJOR),
			Arguments.of("major 65535", container(65535, 0, json.length, json),
				ContainerVerdict.NEWER_MAJOR),
			Arguments.of("major 8", container(8, 0, json.length, json),
				ContainerVerdict.UNKNOWN_MAJOR),
			Arguments.of("major 0", container(0, 0, json.length, json),
				ContainerVerdict.UNKNOWN_MAJOR));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("headerRefusals")
	@DisplayName("a header that is not 9.x is refused with the verdict of the table")
	void read_badHeader_isRefusedWithItsVerdict(final String name, final byte[] bytes,
		final ContainerVerdict verdict)
	{
		assertEquals(verdict, refused(bytes).verdict());
	}

	@Test
	@DisplayName("the verdict of a newer major names the version the file needs")
	void read_newerMajor_namesTheVersionTheFileNeeds()
	{
		ContainerFormatException refusal = refused(
			container(10, 3, validJson().length, validJson()));

		assertTrue(refusal.getMessage().contains("10.3"), refusal.getMessage());
	}

	static Stream<Arguments> jsonLengths()
	{
		byte[] json = validJson();
		return Stream.of(Arguments.of("one byte more than follows", (long)json.length + 1),
			Arguments.of("2^63", Long.MIN_VALUE), Arguments.of("2^64 - 1", -1L),
			Arguments.of("2^63 - 1", Long.MAX_VALUE));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("jsonLengths")
	@DisplayName("a JSON length past the end of the container, signed or not, is refused")
	void read_jsonLengthPastTheEnd_isRefused(final String name, final long length)
	{
		byte[] json = validJson();

		ContainerFormatException refusal = refused(container(9, 0, length, json));

		assertEquals(ContainerVerdict.JSON_PAST_THE_END, refusal.verdict());
	}

	@Test
	@DisplayName("a length prefix of 2^64 - 1 is named in its unsigned form")
	void read_jsonLengthAbove2Pow63_isNamedUnsigned()
	{
		ContainerFormatException refusal = refused(container(9, 0, -1L, validJson()));

		assertTrue(refusal.getMessage().contains("18446744073709551615"), refusal.getMessage());
	}

	@Test
	@DisplayName("a JSON that runs exactly to the end of the container is accepted")
	void read_jsonToTheLastByte_isAccepted()
	{
		byte[] json = validJson();

		ReadContainer read = ContainerReader.read(container(json), LIMITS);

		assertEquals(0, read.blobs().size());
	}

	@Test
	@DisplayName("a byte order mark is refused before the UTF-8 check, which it would pass")
	void read_byteOrderMark_isRefusedAsSuch()
	{
		byte[] json = validJson();
		byte[] withMark = new byte[json.length + 3];
		withMark[0] = (byte)0xef;
		withMark[1] = (byte)0xbb;
		withMark[2] = (byte)0xbf;
		System.arraycopy(json, 0, withMark, 3, json.length);

		assertEquals(ContainerVerdict.JSON_WITH_BOM, refused(container(withMark)).verdict());
	}

	static Stream<Arguments> notUtf8() throws Exception
	{
		return Stream.of(Arguments.of("the byte ff", new byte[] { (byte)0xff }),
			Arguments.of("a two byte sequence cut after its first byte", new byte[] { (byte)0xc3 }),
			Arguments.of("an overlong NUL", new byte[] { (byte)0xc0, (byte)0x80 }),
			Arguments.of("an encoded surrogate", new byte[] { (byte)0xed, (byte)0xa0, (byte)0x80 }),
			Arguments.of("a code point above U+10FFFF",
				new byte[] { (byte)0xf4, (byte)0x90, (byte)0x80, (byte)0x80 }));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("notUtf8")
	@DisplayName("a JSON that is not valid UTF-8 is refused, also when it ends in the bad sequence")
	void read_jsonNotUtf8_isRefused(final String name, final byte[] bad)
	{
		byte[] json = validJson();
		byte[] broken = Arrays.copyOf(json, json.length + bad.length);
		System.arraycopy(bad, 0, broken, json.length, bad.length);

		assertEquals(ContainerVerdict.JSON_NOT_UTF8, refused(container(broken)).verdict());
	}

	static Stream<Arguments> truncatedAreas()
	{
		byte[] json = jsonOf(built(HELLO).document());
		byte[] prefixOf5 = Arrays.copyOf(areaOf(HELLO), 8);
		return Stream
			.of(Arguments.of("three bytes of a length prefix", new byte[] { 0, 0, 0 }),
				Arguments.of("a prefix that names 5 bytes and 3 follow",
					concat(prefixOf5, new byte[] { 1, 2, 3 })),
				Arguments.of("a prefix of 2^63",
					concat(new byte[] { (byte)0x80, 0, 0, 0, 0, 0, 0, 0 }, new byte[] { 1 })),
				Arguments.of("a prefix of 2^64 - 1",
					concat(new byte[] { -1, -1, -1, -1, -1, -1, -1, -1 }, new byte[] { 1 })),
				Arguments.of("a second attachment cut after its prefix",
					concat(areaOf(HELLO), new byte[] { 0, 0, 0, 0, 0, 0, 0, 2 })),
				Arguments.of("a trailing byte after the last attachment",
					concat(areaOf(HELLO), new byte[] { 9 })))
			.map(argument -> Arguments.of(argument.get()[0], json, argument.get()[1]));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("truncatedAreas")
	@DisplayName("a blob area that is cut, or runs past the end, is refused")
	void read_truncatedArea_isRefused(final String name, final byte[] json, final byte[] area)
	{
		byte[] bytes = container("MCVLT1", 9, 0, json.length, json, area);

		assertEquals(ContainerVerdict.TRUNCATED_ATTACHMENT, refused(bytes).verdict());
	}

	static Stream<Arguments> indexesThatDisagree()
	{
		AttachmentInfo fits = built(HELLO).document().attachments().get(0);
		String sha = sha256Hex(HELLO);
		return Stream
			.of(Arguments.of("the index names none and the area holds one",
				List.<AttachmentInfo> of(), new byte[][] { HELLO }),
				Arguments.of("the index names one and the area holds none", List.of(fits),
					new byte[][] { }),
				Arguments
					.of("a length of 6 for a blob of 5", List
						.of(fits.toBuilder().length(6).build()), new byte[][] { HELLO }),
				Arguments.of("a length of 4 for a blob of 5",
					List.of(fits.toBuilder().length(4).build()), new byte[][] { HELLO }),
				Arguments.of("an offset of 1 for a blob at 0",
					List.of(fits.toBuilder().offset(1).build()), new byte[][] { HELLO }),
				Arguments.of("two blobs swapped in the index",
					List.of(
						fits.toBuilder().id(ContainerFixtures.uuid(201)).offset(13).length(3)
							.sha256(sha).build(),
						fits.toBuilder().id(ContainerFixtures.uuid(200)).build()),
					new byte[][] { HELLO, { 1, 2, 3 } }));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("indexesThatDisagree")
	@DisplayName("an index that does not name exactly the attachments the area holds is refused")
	void read_indexAgainstArea_isRefusedWhenTheyDisagree(final String name,
		final List<AttachmentInfo> index, final byte[][] blobs)
	{
		byte[] json = jsonOf(documentWith(index));

		ContainerFormatException refusal = refused(container(json, blobs));

		assertEquals(ContainerVerdict.INDEX_MISMATCH, refusal.verdict());
	}

	@Test
	@DisplayName("a count mismatch names how many attachments the index names and the area holds")
	void read_indexNamingFewerThanTheArea_namesBothCounts()
	{
		byte[] json = jsonOf(documentWith(List.of()));

		ContainerFormatException refusal = refused(
			container(json, new byte[][] { HELLO, { 1, 2, 3 } }));

		assertEquals(ContainerVerdict.INDEX_MISMATCH, refusal.verdict());
		assertTrue(refusal.getMessage().endsWith("names 0 attachments and the blob area holds 2"),
			refusal.getMessage());
	}

	@Test
	@DisplayName("a blob whose SHA-256 is not the index's is refused after the index agrees")
	void read_blobWithAnotherDigest_isRefusedAsChecksumMismatch()
	{
		byte[] json = jsonOf(built(HELLO).document());

		ContainerFormatException refusal = refused(
			container(json, "jello".getBytes(StandardCharsets.US_ASCII)));

		assertEquals(ContainerVerdict.CHECKSUM_MISMATCH, refusal.verdict());
	}

	@Test
	@DisplayName("the checksum check names the attachment's place in the index and no content")
	void read_checksumMismatch_namesThePlaceAndNoBytes()
	{
		byte[] json = jsonOf(built(HELLO, HELLO).document());

		ContainerFormatException refusal = refused(
			container(json, HELLO, "jello".getBytes(StandardCharsets.US_ASCII)));

		assertTrue(refusal.getMessage().contains("$.attachments[1]"), refusal.getMessage());
		assertFalse(refusal.getMessage().contains("jello"), refusal.getMessage());
	}

	static Stream<Arguments> limitsThatHold()
	{
		return Stream.of(
			Arguments.of("a blob of exactly maxAttachmentBytes", new byte[][] { new byte[5] }, 5L,
				100L),
			Arguments.of("an empty blob under a maxAttachmentBytes of 0", new byte[][] { { } }, 0L,
				100L),
			Arguments.of("two blobs of exactly maxTotalAttachmentBytes",
				new byte[][] { new byte[5], new byte[5] }, 100L, 10L));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("limitsThatHold")
	@DisplayName("the attachment limits admit a value at their boundary")
	void read_attachmentLimitsAtTheBoundary_areAccepted(final String name, final byte[][] blobs,
		final long maxAttachmentBytes, final long maxTotal)
	{
		VaultContentLimits limits = LIMITS.toBuilder().maxAttachmentBytes(maxAttachmentBytes)
			.maxTotalAttachmentBytes(maxTotal).build();

		ReadContainer read = ContainerReader.read(containerOf(built(blobs)), limits);

		assertEquals(blobs.length, read.blobs().size());
	}

	static Stream<Arguments> limitsThatRefuse()
	{
		return Stream.of(
			Arguments.of("a blob one over maxAttachmentBytes", new byte[][] { new byte[6] }, 5L,
				100L),
			Arguments.of("a blob of 1 under a maxAttachmentBytes of 0", new byte[][] { { 1 } }, 0L,
				100L),
			Arguments.of("two blobs one over maxTotalAttachmentBytes",
				new byte[][] { new byte[5], new byte[5] }, 100L, 9L));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("limitsThatRefuse")
	@DisplayName("the attachment limits refuse a value one above their boundary")
	void read_attachmentLimitsOneOver_areRefused(final String name, final byte[][] blobs,
		final long maxAttachmentBytes, final long maxTotal)
	{
		VaultContentLimits limits = LIMITS.toBuilder().maxAttachmentBytes(maxAttachmentBytes)
			.maxTotalAttachmentBytes(maxTotal).build();

		ContainerFormatException refusal = refused(containerOf(built(blobs)), limits);

		assertEquals(ContainerVerdict.CONTENT_REFUSED, refusal.verdict());
	}

	@Test
	@DisplayName("a refusal of a limit names the limit and the value")
	void read_blobOverTheLimit_namesTheLimitAndTheValue()
	{
		VaultContentLimits limits = LIMITS.toBuilder().maxAttachmentBytes(5).build();

		ContainerFormatException refusal = refused(containerOf(built(new byte[6])), limits);

		assertTrue(refusal.getMessage().contains("maxAttachmentBytes"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("5") && refusal.getMessage().contains("6"),
			refusal.getMessage());
	}

	@Test
	@DisplayName("a length above the limit is refused from the index, before any blob byte is hashed")
	void read_lengthAboveTheLimit_isRefusedBeforeTheDigestIsLookedAt()
	{
		byte[] bad = "jello".getBytes(StandardCharsets.US_ASCII);
		AttachmentInfo over = built(HELLO).document().attachments().get(0);
		byte[] json = jsonOf(documentWith(List.of(over)));
		VaultContentLimits limits = LIMITS.toBuilder().maxAttachmentBytes(4).build();

		ContainerFormatException refusal = refused(container(json, bad), limits);

		assertEquals(ContainerVerdict.CONTENT_REFUSED, refusal.verdict());
	}

	@Test
	@DisplayName("the byte limit of the JSON comes before the UTF-8 check, which decodes")
	void read_jsonOverMaxDocumentBytes_isRefusedBeforeItIsDecoded()
	{
		byte[] json = validJson();
		byte[] broken = Arrays.copyOf(json, json.length + 1);
		broken[json.length] = (byte)0xff;
		VaultContentLimits limits = LIMITS.toBuilder().maxDocumentBytes(json.length).build();

		assertEquals(ContainerVerdict.CONTENT_REFUSED,
			refused(container(broken), limits).verdict());
	}

	@Test
	@DisplayName("a JSON of exactly maxDocumentBytes is accepted")
	void read_jsonOfMaxDocumentBytes_isAccepted()
	{
		byte[] json = validJson();
		VaultContentLimits limits = LIMITS.toBuilder().maxDocumentBytes(json.length).build();

		assertEquals(0, ContainerReader.read(container(json), limits).blobs().size());
	}

	@Test
	@DisplayName("a document the content layer refuses is refused with its message and as its cause")
	void read_contentRefused_carriesTheContentLayersRefusal()
	{
		byte[] json = "{}".getBytes(StandardCharsets.UTF_8);

		ContainerFormatException refusal = refused(container(json));

		assertEquals(ContainerVerdict.CONTENT_REFUSED, refusal.verdict());
		assertTrue(refusal.getCause() instanceof JsonFormatException);
		assertEquals(refusal.getCause().getMessage(), refusal.getMessage());
	}

	@Test
	@DisplayName("a header of 18 bytes with a JSON length of 0 is read as far as the content layer, which refuses the empty document")
	void read_eighteenByteContainer_isRefusedByTheContentLayer()
	{
		ContainerFormatException refusal = refused(container(new byte[0]));

		assertEquals(ContainerVerdict.CONTENT_REFUSED, refusal.verdict());
	}

	@Test
	@DisplayName("a JSON of exactly the three bytes of a byte order mark is refused as one")
	void read_jsonOfOnlyAByteOrderMark_isRefusedAsSuch()
	{
		byte[] mark = { (byte)0xef, (byte)0xbb, (byte)0xbf };

		assertEquals(ContainerVerdict.JSON_WITH_BOM, refused(container(mark)).verdict());
	}

	private static byte[] concat(final byte[] first, final byte[] second)
	{
		byte[] joined = Arrays.copyOf(first, first.length + second.length);
		System.arraycopy(second, 0, joined, first.length, second.length);
		return joined;
	}
}
