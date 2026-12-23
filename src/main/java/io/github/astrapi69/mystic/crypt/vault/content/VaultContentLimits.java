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

import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;
import lombok.Builder;

/**
 * The ceilings a reader refuses above (docs/vault-content-9.0.md, 2.7 and decision 19). A refusal
 * names the limit and the value.
 *
 * <p>
 * The numbers of {@link #STARTING_VALUES} are the starting values of decision 19: "not yet measured
 * and not part of the format". They are fixed only after a measurement on real vaults, so they are
 * values of this record and not constants spread through the reader.
 *
 * @param maxDocumentBytes
 *            the JSON document in bytes, checked before it is decoded
 * @param maxStringLength
 *            one string, in UTF-16 code units
 * @param maxGroups
 *            groups
 * @param maxEntries
 *            entries
 * @param maxTombstones
 *            tombstones
 * @param maxHistoryVersions
 *            history versions of one entry
 * @param maxCustomFields
 *            custom fields of one entry or version
 * @param maxAttachmentIds
 *            attachment ids of one entry or version
 * @param maxApprovedPlugins
 *            elements of the allow-list
 * @param maxAttachmentBytes
 *            one attachment
 * @param maxTotalAttachmentBytes
 *            all attachments together
 */
@Builder(toBuilder = true)
public record VaultContentLimits(long maxDocumentBytes, int maxStringLength, int maxGroups,
	int maxEntries, int maxTombstones, int maxHistoryVersions, int maxCustomFields,
	int maxAttachmentIds, int maxApprovedPlugins, long maxAttachmentBytes,
	long maxTotalAttachmentBytes) {

	private static final long MEBIBYTE = 1024L * 1024L;

	/**
	 * A Java array cannot hold more than this, whatever the member admits (2^53 - 1): every length
	 * is also below 2^31 - 1.
	 */
	public static final long JAVA_ARRAY_LENGTH_CEILING = Integer.MAX_VALUE;

	/** The starting values of decision 19, inferred and not measured. */
	public static final VaultContentLimits STARTING_VALUES = new VaultContentLimits(64 * MEBIBYTE,
		(int)(16 * MEBIBYTE), 200_000, 200_000, 200_000, 100, 1_000, 1_000, 256, 256 * MEBIBYTE,
		1024 * MEBIBYTE);

	/**
	 * Refuses a count above its limit.
	 *
	 * @param count
	 *            the number found
	 * @param limit
	 *            the most admitted
	 * @param limitName
	 *            the name of the limit
	 * @param path
	 *            where the collection stands
	 */
	public static void checkCount(final long count, final long limit, final String limitName,
		final String path)
	{
		if (count > limit)
		{
			throw new JsonFormatException(
				"the limit " + limitName + " is " + limit + " and " + path + " holds " + count);
		}
	}
}
