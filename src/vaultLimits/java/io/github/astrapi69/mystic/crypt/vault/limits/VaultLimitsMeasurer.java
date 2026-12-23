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

import java.util.Arrays;
import java.util.Map;

import io.github.astrapi69.mystic.crypt.vault.content.AttachmentInfo;
import io.github.astrapi69.mystic.crypt.vault.content.CustomField;
import io.github.astrapi69.mystic.crypt.vault.content.EntryContent;
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentWriter;
import io.github.astrapi69.mystic.crypt.vault.content.VaultDocument;
import io.github.astrapi69.mystic.crypt.vault.content.VaultEntry;
import io.github.astrapi69.mystic.crypt.vault.content.VaultGroup;

/**
 * Measures a mapped 9.0 document against the quantities decision 19 limits. It reads the document
 * and its blobs and keeps nothing of them: the result is {@link VaultLimitsMeasurement}, numbers
 * and the name of one member kind.
 */
public final class VaultLimitsMeasurer
{

	/**
	 * A ceiling nothing reaches, set by name (a test checks that every component is at least the
	 * starting value's), so that the writer measures a document the starting values would refuse
	 * instead of refusing it: a vault above a starting value is the very finding.
	 */
	static final VaultContentLimits NO_CEILING = VaultContentLimits.builder()
		.maxDocumentBytes(Long.MAX_VALUE).maxStringLength(Integer.MAX_VALUE)
		.maxGroups(Integer.MAX_VALUE).maxEntries(Integer.MAX_VALUE).maxTombstones(Integer.MAX_VALUE)
		.maxHistoryVersions(Integer.MAX_VALUE).maxCustomFields(Integer.MAX_VALUE)
		.maxAttachmentIds(Integer.MAX_VALUE).maxApprovedPlugins(Integer.MAX_VALUE)
		.maxAttachmentBytes(Long.MAX_VALUE).maxTotalAttachmentBytes(Long.MAX_VALUE).build();

	private VaultLimitsMeasurer()
	{
	}

	/**
	 * Measures the mapped document and overwrites what it holds: the character members of every
	 * entry and history version and every attachment, whether or not the measuring succeeded.
	 *
	 * @param mapped
	 *            the result of the mapper, which the caller owns and which is unusable afterwards
	 * @return the numbers
	 * @throws io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException
	 *             if the writer refuses the document
	 */
	public static VaultLimitsMeasurement measureAndWipe(final MappedDocument mapped)
	{
		try
		{
			long documentBytes = canonicalBytesOf(mapped.document());
			return measure(mapped.document(), mapped.blobs(), documentBytes);
		}
		finally
		{
			mapped.wipe();
		}
	}

	/**
	 * Counts the canonical 9.0 JSON of the document, the same bytes the writer would hand the
	 * container; the array is overwritten once its length is taken.
	 *
	 * @param document
	 *            the document
	 * @return the length in bytes
	 */
	static long canonicalBytesOf(final VaultDocument document)
	{
		byte[] canonical = VaultContentWriter.toCanonicalUtf8(document, NO_CEILING);
		try
		{
			return canonical.length;
		}
		finally
		{
			Arrays.fill(canonical, (byte)0);
		}
	}

	/**
	 * Measures the quantities of the document and its blobs.
	 *
	 * @param document
	 *            the document
	 * @param blobs
	 *            the attachment bytes by attachment id
	 * @param documentBytes
	 *            the length of the canonical JSON, which {@link #canonicalBytesOf} gives
	 * @return the numbers
	 */
	static VaultLimitsMeasurement measure(final VaultDocument document,
		final Map<String, byte[]> blobs, final long documentBytes)
	{
		Tally tally = new Tally();
		for (VaultGroup group : document.groups())
		{
			tally.string("groups[].name", group.name());
		}
		for (VaultEntry entry : document.entries())
		{
			tally.history(entry.history().size());
			tally.content(entry.content(), "entries[]");
			for (EntryContent version : entry.history())
			{
				tally.content(version, "entries[].history[]");
			}
		}
		for (AttachmentInfo attachment : document.attachments())
		{
			tally.string("attachments[].name", attachment.name());
			tally.string("attachments[].contentType", attachment.contentType());
		}
		long largest = 0;
		long total = 0;
		for (byte[] blob : blobs.values())
		{
			largest = Math.max(largest, blob.length);
			total += blob.length;
		}
		return new VaultLimitsMeasurement(documentBytes, Math.max(0, tally.longest),
			tally.longest < 0 ? VaultLimitsMeasurement.NONE : tally.longestMember,
			document.groups().size(), document.entries().size(), document.tombstones().size(),
			document.approvedPlugins().size(), tally.mostHistoryVersions, tally.mostCustomFields,
			tally.mostAttachmentIds, largest, total);
	}

	/** The running maxima of one measurement. */
	private static final class Tally
	{

		private int longest = -1;
		private String longestMember = VaultLimitsMeasurement.NONE;
		private int mostHistoryVersions;
		private int mostCustomFields;
		private int mostAttachmentIds;

		void history(final int versions)
		{
			mostHistoryVersions = Math.max(mostHistoryVersions, versions);
		}

		void content(final EntryContent content, final String owner)
		{
			if (content == null)
			{
				return;
			}
			characters(owner + ".title", content.title());
			characters(owner + ".userName", content.userName());
			characters(owner + ".password", content.password());
			characters(owner + ".url", content.url());
			characters(owner + ".notes", content.notes());
			mostCustomFields = Math.max(mostCustomFields, content.customFields().size());
			mostAttachmentIds = Math.max(mostAttachmentIds, content.attachmentIds().size());
			for (CustomField field : content.customFields())
			{
				string(owner + ".customFields[].name", field.name());
				string(owner + ".customFields[].value", field.value());
			}
		}

		private void characters(final String member, final char[] characters)
		{
			if (characters != null)
			{
				offer(member, characters.length);
			}
		}

		void string(final String member, final String text)
		{
			if (text != null)
			{
				offer(member, text.length());
			}
		}

		/** The first of equally long strings stays the one named. */
		private void offer(final String member, final int length)
		{
			if (length > longest)
			{
				longest = length;
				longestMember = member;
			}
		}
	}
}
