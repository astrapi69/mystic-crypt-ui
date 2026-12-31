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

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The dialog before an extension: it says which day takes the place of which, before the passphrase
 * is typed
 */
class ExtensionDialogsTest
{

	private static final String TITLE = "Key passphrase";

	private static final String PRIMARY_KEY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String SUBKEY = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";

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
			.asking(() -> new ExtensionDialogs().passphrase(window.panel(),
				new ExtensionTask(Path.of("/home/gnupg"), PRIMARY_KEY,
					new SigningKey(SUBKEY, false, "ed25519", Instant.parse("2028-10-09T12:00:00Z"),
						""),
					LocalDate.of(2030, 10, 9), Path.of("/medium/primary.asc"),
					Path.of("/medium/extended.asc"))));
	}

	@Test
	@DisplayName("the dialog says which subkey expires when, and when not to extend it")
	void passphrase_saysWhatIsExtended() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase();
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(List.of("The subkey " + KeyRows.grouped(SUBKEY),
			"expires on 2030-10-09 from now on, no longer on 2028-10-09. It stays the same key.",
			"If somebody else may have its secret part, do not extend it: cancel and revoke it.",
			"Type the passphrase of the primary key " + KeyRows.grouped(PRIMARY_KEY),
			"It is used for this one step and not kept."),
			EventThread.get(() -> OpenToolWindow.linesOf(dialog).toList()));
		SwingUtilities.invokeAndWait(
			() -> named(dialog, "txtAskedPassphrase", JPasswordField.class).setText(typed));
		OpenToolWindow.press(dialog, "Extend the Expiry");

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
