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

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.swing.listener.document.DocumentListenerAdapter;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * Whom the send window pays: the saved recipients of the wallet's network, the field for what the
 * recipient gave the person, a button that saves it, and the line that says what was recognised in
 * it (#1281, A3 of #804). Choosing a recipient fills in the address, and typing or pasting the
 * address of a saved recipient chooses it.
 * <p>
 * The entries of the book can be changed in the vault while the window is open. The row reads them
 * again whenever something is typed or chosen, when the list opens, when the window comes back to
 * the front and before a transfer is signed. An address the window named somebody for is taken out
 * of the field when the entry has another address or another name by then or is gone, however the
 * address came into the field, and the line says so: a transfer goes to whom the window named. An
 * address nobody was named for stays
 */
final class RecipientRow
{

	/** What the line under the recipient shows for an empty field; the row keeps its height */
	private static final String NOTHING_TYPED = " ";

	private final AddressBook book;

	private final LethenonVault vault;

	private final Locale locale;

	private final JMTextField txtRecipient;

	/** What the window says after a recipient was saved or was not */
	private final Consumer<String> status;

	/** Whom to ask for the name of a new recipient */
	private ContactNameQuestion nameQuestion = ContactNameQuestion.ASK;

	/** Says what the list is, and follows the vault's wallet while the window is on the screen */
	private final WalletFollowingLabel lblContact;

	private final JMComboBox<Contact, ComboBoxModel<Contact>> cbxContact = new JMComboBox<>(
		new DefaultComboBoxModel<>(new Contact[] { Contact.NOBODY }));

	private final JButton btnSaveRecipient;

	/** What was recognised in the field: an account or an address, and whose */
	private final JLabel lblRecipientKind = TextAsWritten.label(NOTHING_TYPED);

	/** Runs what follows a change of the wallet once the change is over */
	private final Executor ui;

	private final WindowWatch windowWatch = new WindowWatch(this::readAgain);

	/** Whom the window names for the address in the field, as the vault held them at that time */
	private Contact named = Contact.NOBODY;

	/** Why the recipient has to be chosen again, or empty */
	private String reason = "";

	/** Whether the row itself is writing into its field or its list */
	private boolean writing;

	/** Whether the book could be read the last time */
	private boolean wasOpen;

	/**
	 * Instantiates a new {@link RecipientRow}
	 *
	 * @param book
	 *            the address book of the open vault
	 * @param vault
	 *            the plugin's view of the vault, whose wallet says which network is paid on
	 * @param locale
	 *            the language of the window
	 * @param recipient
	 *            the window's recipient field, bound to its model
	 * @param contact
	 *            the saved recipient the window's model holds
	 * @param status
	 *            shows what became of saving a recipient
	 * @param ui
	 *            runs what follows a change of the wallet once the change is over: a vault that
	 *            closes takes the wallet away while its entries can still be read
	 */
	RecipientRow(final AddressBook book, final LethenonVault vault, final Locale locale,
		final JMTextField recipient, final IModel<Contact> contact, final Consumer<String> status,
		final Executor ui)
	{
		this.book = book;
		this.vault = vault;
		this.locale = locale;
		this.txtRecipient = recipient;
		this.status = status;
		this.ui = ui;
		lblContact = new WalletFollowingLabel(vault, wallet -> ui.execute(this::readAgain));
		btnSaveRecipient = LethenonSwing.button("btnSaveRecipient",
			text("lethenon.contact.button.save", "Save ..."), event -> onSave(),
			text("lethenon.contact.tooltip.save",
				"keep this address under a name in your address book, which is part of the open vault; an address with its network and its checksum can be saved, an account cannot"));
		cbxContact.setPropertyModel(contact);
		nameAndExplain();
		followTheField();
		followTheList();
	}

	/**
	 * Adds the rows to a window's form
	 *
	 * @param form
	 *            the form, laid out by {@link io.github.astrapi69.mystic.crypt.plugin.api.ToolForm}
	 */
	void addTo(final JPanel form)
	{
		form.add(lblContact, "hidemode 3");
		form.add(cbxContact, "growx, wmin 0, hidemode 3");
		form.add(new JLabel(text("lethenon.send.label.recipient", "To:")));
		form.add(txtRecipient, "growx, split 2");
		form.add(btnSaveRecipient, "alignx left, width pref!, hidemode 3");
		form.add(lblRecipientKind, "skip 1, growx, wmin 0");
		lblContact.follow();
		readAgain();
	}

	/**
	 * Reads the address book again whenever the window comes back to the front, where the person
	 * may have been to change an entry of the vault
	 */
	void followTheWindow()
	{
		windowWatch.watchTheWindowOf(lblContact);
	}

	/**
	 * Reads the address book a last time before the recipient is paid
	 *
	 * @return why the recipient has to be chosen again, or empty when the window still says of the
	 *         address in the field what it said before
	 */
	Optional<String> whyToChooseAgain()
	{
		readAgain();
		return Optional.of(reason).filter(why -> !why.isEmpty());
	}

	/**
	 * Asks for the name of a new recipient through the given question instead of the dialog; a test
	 * answers it itself
	 *
	 * @param question
	 *            whom to ask at the click
	 */
	void askTheNameWith(final ContactNameQuestion question)
	{
		nameQuestion = question;
	}

	private void nameAndExplain()
	{
		lblContact.setText(text("lethenon.contact.label", "Address book:"));
		cbxContact.setName("cbxContact");
		cbxContact.setToolTipText(text("lethenon.contact.tooltip.choose",
			"the recipients you saved for this wallet's network; choosing one fills in the address. Each is an entry of the vault: rename or delete it there"));
		cbxContact.setRenderer(contactRenderer());
		lblRecipientKind.setName("lblRecipientKind");
		lblRecipientKind.setToolTipText(text("lethenon.send.tooltip.recipient.kind",
			"an account is named on the chain as it is; an address is paid at a "
				+ "one-time destination that a reader of the chain cannot connect to the address, "
				+ "while its holder and the sender can; the sender and the amount are on the chain "
				+ "either way"));
	}

	private void followTheField()
	{
		txtRecipient.getDocument().addDocumentListener(new DocumentListenerAdapter()
		{
			@Override
			public void onDocumentChanged(final DocumentEvent event)
			{
				onTyped();
			}
		});
	}

	private void followTheList()
	{
		cbxContact.addActionListener(event -> onChosen());
		cbxContact.addPopupMenuListener(new PopupMenuListener()
		{
			@Override
			public void popupMenuWillBecomeVisible(final PopupMenuEvent event)
			{
				onOpening();
			}

			@Override
			public void popupMenuWillBecomeInvisible(final PopupMenuEvent event)
			{
			}

			@Override
			public void popupMenuCanceled(final PopupMenuEvent event)
			{
			}
		});
	}

	/** Whose address the field holds now is asked anew, and shown while the person types */
	private void onTyped()
	{
		if (!writing)
		{
			named = Contact.NOBODY;
			reason = "";
			readAgain();
		}
	}

	/**
	 * Reads the vault again before the list is seen. A list that has become empty is taken away
	 * once it has opened, since Swing cannot open a list that is no longer on the screen
	 */
	private void onOpening()
	{
		if (book.contactsOn(network()).isEmpty())
		{
			ui.execute(() -> {
				cbxContact.hidePopup();
				readAgain();
			});
		}
		else
		{
			readAgain();
		}
	}

	/**
	 * Fills in the address of the chosen recipient, which is taken out again at once when the vault
	 * no longer holds it as the list showed it. Going back to nobody empties the field when
	 * somebody is named for its address, and leaves any other text
	 */
	private void onChosen()
	{
		if (writing || !(cbxContact.getSelectedItem()instanceof Contact chosen))
		{
			return;
		}
		if (!chosen.equals(named))
		{
			reason = "";
			write(() -> txtRecipient.setText(chosen.address()));
			named = chosen;
		}
		readAgain();
	}

	/** Brings the field, the list, the line and the button into step with the vault as it is now */
	private void readAgain()
	{
		takeOutWhatIsOutdated();
		String recipient = txtRecipient.getText();
		if (named.equals(Contact.NOBODY))
		{
			named = book.contactFor(recipient).orElse(Contact.NOBODY);
		}
		write(this::listTheContacts);
		lblRecipientKind.setText(reason.isEmpty() ? recognisedIn(recipient) : reason);
		btnSaveRecipient.setVisible(book.isAvailable());
		btnSaveRecipient.setEnabled(book.takes(recipient));
		if (txtRecipient.getParent() != null)
		{
			txtRecipient.getParent().revalidate();
		}
	}

	/** Empties the field when the vault holds something else of whom the window names */
	private void takeOutWhatIsOutdated()
	{
		if (!named.equals(Contact.NOBODY))
		{
			Contact shown = named;
			Optional<Contact> today = book.contact(shown.id());
			if (today.filter(shown::equals).isEmpty())
			{
				named = Contact.NOBODY;
				write(() -> txtRecipient.setText(""));
				reason = whyOutdated(shown, today);
			}
		}
		if (wasOpen && !book.isAvailable())
		{
			reason = "";
			status.accept(NOTHING_TYPED);
		}
		wasOpen = book.isAvailable();
	}

	private String whyOutdated(final Contact shown, final Optional<Contact> today)
	{
		if (today.isEmpty())
		{
			return LethenonMessages.format("lethenon.contact.gone",
				"{0} is no longer in your address book: choose the recipient again", locale,
				shown.name());
		}
		return today.get().address().equals(shown.address())
			? LethenonMessages.format("lethenon.contact.renamed",
				"{0} is called {1} in your address book now: choose the recipient again", locale,
				shown.name(), today.get().name())
			: LethenonMessages.format("lethenon.contact.changed",
				"{0} has another address in your address book now: choose the recipient again",
				locale, shown.name());
	}

	private NetworkKind network()
	{
		return vault.chosen().map(wallet -> NetworkKind.of(wallet.network()))
			.orElse(NetworkKind.UNKNOWN);
	}

	/**
	 * Lists the recipients of the wallet's network, with the named one as the chosen one when it is
	 * among them
	 */
	private void listTheContacts()
	{
		List<Contact> contacts = book.contactsOn(network());
		List<Contact> offered = new ArrayList<>(List.of(Contact.NOBODY));
		offered.addAll(contacts);
		Contact chosen = contacts.contains(named) ? named : Contact.NOBODY;
		if (!offered.equals(listed()))
		{
			cbxContact.setModel(new DefaultComboBoxModel<>(offered.toArray(Contact[]::new)));
		}
		cbxContact.setSelectedItem(chosen);
		cbxContact.getPropertyModel().setObject(chosen);
		lblContact.setVisible(!contacts.isEmpty());
		cbxContact.setVisible(!contacts.isEmpty());
	}

	private List<Contact> listed()
	{
		return IntStream.range(0, cbxContact.getItemCount()).mapToObj(cbxContact::getItemAt)
			.toList();
	}

	/** Lets the row write into its own components without taking that for the person's doing */
	private void write(final Runnable change)
	{
		writing = true;
		try
		{
			change.run();
		}
		finally
		{
			writing = false;
		}
	}

	private String recognisedIn(final String recipient)
	{
		if (recipient.isBlank())
		{
			return NOTHING_TYPED;
		}
		String recognised = RecipientKind.recognisedIn(recipient)
			.map(kind -> kind.description(locale))
			.orElseGet(() -> text("lethenon.recipient.unrecognised",
				"neither an account nor an address so far: compare it with what the recipient "
					+ "gave you"));
		return named.equals(Contact.NOBODY)
			? recognised
			: LethenonMessages.format("lethenon.recipient.saved", "saved as {0}: {1}", locale,
				named.name(), recognised);
	}

	/** Asks for a name and saves the address in the field under it */
	private void onSave()
	{
		String recipient = txtRecipient.getText();
		AddressBook.networkOf(recipient)
			.flatMap(network -> nameQuestion.ask(txtRecipient, recipient.strip(), network, locale))
			.ifPresent(name -> save(name, recipient));
	}

	private void save(final String name, final String recipient)
	{
		try
		{
			Contact saved = book.save(name, recipient, locale);
			readAgain();
			status.accept(LethenonMessages.format("lethenon.contact.saved",
				"{0} is in your address book now. Save the vault to keep it there", locale,
				saved.name()));
		}
		catch (final IllegalArgumentException | VaultAccessRefusedException refused)
		{
			status.accept(text("lethenon.contact.not.saved", "the recipient was not saved") + ": "
				+ refused.getMessage());
		}
	}

	/** A recipient by its name and the end of its address, which tells two of one name apart */
	private DefaultListCellRenderer contactRenderer()
	{
		return TextAsWritten.on(new DefaultListCellRenderer()
		{
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> list, final Object value,
				final int index, final boolean selected, final boolean focused)
			{
				return super.getListCellRendererComponent(list,
					value instanceof Contact contact ? described(contact) : value, index, selected,
					focused);
			}
		});
	}

	private String described(final Contact contact)
	{
		return contact.equals(Contact.NOBODY)
			? text("lethenon.contact.nobody", "choose a saved recipient")
			: contact.name() + " (" + LongValues.endOf(contact.address()) + ")";
	}

	private String text(final String key, final String defaultValue)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}
}
