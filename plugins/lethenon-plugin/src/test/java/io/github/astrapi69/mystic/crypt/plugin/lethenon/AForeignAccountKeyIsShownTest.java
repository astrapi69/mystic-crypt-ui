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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.lethenon.SignatureSuite;
import io.github.astrapi69.lethenon.Wallet;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;

/**
 * A wallet's entry that records the key of a quantum-safe account the wallet does not have (#700):
 * the overview counts that account, so every unseal says so in a dialog, as for a foreign address.
 * "Close" changes nothing, and the entry gets the wallet's own key only by the other button.
 */
class AForeignAccountKeyIsShownTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private static final String TITLE = "The quantum-safe account in this entry does not belong to its wallet";

	private static final String CLOSE = "Close";

	private static final String USE = "Use the wallet's key";

	private final char[] password = ThrowawayPasswords.next();

	private final Wallet wallet = Wallet.create();

	private final String foreign = accountKeyOf(Wallet.create());

	private final InMemoryVaultAccess access = new InMemoryVaultAccess();

	private final LethenonVault vault = new LethenonVault();

	private UUID id;

	@BeforeEach
	void aWalletInTheVaultOfARunningApplication() throws Exception
	{
		vault.connect(access);
		id = vault.restore(wallet.phrase().toCharArray(), password.clone(), WalletNetwork.TESTNET);
		vault.askWhenTheAddressDiffers(AddressMismatchQuestion.ASK);
		SwingUtilities.invokeAndWait(() -> {
			JFrame application = new JFrame("the application");
			application.setSize(600, 400);
			application.setVisible(true);
		});
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> Stream.of(Window.getWindows()).forEach(Window::dispose));
	}

	@Test
	@DisplayName("the dialog says what the overview counts, and \"Close\", its first choice, changes nothing")
	void close_changesNothing() throws Exception
	{
		record(WalletEntry.ACCOUNT_ML_DSA, foreign);

		FutureTask<UnsealedWallet> opening = open();
		JDialog dialog = shownDialog(opening);

		assertEquals(TITLE, dialog.getTitle());
		assertEquals(List.of(CLOSE, USE),
			componentsOf(dialog, JButton.class).map(JButton::getText).toList());
		String shown = String.join(" ", componentsOf(dialog, JLabel.class).map(JLabel::getText)
			.filter(text -> text != null).toList());
		assertTrue(shown.contains("The balance in the overview counts that account"), shown);
		press(dialog, button -> button.isDefaultButton());

		assertEquals(wallet.address(), opened(opening).address());
		assertEquals(foreign, vault.wallets().get(0).mlDsaAccount(), "nothing was changed");
	}

	@Test
	@DisplayName("the other button writes the wallet's own key on the entry and tells the windows")
	void use_writesTheWalletsKey() throws Exception
	{
		record(WalletEntry.ACCOUNT_ML_DSA, foreign);
		vault.choose(vault.wallets().get(0));
		List<VaultWallet> told = new ArrayList<>();
		vault.whenTheWalletChanges(changed -> changed.ifPresent(told::add));

		FutureTask<UnsealedWallet> opening = open();
		press(shownDialog(opening), button -> USE.equals(button.getText()));
		opened(opening);

		assertEquals(accountKeyOf(wallet), vault.wallets().get(0).mlDsaAccount());
		assertEquals(accountKeyOf(wallet), told.get(told.size() - 1).mlDsaAccount(),
			"the overview counts the wallet's own account now");
	}

	@Test
	@DisplayName("an entry with a foreign address and a foreign key asks about the address first, then about the key")
	void aForeignAddressAndAForeignKey_areBothShown() throws Exception
	{
		record(WalletEntry.ADDRESS, Wallet.create().address().toText());
		record(WalletEntry.ACCOUNT_ML_DSA, foreign);

		FutureTask<UnsealedWallet> opening = open();
		JDialog first = shownDialog(opening);
		String firstTitle = first.getTitle();
		press(first, button -> button.isDefaultButton());
		JDialog second = shownDialog(opening);
		String secondTitle = second.getTitle();
		press(second, button -> button.isDefaultButton());
		opened(opening);

		assertEquals(List.of("The address in this entry does not belong to its wallet", TITLE),
			List.of(firstTitle, secondTitle));
	}

	@Test
	@DisplayName("a key that is the wallet's own is no question")
	void theWalletsOwnKey_isNoQuestion() throws Exception
	{
		assertEquals(wallet.address(), opened(open()).address());

		assertEquals(accountKeyOf(wallet), vault.wallets().get(0).mlDsaAccount());
	}

	@Test
	@DisplayName("a key somebody emptied on the entry is none, so it is added without a question")
	void anEmptyKey_isAddedWithoutAQuestion() throws Exception
	{
		record(WalletEntry.ACCOUNT_ML_DSA, "");

		opened(open());

		assertEquals(accountKeyOf(wallet), vault.wallets().get(0).mlDsaAccount());
	}

	private void record(final String property, final String recorded)
	{
		MysticCryptEntryModelBean entry = access.stored.get(0);
		Map<String, String> values = new HashMap<>(VaultEntryProperties.valuesOf(entry));
		values.put(property, recorded);
		VaultEntryProperties.replace(entry, values, Set.of());
	}

	/** Unseals beside the event thread, as the windows do it */
	private FutureTask<UnsealedWallet> open()
	{
		FutureTask<UnsealedWallet> opening = new FutureTask<>(
			() -> vault.open(id, password.clone()));
		Thread.ofPlatform().daemon().start(opening);
		return opening;
	}

	private static Wallet opened(final FutureTask<UnsealedWallet> opening) throws Exception
	{
		return opening.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).wallet();
	}

	private static String accountKeyOf(final Wallet wallet)
	{
		return wallet.spendKey(SignatureSuite.ML_DSA_65).toString();
	}

	private static void press(final JDialog dialog, final Predicate<JButton> which) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> componentsOf(dialog, JButton.class).filter(which)
			.findFirst().orElseThrow(() -> new AssertionError("no such button")).doClick());
	}

	private static <T extends Component> Stream<T> componentsOf(final Container container,
		final Class<T> type)
	{
		return Stream.of(container.getComponents())
			.flatMap(component -> Stream.concat(
				type.isInstance(component) ? Stream.of(type.cast(component)) : Stream.empty(),
				component instanceof Container inner ? componentsOf(inner, type) : Stream.empty()));
	}

	/** Waits for a dialog; an unseal that ends without one has asked nothing */
	private static JDialog shownDialog(final FutureTask<UnsealedWallet> opening) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (System.nanoTime() < deadline && !opening.isDone())
		{
			Optional<JDialog> dialog = onTheEventThread(
				() -> Stream.of(Window.getWindows()).filter(JDialog.class::isInstance)
					.map(JDialog.class::cast).filter(Component::isShowing).findFirst());
			if (dialog.isPresent())
			{
				return dialog.get();
			}
			Thread.sleep(20);
		}
		throw new AssertionError(opening.isDone()
			? "the wallet was unsealed and nothing was said"
			: "no dialog within " + TIMEOUT_SECONDS + " seconds");
	}

	private static <T> T onTheEventThread(final Callable<T> question) throws Exception
	{
		FutureTask<T> asking = new FutureTask<>(question);
		SwingUtilities.invokeLater(asking);
		return asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
	}
}
