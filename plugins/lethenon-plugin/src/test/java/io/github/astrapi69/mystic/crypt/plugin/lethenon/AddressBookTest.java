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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;

/**
 * The address book of a vault (#1281): what it saves and what it refuses, whom it offers to which
 * wallet, and what it says before the vault leaves in a KeePass file
 */
class AddressBookTest
{

	private InMemoryVaultAccess access;

	private AddressBook book;

	@BeforeEach
	void aBookOfAnOpenVault()
	{
		access = new InMemoryVaultAccess(AddressBook.CONTACT);
		book = new AddressBook();
		book.connect(access);
	}

	private static String addressOn(final String chainIdentifier)
	{
		return AddressText.of(Wallet.create().address(), chainIdentifier);
	}

	/** An entry of the vault as the book writes it, or as somebody changed it by hand */
	private static PluginEntry entry(final String name, final String version, final String network,
		final String address)
	{
		PluginEntry entry = new PluginEntry();
		entry.setTitle(name.toCharArray());
		entry.setProperty(new EntryProperty(AddressBook.CONTACT, version, false));
		entry.setProperty(new EntryProperty(WalletEntry.NETWORK, network, false));
		entry.setProperty(new EntryProperty(WalletEntry.ADDRESS, address, false));
		return entry;
	}

	@Test
	@DisplayName("a saved recipient is an entry of the vault with the name as its title, the network and the address")
	void save_addsAnEntryOfTheVault()
	{
		String address = addressOn(Chain.TEST_IDENTIFIER);

		Contact saved = book.save("  Anna  ", "  " + address.toUpperCase(Locale.ROOT) + " ",
			Locale.ENGLISH);

		PluginEntry entry = access.stored.getFirst();
		assertEquals("Anna", new String(entry.getTitle()));
		assertEquals(Map.of("lethenon.contact", "1", "lethenon.network", "testnet",
			"lethenon.address", address), InMemoryVaultAccess.valuesOf(entry));
		assertEquals(new Contact(entry.getId(), "Anna", WalletNetwork.TESTNET, address), saved);
		assertEquals(List.of(saved), book.contactsOn(NetworkKind.TEST));
	}

	@Test
	@DisplayName("a recipient of the main network is saved as one, whichever wallet is open")
	void save_takesTheNetworkFromTheAddress()
	{
		Contact saved = book.save("Anna", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);

		assertEquals(WalletNetwork.MAINNET, saved.network());
		assertEquals(List.of(saved), book.contactsOn(NetworkKind.MAIN));
	}

	static Stream<Arguments> whatIsNoAddressToSave()
	{
		Wallet payee = Wallet.create();
		String address = AddressText.of(payee.address(), Chain.TEST_IDENTIFIER);
		return Stream.of(argumentSet("nothing", ""), argumentSet("a word", "somebody"),
			argumentSet("an account of the test network",
				AddressText.ofAccount(payee.spendKey(SignatureSuite.ED25519),
					Chain.TEST_IDENTIFIER)),
			argumentSet("an address in the older form, which carries no checksum",
				payee.address().toText()),
			argumentSet("an address cut short by one character",
				address.substring(0, address.length() - 1)),
			argumentSet("an address with one wrong character", swapped(address)));
	}

	/** The address with its last character replaced, which its checksum notices */
	private static String swapped(final String address)
	{
		return address.substring(0, address.length() - 1) + (address.endsWith("0") ? '1' : '0');
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("whatIsNoAddressToSave")
	@DisplayName("only an address that names its network and carries a checksum is saved")
	void save_refusesWhatIsNoCompleteAddress(final String recipient)
	{
		assertFalse(book.takes(recipient));

		IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
			() -> book.save("Anna", recipient, Locale.ENGLISH));

		assertEquals("only an address that names its network and carries a checksum can be saved",
			refused.getMessage());
		assertTrue(access.stored.isEmpty());
	}

	@Test
	@DisplayName("a recipient without a name is not saved")
	void save_refusesAnEmptyName()
	{
		IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
			() -> book.save("  ", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH));

		assertEquals("it needs a name", refused.getMessage());
		assertTrue(access.stored.isEmpty());
	}

	@Test
	@DisplayName("an address is saved once, and the refusal names whose it is")
	void save_refusesAnAddressItKnows()
	{
		String address = addressOn(Chain.TEST_IDENTIFIER);
		assertTrue(book.takes(address));
		book.save("Anna", address, Locale.ENGLISH);

		assertFalse(book.takes(address));
		IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
			() -> book.save("Berta", address, Locale.ENGLISH));

		assertEquals("this address is already saved as Anna", refused.getMessage());
		assertEquals(1, access.stored.size());
	}

	@Test
	@DisplayName("two recipients of one network have two names, whatever their capitals; the other network may use the name again")
	void save_refusesANameTheNetworkHas()
	{
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);

		IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
			() -> book.save("ANNA", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH));
		assertEquals("another recipient on this network is already called ANNA",
			refused.getMessage());

		book.save("Anna", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);
		assertEquals(2, access.stored.size());
	}

	@Test
	@DisplayName("a vault that cannot be written refuses, and a book no host connected does")
	void save_needsAVaultItCanWrite()
	{
		access.readOnly = true;
		assertThrows(VaultAccessRefusedException.class,
			() -> book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH));

		AddressBook unconnected = new AddressBook();
		assertFalse(unconnected.isAvailable());
		assertFalse(unconnected.takes(addressOn(Chain.TEST_IDENTIFIER)));
		assertThrows(VaultAccessRefusedException.class,
			() -> unconnected.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH));
	}

	@Test
	@DisplayName("the recipients of a network are listed by name, and those of the other network are not")
	void contactsOn_listsTheNetworkByName()
	{
		book.save("berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Clara", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);

		assertEquals(List.of("Anna", "berta"), namesOn(NetworkKind.TEST));
		assertEquals(List.of("Clara"), namesOn(NetworkKind.MAIN));
	}

	private List<String> namesOn(final NetworkKind network)
	{
		return book.contactsOn(network).stream().map(Contact::name).toList();
	}

	@Test
	@DisplayName("a wallet whose network nobody knows is offered no recipient")
	void contactsOn_offersNobodyOnAnUnknownNetwork()
	{
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Clara", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);

		assertEquals(List.of(), book.contactsOn(NetworkKind.UNKNOWN));
	}

	static Stream<Arguments> entriesNobodyIsOffered()
	{
		String address = addressOn(Chain.TEST_IDENTIFIER);
		return Stream.of(
			argumentSet("an address of the main network under the test network",
				entry("Anna", "1", "testnet", addressOn(Chain.IDENTIFIER))),
			argumentSet("a network this plugin does not know",
				entry("Anna", "1", "moonnet", address)),
			argumentSet("no network", entry("Anna", "1", "", address)),
			argumentSet("one wrong character in the address",
				entry("Anna", "1", "testnet", swapped(address))),
			argumentSet("the older form of the address, without a checksum",
				entry("Anna", "1", "testnet", Wallet.create().address().toText())),
			argumentSet("a later version of the entry", entry("Anna", "2", "testnet", address)));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("entriesNobodyIsOffered")
	@DisplayName("an entry somebody changed by hand is offered only when it is still whole")
	void contactsOn_offersNoEntryThatIsNotWhole(final PluginEntry entry)
	{
		access.add(entry);

		assertEquals(List.of(), book.contactsOn(NetworkKind.TEST));
		assertEquals(List.of(), book.contactsOn(NetworkKind.MAIN));
		assertEquals(Optional.empty(),
			book.contactFor(entry.getProperty(WalletEntry.ADDRESS).orElseThrow().value()));
	}

	@Test
	@DisplayName("a name changed and an entry deleted in the vault count at once")
	void theBook_readsTheVaultAnew()
	{
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		PluginEntry entry = access.entries().getFirst();
		entry.setTitle("Anna Maria".toCharArray());
		access.change(entry);

		assertEquals("Anna Maria", book.contactFor(anna.address()).orElseThrow().name());

		access.remove(anna.id());
		assertEquals(Optional.empty(), book.contactFor(anna.address()));
	}

	@Test
	@DisplayName("spaces around a title in the vault are no part of the name, and an entry without a name is nobody to choose")
	void theName_isTheTitleWithoutTheSpacesAroundIt()
	{
		access.add(entry(" Anna ", "1", "testnet", addressOn(Chain.TEST_IDENTIFIER)));
		access.add(entry("  ", "1", "testnet", addressOn(Chain.TEST_IDENTIFIER)));

		assertEquals(List.of("Anna"), namesOn(NetworkKind.TEST));
		assertThrows(IllegalArgumentException.class,
			() -> book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH));
	}

	@Test
	@DisplayName("a recipient is recognised by its address in every form lethenon reads, and an account is nobody's")
	void contactFor_recognisesTheAddress()
	{
		Wallet payee = Wallet.create();
		Contact anna = book.save("Anna", AddressText.of(payee.address(), Chain.TEST_IDENTIFIER),
			Locale.ENGLISH);

		assertEquals(Optional.of(anna), book.contactFor(" " + anna.address() + " "));
		assertEquals(Optional.of(anna), book.contactFor(payee.address().toText()));
		assertEquals(Optional.empty(), book.contactFor(addressOn(Chain.TEST_IDENTIFIER)));
		assertEquals(Optional.empty(),
			book.contactFor(AddressText.of(payee.address(), Chain.IDENTIFIER)),
			"the same keys on the other network are another recipient");
		assertEquals(Optional.empty(),
			book.contactFor(payee.spendKey(SignatureSuite.ED25519).toString()));
		assertEquals(Optional.empty(), book.contactFor(""));
	}

	@Test
	@DisplayName("a locked vault names nobody")
	void aLockedVault_namesNobody()
	{
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		access.available = false;

		assertFalse(book.isAvailable());
		assertEquals(List.of(), book.contactsOn(NetworkKind.TEST));
		assertEquals(Optional.empty(), book.contactFor(anna.address()));
		assertEquals(Optional.empty(), book.exportNotice(VaultExport.DATABASE, Locale.ENGLISH));
	}

	static Stream<Arguments> recipientsInTheVault()
	{
		return Stream.of(argumentSet("none", 0, Optional.empty(), Optional.empty()), argumentSet(
			"one", 1,
			Optional.of(
				"The file names 1 recipient of your lethenon address book: whoever can open it sees whom you pay."),
			Optional.of(
				"Die Datei nennt 1 Empfänger aus deinem lethenon-Adressbuch: Wer sie öffnen kann, sieht, wen du bezahlst.")),
			argumentSet("three", 3, Optional.of(
				"The file names 3 recipients of your lethenon address book: whoever can open it sees whom you pay."),
				Optional.of(
					"Die Datei nennt 3 Empfänger aus deinem lethenon-Adressbuch: Wer sie öffnen kann, sieht, wen du bezahlst.")));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("recipientsInTheVault")
	@DisplayName("the export of the vault says how many recipients the file names")
	void theExportOfTheVault_countsTheRecipients(final int recipients,
		final Optional<String> english, final Optional<String> german)
	{
		for (int index = 0; index < recipients; index++)
		{
			book.save("recipient " + index,
				addressOn(index % 2 == 0 ? Chain.TEST_IDENTIFIER : Chain.IDENTIFIER),
				Locale.ENGLISH);
		}

		assertEquals(english, book.exportNotice(VaultExport.DATABASE, Locale.ENGLISH));
		assertEquals(german, book.exportNotice(VaultExport.DATABASE, Locale.GERMAN));
	}

	@Test
	@DisplayName("a recipient whose address was damaged by hand is in the file all the same and counts")
	void theExportOfTheVault_countsADamagedRecipient()
	{
		access.add(entry("Anna", "1", "testnet", swapped(addressOn(Chain.TEST_IDENTIFIER))));

		assertTrue(book.exportNotice(VaultExport.DATABASE, Locale.ENGLISH).orElseThrow()
			.startsWith("The file names 1 recipient "));
	}

	@Test
	@DisplayName("the export of chosen entries counts those whose address goes into the file, not the others of the vault")
	void theExportOfChosenEntries_countsTheChosen()
	{
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		PluginEntry whole = access.entries().getFirst();
		PluginEntry titleOnly = new PluginEntry();
		titleOnly.setTitle("Berta".toCharArray());

		assertTrue(book
			.exportNotice(VaultExport.SELECTED_ENTRIES, List.of(whole, titleOnly), Locale.ENGLISH)
			.orElseThrow().startsWith("The file names 1 recipient "));
		assertEquals(Optional.empty(),
			book.exportNotice(VaultExport.SELECTED_ENTRIES, List.of(titleOnly), Locale.ENGLISH));
	}

	@Test
	@DisplayName("a saved attachment gets no line, since the book keeps nothing in one")
	void aSavedAttachment_getsNoLine()
	{
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);

		assertEquals(Optional.empty(), book.exportNotice(VaultExport.ATTACHMENT, Locale.ENGLISH));
		assertEquals(Optional.empty(),
			book.exportNotice(VaultExport.ATTACHMENT, access.entries(), Locale.ENGLISH));
	}

	@ParameterizedTest
	@EnumSource(WalletNetwork.class)
	@DisplayName("the plugin declares the recipients beside the wallets, and its access fills the one book")
	void theContribution_connectsTheOneBook(final WalletNetwork network)
	{
		LethenonContactsContribution contribution = new LethenonContactsContribution();
		assertEquals("lethenon.contact", contribution.getEntryMarker());
		try
		{
			contribution.connect(access);
			Contact saved = AddressBook.current().save("Anna",
				addressOn(
					network == WalletNetwork.MAINNET ? Chain.IDENTIFIER : Chain.TEST_IDENTIFIER),
				Locale.ENGLISH);

			assertEquals(network, saved.network());
			assertTrue(contribution.exportNotice(VaultExport.DATABASE).isPresent());
			assertTrue(contribution.exportNotice(VaultExport.SELECTED_ENTRIES, access.entries())
				.isPresent());
		}
		finally
		{
			contribution.connect(null);
		}
	}
}
