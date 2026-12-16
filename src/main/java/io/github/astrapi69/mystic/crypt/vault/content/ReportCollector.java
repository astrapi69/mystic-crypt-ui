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

/** Counts the repairs of one run of the mapper. */
final class ReportCollector
{

	private int emptyTreeRepaired;

	private int leafFlagsCleared;

	private int iconsDropped;

	private int duplicateEntryIdsRenewed;

	private int dataOfNodesEntriesMoved;

	private int expiryDatesDropped;

	void emptyTreeRepaired()
	{
		emptyTreeRepaired++;
	}

	void leafFlagCleared()
	{
		leafFlagsCleared++;
	}

	void iconDropped()
	{
		iconsDropped++;
	}

	void duplicateEntryIdRenewed()
	{
		duplicateEntryIdsRenewed++;
	}

	void dataOfNodesEntryMoved()
	{
		dataOfNodesEntriesMoved++;
	}

	void expiryDateDropped()
	{
		expiryDatesDropped++;
	}

	MappingReport build()
	{
		return new MappingReport(emptyTreeRepaired, leafFlagsCleared, iconsDropped,
			duplicateEntryIdsRenewed, dataOfNodesEntriesMoved, expiryDatesDropped);
	}
}
