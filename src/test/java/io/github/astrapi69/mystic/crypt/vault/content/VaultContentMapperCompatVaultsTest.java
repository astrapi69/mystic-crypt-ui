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
package io.github.astrapi69.mystic.crypt.vault.content;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.Security;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeySetPair;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileReader;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * Every vault a release wrote, 7.2 to 8.14, with every protection, is opened through the sign-in
 * and mapped to a document that the writer and the reader accept. Every vault of 8 and later holds
 * two values under a key in {@code dateTimesOfModification} of its entries, because the fixture
 * writer fills the field on purpose ({@code scripts/fixtures/WriteWithAnOldRelease.java}, the lines
 * that set the key "title" and two times); no release writes it. The specification (2.6, 4.4) calls
 * the field empty and refuses a vault where it is not: one case pins that refusal on an untouched
 * fixture, the others empty the field on the model they read and then map it.
 */
class VaultContentMapperCompatVaultsTest
{

	private record Fixture(String file, String password, boolean keyFile) {
	}

	static Stream<Fixture> compatVaults()
	{
		String sevenX = TestPasswords.VAULTS_OF_7X_FIXTURE;
		String everyVariant = TestPasswords.VAULTS_OF_EVERY_VARIANT_FIXTURE;
		String eight = TestPasswords.VAULT_OF_8_FIXTURE;
		String eightFourteen = TestPasswords.VAULT_OF_8_14_FIXTURE;
		return Stream.of(new Fixture("vault-7.2.mcrdb", sevenX, false),
			new Fixture("vault-7.3.mcrdb", sevenX, false),
			new Fixture("vault-7.2-key-file.mcrdb", null, true),
			new Fixture("vault-7.3-key-file.mcrdb", null, true),
			new Fixture("vault-7.2-password-and-key-file.mcrdb", everyVariant, true),
			new Fixture("vault-7.3-password-and-key-file.mcrdb", everyVariant, true),
			new Fixture("vault-8.mcrdb", everyVariant, false),
			new Fixture("vault-8-key-file.mcrdb", null, true),
			new Fixture("vault-8-password-and-key-file.mcrdb", eight, true),
			new Fixture("vault-8.1.1.mcrdb", everyVariant, false),
			new Fixture("vault-8.1.1-key-file.mcrdb", null, true),
			new Fixture("vault-8.1.1-password-and-key-file.mcrdb", everyVariant, true),
			new Fixture("vault-8.14.mcrdb", eightFourteen, false),
			new Fixture("vault-8.14-keepass-import.mcrdb", eightFourteen, false),
			new Fixture("vault-8.14-lethenon-wallet.mcrdb", eightFourteen, false));
	}

	@BeforeAll
	static void bouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	private static File copy(final String resource, final File target) throws IOException
	{
		try (
			InputStream in = VaultContentMapperCompatVaultsTest.class.getResourceAsStream(resource))
		{
			assertTrue(in != null, resource + " is on the class path");
			Files.copy(in, target.toPath());
		}
		return target;
	}

	private static void emptyDateTimesOfModification(final ApplicationModelBean model)
	{
		model.getRootTreeAsMap().values().forEach(node -> {
			Object content = node.getValue().getDefaultContent();
			if (content instanceof List<?> beans)
			{
				beans.forEach(bean -> empty((MysticCryptEntryModelBean)bean));
			}
		});
		if (model.getDataOfNodes() != null)
		{
			model.getDataOfNodes().values()
				.forEach(beans -> beans.forEach(VaultContentMapperCompatVaultsTest::empty));
		}
	}

	private static void empty(final MysticCryptEntryModelBean bean)
	{
		bean.setDateTimesOfModification(new KeySetPair<>());
		if (bean.getHistory() != null)
		{
			bean.getHistory().forEach(VaultContentMapperCompatVaultsTest::empty);
		}
	}

	private static ApplicationModelBean open(final Fixture fixture, final File directory)
		throws IOException
	{
		File vault = copy("/compat/vaults/" + fixture.file(), new File(directory, fixture.file()));
		MasterPwFileModelBean credentials = MasterPwFileModelBean.builder()
			.applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath())
			.withMasterPw(fixture.password() != null).withKeyFile(fixture.keyFile()).build();
		if (fixture.password() != null)
		{
			credentials.setMasterPw(fixture.password().toCharArray());
		}
		if (fixture.keyFile())
		{
			credentials.setKeyFileInfo(
				FileInfo.toFileInfo(copy("/pem/private.pem", new File(directory, "private.pem"))));
		}
		return ApplicationXmlFileReader.read(credentials);
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a vault of every release, with the fixture writer's dateTimesOfModification emptied, is mapped to a document that the writer accepts")
	@MethodSource("compatVaults")
	void toDocument_everyCompatVault_isMappedAndWritable(final Fixture fixture,
		@TempDir final File directory) throws IOException
	{
		ApplicationModelBean model = open(fixture, directory);
		emptyDateTimesOfModification(model);

		MappedDocument mapped = VaultContentMapper.toDocument(model, LegacyModels.context());

		assertFalse(mapped.document().groups().isEmpty(), fixture.file());
		assertFalse(mapped.document().entries().isEmpty(), fixture.file());
		assertDoesNotThrow(() -> VaultContentWriter.toCanonicalUtf8(mapped.document(),
			VaultContentLimits.STARTING_VALUES), fixture.file());
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a vault of every release that stays open after its first save as 9.0 writes the same document again")
	@MethodSource("compatVaults")
	void sidecar_everyCompatVault_writesOneIdentity(final Fixture fixture,
		@TempDir final File directory) throws IOException
	{
		ApplicationModelBean model = open(fixture, directory);
		emptyDateTimesOfModification(model);
		VaultDocument migrated = VaultContentMapper.toDocument(model, LegacyModels.context())
			.document();
		VaultSidecar sidecar = VaultSidecar.forMigration(LegacyModels.context());

		VaultDocument first = sidecar.toDocument(model, LegacyModels.context()).document();
		VaultDocument second = sidecar
			.toDocument(model, new MappingContext(SidecarVault.SAVE, UUID::randomUUID)).document();

		assertEquals(migrated.groups().stream().map(group -> withoutIds(group)).toList(),
			first.groups().stream().map(group -> withoutIds(group)).toList());
		assertEquals(migrated.entries().stream().map(VaultEntry::id).toList(),
			first.entries().stream().map(VaultEntry::id).toList());
		assertEquals(first, second);
	}

	private static VaultGroup withoutIds(final VaultGroup group)
	{
		return group.toBuilder().id(null).parentId(null).build();
	}

	@Test
	@DisplayName("a vault of 8 and later as the fixture writer wrote it is refused for its dateTimesOfModification")
	void toDocument_untouchedVaultOf8_isRefused(@TempDir final File directory) throws IOException
	{
		ApplicationModelBean model = open(
			new Fixture("vault-8.14.mcrdb", TestPasswords.VAULT_OF_8_14_FIXTURE, false), directory);

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toDocument(model, LegacyModels.context()));

		assertTrue(refusal.getMessage().contains("dateTimesOfModification (key set, 2 values)"),
			refusal.getMessage());
	}
}
