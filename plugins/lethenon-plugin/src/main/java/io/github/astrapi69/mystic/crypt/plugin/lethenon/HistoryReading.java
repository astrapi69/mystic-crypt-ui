/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.util.List;

import io.github.astrapi69.lethenon.Amount;

/**
 * What one reading of a chain file says about a wallet's history
 *
 * @param rows
 *            the movements, the newest first: the ones that wait for a block, then the ones of the
 *            last block and back to the first
 * @param received
 *            what came to the wallet in blocks
 * @param spent
 *            what left the wallet in blocks, fees included
 * @param replay
 *            what the replay checked before anything was listed
 */
record HistoryReading(List<HistoryRow> rows, Amount received, Amount spent,
	ChainReplayReport replay) {

	/**
	 * Keeps the rows as an unmodifiable copy
	 */
	HistoryReading {
		rows = List.copyOf(rows);
	}

	/**
	 * @return how many movements wait for a block
	 */
	long waiting()
	{
		return rows.stream().filter(row -> row.movement().waiting()).count();
	}

	/**
	 * @return how many movements the blocks of the chain hold
	 */
	long inBlocks()
	{
		return rows.size() - waiting();
	}
}
