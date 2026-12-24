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

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.content;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.minimal;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.uuid;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.withEntry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * The writer: what it emits for the smallest document, what it omits (decision 9) and what it
 * refuses, since a writer must never emit a document its own reader refuses.
 */
class VaultContentWriterTest
{

	private static final VaultContentLimits LIMITS = VaultContentLimits.STARTING_VALUES;

	private static String written(final VaultDocument document)
	{
		return new String(VaultContentWriter.toCanonicalUtf8(document, LIMITS),
			StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("the smallest document has every root collection and no optional member")
	void toCanonicalUtf8_minimalDocument_writesTheRootCollectionsAndNoOptionalMember()
	{
		String expected = "{\"attachments\":[],\"entries\":[],\"groups\":[{\"id\":\"" + uuid(1)
			+ "\",\"lastModificationTime\":\"2026-01-01T00:00:00.000Z\","
			+ "\"lastMoveTime\":\"2026-01-01T00:00:00.000Z\",\"leaf\":false,\"name\":\"root\"}],"
			+ "\"lastModificationTime\":\"2026-01-01T00:00:00.000Z\",\"tombstones\":[],"
			+ "\"vaultId\":\"" + uuid(100) + "\"}";

		assertEquals(expected, written(minimal()));
	}

	@Test
	@DisplayName("an empty string is written, an absent one is not (decision 9)")
	void toCanonicalUtf8_emptyAndAbsentText_areDistinct()
	{
		EntryContent empty = content(null).toBuilder().userName(new char[0]).build();

		String text = written(withEntry(empty));

		assertTrue(text.contains("\"userName\":\"\""), text);
		assertFalse(text.contains("\"title\""), text);
		assertFalse(text.contains("\"customFields\""), text);
		assertFalse(text.contains("\"history\""), text);
		assertFalse(text.contains("\"attachmentIds\""), text);
	}

	@Test
	@DisplayName("a time is written in UTC, cut to milliseconds by truncation")
	void toCanonicalUtf8_timeWithNanoseconds_isTruncated()
	{
		EntryContent nanos = content("t").toBuilder()
			.lastModificationTime(Instant.parse("2026-12-01T10:00:00.999999999Z")).build();

		String text = written(withEntry(nanos));

		assertTrue(text.contains("\"lastModificationTime\":\"2026-12-01T10:00:00.999Z\""), text);
	}

	@Test
	@DisplayName("a model the reader would refuse is refused by the writer, naming the member")
	void toCanonicalUtf8_iconIndexAbove68_isRefused()
	{
		VaultDocument document = withEntry(content("icon").toBuilder().iconIndex(69).build());

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toCanonicalUtf8(document, LIMITS));

		assertTrue(refusal.getMessage().contains("$.entries[0].iconIndex"), refusal.getMessage());
	}

	@Test
	@DisplayName("a required member that is not set is refused by the writer")
	void toCanonicalUtf8_documentWithoutVaultId_isRefused()
	{
		VaultDocument document = minimal().toBuilder().vaultId(null).build();

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toCanonicalUtf8(document, LIMITS));

		assertTrue(refusal.getMessage().contains("$.vaultId"), refusal.getMessage());
	}

	@Test
	@DisplayName("a time outside the years 0001 to 9999 is refused, never clamped")
	void toJson_timeOutsideTheSupportedYears_isRefused()
	{
		VaultDocument document = minimal().toBuilder()
			.lastModificationTime(Instant.parse("+10000-01-01T00:00:00Z")).build();

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toJson(document));

		assertTrue(refusal.getMessage().contains("$.lastModificationTime"), refusal.getMessage());
	}

	@Test
	@DisplayName("an additional member must not overwrite a member the format knows")
	void toJson_additionalMemberNamedLikeAKnownOne_isRefused()
	{
		VaultDocument document = minimal().toBuilder()
			.additionalMembers(Map.of("vaultId", new JsonValue.JsonString("x"))).build();

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toJson(document));

		assertTrue(refusal.getMessage().contains("$.vaultId"), refusal.getMessage());
	}

	@Test
	@DisplayName("an equal model gives the same bytes and an unequal one other bytes")
	void toCanonicalUtf8_equalDocuments_giveEqualBytes()
	{
		VaultDocument first = withEntry(content("same"));
		VaultDocument second = withEntry(content("same"));
		VaultDocument other = withEntry(content("other"));

		assertEquals(written(first), written(second));
		assertFalse(written(first).equals(written(other)));
	}
}
