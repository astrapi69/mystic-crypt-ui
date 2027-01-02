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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.SignInType;
import io.github.astrapi69.mystic.crypt.plugin.vault.ModelVaultState;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;
import io.github.astrapi69.mystic.crypt.vault.VaultCloseSupport;

/**
 * A database saved in format 9.0 (#866) is opened by a version that does not write that format: its
 * content is shown, it stays read-only and says which format it is in, and what this version cannot
 * read is refused with the reason, never as a wrong password or a wrong key file. The databases
 * here hold the container of docs/vault-container-9.0.md in the envelope of their sign-in variant.
 */
class AVaultOfFormatNineOpensReadOnlyTest
{

	private static final String NEWER = "This database was saved in format version 10.3, which this version of the application does not read. Open it with a newer version. It was not opened, and the file is unchanged.";

	private static final String READ_ONLY = "This database is in format version %1$s, which this version of the application reads and does not write. It is open read-only. Open it with a version that writes format version %1$s to change it.";

	private static final String NEEDS_ITS_KEY_FILE = "This database is protected with a key file. Choose its key file as well.";

	private static final String SAYS_THAT_IT_NEEDS_BOTH = "This database is protected with a master password. Enter its master password as well.";

	private static final String OPENS_WITH_ITS_MASTER_ALONE = "This database opens with its master password alone, without a key file. It was not opened, and the file is unchanged.";

	private static final String IN_NO_FORMAT_THIS_VERSION_READS = "The key file opened the key of this database, but its content is in no format this version reads (%1$s). It was not opened, and the file is unchanged.";

	private static final String OPENS_WITH_THE_KEY_FILE_ALONE = "This database opens with its key file alone, without a master password. It was not opened, and the file is unchanged.";

	@TempDir
	File directory;

	private final char[] passwordOfTheVault = TestPasswords.throwawayChars();

	/** What a database is protected with */
	enum Protection
	{
		PASSWORD(SignInType.PASSWORD, true, false), KEY_FILE(SignInType.PRIVATE_KEY, false,
			true), BOTH(SignInType.PASSWORD_AND_PRIVATE_KEY, true, true);

		private final SignInType signInType;
		private final boolean withAPassword;
		private final boolean withAKeyFile;

		Protection(final SignInType signInType, final boolean withAPassword,
			final boolean withAKeyFile)
		{
			this.signInType = signInType;
			this.withAPassword = withAPassword;
			this.withAKeyFile = withAKeyFile;
		}
	}

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@ParameterizedTest(name = "{0}: every entry is there, with its attachments and its identifier")
	@EnumSource(Protection.class)
	void theContent_isThere(final Protection protection) throws Exception
	{
		UUID identifier = UUID.randomUUID();
		ApplicationModelBean written = SampleVaults.aVaultWith(entry -> entry.setId(identifier));
		List<String> expected = SampleVaults.entryLines(written);
		Vault vault = saved(protection, FormatNineVaults.containerOf(written));

		ApplicationModelBean opened = vault.open();

		assertEquals(expected, SampleVaults.entryLines(opened));
		assertFalse(opened.isDirty(), "opening it changed nothing");
		MysticCryptEntryModelBean first = SampleVaults.entriesOf(opened, "root").getFirst();
		assertEquals(identifier, first.getId());
		assertArrayEquals("the recovery codes".getBytes(StandardCharsets.UTF_8),
			first.getResources().getFirst().getContent());
	}

	@ParameterizedTest(name = "{0}: the open database names the file and the factors it was opened with")
	@EnumSource(Protection.class)
	void theSignInData_areThoseOfTheSignIn(final Protection protection) throws Exception
	{
		Vault vault = saved(protection, sampleContainer());

		MasterPwFileModelBean signedInWith = vault.open().getMasterPwFileModelBean();

		assertEquals(vault.file().getAbsolutePath(), signedInWith.getSelectedApplicationFilePath());
		assertEquals(protection.signInType, SignInType.toSignInType(signedInWith));
		assertArrayEquals(protection.withAPassword ? passwordOfTheVault : null,
			signedInWith.getMasterPw());
		assertEquals(protection.withAKeyFile, signedInWith.getPrivateKeyInfo() != null);
		assertEquals(protection.withAKeyFile ? vault.keyFile().getAbsolutePath() : null,
			signedInWith.getSelectedKeyFilePath());
	}

	static Stream<Arguments> readableVersions()
	{
		return Stream.of(Protection.values())
			.flatMap(protection -> Stream.of(Arguments.of(protection, 0, "9.0"),
				Arguments.of(protection, 1, "9.1"), Arguments.of(protection, 0xFFFF, "9.65535")));
	}

	@ParameterizedTest(name = "{0}: a database of format {2} is read-only and says so")
	@MethodSource("readableVersions")
	void theOpenDatabase_saysWhyItIsReadOnly(final Protection protection, final int minor,
		final String version) throws Exception
	{
		Vault vault = saved(protection, FormatNineVaults.ofVersion(sampleContainer(), 9, minor));

		assertEquals(String.format(READ_ONLY, version),
			new ModelVaultState(vault.open()).readOnlyReason());
	}

	@ParameterizedTest(name = "{0}: opening a database of format {2} keeps the backup beside it")
	@MethodSource("readableVersions")
	void theBackupBesideIt_stays(final Protection protection, final int minor, final String version)
		throws Exception
	{
		Vault vault = saved(protection, FormatNineVaults.ofVersion(sampleContainer(), 9, minor));
		File backup = new File(directory, vault.file().getName() + ".bak");
		byte[] theDatabaseBeforeIt = "the database as 8.x wrote it"
			.getBytes(StandardCharsets.UTF_8);
		Files.write(backup.toPath(), theDatabaseBeforeIt);

		vault.open();

		assertTrue(backup.exists(),
			"the backup can be the last state of the database this version can still write");
		assertArrayEquals(theDatabaseBeforeIt, Files.readAllBytes(backup.toPath()));
	}

	static Stream<Arguments> everyWayOfWriting()
	{
		return Stream.of(Arguments.of("the save of the application", Protection.PASSWORD,
			(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::storeApplicationFile),
			Arguments.of("the save of the application", Protection.KEY_FILE,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::storeApplicationFile),
			Arguments.of("the save of the application", Protection.BOTH,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::storeApplicationFile),
			Arguments.of("the writer of the password alone", Protection.PASSWORD,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::saveToFileWithPassword),
			Arguments.of("the writer of the key file alone", Protection.KEY_FILE,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::saveToFileWithPrivateKey),
			Arguments.of("the writer of both", Protection.BOTH,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::saveToFileWithPasswordAndPrivateKey));
	}

	@ParameterizedTest(name = "{1}: {0} refuses it, and the file is as it was")
	@MethodSource("everyWayOfWriting")
	void aWrite_isRefused(final String wayOfWriting, final Protection protection,
		final Consumer<ApplicationModelBean> write) throws Exception
	{
		Vault vault = saved(protection, sampleContainer());
		byte[] asItWas = Files.readAllBytes(vault.file().toPath());
		ApplicationModelBean opened = vault.open();
		opened.setDirty(true);

		IllegalStateException refused = assertThrows(IllegalStateException.class,
			() -> write.accept(opened));

		assertEquals(String.format(READ_ONLY, "9.0"), refused.getMessage());
		assertArrayEquals(asItWas, Files.readAllBytes(vault.file().toPath()));
		assertEquals(List.of(vault.file().getName()), vaultsIn(directory),
			"nothing was written beside it either");
	}

	@ParameterizedTest(name = "{0}: a database of a newer major version is refused, and the refusal names the version")
	@EnumSource(Protection.class)
	void aNewerMajorVersion_isRefusedByItsName(final Protection protection) throws Exception
	{
		Vault vault = saved(protection, FormatNineVaults.ofVersion(sampleContainer(), 10, 3));

		vault.assertRefusedWith("Database not opened", NEWER);
	}

	private record Damage(String name, UnaryOperator<byte[]> change, String verdict) {
	}

	static Stream<Arguments> everyDamage()
	{
		return Stream
			.of(new Damage("its last byte changed",
				container -> with(container, container.length - 1,
					container[container.length - 1] ^ 1),
				"CHECKSUM_MISMATCH"),
				new Damage("without its last byte",
					container -> Arrays.copyOf(container, container.length - 1),
					"TRUNCATED_ATTACHMENT"),
				new Damage("cut off within its header", container -> Arrays.copyOf(container, 10),
					"TRUNCATED_HEADER"),
				new Damage("cut off within its JSON", container -> Arrays.copyOf(container, 40),
					"JSON_PAST_THE_END"),
				new Damage("its first member no JSON", container -> with(container, 18, 'x'),
					"CONTENT_REFUSED"),
				new Damage("a major version there never was",
					container -> FormatNineVaults.ofVersion(container, 8, 0), "UNKNOWN_MAJOR"))
			.flatMap(damage -> Stream.of(Protection.values())
				.map(protection -> Arguments.of(protection, damage.name(), damage)));
	}

	@ParameterizedTest(name = "{0}, {1}: refused as content that could not be read")
	@MethodSource("everyDamage")
	void aContainerThatCannotBeRead_isRefusedWithTheReason(final Protection protection,
		final String name, final Damage damage) throws Exception
	{
		Vault vault = saved(protection, damage.change().apply(sampleContainer()));

		vault.assertRefusedWith("Database not opened",
			"This database was decrypted, but its content could not be read: the container was refused as "
				+ damage.verdict() + ". It was not opened, and the file is unchanged.");
	}

	@Test
	@DisplayName("a wrong password stays a wrong password")
	void aWrongPassword_staysAWrongPassword() throws Exception
	{
		File file = FormatNineVaults.withThePassword(new File(directory, "vault.mcrdb"),
			sampleContainer(), passwordOfTheVault);

		SignInRefusedException refused = SampleVaults.refusalOf(file,
			TestPasswords.throwawayChars());

		assertEquals(html("Authentication with Password", "Wrong master password."),
			refused.getHtml());
	}

	@Test
	@DisplayName("a wrong key file stays a wrong key file")
	void aWrongKeyFile_staysAWrongKeyFile() throws Exception
	{
		Vault vault = saved(Protection.KEY_FILE, sampleContainer());
		File anotherKeyFile = pem("another.pem", rsa());

		new Vault(vault.file(), anotherKeyFile, credentials(vault.file(), anotherKeyFile, null))
			.assertRefusedWith("Authentication with key file",
				"This key file does not unlock this database.");
	}

	@Test
	@DisplayName("a database of both, opened with a wrong password or with a wrong key file, is told as one of the two")
	void aWrongFactor_ofADatabaseWithBoth_staysAWrongFactor() throws Exception
	{
		Vault vault = saved(Protection.BOTH, sampleContainer());
		String title = "Authentication with Password or key file";
		String eitherIsWrong = "The master password or the key file is wrong.";
		File anotherKeyFile = pem("another.pem", rsa());

		new Vault(vault.file(), vault.keyFile(),
			credentials(vault.file(), vault.keyFile(), TestPasswords.throwawayChars()))
				.assertRefusedWith(title, eitherIsWrong);
		new Vault(vault.file(), anotherKeyFile,
			credentials(vault.file(), anotherKeyFile, passwordOfTheVault.clone()))
				.assertRefusedWith(title, eitherIsWrong);
	}

	@Test
	@DisplayName("a database of both, opened with one factor alone, names the other one")
	void aDatabaseOfBoth_openedWithOneFactorAlone_namesTheOther() throws Exception
	{
		Vault vault = saved(Protection.BOTH, sampleContainer());

		new Vault(vault.file(), vault.keyFile(), credentials(vault.file(), vault.keyFile(), null))
			.assertRefusedWith("Database not opened", SAYS_THAT_IT_NEEDS_BOTH);
		new Vault(vault.file(), null, credentials(vault.file(), null, passwordOfTheVault.clone()))
			.assertRefusedWith("Database not opened", NEEDS_ITS_KEY_FILE);
	}

	@ParameterizedTest(name = "a password as well: {0}")
	@ValueSource(booleans = { true, false })
	@DisplayName("a database of the password alone, opened with a key file, says that it opens with its master password alone")
	void aDatabaseOfThePasswordAlone_openedWithAKeyFile(final boolean withThePasswordAsWell)
		throws Exception
	{
		Vault vault = saved(Protection.PASSWORD, sampleContainer());
		File keyFile = pem("key.pem", rsa());

		new Vault(vault.file(), keyFile,
			credentials(vault.file(), keyFile,
				withThePasswordAsWell ? passwordOfTheVault.clone() : null))
					.assertRefusedWith("Database not opened", OPENS_WITH_ITS_MASTER_ALONE);
	}

	@Test
	@DisplayName("a password layer that holds no container is in no format this version reads: no version wrote one behind a key file")
	void aPasswordLayerWithoutAContainer_isInNoFormatThisVersionReads() throws Exception
	{
		byte[] xml = new String(VaultXmlCodec.toXml(SampleVaults.aVaultWith(entry -> {
		}))).getBytes(StandardCharsets.UTF_8);

		saved(Protection.BOTH, xml).assertRefusedWith("Database not opened", String
			.format(IN_NO_FORMAT_THIS_VERSION_READS, "the password layer holds no container"));
	}

	private record Unknown(String name, UnaryOperator<byte[]> content) {
	}

	static Stream<Arguments> everyContentNoVersionWroteBehindAKeyFile()
	{
		int header = PassphraseEnvelope.headerLength(PasswordVaultFormat.MAGIC);
		Stream<Arguments> withEitherSignIn = Stream
			.of(new Unknown("a layer with the marker of a format to come",
				passwordLayer -> with(passwordLayer, PasswordVaultFormat.MAGIC.length - 1, '3')),
				new Unknown("a text", passwordLayer -> "a text".getBytes(StandardCharsets.UTF_8)),
				new Unknown("nothing", passwordLayer -> new byte[0]))
			.flatMap(unknown -> Stream.of(Protection.KEY_FILE, Protection.BOTH)
				.map(protection -> Arguments.of(protection, unknown.name(), unknown.content())));
		Stream<Arguments> withBoth = Stream
			.of(new Unknown("a password layer of its marker alone",
				passwordLayer -> Arrays.copyOf(passwordLayer, PasswordVaultFormat.MAGIC.length)),
				new Unknown("a password layer of its header alone",
					passwordLayer -> Arrays.copyOf(passwordLayer, header)),
				new Unknown("a password layer cut off after its header",
					passwordLayer -> Arrays.copyOf(passwordLayer, header + 1)),
				new Unknown("a password layer of no rounds",
					passwordLayer -> withRounds(passwordLayer, 0)))
			.map(unknown -> Arguments.of(Protection.BOTH, unknown.name(), unknown.content()));
		return Stream.concat(withEitherSignIn, withBoth);
	}

	@ParameterizedTest(name = "{0}, {1}: the key file opened it, so it is a database, in no format this version reads")
	@MethodSource("everyContentNoVersionWroteBehindAKeyFile")
	void whatNoVersionWroteBehindAKeyFile_isInNoFormatThisVersionReads(final Protection protection,
		final String name, final UnaryOperator<byte[]> content) throws Exception
	{
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		File file = FormatNineVaults.withTheKeyFile(
			new File(directory, "vault.mcrdb"), content.apply(PassphraseEnvelope
				.encrypt(PasswordVaultFormat.MAGIC, sampleContainer(), passwordOfTheVault)),
			key.getPublic());

		assertInNoFormat(new Vault(file, keyFile, credentials(file, keyFile,
			protection.withAPassword ? passwordOfTheVault.clone() : null)));
	}

	@Test
	@DisplayName("the password layer in the layer of a key file that 8 wrote is in no format this version reads: no version wrote one there")
	void thePasswordLayerInTheLayerOfEight_isInNoFormatThisVersionReads() throws Exception
	{
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		File file = new File(directory, "vault.mcrdb");
		Files.write(file.toPath(),
			UnauthenticatedVaults.keyFileLayerAsEightWroteIt(key.getPublic(), PassphraseEnvelope
				.encrypt(PasswordVaultFormat.MAGIC, sampleContainer(), passwordOfTheVault)));

		assertInNoFormat(
			new Vault(file, keyFile, credentials(file, keyFile, passwordOfTheVault.clone())));
	}

	@Test
	@DisplayName("a password layer that asks for more rounds than this application derives a key with is in no format this version reads, and is refused fast")
	void aPasswordLayerWithTooManyRounds_isRefusedBeforeAKeyIsDerived() throws Exception
	{
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		byte[] passwordLayer = withRounds(PassphraseEnvelope.encrypt(PasswordVaultFormat.MAGIC,
			sampleContainer(), passwordOfTheVault), Integer.MAX_VALUE);
		File file = FormatNineVaults.withTheKeyFile(new File(directory, "vault.mcrdb"),
			passwordLayer, key.getPublic());

		assertTimeoutPreemptively(Duration.ofSeconds(20), () -> assertInNoFormat(
			new Vault(file, keyFile, credentials(file, keyFile, passwordOfTheVault.clone()))));
	}

	@Test
	@DisplayName("a database of the key file alone, opened with a password as well, says that it opens with its key file alone")
	void aDatabaseOfTheKeyFileAlone_openedWithAPasswordAsWell() throws Exception
	{
		Vault vault = saved(Protection.KEY_FILE, sampleContainer());

		new Vault(vault.file(), vault.keyFile(),
			credentials(vault.file(), vault.keyFile(), passwordOfTheVault.clone()))
				.assertRefusedWith("Database not opened", OPENS_WITH_THE_KEY_FILE_ALONE);
	}

	@Test
	@DisplayName("a container in the layer of a key file that 8 wrote is in no format this version reads: no version wrote one there")
	void theContainerInTheLayerOfEight_isInNoFormatThisVersionReads() throws Exception
	{
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		File file = new File(directory, "vault.mcrdb");
		Files.write(file.toPath(),
			UnauthenticatedVaults.keyFileLayerAsEightWroteIt(key.getPublic(), sampleContainer()));

		assertInNoFormat(new Vault(file, keyFile, credentials(file, keyFile, null)));
	}

	@Test
	@DisplayName("a new database after one of format 9.0 was closed is not read-only")
	void theReadOnlyState_goesWithTheClosedDatabase() throws Exception
	{
		ApplicationModelBean opened = saved(Protection.PASSWORD, sampleContainer()).open();

		VaultCloseSupport.closeVault(opened);

		assertNull(new ModelVaultState(opened).readOnlyReason());
	}

	@Test
	@DisplayName("a database this version wrote is not read-only")
	void aDatabaseOfThisVersion_isNotReadOnly()
	{
		File file = SampleVaults.save(SampleVaults.aVaultWith(entry -> {
		}), directory, passwordOfTheVault);

		ApplicationModelBean opened = SampleVaults.open(file, passwordOfTheVault);

		assertNull(new ModelVaultState(opened).readOnlyReason());
		assertFalse(opened.isDirty());
	}

	@Test
	@DisplayName("the German texts of the read-only database and of the newer one")
	void theGermanTexts()
	{
		ResourceBundle german = ResourceBundle.getBundle("ui.messages", Locale.GERMAN);

		assertEquals(
			"Diese Datenbank liegt in der Formatversion %1$s vor, die diese Version der Anwendung liest und nicht schreibt. Sie ist schreibgeschützt geöffnet. Öffne sie mit einer Version, die die Formatversion %1$s schreibt, um sie zu ändern.",
			german.getString("dialog.read.only.container.message"));
		assertEquals(
			"Diese Datenbank wurde in der Formatversion %1$s gespeichert, die diese Version der Anwendung nicht liest. Öffne sie mit einer neueren Version. Sie wurde nicht geöffnet, die Datei ist unverändert.",
			german.getString("dialog.vault.container.newer.message"));
		assertEquals("Datenbank nicht geöffnet",
			german.getString("dialog.vault.container.newer.title"));
		assertEquals(
			"Diese Datenbank ist mit einem Master-Passwort geschützt. Gib zusätzlich ihr Master-Passwort ein.",
			german.getString("dialog.vault.needs.password.message"));
		assertEquals("Datenbank nicht geöffnet",
			german.getString("dialog.vault.needs.password.title"));
	}

	/** A database of format 9.0 and the credentials that open it */
	private record Vault(File file, File keyFile, MasterPwFileModelBean credentials) {

		ApplicationModelBean open()
		{
			return ApplicationXmlFileReader.read(credentials);
		}

		void assertRefusedWith(final String title, final String reason) throws Exception
		{
			byte[] asItWas = Files.readAllBytes(file.toPath());

			SignInRefusedException refused = assertThrows(SignInRefusedException.class, this::open);

			assertEquals(html(title, reason), refused.getHtml());
			assertArrayEquals(asItWas, Files.readAllBytes(file.toPath()), "the file is unchanged");
		}
	}

	private static void assertInNoFormat(final Vault vault)
	{
		SignInRefusedException refused = assertThrows(SignInRefusedException.class, vault::open);

		assertTrue(
			refused.getHtml().startsWith(html("Database not opened", IN_NO_FORMAT_THIS_VERSION_READS
				.substring(0, IN_NO_FORMAT_THIS_VERSION_READS.indexOf("%1$s")))),
			refused.getHtml());
	}

	private Vault saved(final Protection protection, final byte[] container) throws Exception
	{
		File file = new File(directory, "vault.mcrdb");
		if (protection == Protection.PASSWORD)
		{
			FormatNineVaults.withThePassword(file, container, passwordOfTheVault);
			return new Vault(file, null, credentials(file, null, passwordOfTheVault.clone()));
		}
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		if (protection == Protection.BOTH)
		{
			FormatNineVaults.withBoth(file, container, passwordOfTheVault, key.getPublic());
			return new Vault(file, keyFile, credentials(file, keyFile, passwordOfTheVault.clone()));
		}
		FormatNineVaults.withTheKeyFile(file, container, key.getPublic());
		return new Vault(file, keyFile, credentials(file, keyFile, null));
	}

	private static MasterPwFileModelBean credentials(final File file, final File keyFile,
		final char[] password)
	{
		MasterPwFileModelBean.MasterPwFileModelBeanBuilder credentials = MasterPwFileModelBean
			.builder().applicationFileInfo(FileInfo.toFileInfo(file))
			.selectedApplicationFilePath(file.getAbsolutePath()).masterPw(password)
			.withMasterPw(password != null).withKeyFile(keyFile != null).minPasswordLength(6);
		return keyFile == null
			? credentials.build()
			: credentials.keyFileInfo(FileInfo.toFileInfo(keyFile))
				.selectedKeyFilePath(keyFile.getAbsolutePath()).build();
	}

	private static byte[] sampleContainer()
	{
		return FormatNineVaults.containerOf(SampleVaults.aVaultWith(entry -> {
		}));
	}

	private static KeyPair rsa() throws Exception
	{
		return KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA, 2048);
	}

	private File pem(final String name, final KeyPair key) throws Exception
	{
		File keyFile = new File(directory, name);
		PrivateKeyWriter.writeInPemFormat(key.getPrivate(), keyFile);
		return keyFile;
	}

	private static byte[] withRounds(final byte[] passwordLayer, final int rounds)
	{
		byte[] changed = passwordLayer.clone();
		ByteBuffer.wrap(changed)
			.putInt(PasswordVaultFormat.MAGIC.length + PasswordVaultFormat.SALT_LENGTH, rounds);
		return changed;
	}

	private static byte[] with(final byte[] container, final int offset, final int value)
	{
		byte[] changed = container.clone();
		changed[offset] = (byte)value;
		return changed;
	}

	private static List<String> vaultsIn(final File directory)
	{
		return Stream.of(directory.list()).filter(name -> !name.endsWith(".pem")).sorted().toList();
	}

	private static String html(final String title, final String reason)
	{
		return "<html><body width='350'><h2>" + title + "</h2><p>" + reason;
	}
}
