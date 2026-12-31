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

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.PublishedAddress;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;

/**
 * The recipients this vault pays, each an ordinary entry of the open vault that carries the marker
 * {@value #CONTACT} (#1281, docs/decisions/lethenon-address-book-2026-12-31.md). The title of the
 * entry is the name, two properties hold the network and the published address. The book reads them
 * anew each time and keeps none, so a name changed or an entry deleted in the vault counts at once.
 * <p>
 * An address is checked when it is saved, when it is read back and once more when it is paid
 * ({@link TransferSupport}): an entry whose address does not match its checksum, has none, or
 * belongs to another network than the entry names is not offered, nor is one without a title
 */
final class AddressBook
{

	/** The marker property, holding the version of the entry's format */
	static final String CONTACT = "lethenon.contact";

	/** The version of the entry's format this plugin writes and reads */
	static final String FORMAT_VERSION = "1";

	private static final AddressBook CURRENT = new AddressBook();

	private volatile VaultAccess access;

	/**
	 * The plugin's one address book, connected by {@link LethenonContactsContribution}
	 *
	 * @return the address book
	 */
	static AddressBook current()
	{
		return CURRENT;
	}

	/**
	 * Takes the access the host hands over
	 *
	 * @param access
	 *            the access bound to {@value #CONTACT}
	 */
	void connect(final VaultAccess access)
	{
		this.access = access;
	}

	/**
	 * @return whether a vault is open and unlocked
	 */
	boolean isAvailable()
	{
		VaultAccess current = access;
		return current != null && current.isAvailable();
	}

	/**
	 * The recipients of one network, by name
	 *
	 * @param network
	 *            the network of the wallet that pays
	 * @return the recipients; none for an unknown network, whose wallet may be on either
	 */
	List<Contact> contactsOn(final NetworkKind network)
	{
		return contacts().filter(contact -> NetworkKind.of(contact.network().hint()) == network)
			.sorted(Comparator.comparing(Contact::name, Collator.getInstance())).toList();
	}

	/**
	 * A recipient as the vault holds it now
	 *
	 * @param id
	 *            the identifier of the recipient's entry
	 * @return the recipient, or empty when the entry is gone or cannot be paid any more
	 */
	Optional<Contact> contact(final UUID id)
	{
		return contacts().filter(contact -> contact.id().equals(id)).findFirst();
	}

	/**
	 * The saved recipient a text is the address of
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return the recipient, or empty when the book does not know the address
	 */
	Optional<Contact> contactFor(final String recipient)
	{
		return contacts().filter(contact -> contact.isAddressedBy(recipient)).findFirst();
	}

	/**
	 * Whether a text can be saved: it is a published address with its network and its checksum, and
	 * the book does not know it yet
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return true when {@link #save} would take the address
	 */
	boolean takes(final String recipient)
	{
		return isAvailable() && networkOf(recipient).isPresent() && contactFor(recipient).isEmpty();
	}

	/**
	 * The network a complete published address names
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @return the network, or empty for an account, for a text that cannot be read, and for an
	 *         address without a checksum, in which nobody would notice a typing mistake
	 */
	static Optional<WalletNetwork> networkOf(final String recipient)
	{
		return AddressText.hasNoChecksum(recipient)
			? Optional.empty()
			: Stream.of(WalletNetwork.values())
				.filter(network -> published(recipient, network).isPresent()).findFirst();
	}

	/**
	 * Saves a recipient as a new entry of the vault
	 *
	 * @param name
	 *            what the person calls the recipient
	 * @param recipient
	 *            the published address, with its network and its checksum
	 * @param locale
	 *            the language of the reason when the recipient is not taken
	 * @return the saved recipient
	 * @throws IllegalArgumentException
	 *             when the name is empty or taken on this network, or the address cannot be saved;
	 *             the message is the reason, for the person
	 * @throws VaultAccessRefusedException
	 *             when the vault cannot be written
	 */
	Contact save(final String name, final String recipient, final Locale locale)
	{
		VaultAccess target = requireAccess();
		String called = name.strip();
		if (called.isEmpty())
		{
			throw new IllegalArgumentException(LethenonMessages
				.getString("lethenon.contact.refused.no.name", "it needs a name", locale));
		}
		WalletNetwork network = networkOf(recipient).orElseThrow(() -> new IllegalArgumentException(
			LethenonMessages.getString("lethenon.contact.refused.address",
				"only an address that names its network and carries a checksum can be saved",
				locale)));
		contactFor(recipient).ifPresent(known -> {
			throw new IllegalArgumentException(
				LethenonMessages.format("lethenon.contact.refused.address.known",
					"this address is already saved as {0}", locale, known.name()));
		});
		if (contactsOn(NetworkKind.of(network.hint())).stream()
			.anyMatch(known -> known.name().equalsIgnoreCase(called)))
		{
			throw new IllegalArgumentException(
				LethenonMessages.format("lethenon.contact.refused.name.taken",
					"another recipient on this network is already called {0}", locale, called));
		}
		Contact contact = new Contact(null, called, network, written(recipient, network));
		PluginEntry entry = entryFor(contact);
		target.add(entry);
		return new Contact(entry.getId(), called, network, contact.address());
	}

	/**
	 * The line the host shows before the vault leaves in a KeePass file: a list of recipients says
	 * whom the wallets of this vault pay, which the chain does not say of a published address
	 *
	 * @param export
	 *            what leaves the vault
	 * @param locale
	 *            the language of the line
	 * @return the line, or empty for a vault without recipients and for an attachment, since the
	 *         book keeps nothing in one
	 */
	Optional<String> exportNotice(final VaultExport export, final Locale locale)
	{
		return export == VaultExport.ATTACHMENT || !isAvailable()
			? Optional.empty()
			: noticeFor(access.entries(), locale);
	}

	/**
	 * The line before chosen entries leave the vault, about those of them that still name an
	 * address in the file
	 *
	 * @param export
	 *            what leaves the vault
	 * @param exported
	 *            the chosen recipients as they are written to the file
	 * @param locale
	 *            the language of the line
	 * @return the line, or empty when the file names no recipient's address
	 */
	Optional<String> exportNotice(final VaultExport export, final List<PluginEntry> exported,
		final Locale locale)
	{
		return export == VaultExport.SELECTED_ENTRIES
			? noticeFor(exported, locale)
			: exportNotice(export, locale);
	}

	private static Optional<String> noticeFor(final List<PluginEntry> entries, final Locale locale)
	{
		long recipients = entries.stream()
			.filter(entry -> entry.getProperty(WalletEntry.ADDRESS).isPresent()).count();
		return recipients == 0
			? Optional.empty()
			: Optional.of(LethenonMessages.format("lethenon.export.contacts",
				"The file names {0,choice,1#1 recipient|1<{0,number,integer} recipients} of your lethenon address book: whoever can open it sees whom you pay.",
				locale, recipients));
	}

	/**
	 * Reads a published address for a network
	 *
	 * @param recipient
	 *            the recipient as typed
	 * @param network
	 *            the network it has to belong to
	 * @return the address, or empty when the text is none of this network
	 */
	static Optional<PublishedAddress> published(final String recipient, final WalletNetwork network)
	{
		try
		{
			return Optional.of(AddressText.published(recipient, chainOf(network)));
		}
		catch (final IllegalArgumentException notTaken)
		{
			return Optional.empty();
		}
	}

	/**
	 * An address of this network as lethenon writes it, whatever spaces or capitals it came with
	 */
	private static String written(final String address, final WalletNetwork network)
	{
		return AddressText.of(published(address, network).orElseThrow(), chainOf(network));
	}

	private static String chainOf(final WalletNetwork network)
	{
		return NetworkKind.of(network.hint()).chainIdentifier().orElseThrow();
	}

	private Stream<Contact> contacts()
	{
		return isAvailable()
			? access.entries().stream().map(AddressBook::read).flatMap(Optional::stream)
			: Stream.empty();
	}

	private static Optional<Contact> read(final PluginEntry entry)
	{
		String name = new String(entry.getTitle()).strip();
		String address = valueOf(entry, WalletEntry.ADDRESS);
		return !name.isEmpty() && FORMAT_VERSION.equals(valueOf(entry, CONTACT))
			? networkOf(address)
				.filter(network -> network.hint().equals(valueOf(entry, WalletEntry.NETWORK))).map(
					network -> new Contact(entry.getId(), name, network, written(address, network)))
			: Optional.empty();
	}

	private static String valueOf(final PluginEntry entry, final String property)
	{
		return entry.getProperty(property).map(EntryProperty::value).orElse("");
	}

	private static PluginEntry entryFor(final Contact contact)
	{
		PluginEntry entry = new PluginEntry();
		entry.setTitle(contact.name().toCharArray());
		entry.setProperty(new EntryProperty(CONTACT, FORMAT_VERSION, false));
		entry.setProperty(new EntryProperty(WalletEntry.NETWORK, contact.network().hint(), false));
		entry.setProperty(new EntryProperty(WalletEntry.ADDRESS, contact.address(), false));
		return entry;
	}

	private VaultAccess requireAccess()
	{
		VaultAccess current = access;
		if (current == null)
		{
			throw new VaultAccessRefusedException(
				"no vault access: the host has not connected the lethenon plugin");
		}
		return current;
	}
}
