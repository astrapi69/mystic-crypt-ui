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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;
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
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.MappingReport;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultEntry;
import io.github.astrapi69.mystic.crypt.vault.content.VaultGroup;

/**
 * A vault above a starting value is measured, not refused: that is what the measurement is for. The
 * writer proves its output with its own reader, so every ceiling of
 * {@link VaultLimitsMeasurer#NO_CEILING} must be out of the way of these documents, which hold more
 * than {@link VaultContentLimits#STARTING_VALUES} admits. The counts of groups, entries and
 * tombstones (200,000 each) are not built here: a document that large does not fit the memory of a
 * test, and the same builder line sets all three.
 */
class VaultAboveTheStartingValuesTest
{

	private static final Instant TIME = Instant.parse("2026-01-01T00:00:00Z");

	private static final VaultContentLimits STARTING = VaultContentLimits.STARTING_VALUES;

	private static String uuid(final int number)
	{
		return new UUID(0L, number).toString();
	}

	private static VaultDocument.VaultDocumentBuilder document()
	{
		return VaultDocument.builder().vaultId(uuid(100)).lastModificationTime(TIME)
			.groups(List.of(VaultGroup.builder().id(uuid(1)).name("root").lastModificationTime(TIME)
				.lastMoveTime(TIME).build()));
	}

	private static EntryContent.EntryContentBuilder content()
	{
		return EntryContent.builder().title("title".toCharArray()).lastModificationTime(TIME);
	}

	private static VaultEntry entry(final EntryContent content, final List<EntryContent> history)
	{
		return VaultEntry.builder().id(uuid(10)).groupId(uuid(1)).lastMoveTime(TIME)
			.content(content).history(history).build();
	}

	private static VaultDocument withHistory(final int versions)
	{
		List<EntryContent> history = IntStream.range(0, versions)
			.mapToObj(index -> content().build()).toList();
		return document().entries(List.of(entry(content().build(), history))).build();
	}

	private static VaultDocument withCustomFields(final int count)
	{
		List<CustomField> fields = IntStream.range(0, count)
			.mapToObj(index -> CustomField.builder().name("n").value("v").build()).toList();
		return document().entries(List.of(entry(content().customFields(fields).build(), List.of())))
			.build();
	}

	private static VaultDocument withAttachmentIds(final int count)
	{
		List<AttachmentInfo> attachments = IntStream.range(0, count)
			.mapToObj(index -> AttachmentInfo.builder().id(uuid(2000 + index)).name("f").length(1)
				.offset(9L * index).sha256("0".repeat(64)).build())
			.toList();
		List<String> ids = attachments.stream().map(AttachmentInfo::id).toList();
		return document().attachments(attachments)
			.entries(List.of(entry(content().attachmentIds(ids).build(), List.of()))).build();
	}

	private static VaultDocument withApprovedPlugins(final int count)
	{
		List<ApprovedPlugin> plugins = IntStream.range(0, count).mapToObj(index -> ApprovedPlugin
			.builder().pluginId("p").version("v" + index).zipSha256("0".repeat(64)).build())
			.toList();
		return document().approvedPlugins(plugins).build();
	}

	private static VaultDocument withAString(final int length)
	{
		char[] notes = new char[length];
		java.util.Arrays.fill(notes, 'a');
		return document().entries(List.of(entry(content().notes(notes).build(), List.of())))
			.build();
	}

	private static Arguments scenario(final String name, final VaultDocument document,
		final Function<VaultLimitsMeasurement, Number> quantity, final long measured,
		final long startingValue)
	{
		return Arguments.of(name, document, quantity, measured, startingValue);
	}

	static Stream<Arguments> aboveTheStartingValues()
	{
		return Stream.of(scenario("101 history versions of one entry, the starting value is 100",
			withHistory(101), measurement -> measurement.mostHistoryVersions(), 101,
			STARTING.maxHistoryVersions()),
			scenario("1001 custom fields of one entry, the starting value is 1000",
				withCustomFields(1001), measurement -> measurement.mostCustomFields(), 1001,
				STARTING.maxCustomFields()),
			scenario("1001 attachment ids of one entry, the starting value is 1000",
				withAttachmentIds(1001), measurement -> measurement.mostAttachmentIds(), 1001,
				STARTING.maxAttachmentIds()),
			scenario("257 approved plugins, the starting value is 256", withApprovedPlugins(257),
				measurement -> measurement.approvedPlugins(), 257, STARTING.maxApprovedPlugins()),
			scenario("a string of one character above the starting value of 16 MiB",
				withAString(STARTING.maxStringLength() + 1),
				measurement -> measurement.longestString(), STARTING.maxStringLength() + 1L,
				STARTING.maxStringLength()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("aboveTheStartingValues")
	@DisplayName("measureAndWipe measures a document above a starting value of decision 19 instead of refusing it")
	void measureAndWipe_aDocumentAboveAStartingValue_isMeasuredNotRefused(final String name,
		final VaultDocument document, final Function<VaultLimitsMeasurement, Number> quantity,
		final long measured, final long startingValue)
	{
		assertTrue(measured > startingValue, name + ": the scenario is above the starting value");

		VaultLimitsMeasurement measurement = VaultLimitsMeasurer.measureAndWipe(
			new MappedDocument(document, Map.of(), new MappingReport(0, 0, 0, 0, 0, 0)));

		assertEquals(measured, quantity.apply(measurement).longValue(), name);
		assertTrue(measurement.documentBytes() > 0, name);
	}

	@Test
	@DisplayName("an attachment whose index says it is above the starting values of 256 MiB and 1 GiB is measured, not refused")
	void measureAndWipe_anAttachmentIndexAboveTheStartingValues_isMeasuredNotRefused()
	{
		long threeHundredMebibytes = 300L * 1024 * 1024;
		List<AttachmentInfo> attachments = IntStream.range(0, 5)
			.mapToObj(index -> AttachmentInfo.builder().id(uuid(3000 + index)).name("f")
				.length(threeHundredMebibytes).offset(threeHundredMebibytes * index)
				.sha256("0".repeat(64)).build())
			.toList();
		VaultDocument document = document().attachments(new ArrayList<>(attachments))
			.entries(List.of(
				entry(content().attachmentIds(attachments.stream().map(AttachmentInfo::id).toList())
					.build(), List.of())))
			.build();

		VaultLimitsMeasurement measurement = VaultLimitsMeasurer.measureAndWipe(
			new MappedDocument(document, Map.of(), new MappingReport(0, 0, 0, 0, 0, 0)));

		assertTrue(measurement.documentBytes() > 0);
		assertTrue(5 * threeHundredMebibytes > STARTING.maxTotalAttachmentBytes());
	}

	@Test
	@DisplayName("every component of NO_CEILING is at least the matching starting value, so a limit added to the record cannot silently stay a ceiling")
	void noCeiling_everyComponent_isAtLeastTheStartingValue() throws ReflectiveOperationException
	{
		for (RecordComponent component : VaultContentLimits.class.getRecordComponents())
		{
			long noCeiling = valueOf(component, VaultLimitsMeasurer.NO_CEILING);
			long starting = valueOf(component, STARTING);

			assertTrue(noCeiling >= starting, component.getName());
			assertTrue(noCeiling >= Integer.MAX_VALUE, component.getName() + " is a ceiling");
		}
	}

	private static long valueOf(final RecordComponent component, final VaultContentLimits limits)
		throws IllegalAccessException, InvocationTargetException
	{
		return ((Number)component.getAccessor().invoke(limits)).longValue();
	}
}
