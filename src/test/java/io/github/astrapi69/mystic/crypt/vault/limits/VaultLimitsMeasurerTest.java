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
package io.github.astrapi69.mystic.crypt.vault.limits;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.vault.content.ApprovedPlugin;
import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.CustomField;
import io.github.astrapi69.mystic.crypt.vault.content.EntryContent;
import io.github.astrapi69.mystic.crypt.vault.content.Tombstone;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultEntry;
import io.github.astrapi69.mystic.crypt.vault.content.VaultGroup;

/**
 * The statistics over a document built here: what each quantity counts and where the maxima lie.
 */
class VaultLimitsMeasurerTest
{

	private static final long DOCUMENT_BYTES = 4242L;

	private static VaultGroup group(final String name)
	{
		return VaultGroup.builder().id("group-" + name).name(name)
			.lastModificationTime(Instant.EPOCH).lastMoveTime(Instant.EPOCH).build();
	}

	private static EntryContent.EntryContentBuilder content()
	{
		return EntryContent.builder().lastModificationTime(Instant.EPOCH);
	}

	private static VaultEntry entry(final EntryContent content, final EntryContent... history)
	{
		return VaultEntry.builder().id("entry").groupId("group-a").lastMoveTime(Instant.EPOCH)
			.content(content).history(List.of(history)).build();
	}

	private static List<CustomField> fields(final int count)
	{
		return Stream.iterate(0, index -> index + 1).limit(count)
			.map(index -> CustomField.builder().name("n" + index).value("v").build()).toList();
	}

	private static List<String> ids(final int count)
	{
		return Stream.iterate(0, index -> index + 1).limit(count).map(index -> "id" + index)
			.toList();
	}

	private static Arguments scenario(final String name, final VaultDocument document,
		final Map<String, byte[]> blobs, final VaultLimitsMeasurement expected)
	{
		return Arguments.of(name, document, blobs, expected);
	}

	private static VaultLimitsMeasurement expected(final int longest, final String member,
		final int groups, final int entries, final int tombstones, final int plugins,
		final int history, final int customFields, final int attachmentIds, final long largest,
		final long total)
	{
		return new VaultLimitsMeasurement(DOCUMENT_BYTES, longest, member, groups, entries,
			tombstones, plugins, history, customFields, attachmentIds, largest, total);
	}

	static Stream<Arguments> scenarios()
	{
		return Stream.of(
			scenario("an empty vault: one group with an empty name and nothing else",
				VaultDocument.builder().groups(List.of(group(""))).build(), Map.of(),
				expected(0, "groups[].name", 1, 0, 0, 0, 0, 0, 0, 0, 0)),
			scenario(
				"the longest string is the note of a history version, named by its member kind",
				VaultDocument.builder().groups(List.of(group("a")))
					.entries(List.of(entry(content().title("title".toCharArray()).build(),
						content().notes("a note of 12 chr".toCharArray()).build())))
					.build(),
				Map.of(), expected(16, "entries[].history[].notes", 1, 1, 0, 0, 1, 0, 0, 0, 0)),
			scenario("the longest string is a custom field value, a longer name does not hide it",
				VaultDocument.builder().groups(List.of(group("a")))
					.entries(List.of(entry(content()
						.customFields(
							List.of(CustomField.builder().name("name").value("0123456789").build()))
						.build())))
					.build(),
				Map.of(),
				expected(10, "entries[].customFields[].value", 1, 1, 0, 0, 0, 1, 0, 0, 0)),
			scenario("of equally long strings the first one stays the one named",
				VaultDocument.builder().groups(List.of(group("abc")))
					.entries(List.of(entry(content().title("xyz".toCharArray()).build()))).build(),
				Map.of(), expected(3, "groups[].name", 1, 1, 0, 0, 0, 0, 0, 0, 0)),
			scenario("the maxima are taken over entries and over history versions alike",
				VaultDocument.builder().groups(List.of(group("a")))
					.entries(List.of(
						entry(content().customFields(fields(2)).attachmentIds(ids(1)).build()),
						entry(content().customFields(fields(1)).build(),
							content().customFields(fields(5)).attachmentIds(ids(4)).build(),
							content().build())))
					.build(),
				Map.of(), expected(2, "entries[].customFields[].name", 1, 2, 0, 0, 2, 5, 4, 0, 0)),
			scenario(
				"the attachments: the largest one and the sum of all, an empty one counts as zero",
				VaultDocument.builder().groups(List.of(group("a")))
					.attachments(List.of(AttachmentInfo.builder().id("a").name("file name")
						.contentType("text/plain").build()))
					.build(),
				Map.of("a", new byte[5], "b", new byte[300], "c", new byte[0]),
				expected(10, "attachments[].contentType", 1, 0, 0, 0, 0, 0, 0, 300, 305)),
			scenario("tombstones, approved plugins and groups are counted",
				VaultDocument.builder().groups(List.of(group("a"), group("b"), group("c")))
					.tombstones(List.of(Tombstone.builder().objectType(Tombstone.ENTRY).build(),
						Tombstone.builder().objectType(Tombstone.GROUP).build()))
					.approvedPlugins(List.of(ApprovedPlugin.builder().pluginId("p").build()))
					.build(),
				Map.of(), expected(1, "groups[].name", 3, 0, 2, 1, 0, 0, 0, 0, 0)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("scenarios")
	@DisplayName("measure counts every quantity of decision 19 and names the member kind of the longest string")
	void measure_aDocument_givesTheQuantitiesAndTheMemberKind(final String name,
		final VaultDocument document, final Map<String, byte[]> blobs,
		final VaultLimitsMeasurement expected)
	{
		VaultLimitsMeasurement measured = VaultLimitsMeasurer.measure(document, blobs,
			DOCUMENT_BYTES);

		assertEquals(expected, measured, name);
	}

	@Test
	@DisplayName("a document without a string names the member kind none, not a member of the vault")
	void measure_aDocumentWithoutAString_namesNone()
	{
		VaultLimitsMeasurement measured = VaultLimitsMeasurer
			.measure(VaultDocument.builder().build(), Map.of(), 0L);

		assertEquals(VaultLimitsMeasurement.NONE, measured.longestStringMember());
		assertEquals(0, measured.longestString());
		assertEquals(0L, measured.documentBytes());
	}
}
