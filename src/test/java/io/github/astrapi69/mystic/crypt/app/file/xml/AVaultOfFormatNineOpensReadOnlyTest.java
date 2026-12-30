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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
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

	private static final String OPENS_WITH_THE_KEY_FILE_ALONE = "This database opens with its key file alone, without a master password. It was not opened, and the file is unchanged.";

	@TempDir
	File directory;

	private final char[] passwordOfTheVault = TestPasswords.throwawayChars();

	/** What a database is protected with, of the two variants that hold the container as it is */
	enum Protection
	{
		PASSWORD, KEY_FILE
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

		boolean withTheKeyFile = protection == Protection.KEY_FILE;
		assertEquals(vault.file().getAbsolutePath(), signedInWith.getSelectedApplicationFilePath());
		assertEquals(withTheKeyFile ? SignInType.PRIVATE_KEY : SignInType.PASSWORD,
			SignInType.toSignInType(signedInWith));
		assertArrayEquals(withTheKeyFile ? null : passwordOfTheVault, signedInWith.getMasterPw());
		assertEquals(withTheKeyFile, signedInWith.getPrivateKeyInfo() != null);
		assertEquals(withTheKeyFile ? vault.keyFile().getAbsolutePath() : null,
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
			Arguments.of("the writer of the password alone", Protection.PASSWORD,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::saveToFileWithPassword),
			Arguments.of("the writer of the key file alone", Protection.KEY_FILE,
				(Consumer<ApplicationModelBean>)ApplicationXmlFileStoreWorker::saveToFileWithPrivateKey));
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

		new Vault(vault.file(), anotherKeyFile, credentials(vault.file(), anotherKeyFile, false))
			.assertRefusedWith("Authentication with key file",
				"This key file does not unlock this database.");
	}

	@Test
	@DisplayName("a database of the key file alone, opened with a password as well, says that it opens with its key file alone")
	void aDatabaseOfTheKeyFileAlone_openedWithAPasswordAsWell() throws Exception
	{
		Vault vault = saved(Protection.KEY_FILE, sampleContainer());

		new Vault(vault.file(), vault.keyFile(), credentials(vault.file(), vault.keyFile(), true))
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

		SignInRefusedException refused = assertThrows(SignInRefusedException.class,
			() -> ApplicationXmlFileReader.read(credentials(file, keyFile, false)));
		assertTrue(refused.getHtml().startsWith(html("Database not opened",
			"The key file opened the key of this database, but its content is in no format this version reads (")),
			refused.getHtml());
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

	private Vault saved(final Protection protection, final byte[] container) throws Exception
	{
		File file = new File(directory, "vault.mcrdb");
		if (protection == Protection.PASSWORD)
		{
			FormatNineVaults.withThePassword(file, container, passwordOfTheVault);
			return new Vault(file, null,
				MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(file))
					.selectedApplicationFilePath(file.getAbsolutePath())
					.masterPw(passwordOfTheVault.clone()).withMasterPw(true).minPasswordLength(6)
					.build());
		}
		KeyPair key = rsa();
		File keyFile = pem("key.pem", key);
		FormatNineVaults.withTheKeyFile(file, container, key.getPublic());
		return new Vault(file, keyFile, credentials(file, keyFile, false));
	}

	private MasterPwFileModelBean credentials(final File file, final File keyFile,
		final boolean withThePassword)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(file))
			.selectedApplicationFilePath(file.getAbsolutePath())
			.keyFileInfo(FileInfo.toFileInfo(keyFile))
			.selectedKeyFilePath(keyFile.getAbsolutePath())
			.masterPw(withThePassword ? passwordOfTheVault.clone() : null)
			.withMasterPw(withThePassword).withKeyFile(true).minPasswordLength(6).build();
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
