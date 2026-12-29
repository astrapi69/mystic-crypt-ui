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

import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.lethenon.SignedTransaction;

/**
 * Remembers the transfers of a wallet the overview saw waiting, from one reading of the chain file
 * to the next (#921). One that is gone from the waiting list and in no block of the chain has
 * vanished: it was not paid, and nothing else would say so. That happens when a node that does not
 * know the transfer writes its next block to the same chain file, for instance.
 * <p>
 * It is kept in memory alone, by the open window: a transfer dropped while the window was closed,
 * or before its first reading, is not seen. A transfer stays remembered once it is in a block, so
 * that one whose block a longer fork leaves out is seen as well.
 * <p>
 * Not safe for use by several threads: the window uses it where it shows its results.
 */
final class VanishedTransfers
{

	/** A wallet on a chain file, since the settings can name another file at any time */
	private record Place(UUID wallet, Path chainFile) {
	}

	private final Map<Place, Set<SignedTransaction>> seenWaiting = new HashMap<>();

	/**
	 * Remembers what waits and compares it with what was seen waiting before
	 *
	 * @param wallet
	 *            the vault entry of the wallet
	 * @param chainFile
	 *            the chain file that was read
	 * @param read
	 *            the wallet's transfers this reading found
	 * @return the transfers that were seen waiting and that this reading found nowhere
	 */
	List<SignedTransaction> after(final UUID wallet, final Path chainFile,
		final WalletTransfers read)
	{
		Set<SignedTransaction> seen = seenIn(wallet, chainFile);
		seen.addAll(read.waiting());
		return seen.stream().filter(transfer -> !read.holds(transfer)).toList();
	}

	/**
	 * The person has read that these transfers vanished: they are not named again
	 *
	 * @param wallet
	 *            the vault entry of the wallet
	 * @param chainFile
	 *            the chain file they waited on
	 * @param named
	 *            the transfers that were named
	 */
	void understood(final UUID wallet, final Path chainFile,
		final Collection<SignedTransaction> named)
	{
		named.forEach(seenIn(wallet, chainFile)::remove);
	}

	/** Forgets every transfer, when the vault closes */
	void forget()
	{
		seenWaiting.clear();
	}

	private Set<SignedTransaction> seenIn(final UUID wallet, final Path chainFile)
	{
		return seenWaiting.computeIfAbsent(new Place(wallet, chainFile),
			place -> new LinkedHashSet<>());
	}
}
