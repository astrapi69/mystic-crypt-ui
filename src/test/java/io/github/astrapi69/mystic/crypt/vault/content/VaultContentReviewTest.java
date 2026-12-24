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
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.withEntry;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.bytesOf;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.limits;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withApprovedPlugins;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withAttachmentIds;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withCustomFields;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withEntries;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withGroups;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withHistory;
import static io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimitsTest.withTombstones;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * The findings of the blind review of the reader and the writer: the 2.7 limits hold while the tree
 * is built, the writer holds the document byte limit, and a history version carries none of the
 * members 2.4 excludes from it.
 */
class VaultContentReviewTest
{

	private static final VaultContentLimits DEFAULTS = VaultContentLimits.STARTING_VALUES;

	private static JsonValue.JsonObject extensionsWith(final String key)
	{
		return new JsonValue.JsonObject(Map.of(key, new JsonValue.JsonString("v")));
	}

	static Stream<Arguments> overLimitBeforeASyntaxError()
	{
		return Stream.of(
			Arguments.of("groups", withGroups(4), limits(l -> l.maxGroups(3)), "maxGroups"),
			Arguments.of("entries", withEntries(4), limits(l -> l.maxEntries(3)), "maxEntries"),
			Arguments.of("tombstones", withTombstones(4), limits(l -> l.maxTombstones(3)),
				"maxTombstones"),
			Arguments.of("approved plugins", withApprovedPlugins(4),
				limits(l -> l.maxApprovedPlugins(3)), "maxApprovedPlugins"),
			Arguments.of("history versions", withHistory(4), limits(l -> l.maxHistoryVersions(3)),
				"maxHistoryVersions"),
			Arguments.of("custom fields", withCustomFields(4), limits(l -> l.maxCustomFields(3)),
				"maxCustomFields"),
			Arguments.of("attachment ids", withAttachmentIds(4), limits(l -> l.maxAttachmentIds(3)),
				"maxAttachmentIds"),
			Arguments.of("a string of an entry", withEntry(content("a".repeat(41))),
				limits(l -> l.maxStringLength(40)), "maxStringLength"),
			Arguments.of("a key in extensions",
				withEntry(
					content("a").toBuilder().extensions(extensionsWith("k".repeat(41))).build()),
				limits(l -> l.maxStringLength(40)), "maxStringLength"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a limit is refused while the tree is built: the error after the document is never reached")
	@MethodSource("overLimitBeforeASyntaxError")
	void readUtf8_overALimitFollowedByASyntaxError_refusesTheLimitFirst(final String name,
		final VaultDocument document, final VaultContentLimits limits, final String limitName)
	{
		byte[] valid = bytesOf(document);
		byte[] withTrailingData = new byte[valid.length + 1];
		System.arraycopy(valid, 0, withTrailingData, 0, valid.length);
		withTrailingData[valid.length] = 'x';

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(withTrailingData, limits,
				ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains(limitName),
			"the message should name " + limitName + " but is: " + refusal.getMessage());
	}

	static Stream<Arguments> keys()
	{
		JsonValue.JsonObject atLimit = extensionsWith("k".repeat(40));
		JsonValue.JsonObject aboveLimit = extensionsWith("k".repeat(41));
		return Stream.of(
			Arguments.of("a key of exactly maxStringLength in extensions", atLimit, false),
			Arguments.of("a key one above maxStringLength in extensions", aboveLimit, true),
			Arguments.of("a key one above maxStringLength nested in extensions",
				new JsonValue.JsonObject(Map.of("outer", aboveLimit)), true));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("an object key is held to maxStringLength like a string, in the tree and in the bytes")
	@MethodSource("keys")
	void read_aKeyAtAndAboveMaxStringLength_isAcceptedOrRefused(final String name,
		final JsonValue.JsonObject extensions, final boolean refused)
	{
		VaultContentLimits limits = limits(l -> l.maxStringLength(40));
		VaultDocument document = withEntry(content("a").toBuilder().extensions(extensions).build());
		JsonValue tree = VaultContentWriter.toJson(document);
		byte[] bytes = CanonicalJsonWriter.writeUtf8(tree);

		if (!refused)
		{
			assertDoesNotThrow(
				() -> VaultContentReader.read(tree, limits, ContentMinorVersion.SAME_OR_OLDER));
			assertDoesNotThrow(() -> VaultContentReader.readUtf8(bytes, limits,
				ContentMinorVersion.SAME_OR_OLDER));
			return;
		}
		JsonFormatException fromTree = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.read(tree, limits, ContentMinorVersion.SAME_OR_OLDER));
		JsonFormatException fromBytes = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(bytes, limits, ContentMinorVersion.SAME_OR_OLDER));
		assertTrue(fromTree.getMessage().contains("maxStringLength"), fromTree.getMessage());
		assertTrue(fromBytes.getMessage().contains("maxStringLength"), fromBytes.getMessage());
	}

	@Test
	@DisplayName("a key of an unknown member is held to maxStringLength")
	void read_anUnknownMemberKeyAboveTheLimit_isRefused()
	{
		VaultDocument document = ContentFixtures.minimal().toBuilder()
			.additionalMembers(Map.of("m".repeat(41), new JsonValue.JsonString("v"))).build();
		JsonValue tree = VaultContentWriter.toJson(document);
		VaultContentLimits limits = limits(l -> l.maxStringLength(40));

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.read(tree, limits, ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("maxStringLength"), refusal.getMessage());
	}

	static Stream<Arguments> documentBytes()
	{
		long exact = bytesOf(withEntry(content("size"))).length;
		return Stream.of(Arguments.of("exactly maxDocumentBytes", exact, false),
			Arguments.of("one byte above maxDocumentBytes", exact - 1, true));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("the writer holds maxDocumentBytes on its own output")
	@MethodSource("documentBytes")
	void toCanonicalUtf8_outputAtAndAboveTheByteLimit_isWrittenOrRefused(final String name,
		final long maxDocumentBytes, final boolean refused)
	{
		VaultDocument document = withEntry(content("size"));
		VaultContentLimits limits = limits(l -> l.maxDocumentBytes(maxDocumentBytes));

		if (!refused)
		{
			assertEquals(maxDocumentBytes,
				VaultContentWriter.toCanonicalUtf8(document, limits).length);
			return;
		}
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentWriter.toCanonicalUtf8(document, limits));
		assertTrue(refusal.getMessage().contains("maxDocumentBytes"), refusal.getMessage());
	}

	static Stream<Arguments> excludedMembers()
	{
		return Stream.of(
			Arguments.of("id", (JsonValue)new JsonValue.JsonString(ContentFixtures.uuid(77))),
			Arguments.of("groupId", new JsonValue.JsonString(ContentFixtures.uuid(1))),
			Arguments.of("lastMoveTime", new JsonValue.JsonString("2026-01-01T00:00:00.000Z")),
			Arguments.of("history", new JsonValue.JsonArray(List.of())));
	}

	private static JsonValue.JsonObject with(final JsonValue.JsonObject object, final String key,
		final JsonValue value)
	{
		Map<String, JsonValue> members = new TreeMap<>(object.members());
		members.put(key, value);
		return new JsonValue.JsonObject(members);
	}

	private static JsonValue.JsonObject firstVersionWith(final JsonValue.JsonObject root,
		final String key, final JsonValue value)
	{
		JsonValue.JsonArray entries = (JsonValue.JsonArray)root.members().get("entries");
		JsonValue.JsonObject entry = (JsonValue.JsonObject)entries.elements().get(0);
		JsonValue.JsonArray history = (JsonValue.JsonArray)entry.members().get("history");
		List<JsonValue> versions = new ArrayList<>(history.elements());
		versions.set(0, with((JsonValue.JsonObject)versions.get(0), key, value));
		JsonValue.JsonObject changedEntry = with(entry, "history",
			new JsonValue.JsonArray(versions));
		return with(root, "entries", new JsonValue.JsonArray(List.of(changedEntry)));
	}

	@ParameterizedTest(name = "a history version with {0}")
	@DisplayName("a history version holds none of id, groupId, lastMoveTime and history (2.4)")
	@MethodSource("excludedMembers")
	void read_aHistoryVersionWithAnEntryOnlyMember_isRefusedByName(final String member,
		final JsonValue value)
	{
		JsonValue.JsonObject root = (JsonValue.JsonObject)VaultContentWriter.toJson(withHistory(1));
		JsonValue tree = firstVersionWith(root, member, value);

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.read(tree, DEFAULTS, ContentMinorVersion.SAME_OR_OLDER));

		assertTrue(refusal.getMessage().contains("$.entries[0].history[0]." + member),
			refusal.getMessage());
		assertTrue(refusal.getMessage().contains("history version"), refusal.getMessage());
	}

	@Test
	@DisplayName("a history version without those members is read")
	void read_aHistoryVersionWithoutThem_isAccepted()
	{
		JsonValue tree = VaultContentWriter.toJson(withHistory(1));

		assertEquals(1, VaultContentReader.read(tree, DEFAULTS, ContentMinorVersion.SAME_OR_OLDER)
			.entries().get(0).history().size());
	}

	@Test
	@DisplayName("the bytes of such a version are refused too")
	void readUtf8_aHistoryVersionWithAnId_isRefused()
	{
		JsonValue.JsonObject root = (JsonValue.JsonObject)VaultContentWriter.toJson(withHistory(1));
		byte[] bytes = CanonicalJsonWriter.writeUtf8(
			firstVersionWith(root, "id", new JsonValue.JsonString(ContentFixtures.uuid(77))));

		assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(bytes, DEFAULTS, ContentMinorVersion.SAME_OR_OLDER));
	}
}
