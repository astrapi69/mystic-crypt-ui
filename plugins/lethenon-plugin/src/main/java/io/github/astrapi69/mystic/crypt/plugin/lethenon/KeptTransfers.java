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

import java.time.DateTimeException;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.CanonicalEncoding;
import io.github.astrapi69.lethenon.TransactionBody;

/**
 * The transfers a wallet's entry in the vault keeps because they still wait for a block (#921), so
 * that one that was dropped while the overview was closed is named as well. One that is in a block
 * leaves the entry: what was paid is read from the chain, and the vault holds no payment history.
 * <p>
 * Each is kept with the chain file it waits next to, named by when the file was made, and only that
 * file judges it: a synchronised vault is opened on another computer too, whose chain file knows
 * nothing of the transfer, and that is no reason to call it not paid. When the file was made says
 * nothing about the computer or its folders.
 * <p>
 * No logic of the chain: {@link CanonicalEncoding} writes and reads the transfers, without their
 * signatures.
 *
 * @param all
 *            the transfers, in the order they were seen first
 */
record KeptTransfers(Set<Kept> all) {

	/** What the property's value starts with; a value of another version is left as it is */
	private static final String VERSION = "1";

	private static final String BETWEEN_TRANSFERS = " ";

	private static final String AFTER_THE_CHAIN_FILE = "=";

	/**
	 * A transfer and the chain file it waits next to
	 *
	 * @param chainFile
	 *            when the chain file was made
	 * @param transfer
	 *            the transfer
	 */
	record Kept(Instant chainFile, TransactionBody transfer) {
	}

	/** No transfer */
	static KeptTransfers none()
	{
		return new KeptTransfers(Set.of());
	}

	/**
	 * Reads the value of the property. A transfer in it that cannot be read or is of no network
	 * this plugin knows, because the value was edited by hand for instance, is left out: the others
	 * are still known
	 *
	 * @param value
	 *            the value, blank when nothing is kept
	 * @return the transfers, or empty when a later version of this plugin wrote the value
	 */
	static Optional<KeptTransfers> parse(final String value)
	{
		if (value.isBlank())
		{
			return Optional.of(none());
		}
		List<String> parts = List.of(value.trim().split("\\s+"));
		if (!VERSION.equals(parts.getFirst()))
		{
			return Optional.empty();
		}
		return Optional.of(of(parts.stream().skip(1).map(KeptTransfers::read)
			.flatMap(Optional::stream).filter(kept -> isOfAKnownNetwork(kept.transfer()))));
	}

	private static boolean isOfAKnownNetwork(final TransactionBody transfer)
	{
		return Stream.of(NetworkKind.values()).map(NetworkKind::chainIdentifier)
			.flatMap(Optional::stream).anyMatch(transfer.chainIdentifier()::equals);
	}

	private static Optional<Kept> read(final String part)
	{
		String[] fileAndTransfer = part.split(AFTER_THE_CHAIN_FILE, 2);
		if (fileAndTransfer.length < 2)
		{
			return Optional.empty();
		}
		try
		{
			return Optional.of(new Kept(Instant.parse(fileAndTransfer[0]),
				CanonicalEncoding.readTransaction(Bytes.ofHex(fileAndTransfer[1]).toByteArray())));
		}
		catch (final DateTimeException | IllegalArgumentException notReadable)
		{
			return Optional.empty();
		}
	}

	/**
	 * The value of the property
	 *
	 * @return the version and every transfer, empty when there is none
	 */
	String text()
	{
		return all.isEmpty()
			? ""
			: Stream
				.concat(Stream.of(VERSION),
					all.stream()
						.map(kept -> kept.chainFile() + AFTER_THE_CHAIN_FILE
							+ Bytes.of(CanonicalEncoding.encode(kept.transfer()))))
				.collect(Collectors.joining(BETWEEN_TRANSFERS));
	}

	/**
	 * What the entry keeps after a reading: the transfers that wait are added, and those in a block
	 * leave, whichever chain file they waited next to. One found nowhere stays until
	 * {@link #without}, so that it is named as long as the person has not taken note. One that
	 * waited next to another file leaves without a word when a block of this chain holds another
	 * transfer in its place: that file may be gone, and then nothing else would ever remove it
	 *
	 * @param chainFile
	 *            when the chain file that was read was made
	 * @param read
	 *            the wallet's transfers this reading found
	 * @return the transfers to keep
	 */
	KeptTransfers after(final Instant chainFile, final WalletTransfers read)
	{
		return of(Stream
			.concat(all.stream(),
				read.waiting().stream().map(transfer -> new Kept(chainFile, transfer)))
			.filter(kept -> !read.inBlocks().contains(kept.transfer()))
			.filter(kept -> kept.chainFile().equals(chainFile)
				|| read.inBlocks().stream().noneMatch(takesThePlaceOf(kept.transfer()))));
	}

	/**
	 * The transfers that wait next to a chain file, the only ones a reading of it can call not
	 * paid. Another transfer in their place in a block of another chain file is no proof: the two
	 * chains may have grown apart, and the file the transfer waits next to may still take it
	 *
	 * @param chainFile
	 *            when the chain file was made
	 * @return the transfers, in the order they were seen first
	 */
	Set<TransactionBody> nextTo(final Instant chainFile)
	{
		return all.stream().filter(kept -> kept.chainFile().equals(chainFile)).map(Kept::transfer)
			.collect(Collectors.toCollection(LinkedHashSet::new));
	}

	private static Predicate<TransactionBody> takesThePlaceOf(final TransactionBody kept)
	{
		return mined -> mined.chainIdentifier().equals(kept.chainIdentifier())
			&& mined.sender().equals(kept.sender()) && mined.nonce() == kept.nonce();
	}

	/**
	 * What the entry keeps once the person has read that transfers were not paid
	 *
	 * @param chainFile
	 *            when the chain file they waited next to was made
	 * @param named
	 *            the transfers that were named
	 * @return the others, and the same ones next to another chain file
	 */
	KeptTransfers without(final Instant chainFile, final Collection<TransactionBody> named)
	{
		return of(all.stream().filter(
			kept -> !kept.chainFile().equals(chainFile) || !named.contains(kept.transfer())));
	}

	private static KeptTransfers of(final Stream<Kept> kept)
	{
		return new KeptTransfers(kept.collect(Collectors.toCollection(LinkedHashSet::new)));
	}
}
