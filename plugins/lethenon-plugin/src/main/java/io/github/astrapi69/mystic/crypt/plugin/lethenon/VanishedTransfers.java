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
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.lethenon.TransactionBody;

/**
 * Remembers the transfers of a wallet the overview saw waiting, from one reading of the chain file
 * to the next (#921). One that is gone from the waiting list and in no block of the chain has
 * vanished: it was not paid, and nothing else would say so. That happens when a node that does not
 * know the transfer writes its next block to the same chain file, for instance.
 * <p>
 * The wallet's entry in the vault keeps the ones that still wait ({@link KeptTransfers}), so one
 * dropped while the window was closed is seen by the next reading. The window's own memory beside
 * it knows a transfer that was in a block, so that one whose block a longer fork leaves out is seen
 * as well while the window is open, and it stands in for a vault that cannot be written.
 * <p>
 * Not safe for use by several threads: the window uses it where it shows its results.
 */
final class VanishedTransfers
{

	/** A wallet on a chain file, since the settings can name another file at any time */
	private record Place(UUID wallet, Path chainFile) {
	}

	/** What the window knows of a wallet on a chain file */
	private static final class Memory
	{

		private final Set<TransactionBody> seenWaiting = new LinkedHashSet<>();

		private final Set<TransactionBody> understood = new LinkedHashSet<>();

		private Optional<Instant> chainFileMade = Optional.empty();
	}

	/**
	 * A reading of a chain file that has begun, with what the wallet's entry kept by then. It
	 * judges no other transfer: one that is sent while the file is being read is in the entry when
	 * the reading ends and not in what was read, and still waits
	 *
	 * @param wallet
	 *            the vault entry of the wallet
	 * @param chainFile
	 *            the chain file that is read
	 * @param kept
	 *            what the entry kept when the reading began
	 */
	record Begun(UUID wallet, Path chainFile, KeptTransfers kept) {
	}

	private final Map<Place, Memory> memories = new HashMap<>();

	private final LethenonVault vault;

	/**
	 * Instantiates a new {@link VanishedTransfers}
	 *
	 * @param vault
	 *            the plugin's view of the vault, whose entries keep what waits
	 */
	VanishedTransfers(final LethenonVault vault)
	{
		this.vault = vault;
	}

	/**
	 * Notes what the wallet's entry keeps, before the chain file is read
	 *
	 * @param wallet
	 *            the vault entry of the wallet
	 * @param chainFile
	 *            the chain file that will be read
	 * @return the reading, for {@link #after}
	 */
	Begun begin(final UUID wallet, final Path chainFile)
	{
		return new Begun(wallet, chainFile, vault.keptTransfers(wallet));
	}

	/**
	 * Remembers what waits, in the wallet's entry too, and compares it with what was seen waiting
	 * before
	 *
	 * @param reading
	 *            the reading, as it began
	 * @param made
	 *            when the chain file was made, see {@link ChainFiles#madeAt}; without it the entry
	 *            neither says nor keeps anything
	 * @param read
	 *            the wallet's transfers this reading found
	 * @return the transfers that were seen waiting and that this reading found nowhere
	 */
	List<TransactionBody> after(final Begun reading, final Optional<Instant> made,
		final WalletTransfers read)
	{
		Memory memory = memoryOf(reading.wallet(), reading.chainFile());
		memory.chainFileMade = made;
		memory.understood.removeAll(read.waiting());
		made.ifPresent(madeAt -> {
			memory.seenWaiting.addAll(reading.kept().nextTo(madeAt));
			vault.keepTransfers(reading.wallet(), kept -> kept.after(madeAt, read));
		});
		memory.seenWaiting.addAll(read.waiting());
		memory.seenWaiting.removeAll(memory.understood);
		return memory.seenWaiting.stream().filter(read::misses).toList();
	}

	/**
	 * The person has read that these transfers vanished: they are not named again and leave the
	 * wallet's entry
	 *
	 * @param wallet
	 *            the vault entry of the wallet
	 * @param chainFile
	 *            the chain file they waited on
	 * @param named
	 *            the transfers that were named
	 */
	void understood(final UUID wallet, final Path chainFile,
		final Collection<TransactionBody> named)
	{
		Memory memory = memoryOf(wallet, chainFile);
		memory.seenWaiting.removeAll(named);
		memory.understood.addAll(named);
		memory.chainFileMade
			.ifPresent(made -> vault.keepTransfers(wallet, kept -> kept.without(made, named)));
	}

	/** Forgets what the window saw, when the vault closes; the entries keep what they have */
	void forget()
	{
		memories.clear();
	}

	private Memory memoryOf(final UUID wallet, final Path chainFile)
	{
		return memories.computeIfAbsent(new Place(wallet, chainFile), place -> new Memory());
	}
}
