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
package io.github.astrapi69.mystic.crypt.vault.content;

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.exampleText;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.replaceOnce;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;
import io.github.astrapi69.mystic.crypt.vault.json.StrictJsonReader;

/**
 * The round-trip tests of the decision record (section 4, "Preservation means semantic equality of
 * JSON values, not byte equality ... Round-trip tests compare parsed JSON values and verify that
 * repeated writes produce identical canonical output") on the canonical example of
 * docs/vault-content-9.0.md section 3.
 */
class VaultContentRoundTripTest
{

	private static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	private static VaultDocument read(final byte[] utf8)
	{
		return VaultContentReader.readUtf8(utf8, LIMITS, ContentMinorVersion.SAME_OR_OLDER);
	}

	private static byte[] exampleBytes()
	{
		return exampleText().getBytes(StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("the example reads and writes back byte for byte, as section 3 asks of the first test")
	void example_readThenWritten_isByteIdentical()
	{
		byte[] original = exampleBytes();

		byte[] written = VaultContentWriter.toCanonicalUtf8(read(original), LIMITS);

		assertEquals(2669, original.length);
		assertArrayEquals(original, written);
	}

	@Test
	@DisplayName("repeated writes produce identical canonical output")
	void write_repeatedly_producesIdenticalBytes()
	{
		VaultDocument document = read(exampleBytes());

		byte[] first = VaultContentWriter.toCanonicalUtf8(document, LIMITS);
		byte[] second = VaultContentWriter.toCanonicalUtf8(read(first), LIMITS);
		byte[] third = VaultContentWriter.toCanonicalUtf8(read(second), LIMITS);

		assertArrayEquals(first, second);
		assertArrayEquals(second, third);
	}

	@Test
	@DisplayName("the document read back from what was written equals the one written")
	void write_thenRead_givesAnEqualDocument()
	{
		VaultDocument document = read(exampleBytes());

		VaultDocument again = read(VaultContentWriter.toCanonicalUtf8(document, LIMITS));

		assertEquals(document, again);
	}

	@Test
	@DisplayName("the example's members reach the model")
	void example_read_hasEveryMemberInTheModel()
	{
		VaultDocument document = read(exampleBytes());

		assertEquals(3, document.groups().size());
		assertEquals(2, document.entries().size());
		VaultEntry bank = document.entries().get(0);
		assertArrayEquals("Example Bank".toCharArray(), bank.content().title());
		assertEquals(66, bank.content().iconIndex());
		assertEquals(Boolean.TRUE, bank.content().expires());
		assertEquals(Instant.parse("2027-06-30T00:00:00Z"), bank.content().expiryTime());
		assertEquals(2, bank.content().customFields().size());
		assertTrue(bank.content().customFields().get(1).protectedValue());
		assertEquals(1, bank.history().size());
		assertArrayEquals("older-placeholder".toCharArray(), bank.history().get(0).password());
		assertEquals(1, bank.content().attachmentIds().size());
		assertEquals(1, document.attachments().size());
		assertEquals(5, document.attachments().get(0).length());
		assertEquals("text/plain", document.attachments().get(0).contentType());
		assertEquals(Tombstone.ENTRY, document.tombstones().get(0).objectType());
		assertEquals("lethenon", document.approvedPlugins().get(0).pluginId());
		VaultGroup banking = document.groups().get(2);
		assertEquals("9b1e3d5f-7a92-4c04-b6d8-0f2a4c6e8b13", banking.keepassUuid());
		assertTrue(banking.leaf());
		assertEquals(Boolean.FALSE, banking.recycleBin());
		assertNull(document.groups().get(0).parentId());
	}

	@Test
	@DisplayName("a null inside extensions is kept, since extensions are arbitrary JSON")
	void extensions_withNullAndNesting_arePreservedSemantically()
	{
		VaultDocument document = read(exampleBytes());

		JsonValue.JsonObject extensions = document.entries().get(0).content().extensions();

		assertNotNull(extensions);
		JsonValue expected = StrictJsonReader.parse(
			"{\"lethenon.example\":{\"flag\":true,\"names\":[\"a\",\"b\"],\"nothing\":null}}");
		assertEquals(expected, extensions);
	}

	static Stream<Arguments> unknownMembersAtEveryLevel()
	{
		String unknown = "\"x-newer\":{\"a\":[1,null,\"b\"]},";
		return Stream.of(
			Arguments.of("the root", "{\"approvedPlugins\":",
				"{" + unknown + "\"approvedPlugins\":"),
			Arguments.of("a group", "{\"id\":\"3c1d8a52-7e04-4b69-9a1f-2d5e8b7c4a10\"",
				"{" + unknown + "\"id\":\"3c1d8a52-7e04-4b69-9a1f-2d5e8b7c4a10\""),
			Arguments.of("an entry", "{\"creationTime\":\"2026-11-10T14:02:00.000Z\",\"groupId\"",
				"{" + unknown + "\"creationTime\":\"2026-11-10T14:02:00.000Z\",\"groupId\""),
			Arguments.of("a history version",
				"{\"creationTime\":\"2026-03-01T08:15:30.250Z\",\"lastModificationTime\"",
				"{" + unknown
					+ "\"creationTime\":\"2026-03-01T08:15:30.250Z\",\"lastModificationTime\""),
			Arguments.of("a custom field", "{\"name\":\"customer number\"",
				"{" + unknown + "\"name\":\"customer number\""),
			Arguments.of("an attachment", "{\"contentType\":\"text/plain\"",
				"{" + unknown + "\"contentType\":\"text/plain\""),
			Arguments.of("a tombstone", "{\"deletionTime\":\"2026-12-10T12:00:00.000Z\"",
				"{" + unknown + "\"deletionTime\":\"2026-12-10T12:00:00.000Z\""),
			Arguments.of("an allow-list element", "{\"pluginId\":\"lethenon\"",
				"{" + unknown + "\"pluginId\":\"lethenon\""));
	}

	@ParameterizedTest(name = "an unknown member of {0} is kept and written back")
	@MethodSource("unknownMembersAtEveryLevel")
	void unknownMember_atEveryLevel_isPreservedSemantically(final String level, final String anchor,
		final String replacement)
	{
		String text = replaceOnce(exampleText(), anchor, replacement);
		JsonValue input = StrictJsonReader.parse(text);

		byte[] written = VaultContentWriter
			.toCanonicalUtf8(read(text.getBytes(StandardCharsets.UTF_8)), LIMITS);

		assertEquals(input, StrictJsonReader.parseUtf8(written));
	}

	@Test
	@DisplayName("extensions keys are written in UTF-16 code unit order, a non-BMP key before U+FF21")
	void extensions_keysOfEveryKind_areWrittenInUtf16Order()
	{
		JsonValue.JsonObject extensions = new JsonValue.JsonObject(
			Map.of("", new JsonValue.JsonNumber(1), "a", new JsonValue.JsonNumber(2), "Ａ",
				new JsonValue.JsonNumber(4), "😀", new JsonValue.JsonNumber(3)));
		VaultDocument document = ContentFixtures.minimal().toBuilder().extensions(extensions)
			.build();

		String written = new String(VaultContentWriter.toCanonicalUtf8(document, LIMITS),
			StandardCharsets.UTF_8);

		assertTrue(written.contains("\"extensions\":{\"\":1,\"a\":2,\"😀\":3,\"Ａ\":4}"), written);
		assertEquals(document, VaultContentReader.readUtf8(written.getBytes(StandardCharsets.UTF_8),
			LIMITS, ContentMinorVersion.SAME_OR_OLDER));
	}

	@Test
	@DisplayName("an empty array where the writer would omit it is read, and written without it")
	void emptyOptionalArrays_areReadAndOmittedOnWrite()
	{
		String text = replaceOnce(exampleText(),
			"\"approvedPlugins\":[{\"pluginId\":\"lethenon\",\"version\":\"1.4\",\"zipSha256\":\"4a70fe9aa6436e02c2dea340fbd1e352e4ef2d8ce6ca52ad25d4b95471fc8bf2\"}]",
			"\"approvedPlugins\":[]");

		VaultDocument document = read(text.getBytes(StandardCharsets.UTF_8));
		String written = new String(VaultContentWriter.toCanonicalUtf8(document, LIMITS),
			StandardCharsets.UTF_8);

		assertTrue(document.approvedPlugins().isEmpty());
		assertTrue(!written.contains("approvedPlugins"), written);
		assertEquals(document, VaultContentReader.readUtf8(written.getBytes(StandardCharsets.UTF_8),
			LIMITS, ContentMinorVersion.SAME_OR_OLDER));
	}

	@Test
	@DisplayName("a list of groups keeps its order, which is the order among siblings")
	void groups_order_isKept()
	{
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.groups(List.of(ContentFixtures.rootGroup(), ContentFixtures.childGroup(7),
				ContentFixtures.childGroup(3), ContentFixtures.childGroup(5)))
			.build();

		VaultDocument again = read(VaultContentWriter.toCanonicalUtf8(document, LIMITS));

		assertEquals(List.of(ContentFixtures.uuid(1), ContentFixtures.uuid(7),
			ContentFixtures.uuid(3), ContentFixtures.uuid(5)),
			again.groups().stream().map(VaultGroup::id).toList());
	}
}
