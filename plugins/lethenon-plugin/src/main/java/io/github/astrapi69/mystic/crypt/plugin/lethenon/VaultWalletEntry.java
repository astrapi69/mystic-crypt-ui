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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryAttachments;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;

/**
 * Moves a wallet's properties between a vault entry and the wallet tools' view of it. The host's
 * model holds property values as text, and the wallet tools keep them in buffers of their own where
 * they can (see {@link WalletEntry}). The protection flag travels with the names, so the KDBX
 * export keeps it. The sealed wallet travels as the attachment {@code wallet.lethwf}, and a wallet
 * entry gets the title people read, {@code lethenon wallet (testnet)} or {@code (mainnet)}, until a
 * person gives it one of their own; the plugin itself reads the marker, never the title. The host's
 * {@link VaultEntryProperties} and {@link VaultEntryAttachments} do the reading and the writing.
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
	static <T, E extends Exception> T reading(final MysticCryptEntryModelBean entry,
		final Reading<T, E> reading) throws E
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
	static void change(final MysticCryptEntryModelBean entry, final Consumer<WalletEntry> change)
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
	static WalletEntry read(final MysticCryptEntryModelBean entry)
	{
		Map<String, String> values = VaultEntryProperties.valuesOf(entry);
		Set<String> protectedNames = VaultEntryProperties.protectedNamesOf(entry);
		WalletEntry wallet = WalletEntry.empty();
		for (Map.Entry<String, String> value : values.entrySet())
		{
			wallet.setProperty(value.getKey(), value.getValue().toCharArray(),
				protectedNames.contains(value.getKey()));
		}
		wallet
			.setSealed(VaultEntryAttachments.contentOf(entry, WalletVault.ATTACHMENT).orElse(null));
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
	static void write(final WalletEntry wallet, final MysticCryptEntryModelBean entry)
	{
		boolean titleIsOurs = hasNoTitleOfAPerson(entry);
		Map<String, String> values = new LinkedHashMap<>();
		Set<String> protectedNames = new LinkedHashSet<>();
		for (String name : wallet.propertyNames())
		{
			values.put(name, wallet.textOf(name));
			if (wallet.isProtected(name))
			{
				protectedNames.add(name);
			}
		}
		VaultEntryProperties.replace(entry, values, protectedNames);
		if (wallet.sealed() != null)
		{
			VaultEntryAttachments.put(entry, WalletVault.ATTACHMENT, wallet.sealed());
		}
		if (titleIsOurs && WalletVault.isWallet(wallet))
		{
			entry.setTitle(titleFor(values.get(WalletEntry.NETWORK)).toCharArray());
		}
	}

	/**
	 * Sets one property that holds no secret, and leaves the title and every other property as the
	 * person left them, two of one name included
	 *
	 * @param entry
	 *            the vault's entry, changed in place
	 * @param name
	 *            the property's name
	 * @param value
	 *            its value; empty removes the property
	 */
	static void setPlainProperty(final MysticCryptEntryModelBean entry, final String name,
		final String value)
	{
		entry.getProperties().removeIf(property -> name.equals(property.getKey()));
		if (!value.isEmpty())
		{
			entry.getProperties().add(new KeyValuePair<>(name, value));
		}
	}

	/** Whether the entry has no title yet, or the one this class gave it for its network */
	private static boolean hasNoTitleOfAPerson(final MysticCryptEntryModelBean entry)
	{
		char[] title = entry.getTitle();
		return title == null || title.length == 0 || new String(title)
			.equals(titleFor(VaultEntryProperties.valuesOf(entry).get(WalletEntry.NETWORK)));
	}

	private static String titleFor(final String network)
	{
		return network == null ? "lethenon wallet" : "lethenon wallet (" + network + ")";
	}
}
