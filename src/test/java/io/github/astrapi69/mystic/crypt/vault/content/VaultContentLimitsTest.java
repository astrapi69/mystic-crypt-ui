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

import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.attachment;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.childGroup;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.content;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.entry;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.minimal;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.rootGroup;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.uuid;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.withAttachments;
import static io.github.astrapi69.mystic.crypt.vault.content.ContentFixtures.withEntry;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.json.CanonicalJsonWriter;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonValue;

/**
 * The limits of docs/vault-content-9.0.md 2.7 and decision 19 and the safe integer range, each at
 * its boundary: the value at the limit is read, the value one above is refused with a message that
 * names the limit.
 */
class VaultContentLimitsTest
{

	private static final VaultContentLimits DEFAULTS = VaultContentLimits.STARTING_VALUES;

	private static byte[] bytesOf(final VaultDocument document)
	{
		return CanonicalJsonWriter.writeUtf8(VaultContentWriter.toJson(document));
	}

	private static VaultDocument withGroups(final int count)
	{
		List<VaultGroup> groups = new ArrayList<>(List.of(rootGroup()));
		IntStream.range(0, count - 1).forEach(index -> groups.add(childGroup(1000 + index)));
		return minimal().toBuilder().groups(groups).build();
	}

	private static VaultDocument withEntries(final int count)
	{
		List<VaultEntry> entries = IntStream.range(0, count)
			.mapToObj(index -> entry(1000 + index, content("entry " + index))).toList();
		return minimal().toBuilder().entries(entries).build();
	}

	private static VaultDocument withTombstones(final int count)
	{
		List<Tombstone> tombstones = IntStream.range(0, count)
			.mapToObj(index -> Tombstone.builder().objectType(Tombstone.ENTRY)
				.objectId(uuid(1000 + index)).deletionTime(ContentFixtures.TIME).build())
			.toList();
		return minimal().toBuilder().tombstones(tombstones).build();
	}

	private static VaultDocument withHistory(final int count)
	{
		List<EntryContent> versions = IntStream.range(0, count)
			.mapToObj(index -> content("version " + index)).toList();
		return minimal().toBuilder()
			.entries(List.of(entry(10, content("now")).toBuilder().history(versions).build()))
			.build();
	}

	private static VaultDocument withCustomFields(final int count)
	{
		List<CustomField> fields = IntStream.range(0, count)
			.mapToObj(index -> CustomField.builder().name("name").value("value").build()).toList();
		return withEntry(content("fields").toBuilder().customFields(fields).build());
	}

	private static VaultDocument withAttachmentIds(final int count)
	{
		AttachmentInfo[] attachments = IntStream.range(0, count)
			.mapToObj(index -> attachment(2000 + index, 1, 9L * index))
			.toArray(AttachmentInfo[]::new);
		return withAttachments(attachments);
	}

	private static VaultDocument withApprovedPlugins(final int count)
	{
		List<ApprovedPlugin> plugins = IntStream.range(0, count).mapToObj(index -> ApprovedPlugin
			.builder().pluginId("plugin").version("v" + index).zipSha256("0".repeat(64)).build())
			.toList();
		return minimal().toBuilder().approvedPlugins(plugins).build();
	}

	private static VaultContentLimits limits(
		final java.util.function.UnaryOperator<VaultContentLimits.VaultContentLimitsBuilder> change)
	{
		return change.apply(DEFAULTS.toBuilder()).build();
	}

	static Stream<Arguments> boundaries()
	{
		VaultDocument sizeProbe = withEntry(content("size"));
		long exactSize = bytesOf(sizeProbe).length;
		return Stream.of(
			Arguments.of("a string of exactly maxStringLength", withEntry(content("a".repeat(40))),
				limits(l -> l.maxStringLength(40)), null),
			Arguments.of("a string one above maxStringLength", withEntry(content("a".repeat(41))),
				limits(l -> l.maxStringLength(40)), "maxStringLength"),
			Arguments.of("a string in extensions one above maxStringLength",
				withEntry(content("a").toBuilder()
					.extensions(new JsonValue.JsonObject(
						Map.of("x", new JsonValue.JsonString("a".repeat(41)))))
					.build()),
				limits(l -> l.maxStringLength(40)), "maxStringLength"),
			Arguments.of("a document of exactly maxDocumentBytes", sizeProbe,
				limits(l -> l.maxDocumentBytes(exactSize)), null),
			Arguments.of("a document one byte above maxDocumentBytes", sizeProbe,
				limits(l -> l.maxDocumentBytes(exactSize - 1)), "maxDocumentBytes"),
			Arguments.of("exactly maxGroups groups", withGroups(3), limits(l -> l.maxGroups(3)),
				null),
			Arguments.of("one group above maxGroups", withGroups(4), limits(l -> l.maxGroups(3)),
				"maxGroups"),
			Arguments.of("exactly maxEntries entries", withEntries(3), limits(l -> l.maxEntries(3)),
				null),
			Arguments.of("one entry above maxEntries", withEntries(4), limits(l -> l.maxEntries(3)),
				"maxEntries"),
			Arguments.of("exactly maxTombstones tombstones", withTombstones(3),
				limits(l -> l.maxTombstones(3)), null),
			Arguments.of("one tombstone above maxTombstones", withTombstones(4),
				limits(l -> l.maxTombstones(3)), "maxTombstones"),
			Arguments.of("exactly maxHistoryVersions versions", withHistory(3),
				limits(l -> l.maxHistoryVersions(3)), null),
			Arguments.of("one version above maxHistoryVersions", withHistory(4),
				limits(l -> l.maxHistoryVersions(3)), "maxHistoryVersions"),
			Arguments.of("exactly maxCustomFields fields", withCustomFields(3),
				limits(l -> l.maxCustomFields(3)), null),
			Arguments.of("one field above maxCustomFields", withCustomFields(4),
				limits(l -> l.maxCustomFields(3)), "maxCustomFields"),
			Arguments.of("exactly maxAttachmentIds ids", withAttachmentIds(3),
				limits(l -> l.maxAttachmentIds(3)), null),
			Arguments.of("one id above maxAttachmentIds", withAttachmentIds(4),
				limits(l -> l.maxAttachmentIds(3)), "maxAttachmentIds"),
			Arguments.of("exactly maxApprovedPlugins elements", withApprovedPlugins(3),
				limits(l -> l.maxApprovedPlugins(3)), null),
			Arguments.of("one element above maxApprovedPlugins", withApprovedPlugins(4),
				limits(l -> l.maxApprovedPlugins(3)), "maxApprovedPlugins"),
			Arguments.of("an attachment of exactly maxAttachmentBytes",
				withAttachments(attachment(5, 10, 0)), limits(l -> l.maxAttachmentBytes(10)), null),
			Arguments.of("an attachment one byte above maxAttachmentBytes",
				withAttachments(attachment(5, 11, 0)), limits(l -> l.maxAttachmentBytes(10)),
				"maxAttachmentBytes"),
			Arguments.of("attachments of exactly maxTotalAttachmentBytes together",
				withAttachments(attachment(5, 6, 0), attachment(6, 6, 14)),
				limits(l -> l.maxTotalAttachmentBytes(12)), null),
			Arguments.of("attachments one byte above maxTotalAttachmentBytes together",
				withAttachments(attachment(5, 6, 0), attachment(6, 7, 14)),
				limits(l -> l.maxTotalAttachmentBytes(12)), "maxTotalAttachmentBytes"),
			Arguments.of("an attachment of 2^31 - 2 bytes, the most a Java array holds",
				withAttachments(attachment(5, Integer.MAX_VALUE - 1L, 0)),
				limits(l -> l.maxAttachmentBytes(Long.MAX_VALUE)
					.maxTotalAttachmentBytes(Long.MAX_VALUE)),
				null),
			Arguments.of("an attachment of 2^31 - 1 bytes, which no Java array holds",
				withAttachments(attachment(5, Integer.MAX_VALUE, 0)),
				limits(l -> l.maxAttachmentBytes(Long.MAX_VALUE)
					.maxTotalAttachmentBytes(Long.MAX_VALUE)),
				"2^31 - 1"),
			Arguments.of("an icon index of 68, the highest",
				withEntry(content("icon").toBuilder().iconIndex(68).build()), DEFAULTS, null),
			Arguments.of("an icon index of 69, one above the highest",
				withEntry(content("icon").toBuilder().iconIndex(69).build()), DEFAULTS,
				"outside the range"),
			Arguments.of("an icon index of -1",
				withEntry(content("icon").toBuilder().iconIndex(-1).build()), DEFAULTS,
				"outside the range"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a limit holds at its boundary")
	@MethodSource("boundaries")
	void readUtf8_atTheBoundaryOfALimit_acceptsTheLimitAndRefusesOneAbove(final String name,
		final VaultDocument document, final VaultContentLimits limits, final String refusedLimit)
	{
		byte[] bytes = bytesOf(document);

		if (refusedLimit == null)
		{
			assertDoesNotThrow(() -> VaultContentReader.readUtf8(bytes, limits,
				ContentMinorVersion.SAME_OR_OLDER));
			return;
		}
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.readUtf8(bytes, limits, ContentMinorVersion.SAME_OR_OLDER));
		assertTrue(refusal.getMessage().contains(refusedLimit),
			"the message should name " + refusedLimit + " but is: " + refusal.getMessage());
	}

	static Stream<Arguments> safeIntegerRange()
	{
		long safe = CanonicalJsonWriter.MAX_SAFE_INTEGER;
		return Stream.of(Arguments.of("an offset of 0", attachment(5, 1, 0), true),
			Arguments.of("an offset of 2^53 - 1, the largest safe integer", attachment(5, 1, safe),
				true),
			Arguments.of("an offset of 2^53, one above the safe range", attachment(5, 1, safe + 1),
				false),
			Arguments.of("an offset of -1", attachment(5, 1, -1), false),
			Arguments.of("a length of 2^53, one above the safe range", attachment(5, safe + 1, 0),
				false),
			Arguments.of("a length of -1", attachment(5, -1, 0), false));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("an offset or length is an integer of the safe range")
	@MethodSource("safeIntegerRange")
	void read_offsetAndLengthAtTheSafeRange_areAcceptedOrRefused(final String name,
		final AttachmentInfo attachment, final boolean accepted)
	{
		JsonValue tree = VaultContentWriter.toJson(withAttachments(attachment));
		VaultContentLimits unbounded = DEFAULTS.toBuilder().maxAttachmentBytes(Long.MAX_VALUE)
			.maxTotalAttachmentBytes(Long.MAX_VALUE).build();

		if (accepted)
		{
			assertDoesNotThrow(
				() -> VaultContentReader.read(tree, unbounded, ContentMinorVersion.SAME_OR_OLDER));
			return;
		}
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> VaultContentReader.read(tree, unbounded, ContentMinorVersion.SAME_OR_OLDER));
		assertTrue(refusal.getMessage().contains("outside the range"), refusal.getMessage());
	}
}
