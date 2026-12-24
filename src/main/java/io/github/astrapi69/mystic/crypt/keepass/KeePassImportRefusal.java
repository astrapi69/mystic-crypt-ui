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
package io.github.astrapi69.mystic.crypt.keepass;

import java.io.File;
import java.text.MessageFormat;

import org.linguafranca.pwdb.format.KdbxCredentials;

import io.github.astrapi69.mystic.crypt.Messages;

/**
 * What the KeePass import tells a person when it cannot import a file.
 * <p>
 * A KDBX 3.1 file with protected attachments gets words of its own (#568): KeePassJava2 3.1.0
 * refuses it with a Jackson exception about an unrecognized field, which says nothing a person can
 * act on. The message says what the file is, and the way out that was measured to work - saved as
 * KDBX 4 in KeePassXC, the file is imported with its attachments
 * ({@code AKdbx31FileSavedAsKdbx4InKeePassXcIsImportedUiTest}).
 * <p>
 * Every other cause is told as {@link KeePassImportCause} classifies it: a wrong password or key
 * file; a key derivation function or cipher this version cannot read, with the way out that works
 * (Argon2d, AES-256 or ChaCha20 saved in KeePassXC); an element this version cannot read; and a
 * failure of this application's own conversion of a file that was read. What none of them fits gets
 * the bundle's words for a refused import. The text of an exception is never shown (#1005). An
 * import refused before it reads a file, because no vault is open or no file was chosen, has words
 * of its own too.
 */
public final class KeePassImportRefusal
{

	private static final String PROTECTED_ATTACHMENTS_TEXT = "This KeePass file is in the KDBX 3.1 format and has protected attachments,\n"
		+ "which the import cannot read yet. Nothing was imported.\n\n"
		+ "Saved as KDBX 4 in KeePassXC, the file can be imported:\n"
		+ "open it in KeePassXC, choose Database > Database Settings... > Security >\n"
		+ "Encryption Settings, set the database format to KDBX 4 (recommended),\n"
		+ "confirm with OK, save the database, and import it again.";

	private static final String UNSUPPORTED_KDF_TEXT = "This KeePass file uses the key derivation function {0}, which this version "
		+ "cannot read. Nothing was imported.\n\n"
		+ "Saved with Argon2d or AES-KDF (KDBX 4), the file can be imported:\n"
		+ "open it in KeePassXC, choose Database > Database Settings... > Security >\n"
		+ "Encryption Settings > Advanced, set the Key Derivation Function to\n"
		+ "Argon2d or AES-KDF (KDBX 4), confirm with OK, save the database,\n"
		+ "and import it again.";

	private static final String UNSUPPORTED_CIPHER_TEXT = "This KeePass file uses the encryption algorithm {0}, which this version "
		+ "cannot read. Nothing was imported.\n\n"
		+ "Saved with AES 256-bit or ChaCha20 256-bit, the file can be imported:\n"
		+ "open it in KeePassXC, choose Database > Database Settings... > Security >\n"
		+ "Encryption Settings > Advanced, set the Encryption Algorithm to\n"
		+ "AES 256-bit or ChaCha20 256-bit, confirm with OK, save the database,\n"
		+ "and import it again.";

	private static final String UNSUPPORTED_ELEMENT_TEXT = "This KeePass file contains the element {0}, which this version cannot read. "
		+ "Nothing was imported.\n\n"
		+ "The file may have been written by a newer version of KeePass. Please report the name of the\n"
		+ "element, so that it can be supported.";

	private static final String CONVERSION_FAILED_TEXT = "The KeePass file was read, but converting its content failed. "
		+ "Nothing was imported.\n\n"
		+ "Please report this, with the log of the application, so that the cause can be found.";

	private KeePassImportRefusal()
	{
	}

	/**
	 * The title of the dialog that reports a refused import
	 *
	 * @return the title
	 */
	public static String title()
	{
		return Messages.getString("keepass.import.failed.title", "Import failed");
	}

	/**
	 * The message for an import asked for while no vault is open
	 *
	 * @return the message for the person
	 */
	public static String notSignedIn()
	{
		return Messages.getString("keepass.import.failed.not.signed.in", "Please sign in first.");
	}

	/**
	 * The message for an import confirmed without a KeePass file
	 *
	 * @return the message for the person
	 */
	public static String noFileSelected()
	{
		return Messages.getString("keepass.import.failed.no.file", "No KeePass file selected.");
	}

	/**
	 * The message for a refused import
	 *
	 * @param file
	 *            the KeePass file that was to be imported
	 * @param credentials
	 *            the credentials it was to be opened with, or null when they could not be made
	 * @param refusal
	 *            what the import failed with; its text is not shown
	 * @return the message for the person
	 */
	public static String messageFor(final File file, final KdbxCredentials credentials,
		final Exception refusal)
	{
		return messageFor(KeePassImportCause.of(file, credentials, refusal));
	}

	/**
	 * The message for a refused import whose cause is told
	 *
	 * @param cause
	 *            why the import was refused
	 * @return the message for the person: the words of the cause, and the way out where there is
	 *         one
	 */
	public static String messageFor(final KeePassImportCause cause)
	{
		return switch (cause.kind())
		{
			case PROTECTED_ATTACHMENTS -> Messages.getString(
				"keepass.import.failed.kdbx31.protected.attachments", PROTECTED_ATTACHMENTS_TEXT);
			case WRONG_CREDENTIALS -> Messages.getString("keepass.import.failed.credentials",
				"The password or the key file of this KeePass file is wrong. Nothing was imported.");
			case UNSUPPORTED_KEY_DERIVATION -> MessageFormat.format(
				Messages.getString("keepass.import.failed.unsupported.kdf", UNSUPPORTED_KDF_TEXT),
				cause.detail());
			case UNSUPPORTED_CIPHER -> MessageFormat.format(Messages
				.getString("keepass.import.failed.unsupported.cipher", UNSUPPORTED_CIPHER_TEXT),
				cause.detail());
			case UNSUPPORTED_ELEMENT -> MessageFormat.format(Messages
				.getString("keepass.import.failed.unsupported.element", UNSUPPORTED_ELEMENT_TEXT),
				cause.detail());
			case CONVERSION_FAILED -> Messages.getString("keepass.import.failed.conversion",
				CONVERSION_FAILED_TEXT);
			case UNKNOWN -> Messages.getString("keepass.import.failed.message",
				"Could not import the KeePass file. The password or the key file may be wrong, or the "
					+ "file may be unreadable, damaged or in a format this version cannot read.");
		};
	}
}
