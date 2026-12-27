/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.Security;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.UnaryOperator;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import javax.crypto.AEADBadTagException;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * A database saved with a key file starts with the key envelope of the library, whose header is in
 * the clear: the marker, the version, two ids and the lengths of its parts. A database whose
 * envelope is damaged, cut off or of a newer version is refused with a text that says so (#849),
 * with the right key file and, where it needs one, the right password. Only the bytes are changed:
 * every database here is written by the application's own writer
 */
class AKeyFileDatabaseSaysWhyItIsRefusedTest
{

	private static final String DAMAGED = "This database is damaged or incomplete. It was not opened, and the file is unchanged.";

	private static final String BACKUP = "A backup with the extension .bak lies beside it.";

	private static final String NEWER = "This database was saved in a newer format than this version of the application reads. Open it with a newer version. It was not opened, and the file is unchanged.";

	private static final String NOT_A_DATABASE = "This file is not a database this application can open. It was not opened, and the file is unchanged.";

	private static final String WRONG_KEY_FILE = "This key file does not unlock this database.";

	private static final String RECORDED_DAMAGED = "The key envelope of the database is damaged or incomplete.";

	private static final String RECORDED_NEWER = "The key envelope of the database is of a newer version than this application reads.";

	/** The offset of the version in the envelope, after the four bytes of the marker */
	private static final int VERSION = 4;

	/** The offset of the id of the key transport */
	private static final int KEY_TRANSPORT = 5;

	/** The offset of the id of the cipher */
	private static final int CIPHER = 6;

	/** The length of the marker, the version, the two ids and the length of the encrypted key */
	private static final int FIXED_HEADER = 9;

	/** The logger of the reader, as its records name it */
	private static final Logger READER = Logger.getLogger(ApplicationXmlFileReader.class.getName());

	@TempDir
	File directory;

	private final char[] passwordOfTheVault = TestPasswords.throwaway().toCharArray();

	private final List<LogRecord> records = new ArrayList<>();

	private final Handler recorder = new Handler()
	{
		@Override
		public synchronized void publish(final LogRecord logRecord)
		{
			records.add(logRecord);
		}

		@Override
		public void flush()
		{
		}

		@Override
		public void close()
		{
		}
	};

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@BeforeEach
	void recordTheReader()
	{
		recorder.setLevel(Level.ALL);
		READER.addHandler(recorder);
	}

	@AfterEach
	void stopRecording()
	{
		READER.removeHandler(recorder);
	}

	/** One change of the bytes of a database, with the text its refusal shows */
	private record Change(String name, UnaryOperator<byte[]> bytes, String shown, String recorded,
		Class<? extends Exception> cause) {
	}

	private static Change damaged(final String name, final Class<? extends Exception> cause,
		final UnaryOperator<byte[]> bytes)
	{
		return new Change(name, bytes, DAMAGED, RECORDED_DAMAGED, cause);
	}

	private static Change newer(final String name, final UnaryOperator<byte[]> bytes)
	{
		return new Change(name, bytes, NEWER, RECORDED_NEWER, IllegalArgumentException.class);
	}

	private static byte[] with(final byte[] written, final int offset, final int value)
	{
		byte[] changed = written.clone();
		changed[offset] = (byte)value;
		return changed;
	}

	/** Each change on a database of the key file alone and on one with a password as well */
	static Stream<Arguments> everyChangeOfTheEnvelope()
	{
		Class<? extends Exception> refusedByItsHeader = IllegalArgumentException.class;
		Class<? extends Exception> refusedByItsTag = AEADBadTagException.class;
		return Stream
			.of(newer("the next version", written -> with(written, VERSION, written[VERSION] + 1)),
				newer("the highest version a byte names", written -> with(written, VERSION, 0xFF)),
				damaged("a version there never was", refusedByItsHeader,
					written -> with(written, VERSION, 0)),
				damaged(
					"an unknown key transport", refusedByItsHeader,
					written -> with(written, KEY_TRANSPORT, 0)),
				damaged("an unknown cipher", refusedByItsHeader,
					written -> with(written, CIPHER, 0)),
				damaged("cut off after its marker", refusedByItsHeader,
					written -> Arrays.copyOf(written, VERSION)),
				damaged("cut off after its version", refusedByItsHeader,
					written -> Arrays.copyOf(written, VERSION + 1)),
				damaged("cut off within its encrypted key", refusedByItsHeader,
					written -> Arrays.copyOf(written, FIXED_HEADER + 100)),
				damaged("cut off in the middle of its content", refusedByItsTag,
					written -> Arrays.copyOf(written, written.length / 2)),
				damaged("without its last byte", refusedByItsTag,
					written -> Arrays.copyOf(written, written.length - 1)),
				damaged("with one bit of its content changed", refusedByItsTag,
					written -> with(written, written.length - 1, written[written.length - 1] ^ 1)))
			.flatMap(change -> Stream.of(
				Arguments.of("the key file alone", false, change.name(), change),
				Arguments.of("a password and a key file", true, change.name(), change)));
	}

	@ParameterizedTest(name = "a database of {0}, {2}: refused with the reason, and the reader records it")
	@MethodSource("everyChangeOfTheEnvelope")
	void aChangedEnvelope_isRefusedWithTheReason(final String protection,
		final boolean withThePassword, final String name, final Change change) throws Exception
	{
		File keyFile = pem();
		File database = written(keyFile, withThePassword);
		byte[] changed = change.bytes().apply(Files.readAllBytes(database.toPath()));
		Files.write(database.toPath(), changed);

		RuntimeException refused = open(database, keyFile, withThePassword);

		assertEquals("<html><body width='350'><h2>Database not opened</h2><p>" + change.shown(),
			shownBy(refused));
		assertEquals(List.of("SEVERE " + change.recorded() + " "
			+ List.of(change.recorded(), change.cause().getName())), recorded());
		assertArrayEquals(changed, Files.readAllBytes(database.toPath()), "the file is unchanged");
	}

	@Test
	@DisplayName("a damaged database with a backup beside it: the refusal names the backup")
	void aDamagedDatabase_namesTheBackupBesideIt() throws Exception
	{
		File keyFile = pem();
		File database = written(keyFile, false);
		byte[] bytes = Files.readAllBytes(database.toPath());
		Files.write(database.toPath(), Arrays.copyOf(bytes, bytes.length / 2));
		Files.write(new File(database.getPath() + ".bak").toPath(), bytes);

		RuntimeException refused = open(database, keyFile, false);

		assertTrue(refused.getMessage().endsWith("<p>" + DAMAGED + "<p>" + BACKUP),
			refused::getMessage);
	}

	@Test
	@DisplayName("a database of a newer version with a backup beside it: nothing is damaged, so the refusal does not name the backup")
	void aNewerDatabase_doesNotNameTheBackup() throws Exception
	{
		File keyFile = pem();
		File database = written(keyFile, false);
		byte[] bytes = Files.readAllBytes(database.toPath());
		Files.write(database.toPath(), with(bytes, VERSION, bytes[VERSION] + 1));
		Files.write(new File(database.getPath() + ".bak").toPath(), bytes);

		RuntimeException refused = open(database, keyFile, false);

		assertTrue(refused.getMessage().endsWith("<p>" + NEWER), refused::getMessage);
	}

	@Test
	@DisplayName("a file whose marker is changed is no key envelope any more, and stays no database")
	void aChangedMarker_isNoDatabase() throws Exception
	{
		File keyFile = pem();
		File database = written(keyFile, false);
		Files.write(database.toPath(), with(Files.readAllBytes(database.toPath()), 0, 'X'));

		RuntimeException refused = open(database, keyFile, false);

		assertTrue(refused.getMessage().endsWith("<p>" + NOT_A_DATABASE), refused::getMessage);
	}

	static Stream<Arguments> keysOfAnother()
	{
		return Stream.of(Arguments.of("another RSA key", KeyPairGeneratorAlgorithm.RSA, 2048),
			Arguments.of("a key no RSA cipher takes", KeyPairGeneratorAlgorithm.EC, 256));
	}

	@ParameterizedTest(name = "{0} on an unchanged database: a wrong key file, not a damaged database")
	@MethodSource("keysOfAnother")
	void anotherKey_isAWrongKeyFile(final String name, final KeyPairGeneratorAlgorithm algorithm,
		final int bits) throws Exception
	{
		File database = written(pem(), false);

		RuntimeException refused = open(database, pem(algorithm, bits), false);

		assertTrue(refused.getMessage().endsWith("<p>" + WRONG_KEY_FILE), refused::getMessage);
	}

	@Test
	@DisplayName("the unchanged database opens, with the key file alone and with a password as well")
	void theUnchangedDatabase_opens() throws Exception
	{
		for (boolean withThePassword : new boolean[] { false, true })
		{
			File keyFile = pem();
			File database = written(keyFile, withThePassword);
			assertEquals("MCKE", new String(Files.readAllBytes(database.toPath()), 0, VERSION,
				StandardCharsets.US_ASCII), "the envelope the changes above are made in");

			ApplicationModelBean opened = ApplicationXmlFileReader
				.read(credentials(database, keyFile, withThePassword));

			assertEquals(database.getAbsolutePath(),
				opened.getMasterPwFileModelBean().getSelectedApplicationFilePath());
		}
	}

	@Test
	@DisplayName("the German texts of both refusals")
	void theGermanTexts()
	{
		ResourceBundle german = ResourceBundle.getBundle("ui.messages", Locale.GERMAN);

		assertEquals(
			"Diese Datenbank ist beschädigt oder unvollständig. Sie wurde nicht geöffnet, die Datei ist unverändert.",
			german.getString("dialog.vault.key.envelope.damaged.message"));
		assertEquals("Neben ihr liegt eine Sicherung mit der Endung .bak.",
			german.getString("dialog.vault.key.envelope.damaged.backup"));
		assertEquals(
			"Diese Datenbank wurde in einem neueren Format gespeichert, als diese Version der Anwendung liest. Öffne sie mit einer neueren Version. Sie wurde nicht geöffnet, die Datei ist unverändert.",
			german.getString("dialog.vault.key.envelope.newer.message"));
		for (String refusal : new String[] { "damaged", "newer" })
		{
			assertEquals("Datenbank nicht geöffnet",
				german.getString("dialog.vault.key.envelope." + refusal + ".title"));
		}
	}

	/** The html of the refusal, without the title the sign-in dialog takes from its front */
	private static String shownBy(final RuntimeException refused)
	{
		return ((SignInRefusedException)refused).getHtml();
	}

	/** Each record of the reader by its level, its message and the messages along its exception */
	private List<String> recorded()
	{
		List<String> recorded = new ArrayList<>();
		for (LogRecord logRecord : List.copyOf(records))
		{
			List<String> messages = new ArrayList<>();
			for (Throwable link = logRecord.getThrown(); link != null; link = link.getCause())
			{
				messages.add(link.getMessage());
			}
			recorded.add(logRecord.getLevel() + " " + logRecord.getMessage() + " " + messages);
		}
		return recorded;
	}

	private File pem() throws Exception
	{
		return pem(KeyPairGeneratorAlgorithm.RSA, 2048);
	}

	private File pem(final KeyPairGeneratorAlgorithm algorithm, final int bits) throws Exception
	{
		KeyPair key = KeyPairFactory.newKeyPair(algorithm, bits);
		File keyFile = File.createTempFile("key-", ".pem", directory);
		PrivateKeyWriter.writeInPemFormat(key.getPrivate(), keyFile);
		return keyFile;
	}

	/** A database the application's own writer saved */
	private File written(final File keyFile, final boolean withThePassword) throws Exception
	{
		File database = new File(directory,
			withThePassword ? "with-both.mcrdb" : "key-file-alone.mcrdb");
		if (withThePassword)
		{
			return UnauthenticatedVaults.savedWithBoth(database, keyFile, passwordOfTheVault);
		}
		ApplicationModelBean model = SampleVaults.aVaultWith(entry -> {
		});
		model.setMasterPwFileModelBean(credentials(database, keyFile, false));
		ApplicationXmlFileStoreWorker.saveToFileWithPrivateKey(model);
		return database;
	}

	private RuntimeException open(final File database, final File keyFile,
		final boolean withThePassword)
	{
		records.clear();
		MasterPwFileModelBean credentials = credentials(database, keyFile, withThePassword);
		return assertThrows(RuntimeException.class,
			() -> ApplicationXmlFileReader.read(credentials));
	}

	private MasterPwFileModelBean credentials(final File database, final File keyFile,
		final boolean withThePassword)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(database))
			.selectedApplicationFilePath(database.getAbsolutePath())
			.keyFileInfo(FileInfo.toFileInfo(keyFile))
			.masterPw(withThePassword ? passwordOfTheVault.clone() : null)
			.withMasterPw(withThePassword).withKeyFile(true).minPasswordLength(6).build();
	}
}
