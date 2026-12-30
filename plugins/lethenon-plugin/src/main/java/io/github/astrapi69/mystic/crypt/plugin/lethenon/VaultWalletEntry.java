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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;

/**
 * Moves a wallet's properties between a vault entry and the wallet tools' view of it. A
 * {@link PluginEntry} holds property values as text, and the wallet tools keep them in buffers of
 * their own where they can (see {@link WalletEntry}). The protection flag travels with the names,
 * so the KDBX export keeps it. The sealed wallet travels as the attachment {@code wallet.lethwf},
 * and a wallet entry gets the title people read, {@code lethenon wallet (testnet)} or
 * {@code (mainnet)}, until a person gives it one of their own; the plugin itself reads the marker,
 * never the title.
 */
final class VaultWalletEntry
{

	private VaultWalletEntry()
	{
	}

	/**
	 * What an action reads from a wallet's entry
	 *
	 * @param <T>
	 *            what it finds out
	 * @param <E>
	 *            how it can fail
	 */
	@FunctionalInterface
	interface Reading<T, E extends Exception>
	{

		/**
		 * Reads the entry
		 *
		 * @param wallet
		 *            the wallet's properties, overwritten once this returns or throws; must not be
		 *            kept
		 * @return what the action finds out
		 * @throws E
		 *             when the action fails
		 */
		T of(WalletEntry wallet) throws E;
	}

	/**
	 * Reads a vault entry for one action and overwrites what was read, the 24 words among it when
	 * the entry keeps them, when the action returns or throws (lethenon#311)
	 *
	 * @param <T>
	 *            what the action finds out
	 * @param <E>
	 *            how it can fail
	 * @param entry
	 *            the vault's entry; not changed
	 * @param reading
	 *            the action
	 * @return what the action found out
	 * @throws E
	 *             when the action fails
	 */
	static <T, E extends Exception> T reading(final PluginEntry entry, final Reading<T, E> reading)
		throws E
	{
		try (WalletEntry wallet = read(entry))
		{
			return reading.of(wallet);
		}
	}

	/**
	 * Changes the wallet's properties in a vault entry; the copy the change works on is overwritten
	 * afterwards
	 *
	 * @param entry
	 *            the vault's entry, changed in place
	 * @param change
	 *            the change; one that throws leaves the entry as it was
	 */
	static void change(final PluginEntry entry, final Consumer<WalletEntry> change)
	{
		try (WalletEntry wallet = read(entry))
		{
			change.accept(wallet);
			write(wallet, entry);
		}
	}

	/**
	 * The wallet view of a vault entry
	 *
	 * @param entry
	 *            the vault's entry
	 * @return the wallet's properties, each with its protection flag, for the caller to close
	 */
	static WalletEntry read(final PluginEntry entry)
	{
		WalletEntry wallet = WalletEntry.empty();
		for (EntryProperty property : entry.getProperties())
		{
			wallet.setProperty(property.name(), property.value().toCharArray(),
				property.isProtected());
		}
		wallet.setSealed(entry.getAttachment(WalletVault.ATTACHMENT).orElse(null));
		return wallet;
	}

	/**
	 * Writes the wallet's properties into a vault entry, replacing the entry's custom properties. A
	 * title a person gave the entry stays as it is
	 *
	 * @param wallet
	 *            the wallet's properties
	 * @param entry
	 *            the vault's entry, changed in place
	 */
	static void write(final WalletEntry wallet, final PluginEntry entry)
	{
		boolean titleIsOurs = hasNoTitleOfAPerson(entry);
		List<EntryProperty> properties = new ArrayList<>();
		for (String name : wallet.propertyNames())
		{
			properties.add(new EntryProperty(name, wallet.textOf(name), wallet.isProtected(name)));
		}
		entry.setProperties(properties);
		if (wallet.sealed() != null)
		{
			entry.setAttachment(WalletVault.ATTACHMENT, wallet.sealed());
		}
		if (titleIsOurs && WalletVault.isWallet(wallet))
		{
			entry.setTitle(titleFor(entry).toCharArray());
		}
	}

	/**
	 * Sets one property that holds no secret, and leaves the title and every other property as the
	 * person left them, two of one name included. A mark the person set on it stays
	 *
	 * @param entry
	 *            the vault's entry, changed in place
	 * @param name
	 *            the property's name
	 * @param value
	 *            its value; empty removes the property
	 */
	static void setPlainProperty(final PluginEntry entry, final String name, final String value)
	{
		if (value.isEmpty())
		{
			entry.removeProperty(name);
			return;
		}
		boolean isProtected = entry.getProperty(name).filter(EntryProperty::isProtected)
			.isPresent();
		entry.setProperty(new EntryProperty(name, value, isProtected));
	}

	/** Whether the entry has no title yet, or the one this class gave it for its network */
	private static boolean hasNoTitleOfAPerson(final PluginEntry entry)
	{
		String title = new String(entry.getTitle());
		return title.isEmpty() || title.equals(titleFor(entry));
	}

	/** The title this class gives an entry, for the network the entry names now */
	private static String titleFor(final PluginEntry entry)
	{
		Optional<EntryProperty> network = entry.getProperty(WalletEntry.NETWORK);
		return network.map(named -> "lethenon wallet (" + named.value() + ")")
			.orElse("lethenon wallet");
	}
}
