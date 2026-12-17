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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;

/**
 * The text the measurement prints: each quantity next to the starting value of decision 19 it is
 * measured against, so that the margin shows. It prints numbers and the name of one member kind,
 * nothing a vault holds.
 */
public final class VaultLimitsReport
{

	/**
	 * The members the longest string is taken over, which is what the measurer reads: ids, hashes,
	 * times and the plugin and tombstone fields have a fixed shape or are empty in a migrated vault
	 */
	static final String COVERED = "the longest string covers: group names, entry title, userName, "
		+ "password, url and notes (also of history versions), custom field names and values, "
		+ "attachment names and content types";

	private static final String ROW = "%-50s %14s %16s %9s";

	private VaultLimitsReport()
	{
	}

	/**
	 * The lines of the report.
	 *
	 * @param measurement
	 *            what was measured
	 * @param startingValues
	 *            the values it is measured against
	 * @return the lines
	 */
	public static List<String> lines(final VaultLimitsMeasurement measurement,
		final VaultContentLimits startingValues)
	{
		List<String> lines = new ArrayList<>();
		lines.add(String.format(Locale.ROOT, ROW, "quantity (limit)", "measured", "starting value",
			"used"));
		row(lines, "JSON document, bytes (maxDocumentBytes)", measurement.documentBytes(),
			startingValues.maxDocumentBytes());
		row(lines, "longest string, characters (maxStringLength)", measurement.longestString(),
			startingValues.maxStringLength());
		row(lines, "groups (maxGroups)", measurement.groups(), startingValues.maxGroups());
		row(lines, "entries (maxEntries)", measurement.entries(), startingValues.maxEntries());
		row(lines, "tombstones (maxTombstones)", measurement.tombstones(),
			startingValues.maxTombstones());
		row(lines, "approved plugins (maxApprovedPlugins)", measurement.approvedPlugins(),
			startingValues.maxApprovedPlugins());
		row(lines, "history versions of one entry (maxHistoryVersions)",
			measurement.mostHistoryVersions(), startingValues.maxHistoryVersions());
		row(lines, "custom fields of one entry (maxCustomFields)", measurement.mostCustomFields(),
			startingValues.maxCustomFields());
		row(lines, "attachment ids of one entry (maxAttachmentIds)",
			measurement.mostAttachmentIds(), startingValues.maxAttachmentIds());
		row(lines, "largest attachment, bytes (maxAttachmentBytes)",
			measurement.largestAttachmentBytes(), startingValues.maxAttachmentBytes());
		row(lines, "all attachments, bytes (maxTotalAttachmentBytes)",
			measurement.totalAttachmentBytes(), startingValues.maxTotalAttachmentBytes());
		lines.add(COVERED);
		lines.add(
			"the longest string sits in the member kind: " + measurement.longestStringMember());
		return lines;
	}

	private static void row(final List<String> lines, final String quantity, final long measured,
		final long startingValue)
	{
		lines.add(String.format(Locale.ROOT, ROW, quantity, measured, startingValue,
			share(measured, startingValue)));
	}

	/** The part of the starting value the measured number uses, in percent. */
	static String share(final long measured, final long startingValue)
	{
		return String.format(Locale.ROOT, "%.2f %%", 100.0 * measured / startingValue);
	}
}
