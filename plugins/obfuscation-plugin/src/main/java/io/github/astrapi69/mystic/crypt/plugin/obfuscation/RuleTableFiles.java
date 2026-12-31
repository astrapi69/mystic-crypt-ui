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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.logging.Level;

import javax.swing.JOptionPane;

import io.github.astrapi69.file.write.StoreFileExtensions;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import lombok.extern.java.Log;

/**
 * Writes and reads the rule files of both obfuscation windows, encrypted with the key file of the
 * signed-in database, and says in a dialog of the window why a file was not written or not read
 */
@Log
public final class RuleTableFiles
{

	private RuleTableFiles()
	{
	}

	/**
	 * Writes the rule table to the file the user chose. A file that is there is not replaced
	 * without asking (#300)
	 *
	 * @param window
	 *            the window that exports
	 * @param file
	 *            the chosen file
	 * @param rows
	 *            the rows of the table
	 * @param vaultKey
	 *            the encryption with the signed-in database's key file
	 */
	public static void exportTo(final Component window, final File file,
		final List<? extends RuleTableRow<?, ?>> rows, final ObfuscationVaultKey vaultKey)
	{
		if (!OverwriteConfirmation.allowsWriting(window, file, DataClass.DERIVED))
		{
			return;
		}
		try
		{
			StoreFileExtensions.toFile(file, vaultKey.encrypt(ObfuscationRuleTableXml.toXml(rows)));
		}
		// the encryption hands on whatever stopped it as a plain RuntimeException
		catch (IOException | RuntimeException failure)
		{
			log.log(Level.SEVERE, "the rule table was not written to " + file, failure);
			OwnedDialogs.tell(window,
				ObfuscationMessages.format("obfuscation.rule.table.not.exported",
					"The rule table could not be written to {0}: {1}.", file.getPath(),
					reasonOf(failure)),
				ObfuscationMessages.getString("obfuscation.rule.table.not.exported.title",
					"Rule table not exported"),
				JOptionPane.ERROR_MESSAGE);
		}
	}

	/**
	 * Reads the rule table of the file the user chose
	 *
	 * @param window
	 *            the window that imports
	 * @param file
	 *            the chosen file
	 * @param vaultKey
	 *            the encryption with the signed-in database's key file
	 * @param reader
	 *            reads the rules of the window from the decrypted XML
	 * @param <R>
	 *            the type of the window's rows
	 * @return the rows, or nothing when the window has been told why there are none
	 */
	public static <R> Optional<List<R>> importFrom(final Component window, final File file,
		final ObfuscationVaultKey vaultKey, final Function<String, List<R>> reader)
	{
		try
		{
			return Optional.of(reader.apply(decrypted(file, vaultKey)));
		}
		catch (NotDecryptedException refused)
		{
			sayNotImported(window, file, refused.getMessage(), refused);
		}
		catch (RuleTableHoldsAForeignTypeException refused)
		{
			sayNotImported(window, file, ObfuscationRuleTableXml.refusalMessage(refused), refused);
		}
		// what the XML reader throws over a text that is no rule table is its own business
		catch (RuntimeException noRuleTable)
		{
			sayNotImported(window, file,
				ObfuscationMessages.format("obfuscation.rule.table.none.in.file",
					"The file {0} holds no rule table. Nothing was imported.", file.getPath()),
				noRuleTable);
		}
		return Optional.empty();
	}

	private static String decrypted(final File file, final ObfuscationVaultKey vaultKey)
		throws NotDecryptedException
	{
		try
		{
			return vaultKey.decrypt(Files.readAllBytes(file.toPath()));
		}
		catch (IOException | VaultAccessRefusedException failure)
		{
			throw new NotDecryptedException(
				ObfuscationMessages.format("obfuscation.rule.table.not.read",
					"The file {0} could not be read: {1}.\nNothing was imported.", file.getPath(),
					reasonOf(failure)),
				failure);
		}
		// another key and a damaged file end in the same exceptions, so both are named
		catch (RuntimeException failure)
		{
			throw new NotDecryptedException(
				ObfuscationMessages.format("obfuscation.rule.table.not.decrypted",
					"The file {0} could not be decrypted with the key file of this database.\n"
						+ "It was exported in a database with another key file, or it is damaged.\n"
						+ "Nothing was imported.",
					file.getPath()),
				failure);
		}
	}

	private static void sayNotImported(final Component window, final File file,
		final String message, final Exception reason)
	{
		log.log(Level.SEVERE, "the rule table was not imported from " + file, reason);
		OwnedDialogs.tell(window, message, ObfuscationRuleTableXml.refusalTitle(),
			JOptionPane.ERROR_MESSAGE);
	}

	/** The reason in words: the exceptions of the file system often carry the path alone */
	private static String reasonOf(final Exception failure)
	{
		return switch (failure)
		{
			case NoSuchFileException absent -> ObfuscationMessages
				.getString("obfuscation.reason.no.such.file", "there is no such file or folder");
			case AccessDeniedException denied -> ObfuscationMessages
				.getString("obfuscation.reason.access.denied", "access is denied");
			case FileSystemException refused when refused.getReason() != null ->
				refused.getReason();
			default -> failure.getLocalizedMessage() != null
				? failure.getLocalizedMessage()
				: failure.getClass().getSimpleName();
		};
	}

	/** A file gave no text to read rules from; the message is what the window says */
	private static final class NotDecryptedException extends Exception
	{

		private static final long serialVersionUID = 1L;

		private NotDecryptedException(final String message, final Exception cause)
		{
			super(message, cause);
		}
	}
}
