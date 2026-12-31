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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static io.github.astrapi69.mystic.crypt.plugin.releasekey.OpenToolWindow.TIMEOUT_SECONDS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The dialog that asks for the passphrases of a copy. It asks again with the reason as long as they
 * cannot be used, and it closes with the window it belongs to
 */
class CopyDialogsTest
{

	private static final String TITLE = "Passphrases of the copy";

	private static final String GO_ON = "Copy the Keys";

	private static final Path FIRST = Path.of("/first/release-key-secret.asc");

	private static final Path SECOND = Path.of("/second/release-key-secret.asc");

	private static final SecretKeyInFile KEY = new SecretKeyInFile(
		"0123456789ABCDEF0123456789ABCDEF01234567", "89ABCDEF0123456789ABCDEF0123456789ABCDEF", "S",
		null, true);

	/** Made up for this run */
	private final String opening = "throwaway-" + UUID.randomUUID();

	private final String ofTheCopy = "throwaway-" + UUID.randomUUID();

	private OpenToolWindow window;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		window = OpenToolWindow.open();
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		window.close();
	}

	private FutureTask<Optional<CopyPassphrases>> askFor(final CopyPurpose purpose,
		final Path... copies)
	{
		return OpenToolWindow.asking(() -> new CopyDialogs().passphrases(window.panel(),
			new KeyCopyTask(purpose, Path.of("keys.asc"), null, List.of(KEY), List.of(copies))));
	}

	private static void type(final JDialog dialog, final String opening, final String ofTheCopy,
		final String repeated) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			field(dialog, "txtOpeningPassphrase").setText(opening);
			field(dialog, "txtCopyPassphrase").setText(ofTheCopy);
			field(dialog, "txtRepeatedPassphrase").setText(repeated);
		});
	}

	private static JPasswordField field(final JDialog dialog, final String name)
	{
		return named(dialog, name, JPasswordField.class);
	}

	/** The fields of an open dialog: a closed option pane takes its content out of the dialog */
	private static List<JPasswordField> fieldsOf(final JDialog dialog) throws Exception
	{
		return EventThread.get(
			() -> Stream.of("txtOpeningPassphrase", "txtCopyPassphrase", "txtRepeatedPassphrase")
				.map(name -> field(dialog, name)).toList());
	}

	private static void assertEmpty(final List<JPasswordField> fields)
	{
		for (JPasswordField field : fields)
		{
			assertEquals(0, field.getDocument().getLength(),
				"characters left in " + field.getName());
		}
	}

	private static List<String> linesOf(final JDialog dialog) throws Exception
	{
		return EventThread.get(() -> labelsIn(dialog).toList());
	}

	private static Stream<String> labelsIn(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(CopyDialogsTest::labelsIn)
			: Stream.empty();
	}

	@Test
	@DisplayName("a copy for the offline media keeps the passphrase of the keys, which is typed "
		+ "once")
	void offline_keepsThePassphrase() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.OFFLINE_MEDIA, FIRST,
			SECOND);
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(List.of("Type the passphrase that opens the chosen keys:",
			KeyRows.grouped(KEY.fingerprint()), "The copy goes into " + FIRST + ", " + SECOND + ".",
			"The passphrase of the copy, twice:", "They are used for this one step and not kept."),
			linesOf(dialog));
		assertTrue(EventThread
			.get(() -> named(dialog, "chkSamePassphrase", JCheckBox.class).isSelected()));
		assertFalse(EventThread.get(() -> field(dialog, "txtCopyPassphrase").isEnabled()));
		assertFalse(EventThread.get(() -> field(dialog, "txtRepeatedPassphrase").isEnabled()));
		List<JPasswordField> fields = fieldsOf(dialog);
		type(dialog, opening, "", "");
		OpenToolWindow.press(dialog, GO_ON);

		CopyPassphrases given = asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow();
		assertArrayEquals(opening.toCharArray(), given.opening());
		assertArrayEquals(opening.toCharArray(), given.ofTheCopy());
		assertNotSame(given.opening(), given.ofTheCopy(), "each is overwritten by whoever uses it");
		assertEmpty(fields);
	}

	@Test
	@DisplayName("without the tick the copy gets a passphrase of its own")
	void offline_takesAnotherPassphrase() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.OFFLINE_MEDIA, FIRST);
		JDialog dialog = OpenToolWindow.shown(TITLE);
		SwingUtilities
			.invokeAndWait(() -> named(dialog, "chkSamePassphrase", JCheckBox.class).doClick());
		assertTrue(EventThread.get(() -> field(dialog, "txtCopyPassphrase").isEnabled()));
		assertTrue(EventThread.get(() -> field(dialog, "txtRepeatedPassphrase").isEnabled()));
		type(dialog, opening, ofTheCopy, ofTheCopy);

		OpenToolWindow.press(dialog, GO_ON);

		CopyPassphrases given = asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow();
		assertArrayEquals(opening.toCharArray(), given.opening());
		assertArrayEquals(ofTheCopy.toCharArray(), given.ofTheCopy());
	}

	@Test
	@DisplayName("a copy for this computer starts with a passphrase of its own, and keeps the one of "
		+ "the keys only when the user ticks it")
	void thisComputer_startsWithItsOwnPassphrase() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.THIS_COMPUTER, FIRST);
		JDialog dialog = OpenToolWindow.shown(TITLE);
		assertFalse(EventThread
			.get(() -> named(dialog, "chkSamePassphrase", JCheckBox.class).isSelected()));
		assertTrue(EventThread.get(() -> field(dialog, "txtCopyPassphrase").isEnabled()));
		SwingUtilities
			.invokeAndWait(() -> named(dialog, "chkSamePassphrase", JCheckBox.class).doClick());
		assertFalse(EventThread.get(() -> field(dialog, "txtCopyPassphrase").isEnabled()));
		type(dialog, opening, "", "");

		OpenToolWindow.press(dialog, GO_ON);

		assertArrayEquals(opening.toCharArray(),
			asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow().ofTheCopy());
	}

	@Test
	@DisplayName("the copy for a build server offers no passphrase of the key, and what cannot be "
		+ "used is asked again with the reason and empty fields")
	void buildServer_asksAgainUntilItHasItsOwn() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.BUILD_SERVER, FIRST);
		JDialog first = OpenToolWindow.shown(TITLE);
		assertFalse(linesOf(first).stream().anyMatch(line -> line.contains("needs")));
		assertFalse(EventThread.get(() -> hasACheckBox(first)));
		List<JPasswordField> refused = fieldsOf(first);
		type(first, opening, opening, opening);
		OpenToolWindow.press(first, GO_ON);

		JDialog second = OpenToolWindow.shown(TITLE);
		assertEmpty(refused);
		assertEmpty(fieldsOf(second));
		assertEquals(
			"The copy of a build server needs a passphrase of its own, not the one of the key.",
			EventThread.textOf(second, "lblPassphraseRefusal"));
		type(second, opening, ofTheCopy, ofTheCopy);
		OpenToolWindow.press(second, GO_ON);

		CopyPassphrases given = asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow();
		assertArrayEquals(opening.toCharArray(), given.opening());
		assertArrayEquals(ofTheCopy.toCharArray(), given.ofTheCopy());
	}

	private static boolean hasACheckBox(final Component component)
	{
		return component instanceof JCheckBox || component instanceof Container container
			&& Stream.of(container.getComponents()).anyMatch(CopyDialogsTest::hasACheckBox);
	}

	@Test
	@DisplayName("Cancel gives nothing and empties the fields")
	void cancelling_givesNothing() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.BUILD_SERVER, FIRST);
		JDialog dialog = OpenToolWindow.shown(TITLE);
		List<JPasswordField> fields = fieldsOf(dialog);
		type(dialog, opening, ofTheCopy, ofTheCopy);

		OpenToolWindow.press(dialog, "Cancel");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
		assertEmpty(fields);
	}

	@Test
	@DisplayName("the dialog closes with its window, gives nothing and empties the fields")
	void closingTheWindow_givesNothing() throws Exception
	{
		FutureTask<Optional<CopyPassphrases>> asking = askFor(CopyPurpose.BUILD_SERVER, FIRST);
		JDialog dialog = OpenToolWindow.shown(TITLE);
		List<JPasswordField> fields = fieldsOf(dialog);
		type(dialog, opening, ofTheCopy, ofTheCopy);

		window.closeTheToolWindow();

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
		assertFalse(EventThread.get(dialog::isShowing), "the dialog is gone with its window");
		assertEmpty(fields);
	}
}
