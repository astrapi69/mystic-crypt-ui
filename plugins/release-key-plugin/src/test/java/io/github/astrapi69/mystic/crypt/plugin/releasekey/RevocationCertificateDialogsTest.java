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

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;

/**
 * The dialog that asks for the passphrase before a revocation certificate is made. That it closes
 * with its window is the part of {@link PassphraseDialog} {@link SubkeyDialogsTest} looks at
 */
class RevocationCertificateDialogsTest
{

	private static final String TITLE = "Key passphrase";

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final Path CERTIFICATE = Path.of("/other-place/release-key-revoke.asc");

	/** Made up for this run */
	private final String typed = "throwaway-" + UUID.randomUUID();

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

	private FutureTask<Optional<char[]>> askForThePassphrase()
	{
		return OpenToolWindow
			.asking(() -> new RevocationCertificateDialogs().passphrase(window.panel(),
				new OpenPgpRevocationCertificateRequest(Path.of("/medium/primary.asc"), FINGERPRINT,
					CERTIFICATE)));
	}

	private static Stream<String> linesOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents())
				.flatMap(RevocationCertificateDialogsTest::linesOf)
			: Stream.empty();
	}

	@Test
	@DisplayName("the dialog says whose passphrase is asked for, that the key is not revoked and "
		+ "who does that, and gives what was typed")
	void passphrase_isWhatWasTyped() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(
			List.of("Type the passphrase of the primary key " + KeyRows.grouped(FINGERPRINT),
				"to make its revocation certificate in " + CERTIFICATE + ".",
				"This does not revoke the key. Whoever imports the certificate later does.",
				"It is used for this one step and not kept."),
			EventThread.get(() -> linesOf(dialog).toList()));
		SwingUtilities.invokeAndWait(
			() -> named(dialog, "txtAskedPassphrase", JPasswordField.class).setText(typed));
		OpenToolWindow.press(dialog, "Make the Certificate");

		assertArrayEquals(typed.toCharArray(),
			asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow());
	}

	@Test
	@DisplayName("Cancel gives nothing")
	void passphrase_isEmptyWhenCancelled() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();

		OpenToolWindow.press(OpenToolWindow.shown(TITLE), "Cancel");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}
}
