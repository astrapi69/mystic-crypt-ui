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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.keepass.KdbxRefusedFiles.Attempt;
import io.github.astrapi69.mystic.crypt.keepass.KdbxRefusedFiles.Maker;

/**
 * What the dialog of a refused import says for each cause, measured on files the library really
 * refuses: the library's own refusal is read first, so the premise of each case is measured too
 */
class KeePassImportRefusalCauseTest
{

	/** The words every cause that is not told shares */
	private static final String REFUSED_IMPORT = "keepass.import.failed.message";

	private static final String CREDENTIALS = "keepass.import.failed.credentials";

	private static final String KDF = "keepass.import.failed.unsupported.kdf";

	private static final String CIPHER = "keepass.import.failed.unsupported.cipher";

	private static final String ELEMENT_KEY = "keepass.import.failed.unsupported.element";

	/** The name of the element the library does not know, made per run */
	private static final String ELEMENT = "UnknownElement"
		+ UUID.randomUUID().toString().replace("-", "");

	@TempDir
	Path directory;

	static Stream<Arguments> refusedFiles()
	{
		return Stream.of(
			Arguments.of("a wrong password on a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.wrongPassword(dir, 4), CREDENTIALS, "", ""),
			Arguments.of("a wrong password on a KDBX 3.1 file",
				(Maker)dir -> KdbxRefusedFiles.wrongPassword(dir, 3), CREDENTIALS, "", ""),
			Arguments.of("Argon2id as the key derivation of a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.withKeyDerivation(dir, KdbxRefusedFiles.ARGON2ID),
				KDF, "Argon2id", "Argon2d"),
			Arguments.of("AES-KDF as KeePassXC writes it in KDBX 4",
				(Maker)dir -> KdbxRefusedFiles.withKeyDerivation(dir,
					KdbxRefusedFiles.AES_KDF_KDBX4),
				KDF, "AES-KDF (KDBX 4)", "Argon2d"),
			Arguments.of("Twofish as the cipher of a KDBX 4 file",
				(Maker)dir -> KdbxRefusedFiles.withCipher(dir, 4, KdbxRefusedFiles.TWOFISH), CIPHER,
				"Twofish", "AES-256"),
			Arguments.of("Twofish as the cipher of a KDBX 3.1 file",
				(Maker)dir -> KdbxRefusedFiles.withCipher(dir, 3, KdbxRefusedFiles.TWOFISH), CIPHER,
				"Twofish", "ChaCha20"),
			Arguments.of("an element in Meta that the library does not know",
				(Maker)dir -> KdbxRefusedFiles.withAnUnknownElement(dir, ELEMENT), ELEMENT_KEY,
				ELEMENT, "Nothing was imported"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedFiles")
	@DisplayName("the dialog of a refused file shows the words of its cause, naming what this version cannot read")
	void aRefusedFile_isShownInTheWordsOfItsCause(final String caseName, final Maker maker,
		final String key, final String named, final String wayOut) throws Exception
	{
		Attempt attempt = maker.make(directory);
		Exception refusal = KdbxRefusedFiles.refusalOf(attempt);

		String message = KeePassImportRefusal.messageFor(attempt.file(), attempt.credentials(),
			refusal);

		assertEquals(MessageFormat.format(Messages.getString(key, ""), named), message);
		assertTrue(message.contains(named) && message.contains(wayOut), message);
		assertFalse(message.contains(Messages.getString(REFUSED_IMPORT, "")), message);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusedFiles")
	@DisplayName("the log of a refused file holds the types of the exceptions, never the message of one")
	void aRefusedFile_isLoggedByTypesOnly(final String caseName, final Maker maker,
		final String key, final String named, final String wayOut) throws Exception
	{
		Attempt attempt = maker.make(directory);
		Exception refusal = KdbxRefusedFiles.refusalOf(attempt);
		KeePassImportCause cause = KeePassImportCause.of(attempt.file(), attempt.credentials(),
			refusal);

		String logged = KeePassImportRefusalLog.describe(cause, refusal);

		assertTrue(logged.contains(refusal.getClass().getName()), logged);
		assertTrue(logged.contains("\n    at "), "the stack frames: " + logged);
		for (Throwable each : KeePassImportCause.causeChain(refusal))
		{
			if (each.getMessage() != null && each.getMessage().length() > 8)
			{
				assertFalse(logged.contains(each.getMessage()), logged);
			}
		}
	}

	@Test
	@DisplayName("a file whose key derivation carries the UUID 7c02bb82 stays a refused key derivation")
	void anAesKdfFileWithTheUuid7c02bb82_isARefusedKeyDerivation() throws Exception
	{
		Attempt attempt = KdbxRefusedFiles.withKeyDerivation(directory,
			KdbxRefusedFiles.AES_KDF_KDBX4);
		Exception refusal = KdbxRefusedFiles.refusalOf(attempt);

		KeePassImportCause cause = KeePassImportCause.of(attempt.file(), attempt.credentials(),
			refusal);

		assertEquals(KeePassImportCause.Kind.UNSUPPORTED_KEY_DERIVATION, cause.kind());
	}

	@Test
	@DisplayName("a failure of the conversion after the file was read says so, and shows nothing of the failure")
	void aFailureOfTheConversion_saysTheFileWasRead() throws Exception
	{
		String text = "text-" + UUID.randomUUID();
		KeePassConversionFailedException wrapped = assertThrows(
			KeePassConversionFailedException.class,
			() -> KeePassConversionFailedException.converting(() -> {
				throw new NumberFormatException(text);
			}));
		Attempt attempt = KdbxRefusedFiles.wrongPassword(directory, 4);

		String message = KeePassImportRefusal.messageFor(attempt.file(), attempt.credentials(),
			wrapped);

		assertNull(wrapped.getMessage());
		assertInstanceOf(NumberFormatException.class, wrapped.getCause());
		assertEquals(Messages.getString("keepass.import.failed.conversion", ""), message);
		assertTrue(message.contains("was read") && message.contains("Nothing was imported"),
			message);
		assertFalse(message.contains(text), message);
	}

	@Test
	@DisplayName("a conversion that does not fail runs its step once and throws nothing")
	void aConversionThatDoesNotFail_throwsNothing()
	{
		int[] runs = { 0 };

		KeePassConversionFailedException.converting(() -> runs[0]++);

		assertEquals(1, runs[0]);
	}

	static Stream<Arguments> textsOfTheCauses()
	{
		return Stream.of(Arguments.of(CREDENTIALS,
			"The password or the key file of this KeePass file is wrong. Nothing was imported.",
			"Das Passwort oder die Schlüsseldatei dieser KeePass-Datei ist falsch. Es wurde nichts importiert."),
			Arguments.of(KDF,
				"This KeePass file uses the key derivation function {0}, which this version cannot read. Nothing was imported.\n\nSaved with Argon2d, the file can be imported:\nopen it in KeePassXC, choose Database > Database Settings... > Security >\nEncryption Settings, set the key derivation function to Argon2d,\nconfirm with OK, save the database, and import it again.",
				"Diese KeePass-Datei verwendet die Schlüsselableitungsfunktion {0}, die diese Version nicht lesen kann. Es wurde nichts importiert.\n\nMit Argon2d gespeichert, lässt sich die Datei importieren:\nin KeePassXC öffnen, Datenbank > Datenbankeinstellungen... > Sicherheit >\nVerschlüsselungs-Einstellungen wählen, die Schlüsselableitungsfunktion auf Argon2d stellen,\nmit OK bestätigen, die Datenbank speichern und erneut importieren."),
			Arguments.of(CIPHER,
				"This KeePass file uses the encryption algorithm {0}, which this version cannot read. Nothing was imported.\n\nSaved with AES-256 or ChaCha20, the file can be imported:\nopen it in KeePassXC, choose Database > Database Settings... > Security >\nEncryption Settings, set the encryption algorithm to AES-256 or ChaCha20,\nconfirm with OK, save the database, and import it again.",
				"Diese KeePass-Datei verwendet den Verschlüsselungsalgorithmus {0}, den diese Version nicht lesen kann. Es wurde nichts importiert.\n\nMit AES-256 oder ChaCha20 gespeichert, lässt sich die Datei importieren:\nin KeePassXC öffnen, Datenbank > Datenbankeinstellungen... > Sicherheit >\nVerschlüsselungs-Einstellungen wählen, den Verschlüsselungsalgorithmus auf AES-256 oder ChaCha20 stellen,\nmit OK bestätigen, die Datenbank speichern und erneut importieren."),
			Arguments.of(ELEMENT_KEY,
				"This KeePass file contains the element {0}, which this version cannot read. Nothing was imported.\n\nThe file may have been written by a newer version of KeePass. Please report the name of the\nelement, so that it can be supported.",
				"Diese KeePass-Datei enthält das Element {0}, das diese Version nicht lesen kann. Es wurde nichts importiert.\n\nDie Datei wurde möglicherweise von einer neueren KeePass-Version geschrieben. Bitte melde den Namen\ndes Elements, damit es unterstützt werden kann."),
			Arguments.of("keepass.import.failed.conversion",
				"The KeePass file was read, but converting its content failed. Nothing was imported.\n\nPlease report this, with the log of the application, so that the cause can be found.",
				"Die KeePass-Datei wurde gelesen, aber die Umwandlung ihres Inhalts ist fehlgeschlagen. Es wurde nichts importiert.\n\nBitte melde dies mit dem Protokoll der Anwendung, damit die Ursache gefunden werden kann."));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("textsOfTheCauses")
	@DisplayName("the words of each cause read in English and in German, with real umlauts")
	void theWordsOfEachCause_inBothLanguages(final String key, final String english,
		final String german)
	{
		assertEquals(english, ResourceBundle.getBundle("ui.messages", Locale.ROOT).getString(key));
		assertEquals(german, ResourceBundle.getBundle("ui.messages", Locale.GERMAN).getString(key));
	}
}
