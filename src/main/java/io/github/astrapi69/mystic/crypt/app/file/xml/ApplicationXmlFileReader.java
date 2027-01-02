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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.ObjectStreamException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import java.util.logging.Level;
import java.util.stream.Stream;

import javax.crypto.AEADBadTagException;
import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;

import io.github.astrapi69.crypt.api.algorithm.AesAlgorithm;
import io.github.astrapi69.crypt.api.algorithm.Algorithm;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.model.CryptModel;
import io.github.astrapi69.file.create.FileFactory;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.file.read.ReadFileExtensions;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.algorithm.MysticSymmetricAlgorithm;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyDecryptor;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyGenericDecryptor;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.PasswordType;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;
import io.github.astrapi69.mystic.crypt.pw.PasswordStringDecryptor;
import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;
import lombok.NonNull;
import lombok.extern.java.Log;

@Log
public class ApplicationXmlFileReader
{

	/** The first four bytes of a Java serialization stream: the magic number and the version */
	private static final byte[] OBJECT_STREAM_HEADER = { (byte)0xAC, (byte)0xED, 0x00, 0x05 };

	/** The first four bytes of the key envelope that mystic-crypt writes from 14.0 on */
	private static final byte[] KEY_ENVELOPE_MAGIC = "MCKE".getBytes(StandardCharsets.US_ASCII);

	/**
	 * The newest version of the key envelope this application reads, which is the one it writes;
	 * the version is the byte after the magic
	 */
	private static final int NEWEST_KEY_ENVELOPE = 1;

	public static ApplicationModelBean read(@NonNull MasterPwFileModelBean modelObject)
	{
		PasswordType passwordType = PasswordType.resolve(modelObject.isWithMasterPw(),
			modelObject.isWithKeyFile());
		ApplicationModelBean applicationModelBean;
		if (passwordType.equals(PasswordType.PASSWORD_WITH_PRIVATE_KEY))
		{
			applicationModelBean = readApplicationFileWithPasswordAndPrivateKey(modelObject);
		}
		else if (passwordType.equals(PasswordType.PASSWORD))
		{
			applicationModelBean = readApplicationFileWithPassword(modelObject);
		}
		else
		{
			applicationModelBean = readApplicationFileWithPrivateKey(modelObject);
		}
		if (ReadOnlyVault.reasonOf(applicationModelBean).isEmpty())
		{
			discardTheBackup(modelObject);
		}
		return applicationModelBean;
	}

	/**
	 * Removes the backup a save kept, now that the file it guards was read back successfully: the
	 * read is the proof the new file is good (#847). A failed open never reaches this, so its
	 * backup stays as the way back. Neither does a vault that is read-only for this version: a
	 * newer one wrote the file, this one skips what it does not know in it and vouches for nothing,
	 * and the backup can be the last state it can still write (#866). A backup that cannot be
	 * removed is logged and does not fail the open
	 *
	 * @param modelObject
	 *            the credentials the file was opened with
	 */
	private static void discardTheBackup(final MasterPwFileModelBean modelObject)
	{
		File applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		if (applicationFile == null)
		{
			return;
		}
		try
		{
			VaultFileWriter.discardBackup(applicationFile);
		}
		catch (IOException couldNotRemove)
		{
			log.log(Level.WARNING, "the backup of " + applicationFile + " stays: "
				+ couldNotRemove.getLocalizedMessage(), couldNotRemove);
		}
	}

	/**
	 * Stamps the file that was actually opened onto the model that came out of it.
	 * <p>
	 * A database carries its own path inside its encrypted xml, which is the path it had when it
	 * was last saved. Without this, opening a file that was moved, renamed or copied leaves the
	 * application pointing at where the file used to be, and every later save goes there instead: a
	 * moved file is recreated at the old location holding the new entries, and a copy overwrites
	 * the database it was copied from. Neither says anything.
	 * <p>
	 * The path of the key file is in the xml as well, and the same holds for it: the save of a
	 * database with a password and a key file reads the key from that path. A key file that was
	 * moved since is not there, and the changes cannot be saved; another key that lies there by now
	 * encrypts the database, and the key file that opened it does not open it any more.
	 *
	 * @param applicationModelBean
	 *            the model read out of the file
	 * @param applicationFile
	 *            the file the user actually opened
	 * @param credentials
	 *            what the user signed in with
	 * @return the same model, pointing at the files it was opened with
	 * @throws VaultContentUnreadableException
	 *             when the model holds no sign-in data, which the sign-in takes over
	 */
	private static ApplicationModelBean openedFrom(final ApplicationModelBean applicationModelBean,
		final File applicationFile, final MasterPwFileModelBean credentials)
	{
		MasterPwFileModelBean signInModelBean = signInDataOf(applicationModelBean);
		if (applicationFile == null || credentials == null)
		{
			return applicationModelBean;
		}
		signInModelBean.setApplicationFileInfo(FileInfo.toFileInfo(applicationFile));
		signInModelBean.setSelectedApplicationFilePath(applicationFile.getAbsolutePath());
		// the password is not in the file and must not be: it comes from whoever just signed in,
		// and the model needs it for the next save and for the unlock dialog
		signInModelBean.setMasterPw(credentials.getMasterPw());
		if (credentials.isWithKeyFile() && credentials.getKeyFileInfo() != null)
		{
			File keyFile = credentials.getKeyFileInfo().toFile().getAbsoluteFile();
			signInModelBean.setKeyFileInfo(FileInfo.toFileInfo(keyFile));
			signInModelBean.setSelectedKeyFilePath(keyFile.getPath());
		}
		return applicationModelBean;
	}

	/**
	 * The sign-in data of the model that was read. A vault holds them, and the sign-in takes them
	 * over; content that is a vault and holds none was decrypted and cannot be signed in with
	 *
	 * @param applicationModelBean
	 *            the model read out of the file
	 * @return its sign-in data
	 * @throws VaultContentUnreadableException
	 *             when it holds none
	 */
	private static MasterPwFileModelBean signInDataOf(
		final ApplicationModelBean applicationModelBean)
	{
		if (applicationModelBean == null || applicationModelBean.getMasterPwFileModelBean() == null)
		{
			throw VaultContentUnreadableException.withoutItsSignInData();
		}
		return applicationModelBean.getMasterPwFileModelBean();
	}

	public static ApplicationModelBean readApplicationFileWithPasswordAndPrivateKey(
		MasterPwFileModelBean modelObject)
	{
		File applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		char[] password = modelObject.getMasterPw();
		try
		{
			File keyFile = KeyFileOnDisk.existing(modelObject.getKeyFileInfo());
			return openedFrom(getApplicationModelBean(applicationFile, password, keyFile),
				applicationFile, modelObject);
		}
		catch (Exception exception)
		{
			throw notOpened(Factors.PASSWORD_AND_KEY_FILE, applicationFile, exception);
		}
	}

	public static ApplicationModelBean readApplicationFileWithPrivateKey(
		MasterPwFileModelBean modelObject)
	{
		ApplicationModelBean applicationModelBean;
		File applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		SecurityProviderSupport.ensureBouncyCastle();
		try
		{
			PrivateKey privateKey;
			if (modelObject.getPrivateKeyInfo() != null)
			{
				privateKey = KeyModelExtensions.toPrivateKey(modelObject.getPrivateKeyInfo());
			}
			else
			{
				privateKey = KeyFileOnDisk.readKey(modelObject.getKeyFileInfo(), false);
			}
			applicationModelBean = openedFrom(getApplicationModelBean(applicationFile, privateKey),
				applicationFile, modelObject);
		}
		catch (Exception exception)
		{
			throw notOpened(Factors.KEY_FILE, applicationFile, exception);
		}
		return applicationModelBean;
	}

	public static ApplicationModelBean readApplicationFileWithPassword(
		@NonNull final MasterPwFileModelBean modelObject)
	{
		File applicationFile = FileFactory.newFileQuietly(modelObject.getApplicationFileInfo());
		char[] password = modelObject.getMasterPw();
		try
		{
			return openedFrom(getApplicationModelBean(applicationFile, password), applicationFile,
				modelObject);
		}
		catch (Exception exception)
		{
			throw notOpened(Factors.PASSWORD, applicationFile, exception);
		}
	}

	/**
	 * The factors a sign-in asked for, which decide the title of a refusal and the words that say a
	 * factor was wrong, the unlock prompt's own (#880, #1005)
	 */
	private enum Factors
	{
		PASSWORD_AND_KEY_FILE("both", "dialog.signin.both",
			"Authentication with Password or key file",
			"Password or key file or both are not valid",
			"The master password or the key file is wrong.",
			"If both are right, the file may be damaged. A backup with the extension .bak lies "
				+ "beside it."), KEY_FILE("key.file", "dialog.signin.key.file",
					"Authentication with key file", "Key file is not valid",
					"This key file does not unlock this database.",
					"If it is the right key file, the database may be damaged. A backup with the "
						+ "extension .bak lies beside the database."), PASSWORD("password",
							"dialog.signin.password", "Authentication with Password",
							"Password is not valid", "Wrong master password.",
							"If the password is right, the file may be damaged. A backup with the "
								+ "extension .bak lies beside it.");

		private final String unlockKeySuffix;
		private final String signInKeyPrefix;
		private final String defaultTitle;
		private final String defaultReason;
		private final String defaultWrong;
		private final String defaultBackup;

		Factors(final String unlockKeySuffix, final String signInKeyPrefix,
			final String defaultTitle, final String defaultReason, final String defaultWrong,
			final String defaultBackup)
		{
			this.unlockKeySuffix = unlockKeySuffix;
			this.signInKeyPrefix = signInKeyPrefix;
			this.defaultTitle = defaultTitle;
			this.defaultReason = defaultReason;
			this.defaultWrong = defaultWrong;
			this.defaultBackup = defaultBackup;
		}

		String title()
		{
			return Messages.getString(signInKeyPrefix + ".title", defaultTitle);
		}

		String reason()
		{
			return Messages.getString(signInKeyPrefix + ".reason", defaultReason);
		}

		/**
		 * That a factor is wrong. A damaged database fails the same check, so a second paragraph
		 * names the backup when a save left one beside the database
		 */
		String[] wrong(final File applicationFile)
		{
			String wrong = Messages.getString("unlock.failed." + unlockKeySuffix, defaultWrong);
			return VaultFileWriter.hasBackup(applicationFile)
				? new String[] { wrong,
						Messages.getString(signInKeyPrefix + ".backup", defaultBackup) }
				: new String[] { wrong };
		}
	}

	/**
	 * What the sign-in shows when a database could not be opened, as {@code title::html}. A file
	 * that names a type no database holds says so and names the type, a file that decrypted but
	 * whose content cannot be read says so and names the reason (#624), and a file whose key the
	 * key file opened but whose content is in no known format says that (#650), rather than any of
	 * them being taken for a wrong password or key file. A file the format reader refuses as no
	 * database (an {@link IllegalArgumentException}, or a block size no password database has) says
	 * that, and a failed decryption says in the unlock prompt's words that the password or the key
	 * file is wrong (#1005), and names the backup when one lies beside the database. A decryption
	 * that authenticates nothing whose padding check refused the key, or let it through with
	 * content a wrong key could leave, is such a failed decryption, not a database that was
	 * decrypted ({@link VaultNotDecryptedException}, #1188). A database of the key file alone,
	 * opened with a password as well, says that it opens with its key file alone, one of the master
	 * password alone, opened with a key file, that it opens with its password alone
	 * ({@link VaultOpensWithThePasswordAloneException}), and a file that starts as the layer of a
	 * key file does, with the header of a serialization stream or the magic of the key envelope,
	 * opened with the password alone, says that it is protected with a key file
	 * ({@link VaultNeedsItsKeyFileException}). A database with a password and a key file, opened
	 * with the key file alone, says that it needs its master password
	 * ({@link VaultNeedsItsPasswordException}). A key envelope that is damaged, cut off or of a
	 * newer version says so, and names the backup of a damaged one
	 * ({@link VaultKeyEnvelopeRefusedException}, #849). A database whose container is of a newer
	 * major version says so and names the version ({@link VaultOfANewerVersionException}, #866).
	 * The text of the exception is never shown, and the log names the failure by the types along
	 * its chain ({@link ReaderFailureTrace}). Only a failure that carries a message written for the
	 * user, such as a missing key file, keeps showing it.
	 *
	 * @param factors
	 *            what the sign-in asked for
	 * @param applicationFile
	 *            the database file
	 * @param exception
	 *            what opening threw
	 * @return the exception to throw
	 */
	private static RuntimeException notOpened(final Factors factors, final File applicationFile,
		final Exception exception)
	{
		VaultNotDecryptedException notDecrypted = causeOf(exception,
			VaultNotDecryptedException.class);
		if (notDecrypted != null)
		{
			// logged as it is: it has no cause, and its message is fixed
			log.log(Level.SEVERE, notDecrypted.getMessage(), notDecrypted);
			return refusal(factors.title(), exception, factors.wrong(applicationFile));
		}
		VaultOpensWithTheKeyFileAloneException keyFileAlone = causeOf(exception,
			VaultOpensWithTheKeyFileAloneException.class);
		if (keyFileAlone != null)
		{
			return databaseNotOpened("dialog.vault.key.file.alone",
				"This database opens with its key file alone, without a master password. It was "
					+ "not opened, and the file is unchanged.",
				"", keyFileAlone, exception);
		}
		VaultOpensWithThePasswordAloneException passwordAlone = causeOf(exception,
			VaultOpensWithThePasswordAloneException.class);
		if (passwordAlone != null)
		{
			return databaseNotOpened("dialog.vault.password.alone",
				"This database opens with its master password alone, without a key file. It was "
					+ "not opened, and the file is unchanged.",
				"", passwordAlone, exception);
		}
		VaultNeedsItsKeyFileException needsItsKeyFile = causeOf(exception,
			VaultNeedsItsKeyFileException.class);
		if (needsItsKeyFile != null)
		{
			return databaseNotOpened("dialog.vault.needs.key.file",
				"This database is protected with a key file. Choose its key file as well.", "",
				needsItsKeyFile, exception);
		}
		VaultNeedsItsPasswordException needsItsPassword = causeOf(exception,
			VaultNeedsItsPasswordException.class);
		if (needsItsPassword != null)
		{
			return databaseNotOpened("dialog.vault.needs.password",
				"This database is protected with a master password. Enter its master password as "
					+ "well.",
				"", needsItsPassword, exception);
		}
		VaultKeyEnvelopeRefusedException refusedEnvelope = causeOf(exception,
			VaultKeyEnvelopeRefusedException.class);
		if (refusedEnvelope != null)
		{
			return refusedEnvelope.isOfANewerVersion()
				? databaseNotOpened("dialog.vault.key.envelope.newer",
					"This database was saved in a newer format than this version of the "
						+ "application reads. Open it with a newer version. It was not opened, and "
						+ "the file is unchanged.",
					"", refusedEnvelope, exception)
				: databaseNotOpened("dialog.vault.key.envelope.damaged",
					"This database is damaged or incomplete. It was not opened, and the file is "
						+ "unchanged.",
					"", refusedEnvelope, exception, backupBeside(applicationFile));
		}
		VaultOfANewerVersionException ofANewerVersion = causeOf(exception,
			VaultOfANewerVersionException.class);
		if (ofANewerVersion != null)
		{
			return databaseNotOpened("dialog.vault.container.newer",
				"This database was saved in format version %1$s, which this version of the "
					+ "application does not read. Open it with a newer version. It was not opened, "
					+ "and the file is unchanged.",
				ofANewerVersion.getVersion(), ofANewerVersion, exception);
		}
		VaultHoldsAForeignTypeException foreign = causeOf(exception,
			VaultHoldsAForeignTypeException.class);
		if (foreign != null)
		{
			return databaseNotOpened("dialog.vault.foreign.type",
				"This file names the type %1$s, which no database of this application holds. It "
					+ "was not opened.",
				foreign.getTypeName(), foreign, exception);
		}
		VaultContentUnreadableException unreadable = causeOf(exception,
			VaultContentUnreadableException.class);
		if (unreadable != null)
		{
			return databaseNotOpened("dialog.vault.unreadable",
				"This database was decrypted, but its content could not be read: %1$s. It was not "
					+ "opened, and the file is unchanged.",
				unreadable.getReason(), unreadable, exception);
		}
		VaultFormatUnknownException unknownFormat = causeOf(exception,
			VaultFormatUnknownException.class);
		if (unknownFormat != null)
		{
			return databaseNotOpened("dialog.vault.format.unknown",
				"The key file opened the key of this database, but its content is in no format "
					+ "this version reads (%1$s). It was not opened, and the file is unchanged.",
				unknownFormat.getReason(), unknownFormat, exception);
		}
		if (causeOf(exception, KeyFileUnavailableException.class) != null)
		{
			logByItsTypes(exception);
			return refusal(factors.title(), exception, exception.getMessage());
		}
		if (isNoDatabase(factors, exception))
		{
			return databaseNotOpened("dialog.vault.not.a.database",
				"This file is not a database this application can open. It was not opened, and "
					+ "the file is unchanged.",
				"", ReaderFailureTrace.of(exception), exception);
		}
		logByItsTypes(exception);
		if (causeOf(exception, GeneralSecurityException.class) != null
			|| causeOf(exception, SecurityException.class) != null)
		{
			return refusal(factors.title(), exception, factors.wrong(applicationFile));
		}
		return refusal(factors.title(), exception, factors.reason());
	}

	/**
	 * Whether opening failed because the file is no database of this application: the format reader
	 * refused it ({@link IllegalArgumentException}), or, on a path that reads the key first, the
	 * envelope is not a serialized stream or ends early. A block size no password database has
	 * counts too, but only on the password path, and not when the file starts as the layer of a key
	 * file does: that is a key file's database, refused as {@link VaultNeedsItsKeyFileException}
	 * before this is asked. On a key file path the same exception also comes from a foreign key
	 * smaller than the database's, which is a wrong key file
	 */
	private static boolean isNoDatabase(final Factors factors, final Exception exception)
	{
		return causeOf(exception, IllegalArgumentException.class) != null
			|| causeOf(exception, ObjectStreamException.class) != null
			|| causeOf(exception, EOFException.class) != null || factors == Factors.PASSWORD
				&& causeOf(exception, IllegalBlockSizeException.class) != null;
	}

	/** The sentence that names the backup of a damaged database, when a save left one beside it */
	private static String[] backupBeside(final File applicationFile)
	{
		return VaultFileWriter.hasBackup(applicationFile)
			? new String[] { Messages.getString("dialog.vault.key.envelope.damaged.backup",
				"A backup with the extension .bak lies beside it.") }
			: new String[] { };
	}

	private static RuntimeException refusal(final String title, final Exception exception,
		final String... paragraphs)
	{
		return new SignInRefusedException(title,
			SignInRefusal.asTheDialogShowsIt(title, paragraphs), exception);
	}

	/**
	 * Logs the failure by the type of each exception of its chain and the line a parser names,
	 * never by their messages
	 *
	 * @param failure
	 *            what opening threw
	 */
	private static void logByItsTypes(final Exception failure)
	{
		ReaderFailureTrace toldByItsTypes = ReaderFailureTrace.of(failure);
		log.log(Level.SEVERE, toldByItsTypes.getMessage(), toldByItsTypes);
	}

	/**
	 * A "Database not opened" failure from the bundle keys {@code <keyPrefix>.title} and
	 * {@code <keyPrefix>.message}, whose message names the given detail
	 *
	 * @param keyPrefix
	 *            the bundle key without {@code .title} or {@code .message}
	 * @param defaultMessage
	 *            the message when the bundle has none, with {@code %1$s} for the detail
	 * @param detail
	 *            what the message names, never any of the content
	 * @param cause
	 *            the failure that decides the message, logged: one of the reader's own exceptions,
	 *            whose cause is told by its types, or a failure told by its types
	 * @param exception
	 *            what opening threw
	 * @param furtherParagraphs
	 *            what the dialog says after the message, each a paragraph of its own
	 * @return the exception to throw
	 */
	private static RuntimeException databaseNotOpened(final String keyPrefix,
		final String defaultMessage, final String detail, final Exception cause,
		final Exception exception, final String... furtherParagraphs)
	{
		log.log(Level.SEVERE, cause.getMessage(), cause);
		String notOpenedTitle = Messages.getString(keyPrefix + ".title", "Database not opened");
		// %1$s rather than {0}: the bundle lookup formats braces itself and fills them with null
		String notOpenedReason = String
			.format(Messages.getString(keyPrefix + ".message", defaultMessage), detail);
		String[] paragraphs = Stream
			.concat(Stream.of(notOpenedReason), Stream.of(furtherParagraphs))
			.toArray(String[]::new);
		return refusal(notOpenedTitle, exception, paragraphs);
	}

	private static <T extends Throwable> T causeOf(final Throwable failure, final Class<T> type)
	{
		for (Throwable cause = failure; cause != null; cause = cause.getCause())
		{
			if (type.isInstance(cause))
			{
				return type.cast(cause);
			}
		}
		return null;
	}

	public static ApplicationModelBean getApplicationModelBean(File applicationFile,
		char[] password) throws Exception
	{
		// the marker in the file decides which of the two formats this is, and with it what a
		// failure means: the format it names authenticates, the one before it does not (#1188)
		return PasswordVaultFormat.isInCurrentFormat(applicationFile)
			? DecryptedVaultContent.behindThePassword(PasswordLayerOpening
				.contentOf(Files.readAllBytes(applicationFile.toPath()), password))
			: writtenBeforeTheMarker(applicationFile, password);
	}

	/**
	 * The model of a database of the password alone in the format before the marker, whose
	 * decryption authenticates nothing: content a wrong key could leave is a wrong password (#1188)
	 */
	private static ApplicationModelBean writtenBeforeTheMarker(final File applicationFile,
		final char[] password) throws Exception
	{
		try
		{
			return DecryptedVaultContent
				.ofTheXml(PasswordVaultFormat.decryptLegacy(applicationFile, password));
		}
		catch (BadPaddingException | VaultContentUnreadableException
			| VaultHoldsAForeignTypeException failure)
		{
			if (!isWhatAWrongKeyLeaves(failure))
			{
				throw failure;
			}
		}
		catch (IllegalBlockSizeException failure)
		{
			// a block size no password database has is no database, except for the envelope of a
			// key file
			refuseAKeyFileEnvelope(applicationFile);
			throw failure;
		}
		// a key file's envelope whose length is a multiple of the block size ends at the padding
		// check, and is no wrong password either
		refuseAKeyFileEnvelope(applicationFile);
		// the password did not decrypt the database (#1188)
		throw new VaultNotDecryptedException();
	}

	/**
	 * Refuses the envelope of a key file, which a password alone did not decrypt: that database
	 * needs its key file as well. Asked only after the password failed, so that a database of the
	 * password alone which begins with the same four bytes by chance still opens
	 *
	 * @param applicationFile
	 *            the database file
	 * @throws IOException
	 *             if the file cannot be read
	 */
	private static void refuseAKeyFileEnvelope(final File applicationFile) throws IOException
	{
		if (isAKeyFileEnvelope(Files.readAllBytes(applicationFile.toPath())))
		{
			throw new VaultNeedsItsKeyFileException();
		}
	}

	/**
	 * Refuses a database of the master password alone on a path that opens with a key file: only
	 * such a database begins with the marker of the password's envelope. One written before 8.2 has
	 * no marker, begins with the bytes of a cipher and stays a file that is no database here
	 *
	 * @param applicationFile
	 *            the database file
	 * @throws IOException
	 *             if the file cannot be read
	 */
	private static void refuseADatabaseOfThePasswordAlone(final File applicationFile)
		throws IOException
	{
		if (PasswordVaultFormat.isInCurrentFormat(applicationFile))
		{
			throw new VaultOpensWithThePasswordAloneException();
		}
	}

	/**
	 * Whether a file begins the way the layer of a key file does: with the header of a Java
	 * serialization stream, as every release up to mystic-crypt 13 wrote it, or with the magic of
	 * the key envelope that mystic-crypt writes from 14.0 on. A database of the password alone
	 * begins with the marker of the current format, or with the first block of a cipher, which is
	 * one of these about once in 2^31 files
	 *
	 * @param fileBytes
	 *            the database file
	 * @return true if the file is the envelope of a key file
	 */
	private static boolean isAKeyFileEnvelope(final byte[] fileBytes)
	{
		return startsWith(fileBytes, OBJECT_STREAM_HEADER)
			|| startsWith(fileBytes, KEY_ENVELOPE_MAGIC);
	}

	private static boolean startsWith(final byte[] fileBytes, final byte[] header)
	{
		return fileBytes.length >= header.length
			&& Arrays.equals(Arrays.copyOf(fileBytes, header.length), header);
	}

	public static ApplicationModelBean getApplicationModelBean(File applicationFile,
		char[] password, File keyFile) throws Exception
	{
		// before the key is read: whatever is chosen as the key file, this database takes none
		refuseADatabaseOfThePasswordAlone(applicationFile);
		PrivateKey privateKey = KeyFileOnDisk.readKey(keyFile, true);
		byte[] encryptedBytes = ReadFileExtensions.readFileToBytearray(applicationFile);
		ApplicationModelBean applicationModelBean = startsWith(encryptedBytes, KEY_ENVELOPE_MAGIC)
			? behindTheKeyEnvelopeAndThePassword(
				contentOfTheKeyEnvelope(privateKey, encryptedBytes), password)
			: behindThePasswordLayerBeforeNine(decryptedWithKeyFile(privateKey, encryptedBytes),
				password);
		// the key is not in the file and must not be (#350): it comes from the key file whoever
		// signed in just picked, and the model needs it for the next save and for the plugins that
		// read it. The key-only path below does the same thing for the same reason
		signInDataOf(applicationModelBean)
			.setPrivateKeyInfo(KeyModelExtensions.toKeyModel(privateKey));
		return applicationModelBean;
	}

	/**
	 * The model of a database with a password and a key file, from what its key envelope held. The
	 * marker says which password layer that is: the one of format 9.0, which authenticates, so that
	 * a password it refuses is a wrong password and nothing else is tried (#866), or the text the
	 * releases before it wrote
	 *
	 * @param content
	 *            what the key envelope held; overwritten
	 * @param password
	 *            the master password; read, not modified
	 * @return the model
	 * @throws Exception
	 *             when the password does not decrypt the layer, or its content cannot be read
	 */
	static ApplicationModelBean behindTheKeyEnvelopeAndThePassword(final byte[] content,
		final char[] password) throws Exception
	{
		if (!PasswordVaultFormat.isCurrentFormat(content))
		{
			return behindThePasswordLayerBeforeNine(
				DecryptedVaultContent.textBehindTheKeyFile(content), password);
		}
		try
		{
			return DecryptedVaultContent
				.behindBothFactors(contentOfThePasswordLayer(content, password));
		}
		finally
		{
			// still encrypted with the password, but the key file no longer stands before it
			SecretBuffers.wipe(content);
		}
	}

	/**
	 * What the password layer of format 9.0 holds. A layer that was cut off or names a number of
	 * rounds no version writes is in no format this version reads: the key file opened the envelope
	 * around it, which authenticates it, so it is neither damaged nor a wrong password
	 *
	 * @param passwordLayer
	 *            the password layer; read, not modified
	 * @param password
	 *            the master password; read, not modified
	 * @return the content, in an array the caller is expected to overwrite
	 * @throws VaultFormatUnknownException
	 *             when the layer is no password layer behind its marker
	 * @throws GeneralSecurityException
	 *             when the password does not open the layer
	 */
	private static byte[] contentOfThePasswordLayer(final byte[] passwordLayer,
		final char[] password) throws GeneralSecurityException
	{
		try
		{
			return PasswordLayerOpening.contentOf(passwordLayer, password);
		}
		catch (IllegalArgumentException | SecurityException refused)
		{
			// the library refuses a layer too short for its cipher as the cause of a failed opening
			if (causeOf(refused, IllegalArgumentException.class) != null)
			{
				throw new VaultFormatUnknownException(refused);
			}
			throw refused;
		}
	}

	/**
	 * The model behind the password layer the releases before 9.0 wrote: Base64 text, whose
	 * decryption authenticates nothing
	 *
	 * @param passwordLayer
	 *            what the key file opened
	 * @param password
	 *            the master password; read, not modified
	 * @return the model
	 * @throws Exception
	 *             when the password does not decrypt the layer, or its content cannot be read
	 */
	private static ApplicationModelBean behindThePasswordLayerBeforeNine(final String passwordLayer,
		final char[] password) throws Exception
	{
		requireAPasswordLayer(passwordLayer);
		// one unwipeable copy of the master password, and one of the xml: this path decrypts
		// through PasswordStringDecryptor, which takes a String and is a library class that is not
		// changed from this repository (#294, architecture.md)
		String passwordText = String.valueOf(password);
		// the password layer authenticates in neither of its formats (#1188): when the password
		// does not decrypt it, the database was not decrypted
		return behindThePasswordLayer(passwordLayer, passwordText)
			.orElseThrow(VaultNotDecryptedException::new);
	}

	/**
	 * The model behind the password layer, or nothing when the password did not decrypt it: both
	 * formats refused the key, or one of them let it through and what came out is content a wrong
	 * key could leave, and the layer does not read in 8's format either
	 * ({@link #readTheWayEightWroteIt}). Each of these is the same answer: the password did not
	 * decrypt the layer
	 *
	 * @param passwordLayer
	 *            the password layer, in Base64
	 * @param passwordText
	 *            the master password
	 * @return the model, or empty when the password did not decrypt the layer
	 * @throws Exception
	 *             when the content cannot be read for another reason
	 */
	private static Optional<ApplicationModelBean> behindThePasswordLayer(final String passwordLayer,
		final String passwordText) throws Exception
	{
		String xml;
		try
		{
			xml = decryptedWithPassword(passwordLayer, passwordText);
		}
		catch (GeneralSecurityException refusedByBothFormats)
		{
			// the answer, not a failure to pass on: the password did not decrypt the layer, which
			// the caller reports and the sign-in records as such
			return Optional.empty();
		}
		try
		{
			return Optional.of(DecryptedVaultContent.ofTheXml(xml.toCharArray()));
		}
		catch (VaultContentUnreadableException | VaultHoldsAForeignTypeException failure)
		{
			if (!isWhatAWrongKeyLeaves(failure))
			{
				throw failure;
			}
			return readTheWayEightWroteIt(passwordLayer, passwordText);
		}
	}

	/**
	 * Whether a failure of a decryption that authenticates nothing is what a wrong key leaves: the
	 * padding check refused the key, or let it through by chance - about once in 256 tries - and
	 * what came out is no xml at all, or a root the reader fails on before it converts anything: a
	 * name it cannot decode or resolve, or a type other than the vault (#1188). Well-formed xml
	 * whose root is the vault stays what it is on these paths as on every other, the database that
	 * was decrypted and holds what this version cannot build (#624), as a newer version's database
	 * does
	 *
	 * @param failure
	 *            what the decryption or the reader threw
	 * @return true if a wrong key leaves such a failure
	 */
	private static boolean isWhatAWrongKeyLeaves(final Exception failure)
	{
		if (failure instanceof VaultContentUnreadableException unreadable)
		{
			return unreadable.isNoXml() || unreadable.isAtTheRoot();
		}
		if (failure instanceof VaultHoldsAForeignTypeException foreign)
		{
			return foreign.isAtTheRoot();
		}
		return failure instanceof BadPaddingException;
	}

	/**
	 * Requires that what the key file opened is a password layer, which is Base64. A database of
	 * the key file alone holds the vault's xml there instead, and says so; anything else is in no
	 * format this version reads
	 *
	 * @param passwordLayer
	 *            what the key file opened
	 * @throws VaultOpensWithTheKeyFileAloneException
	 *             when it is the xml of a database of the key file alone
	 * @throws VaultFormatUnknownException
	 *             when it is neither a password layer nor xml
	 */
	private static void requireAPasswordLayer(final String passwordLayer)
	{
		try
		{
			Base64.getDecoder().decode(passwordLayer);
		}
		catch (IllegalArgumentException noBase64)
		{
			if (couldBeginAnXmlDocument(passwordLayer))
			{
				throw new VaultOpensWithTheKeyFileAloneException();
			}
			throw new VaultFormatUnknownException(noBase64);
		}
	}

	/**
	 * Whether the text could begin an xml document: after white space and a byte order mark, a
	 * {@code <}
	 */
	private static boolean couldBeginAnXmlDocument(final String text)
	{
		int index = 0;
		while (index < text.length() && " \t\r\n\uFEFF".indexOf(text.charAt(index)) >= 0)
		{
			index++;
		}
		return index < text.length() && text.charAt(index) == '<';
	}

	public static ApplicationModelBean getApplicationModelBean(File applicationFile, File keyFile)
		throws Exception
	{
		return getApplicationModelBean(applicationFile, KeyFileOnDisk.readKey(keyFile, false));
	}

	public static ApplicationModelBean getApplicationModelBean(File applicationFile,
		PrivateKey privateKey) throws Exception
	{
		refuseADatabaseOfThePasswordAlone(applicationFile);
		byte[] encryptedBytes = ReadFileExtensions.readFileToBytearray(applicationFile);
		ApplicationModelBean applicationModelBean = startsWith(encryptedBytes, KEY_ENVELOPE_MAGIC)
			? DecryptedVaultContent
				.behindTheKeyFile(contentOfTheKeyEnvelope(privateKey, encryptedBytes))
			: DecryptedVaultContent
				.ofTheTextBehindTheKeyFile(decryptedWithKeyFile(privateKey, encryptedBytes));
		signInDataOf(applicationModelBean)
			.setPrivateKeyInfo(KeyModelExtensions.toKeyModel(privateKey));
		return applicationModelBean;
	}

	/**
	 * The password layer of a database with a password and a key file, in the format this version
	 * writes or in the one 8 wrote: {@code PBEWithMD5AndDES} with the fixed salt (mystic-crypt 9),
	 * which the next save replaces (#650). Neither layer authenticates, so when both fail the
	 * failure stays the current format's, and the password is called not valid as before
	 *
	 * @param encryptedXml
	 *            the password layer, in Base64
	 * @param passwordText
	 *            the master password
	 * @return the xml
	 * @throws Exception
	 *             when the password does not decrypt it in either format
	 */
	static String decryptedWithPassword(final String encryptedXml, final String passwordText)
		throws Exception
	{
		try
		{
			return new PasswordStringDecryptor(passwordText).decrypt(encryptedXml);
		}
		catch (GeneralSecurityException notTheCurrentFormat)
		{
			try
			{
				return PasswordVaultFormat.decryptLegacy(Base64.getDecoder().decode(encryptedXml),
					passwordText);
			}
			catch (GeneralSecurityException notTheFormatOfEight)
			{
				notTheCurrentFormat.addSuppressed(notTheFormatOfEight);
				throw notTheCurrentFormat;
			}
		}
	}

	/**
	 * The model behind the password layer read the way 8 wrote it, for a layer whose decryption
	 * gave back content a wrong key could leave. This version's format is tried first, and a layer
	 * of 8 whose length after the salt is a whole number of that format's cipher blocks passes its
	 * padding check for about one password in 256: the text it then gives back is noise, at every
	 * sign-in, and the layer is one that only 8's format reads. Only a layer that reads in 8's
	 * format changes the outcome; when it does not, the password did not decrypt the layer, and a
	 * wrong password is still a wrong password (#1188)
	 *
	 * @param encryptedXml
	 *            the password layer, in Base64
	 * @param passwordText
	 *            the master password
	 * @return the model, or empty when the layer does not read in 8's format
	 * @throws Exception
	 *             when the layer cannot be decrypted for another reason than the password
	 */
	private static Optional<ApplicationModelBean> readTheWayEightWroteIt(final String encryptedXml,
		final String passwordText) throws Exception
	{
		try
		{
			return Optional.of(DecryptedVaultContent.ofTheXml(PasswordVaultFormat
				.decryptLegacy(Base64.getDecoder().decode(encryptedXml), passwordText)
				.toCharArray()));
		}
		catch (GeneralSecurityException | VaultContentUnreadableException
			| VaultHoldsAForeignTypeException notTheFormatOfEightEither)
		{
			// the outcome is the one the first decryption gave, which the caller reports
			return Optional.empty();
		}
	}

	/**
	 * The content behind the key that the key file opens, in the format this version writes or in
	 * the one 8 wrote. 8 encrypted the content with plain AES (mystic-crypt 9), and everything
	 * since 8.1.1 with AES-GCM, and both wrap the key the same way. A wrong key file fails at that
	 * key and stays a wrong key file; a failed GCM tag means the key was right and the content
	 * older, so the content is read the way 8 wrote it, and the next save writes the current format
	 * (#650). Content that neither reads is reported as an unknown format, never as a wrong key
	 * file. The key envelope of mystic-crypt 14.0 names its format, so it does not come here
	 * ({@link #contentOfTheKeyEnvelope}).
	 *
	 * @param privateKey
	 *            the key from the key file
	 * @param encryptedBytes
	 *            the file's bytes, which do not start with the magic of the key envelope
	 * @return the content
	 * @throws Exception
	 *             when the key file does not open the key, or the content cannot be read
	 */
	static String decryptedWithKeyFile(final PrivateKey privateKey, final byte[] encryptedBytes)
		throws Exception
	{
		try
		{
			return decryptedWith(privateKey, MysticSymmetricAlgorithm.AES_GCM_NO_PADDING,
				encryptedBytes);
		}
		catch (AEADBadTagException notTheCurrentFormat)
		{
			try
			{
				return decryptedWith(privateKey, AesAlgorithm.AES, encryptedBytes);
			}
			catch (GeneralSecurityException | IOException
				| IllegalArgumentException notTheFormatOfEight)
			{
				notTheFormatOfEight.addSuppressed(notTheCurrentFormat);
				throw new VaultFormatUnknownException(notTheFormatOfEight);
			}
		}
	}

	/**
	 * The content of a key envelope. The library refuses a header it cannot read with an
	 * {@link IllegalArgumentException}, and a header or a content that was changed or cut off after
	 * the key file opened the key with a failed tag; both are the envelope's fault, not the key
	 * file's (#849). A key file that does not open the key fails before that and stays a wrong key
	 * file, and so does an envelope whose encrypted key was damaged, which looks the same.
	 *
	 * @param privateKey
	 *            the key from the key file
	 * @param envelope
	 *            the file's bytes, which start with the magic of the envelope
	 * @return the content, in an array the caller is expected to overwrite
	 * @throws VaultKeyEnvelopeRefusedException
	 *             when the envelope is damaged, cut off or of a newer version
	 * @throws Exception
	 *             when the key file does not open the key
	 */
	private static byte[] contentOfTheKeyEnvelope(final PrivateKey privateKey,
		final byte[] envelope) throws Exception
	{
		try
		{
			return decryptorOf(privateKey, MysticSymmetricAlgorithm.AES_GCM_NO_PADDING)
				.decrypt(envelope);
		}
		catch (AEADBadTagException | IllegalArgumentException refused)
		{
			throw namesANewerVersion(envelope)
				? VaultKeyEnvelopeRefusedException.newerThanThisVersionReads(refused)
				: VaultKeyEnvelopeRefusedException.damaged(refused);
		}
	}

	/** Whether a key envelope names a newer version, in the byte after its magic */
	private static boolean namesANewerVersion(final byte[] envelope)
	{
		return envelope.length > KEY_ENVELOPE_MAGIC.length
			&& Byte.toUnsignedInt(envelope[KEY_ENVELOPE_MAGIC.length]) > NEWEST_KEY_ENVELOPE;
	}

	private static String decryptedWith(final PrivateKey privateKey,
		final Algorithm symmetricAlgorithm, final byte[] encryptedBytes) throws Exception
	{
		PrivateKeyGenericDecryptor<String> genericDecryptor = new PrivateKeyGenericDecryptor<>(
			decryptorOf(privateKey, symmetricAlgorithm));
		return genericDecryptor.decrypt(encryptedBytes);
	}

	private static PrivateKeyDecryptor decryptorOf(final PrivateKey privateKey,
		final Algorithm symmetricAlgorithm) throws GeneralSecurityException, IOException
	{
		CryptModel<Cipher, PrivateKey, byte[]> decryptModel = CryptModel
			.<Cipher, PrivateKey, byte[]> builder().key(privateKey).build();
		return new PrivateKeyDecryptor(decryptModel, symmetricAlgorithm);
	}
}
