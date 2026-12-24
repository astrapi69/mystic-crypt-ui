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

/**
 * What the mapper repaired on its way from today's model to the 9.0 document, counted for the
 * migration report (docs/vault-content-9.0.md, 2.6 and decision 21).
 *
 * @param emptyTreeRepaired
 *            1 when the model had no group and one root group named {@code root} was made
 * @param leafFlagsCleared
 *            groups marked leaf that have child groups, whose flag was cleared
 * @param iconsDropped
 *            icons of entries and groups that are no shipped path or outside the index range
 * @param duplicateEntryIdsRenewed
 *            entries that met an id used before and got a new one
 * @param dataOfNodesEntriesMoved
 *            entries of an older build's {@code dataOfNodes} map appended to their group
 * @param expiryDatesDropped
 *            entries that hold an expiry date while they do not expire; 9.0 keeps the date only
 *            with {@code expires} true
 */
public record MappingReport(int emptyTreeRepaired, int leafFlagsCleared, int iconsDropped,
	int duplicateEntryIdsRenewed, int dataOfNodesEntriesMoved, int expiryDatesDropped) {

	/**
	 * Tells whether the mapper had nothing to repair.
	 *
	 * @return true if every count is zero
	 */
	public boolean isClean()
	{
		return emptyTreeRepaired == 0 && leafFlagsCleared == 0 && iconsDropped == 0
			&& duplicateEntryIdsRenewed == 0 && dataOfNodesEntriesMoved == 0
			&& expiryDatesDropped == 0;
	}
}
