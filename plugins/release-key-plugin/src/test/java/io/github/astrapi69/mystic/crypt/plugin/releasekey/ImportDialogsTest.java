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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.gnupg.RevocationCertificate;
import io.github.astrapi69.mystic.crypt.gnupg.SecretPart;

/**
 * The question before gpg takes a file: what it names, what it warns of, and that Enter does not
 * import
 */
class ImportDialogsTest
{

	private static final String TITLE = "Import a File into GnuPG";

	private static final String PRIMARY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final Instant CREATED = Instant.parse("2026-10-10T09:22:23Z");

	private static final ImportTask TASK = new ImportTask(Path.of("/home/user/.gnupg"),
		Path.of("/medium/<html><b>key</b>.asc"));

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

	private static KeyState primaryKey(final SecretPart secret, final Instant revoked)
	{
		return new KeyState(PRIMARY, true, "ed25519", "SC", CREATED, null, secret, revoked, false);
	}

	private static KeyRingState ringOf(final KeyState key)
	{
		return new KeyRingState(PRIMARY, "Release Test <release@example.org>", List.of(key),
			RevocationCertificate.ABSENT);
	}

	private FutureTask<Boolean> askAbout(final KeyState key)
	{
		List<KeyRingState> held = List.of(ringOf(key));
		return OpenToolWindow.asking(() -> new ImportDialogs().mayImport(window.panel(),
			new ImportProposal(TASK, held, KeyChanges.between(List.of(), held))));
	}

	private static List<String> linesOf(final JDialog dialog) throws Exception
	{
		return EventThread.get(() -> OpenToolWindow.linesOf(dialog).toList());
	}

	private static String lineOfThePrimaryKey(final String difference)
	{
		return "    primary key " + KeyRows.grouped(PRIMARY) + " [SC]: " + difference;
	}

	@Test
	@DisplayName("the dialog names the file, the home, the user ID and each key, as they are "
		+ "written")
	void mayImport_namesWhatTheFileHolds() throws Exception
	{
		FutureTask<Boolean> asking = askAbout(primaryKey(SecretPart.OFFLINE, null));
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(List.of("gpg takes the file /medium/<html><b>key</b>.asc",
			"into the GnuPG home /home/user/.gnupg:", "    Release Test <release@example.org>",
			lineOfThePrimaryKey("new")), linesOf(dialog));
		assertEquals("Cancel",
			EventThread.get(() -> dialog.getRootPane().getDefaultButton().getText()),
			"Enter imports nothing");
		OpenToolWindow.press(dialog, "Cancel");
		assertEquals(false, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("the secret part of a primary key and its revocation are warned of")
	void mayImport_warnsOfWhatCannotBeTakenBack() throws Exception
	{
		FutureTask<Boolean> asking = askAbout(primaryKey(SecretPart.HERE, CREATED));
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(List.of(lineOfThePrimaryKey("new, with its secret part, revoked"),
			"The file holds the secret part of the primary key. If you keep that offline, "
				+ "cancel: it would be on this computer as well.",
			"The file revokes the primary key: nothing signed with it counts any more, and "
				+ "this cannot be taken back."),
			linesOf(dialog).subList(3, 6));
		OpenToolWindow.press(dialog, "Cancel");
		assertEquals(false, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@ParameterizedTest(name = "{0}: {1}")
	@CsvSource({ "Import the File, true", "Cancel, false" })
	@DisplayName("only the button that says so imports")
	void mayImport_isWhatTheButtonSays(final String button, final boolean expected) throws Exception
	{
		FutureTask<Boolean> asking = askAbout(primaryKey(SecretPart.OFFLINE, null));

		OpenToolWindow.press(OpenToolWindow.shown(TITLE), button);

		assertEquals(expected, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a dialog whose window goes away imports nothing")
	void mayImport_isFalseWhenTheWindowGoesAway() throws Exception
	{
		FutureTask<Boolean> asking = askAbout(primaryKey(SecretPart.OFFLINE, null));
		OpenToolWindow.shown(TITLE);

		window.closeTheToolWindow();

		assertEquals(false, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}
}
