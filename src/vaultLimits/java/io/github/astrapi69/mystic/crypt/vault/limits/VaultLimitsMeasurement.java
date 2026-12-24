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

/**
 * What a vault measures against the ceilings of decision 19 (docs/vault-content-9.0.md): numbers
 * and the name of one member kind, never a title, a name, a value or a path of the vault.
 *
 * @param documentBytes
 *            the canonical 9.0 JSON document in bytes
 * @param longestString
 *            the longest string in characters (UTF-16 code units), 0 when there is none
 * @param longestStringMember
 *            the kind of member the longest string sits in, for example {@code entries[].notes}, a
 *            fixed name of this tool and never text of the vault; {@link #NONE} when there is no
 *            string
 * @param groups
 *            the number of groups
 * @param entries
 *            the number of entries
 * @param tombstones
 *            the number of tombstones
 * @param approvedPlugins
 *            the number of elements of the plugin allow-list
 * @param mostHistoryVersions
 *            the most history versions of one entry
 * @param mostCustomFields
 *            the most custom fields of one entry or one history version
 * @param mostAttachmentIds
 *            the most attachment ids of one entry or one history version
 * @param largestAttachmentBytes
 *            the largest attachment in bytes
 * @param totalAttachmentBytes
 *            all attachments together in bytes
 */
public record VaultLimitsMeasurement(long documentBytes, int longestString,
	String longestStringMember, int groups, int entries, int tombstones, int approvedPlugins,
	int mostHistoryVersions, int mostCustomFields, int mostAttachmentIds,
	long largestAttachmentBytes, long totalAttachmentBytes) {

	/** The member kind named when the vault holds no string at all. */
	public static final String NONE = "none";
}
