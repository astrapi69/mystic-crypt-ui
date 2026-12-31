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

import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.component;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.shows;
import static io.github.astrapi69.mystic.crypt.plugin.lethenon.Windows.textOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import java.awt.Component;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.AddressText;
import io.github.astrapi69.lethenon.Chain;
import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The address book in the send window (#1281): the saved recipients of the wallet's network are
 * offered, the address of the chosen one is filled in and named, and an address is saved from there
 */
class AddressBookInTheSendWindowTest
{

	@TempDir
	Path configuration;

	private LethenonVault vault;

	private InMemoryVaultAccess contacts;

	private AddressBook book;

	/** What the window was asked to name, the network with each address */
	private final List<String> asked = new ArrayList<>();

	@BeforeEach
	void aVaultWithAWalletAndABook() throws Exception
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configuration.toString());
		vault = new LethenonVault();
		vault.connect(new InMemoryVaultAccess());
		contacts = new InMemoryVaultAccess(AddressBook.CONTACT);
		book = new AddressBook();
		book.connect(contacts);
	}

	@AfterEach
	void releaseTheConfiguration()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private void chooseAWalletOn(final WalletNetwork network) throws Exception
	{
		UUID restored = vault.restore(Wallet.create().phrase().toCharArray(),
			ThrowawayPasswords.next(), network);
		vault.choose(vault.wallets().stream().filter(wallet -> wallet.id().equals(restored))
			.findFirst().orElseThrow());
	}

	private LethenonSendPanel window(final String name)
	{
		return window(name, Locale.ENGLISH);
	}

	/** The window, whose question for a name is answered with the given one */
	private LethenonSendPanel window(final String name, final Locale locale)
	{
		return window(name, locale, Runnable::run);
	}

	/** The window that does what follows a change of the wallet when the test runs it */
	private LethenonSendPanel window(final String name, final Locale locale, final Executor ui)
	{
		LethenonSendPanel panel = new LethenonSendPanel(ChainConversionConsent.ASK, vault, book,
			SendConfirmation.ASK, locale, ui);
		panel.askTheNameWith((parent, address, network, language) -> {
			asked.add(network + " " + address);
			return Optional.ofNullable(name);
		});
		new JInternalFrame().add(panel);
		panel.addNotify();
		return panel;
	}

	private static String addressOn(final String chainIdentifier)
	{
		return AddressText.of(Wallet.create().address(), chainIdentifier);
	}

	@SuppressWarnings("unchecked")
	private static JComboBox<Contact> list(final LethenonSendPanel window)
	{
		return component(window, "cbxContact", JComboBox.class);
	}

	private static List<String> offered(final LethenonSendPanel window)
	{
		JComboBox<Contact> list = list(window);
		return IntStream.range(0, list.getItemCount()).mapToObj(list::getItemAt).map(Contact::name)
			.toList();
	}

	private static void type(final LethenonSendPanel window, final String recipient)
	{
		component(window, "txtRecipient", JTextComponent.class).setText(recipient);
	}

	/** Opens the list as a click does, without a screen */
	private static void open(final LethenonSendPanel window)
	{
		JComboBox<Contact> list = list(window);
		for (PopupMenuListener listener : list.getPopupMenuListeners())
		{
			listener.popupMenuWillBecomeVisible(new PopupMenuEvent(list));
		}
	}

	@Test
	@DisplayName("choosing a recipient fills in the whole address, and the line under it names whose it is")
	void choosingARecipient_fillsInTheAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);

		list(window).setSelectedItem(anna);

		assertEquals(anna.address(), textOf(window, "txtRecipient"));
		assertEquals(anna.address(), window.getModelObject().getRecipient());
		assertEquals(anna, window.getModelObject().getContact());
		assertEquals("saved as Anna: an address (paid privately)",
			textOf(window, "lblRecipientKind"));
	}

	@Test
	@DisplayName("a wallet is offered the recipients of its own network alone, and those of the other when the wallet changes")
	void theList_followsTheWalletsNetwork() throws Exception
	{
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Clara", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window(null);
		assertEquals(List.of("", "Anna"), offered(window));

		chooseAWalletOn(WalletNetwork.MAINNET);

		assertEquals(List.of("", "Clara"), offered(window));
	}

	@Test
	@DisplayName("a chosen recipient stays in the field when the wallet changes, but is not among the offered ones any more")
	void aChangedWallet_keepsWhatTheFieldHolds() throws Exception
	{
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Clara", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);

		chooseAWalletOn(WalletNetwork.MAINNET);

		assertEquals(anna.address(), textOf(window, "txtRecipient"));
		assertEquals(Contact.NOBODY, list(window).getSelectedItem());
		assertEquals(Contact.NOBODY, window.getModelObject().getContact());
	}

	@Test
	@DisplayName("without a wallet of the vault the network is unknown and nobody is offered; a typed address is named all the same")
	void withoutAWallet_nobodyIsOffered()
	{
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);

		assertFalse(shows(window, "cbxContact"));
		type(window, anna.address());

		assertTrue(textOf(window, "lblRecipientKind").startsWith("saved as Anna: "));
	}

	@Test
	@DisplayName("an empty book shows no list, and without an open vault there is no button to save either")
	void anEmptyBook_showsNoList() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window(null);
		assertFalse(shows(window, "cbxContact"));
		assertTrue(shows(window, "btnSaveRecipient"));

		contacts.available = false;

		assertFalse(shows(window(null), "btnSaveRecipient"));
	}

	@Test
	@DisplayName("typing or pasting a saved address chooses its recipient, and changing it by one character chooses nobody")
	void aTypedAddress_choosesItsRecipient() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);

		type(window, " " + anna.address());
		assertEquals(anna, list(window).getSelectedItem());

		type(window, anna.address().substring(1));

		assertEquals(Contact.NOBODY, list(window).getSelectedItem());
		assertEquals(anna.address().substring(1), textOf(window, "txtRecipient"),
			"what is typed stays");
		assertFalse(textOf(window, "lblRecipientKind").contains("Anna"));
	}

	@Test
	@DisplayName("another address pasted over a chosen recipient is nobody's: neither the list nor the line names the recipient any more")
	void anotherAddress_takesTheNameAway() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		String stranger = addressOn(Chain.TEST_IDENTIFIER);

		component(window, "txtRecipient", JTextComponent.class).selectAll();
		Windows.paste(window, "txtRecipient", stranger);

		assertEquals(stranger, textOf(window, "txtRecipient"));
		assertEquals(stranger, window.getModelObject().getRecipient());
		assertEquals(Contact.NOBODY, list(window).getSelectedItem());
		assertEquals(Contact.NOBODY, window.getModelObject().getContact());
		assertEquals("an address (paid privately)", textOf(window, "lblRecipientKind"));
	}

	@Test
	@DisplayName("a letter typed in the list chooses the recipient whose name begins with it")
	void aLetterTypedInTheList_choosesTheNameThatBeginsWithIt() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		for (String name : List.of("Anna", "Berta", "Clara", "Dora"))
		{
			book.save(name, addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		}
		LethenonSendPanel window = window(null);

		for (String name : List.of("Clara", "Dora", "Anna"))
		{
			assertTrue(list(window).selectWithKeyChar(name.toLowerCase(Locale.ROOT).charAt(0)));
			assertEquals(name, window.getModelObject().getContact().name());
			assertTrue(textOf(window, "lblRecipientKind").startsWith("saved as " + name + ": "));
		}
	}

	@Test
	@DisplayName("going back to nobody empties the field when somebody is named, chosen or pasted, and leaves an address nobody is named for")
	void choosingNobody_emptiesOnlyASavedAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);

		list(window).setSelectedItem(Contact.NOBODY);
		assertEquals("", textOf(window, "txtRecipient"));

		type(window, anna.address());
		list(window).setSelectedItem(Contact.NOBODY);
		assertEquals("", textOf(window, "txtRecipient"));

		String stranger = addressOn(Chain.TEST_IDENTIFIER);
		type(window, stranger);
		list(window).setSelectedIndex(0);
		assertEquals(stranger, textOf(window, "txtRecipient"));
	}

	@Test
	@DisplayName("the button saves the typed address under the name the person gives, and the list shows it as chosen")
	void savingARecipient_offersItAtOnce() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		String address = addressOn(Chain.TEST_IDENTIFIER);
		LethenonSendPanel window = window("Anna");
		AbstractButton save = component(window, "btnSaveRecipient", AbstractButton.class);
		type(window, address);
		assertTrue(save.isEnabled());

		save.doClick();

		assertEquals(List.of("TESTNET " + address), asked);
		assertEquals("Anna", new String(contacts.stored.getFirst().getTitle()));
		assertEquals(List.of("", "Anna"), offered(window));
		assertEquals("Anna", ((Contact)list(window).getSelectedItem()).name());
		assertTrue(shows(window, "cbxContact"));
		assertEquals(address, textOf(window, "txtRecipient"));
		assertEquals("Anna is in your address book now. Save the vault to keep it there",
			textOf(window, "lblResult"));
		assertFalse(save.isEnabled(), "the address is saved already");
	}

	@Test
	@DisplayName("cancelling the question saves nothing and says nothing")
	void cancellingTheQuestion_savesNothing() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window(null);
		type(window, addressOn(Chain.TEST_IDENTIFIER));

		component(window, "btnSaveRecipient", AbstractButton.class).doClick();

		assertEquals(1, asked.size());
		assertTrue(contacts.stored.isEmpty());
		assertEquals(" ", textOf(window, "lblResult"));
	}

	@Test
	@DisplayName("a refused name and a vault that cannot be written are told with their reason")
	void aRefusedSave_isToldWithItsReason() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel nameless = window(" ");
		type(nameless, addressOn(Chain.TEST_IDENTIFIER));
		component(nameless, "btnSaveRecipient", AbstractButton.class).doClick();
		assertEquals("the recipient was not saved: it needs a name", textOf(nameless, "lblResult"));

		contacts.readOnly = true;
		LethenonSendPanel named = window("Anna");
		type(named, addressOn(Chain.TEST_IDENTIFIER));
		component(named, "btnSaveRecipient", AbstractButton.class).doClick();
		assertEquals("the recipient was not saved: the vault is read-only",
			textOf(named, "lblResult"));
	}

	@Test
	@DisplayName("an account and an address without a checksum cannot be saved: the button stays off")
	void whatHasNoChecksum_cannotBeSaved() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window("Anna");
		AbstractButton save = component(window, "btnSaveRecipient", AbstractButton.class);
		assertFalse(save.isEnabled(), "nothing is typed");

		type(window, AddressText.ofAccount(Wallet.create().spendKey(SignatureSuite.ED25519),
			Chain.TEST_IDENTIFIER));
		assertFalse(save.isEnabled());
		type(window, Wallet.create().address().toText());
		assertFalse(save.isEnabled());
	}

	@Test
	@DisplayName("the list is read again when it opens: an entry added or renamed in the vault shows")
	void openingTheList_readsTheVaultAgain() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		rename(anna, "Zoe");
		book.save("Berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		assertEquals(List.of("", "Anna"), offered(window));

		open(window);

		assertEquals(List.of("", "Berta", "Zoe"), offered(window));
		assertEquals(Contact.NOBODY, list(window).getSelectedItem());
	}

	@Test
	@DisplayName("a list whose last recipient was deleted opens before it is taken away, since Swing cannot open one that is gone")
	void aListThatHasBecomeEmpty_isTakenAwayOnceItHasOpened() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		List<Runnable> later = new ArrayList<>();
		LethenonSendPanel window = window(null, Locale.ENGLISH, later::add);
		contacts.remove(anna.id());

		open(window);
		assertTrue(shows(window, "cbxContact"));

		later.forEach(Runnable::run);
		assertFalse(shows(window, "cbxContact"));
	}

	/** Gives an entry of the vault another value, as the edit dialog of the entry does */
	private void changeInTheVault(final Contact contact, final Consumer<PluginEntry> change)
	{
		PluginEntry entry = contacts.entries().stream()
			.filter(stored -> stored.getId().equals(contact.id())).findFirst().orElseThrow();
		change.accept(entry);
		contacts.change(entry);
	}

	private void rename(final Contact contact, final String name)
	{
		changeInTheVault(contact, entry -> entry.setTitle(name.toCharArray()));
	}

	private String giveAnotherAddress(final Contact contact)
	{
		String other = addressOn(Chain.TEST_IDENTIFIER);
		changeInTheVault(contact,
			entry -> entry.setProperty(new EntryProperty(WalletEntry.ADDRESS, other, false)));
		return other;
	}

	private static void comeBackToTheFront(final LethenonSendPanel window)
	{
		Windows.anotherWasInFrontOf(
			(JInternalFrame)SwingUtilities.getAncestorOfClass(JInternalFrame.class, window));
	}

	static Stream<Arguments> whenTheWindowReadsTheVaultAgain()
	{
		return Stream.of(
			argumentSet("the list is opened",
				(Consumer<LethenonSendPanel>)AddressBookInTheSendWindowTest::open),
			argumentSet("the window comes back to the front",
				(Consumer<LethenonSendPanel>)AddressBookInTheSendWindowTest::comeBackToTheFront),
			argumentSet("the window was minimised and is restored",
				(Consumer<LethenonSendPanel>)window -> {
					window.removeNotify();
					window.addNotify();
				}),
			argumentSet("\"Send\" is clicked", (Consumer<LethenonSendPanel>)window -> {
				window.askThePasswordWith((parent, purpose) -> {
					throw new AssertionError("the password was asked for an outdated recipient");
				});
				window.onSend();
				assertTrue(textOf(window, "lblResult").startsWith("the transfer was not signed: "));
				assertTrue(textOf(window, "lblResult").endsWith(": choose the recipient again"));
			}));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("whenTheWindowReadsTheVaultAgain")
	@DisplayName("a chosen recipient whose address changed in the vault is not paid at the old one: the field is emptied and the line says why")
	void anAddressChangedInTheVault_emptiesTheField(final Consumer<LethenonSendPanel> occasion)
		throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		String other = giveAnotherAddress(anna);

		occasion.accept(window);

		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals("", window.getModelObject().getRecipient());
		assertEquals(Contact.NOBODY, window.getModelObject().getContact());
		assertEquals(
			"Anna has another address in your address book now: choose the recipient again",
			textOf(window, "lblRecipientKind"));
		assertEquals(other, list(window).getItemAt(1).address());

		list(window).setSelectedIndex(1);
		assertEquals(other, textOf(window, "txtRecipient"));
		assertEquals("saved as Anna: an address (paid privately)",
			textOf(window, "lblRecipientKind"));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("whenTheWindowReadsTheVaultAgain")
	@DisplayName("a chosen recipient whose entry is deleted in the vault is not paid any more, and the list goes with the last one")
	void aDeletedEntry_emptiesTheField(final Consumer<LethenonSendPanel> occasion) throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		contacts.remove(anna.id());

		occasion.accept(window);

		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals("Anna is no longer in your address book: choose the recipient again",
			textOf(window, "lblRecipientKind"));
		assertFalse(shows(window, "cbxContact"));
	}

	@ParameterizedTest(name = "{argumentSetName}")
	@MethodSource("whenTheWindowReadsTheVaultAgain")
	@DisplayName("a chosen recipient who has another name in the vault by now has to be chosen again: two entries may have swapped their names")
	void aRenamedEntry_emptiesTheField(final Consumer<LethenonSendPanel> occasion) throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		Contact berta = book.save("Berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		rename(anna, "Berta");
		rename(berta, "Anna");

		occasion.accept(window);

		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals(Contact.NOBODY, window.getModelObject().getContact());
		assertEquals("Anna is called Berta in your address book now: choose the recipient again",
			textOf(window, "lblRecipientKind"));

		list(window).setSelectedIndex(1);
		assertEquals(berta.address(), textOf(window, "txtRecipient"));
		assertEquals("saved as Anna: an address (paid privately)",
			textOf(window, "lblRecipientKind"));
	}

	/**
	 * Gives the recipient the window names another address in the vault and clicks "Send", without
	 * the window having come back to the front
	 */
	private void assertIsNotPaidAtTheOldAddress(final LethenonSendPanel window)
	{
		Contact named = window.getModelObject().getContact();
		assertEquals("Anna", named.name());
		window.askThePasswordWith((parent, purpose) -> {
			throw new AssertionError("the password was asked for an outdated recipient");
		});
		giveAnotherAddress(named);

		window.onSend();

		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals(
			"the transfer was not signed: "
				+ "Anna has another address in your address book now: choose the recipient again",
			textOf(window, "lblResult"));
	}

	@Test
	@DisplayName("a recipient saved from this window is not paid at that address once the entry has another one")
	void aRecipientSavedHere_isNotPaidAtAnOldAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window("Anna");
		type(window, addressOn(Chain.TEST_IDENTIFIER));
		component(window, "btnSaveRecipient", AbstractButton.class).doClick();

		assertIsNotPaidAtTheOldAddress(window);
	}

	@Test
	@DisplayName("a recipient named for a pasted address is not paid at it once the entry has another one")
	void aPastedRecipient_isNotPaidAtAnOldAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		Windows.paste(window, "txtRecipient", anna.address());

		assertIsNotPaidAtTheOldAddress(window);
	}

	@Test
	@DisplayName("a chosen recipient whose address was touched without changing it is not paid at it once the entry has another one")
	void aChosenRecipientWithASpaceTyped_isNotPaidAtAnOldAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		type(window, anna.address() + " ");

		assertIsNotPaidAtTheOldAddress(window);
	}

	@Test
	@DisplayName("a recipient chosen with the keys, from a list that was not opened again, is not filled in with another address than the list showed")
	void choosingFromAnOldList_fillsInNoOtherAddress() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		String other = giveAnotherAddress(anna);

		list(window).setSelectedIndex(1);
		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals(
			"Anna has another address in your address book now: choose the recipient again",
			textOf(window, "lblRecipientKind"));

		list(window).setSelectedIndex(1);
		assertEquals(other, textOf(window, "txtRecipient"));
	}

	@Test
	@DisplayName("typing reads the vault again as well: a list whose last recipient was deleted goes")
	void typing_readsTheVaultAgain() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		contacts.remove(anna.id());

		type(window, addressOn(Chain.TEST_IDENTIFIER));

		assertFalse(shows(window, "cbxContact"));
	}

	@Test
	@DisplayName("choosing somebody who was deleted meanwhile pays nobody, also not whom the field held before")
	void choosingADeletedRecipient_paysNobody() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		Contact berta = book.save("Berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedIndex(1);
		contacts.remove(berta.id());

		list(window).setSelectedIndex(2);

		assertEquals("", textOf(window, "txtRecipient"));
		assertEquals("Berta is no longer in your address book: choose the recipient again",
			textOf(window, "lblRecipientKind"));
		assertEquals(List.of("", "Anna"), offered(window));
	}

	@Test
	@DisplayName("the address of somebody saved since the list was read is recognised in the list as well as in the line")
	void aTypedAddress_choosesSomebodySavedMeanwhile() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		LethenonSendPanel window = window(null);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);

		type(window, anna.address());

		assertEquals(anna, list(window).getSelectedItem());
		assertTrue(shows(window, "cbxContact"));
	}

	@Test
	@DisplayName("an address nobody is named for stays in the field, whatever changes in the vault")
	void anAddressOfNobody_stays() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		String stranger = addressOn(Chain.TEST_IDENTIFIER);
		type(window, stranger);
		giveAnotherAddress(anna);

		comeBackToTheFront(window);
		assertEquals(stranger, textOf(window, "txtRecipient"));
		assertEquals("an address (paid privately)", textOf(window, "lblRecipientKind"));

		contacts.remove(anna.id());
		vault.vaultClosing();
		contacts.available = false;
		comeBackToTheFront(window);
		assertEquals(stranger, textOf(window, "txtRecipient"));
	}

	@Test
	@DisplayName("the reason goes as soon as something else is typed")
	void theReason_goesWithTheNextRecipient() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);
		list(window).setSelectedItem(anna);
		giveAnotherAddress(anna);
		comeBackToTheFront(window);

		type(window, addressOn(Chain.TEST_IDENTIFIER));
		assertEquals("an address (paid privately)", textOf(window, "lblRecipientKind"));
		type(window, "");
		assertEquals(" ", textOf(window, "lblRecipientKind"));
	}

	@Test
	@DisplayName("of two entries with one address the chosen one is named")
	void ofTwoEntriesWithOneAddress_theChosenOneIsNamed() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		Contact berta = book.save("Berta", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		changeInTheVault(berta, entry -> entry
			.setProperty(new EntryProperty(WalletEntry.ADDRESS, anna.address(), false)));
		LethenonSendPanel window = window(null);

		list(window).setSelectedIndex(2);

		assertEquals("Berta", window.getModelObject().getContact().name());
		assertEquals("saved as Berta: an address (paid privately)",
			textOf(window, "lblRecipientKind"));
	}

	@Test
	@DisplayName("a vault that closes takes every name along, and the addresses under them")
	void aClosingVault_takesTheNamesAlong() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		String address = addressOn(Chain.TEST_IDENTIFIER);
		List<Runnable> later = new ArrayList<>();
		LethenonSendPanel saving = window("Anna", Locale.ENGLISH, later::add);
		type(saving, address);
		component(saving, "btnSaveRecipient", AbstractButton.class).doClick();
		LethenonSendPanel chosen = window(null, Locale.ENGLISH, later::add);
		list(chosen).setSelectedIndex(1);
		LethenonSendPanel pasted = window(null, Locale.ENGLISH, later::add);
		type(pasted, address);

		vault.vaultClosing();
		contacts.available = false;
		later.forEach(Runnable::run);

		for (LethenonSendPanel window : List.of(saving, chosen, pasted))
		{
			assertEquals("", textOf(window, "txtRecipient"));
			assertEquals(" ", textOf(window, "lblRecipientKind"));
			assertEquals(" ", textOf(window, "lblResult"));
			assertEquals(List.of(""), offered(window));
			assertFalse(shows(window, "cbxContact"));
			assertFalse(shows(window, "btnSaveRecipient"));
		}
	}

	@Test
	@DisplayName("the list shows a recipient by name and the end of the address, and says what to do while nobody is chosen")
	void theList_tellsTwoOfOneNameApart() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		Contact anna = book.save("<html><b>Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);

		assertEquals("<html><b>Anna (" + LongValues.endOf(anna.address()) + ")",
			rendered(window, anna).getText());
		assertEquals(Boolean.TRUE, rendered(window, anna).getClientProperty("html.disable"),
			"the name of an entry is text, never markup");
		assertEquals("choose a saved recipient", rendered(window, Contact.NOBODY).getText());
		assertEquals("gespeicherten Empfänger wählen",
			rendered(window(null, Locale.GERMAN), Contact.NOBODY).getText());
	}

	private static JLabel rendered(final LethenonSendPanel window, final Contact contact)
	{
		Component shown = list(window).getRenderer()
			.getListCellRendererComponent(new JList<Contact>(), contact, 0, false, false);
		return (JLabel)shown;
	}

	@Test
	@DisplayName("a closed window follows the vault's wallet no longer")
	void aClosedWindow_followsTheWalletNoLonger() throws Exception
	{
		chooseAWalletOn(WalletNetwork.TESTNET);
		book.save("Anna", addressOn(Chain.TEST_IDENTIFIER), Locale.ENGLISH);
		book.save("Clara", addressOn(Chain.IDENTIFIER), Locale.ENGLISH);
		LethenonSendPanel window = window(null);

		window.removeNotify();
		chooseAWalletOn(WalletNetwork.MAINNET);

		assertEquals(List.of("", "Anna"), offered(window));
	}
}
