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
package io.github.astrapi69.mystic.crypt.plugin.keystore.wizard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.Security;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.crypt.api.type.KeystoreType;
import io.github.astrapi69.mystic.crypt.plugin.keystore.KeyStoreSupport;

/**
 * Finish works from any step of the wizard, so it creates the key store that was asked for or
 * nothing: neither a store under a password that was typed only once, nor half of one
 */
class KeyStoreCreationTest
{

	private static final String PASSWORD = "throwaway-" + UUID.randomUUID();

	@TempDir
	File directory;

	/** What is missing when Finish is pressed, and what the refusal says about it */
	enum Incomplete
	{
		NO_FILE(model -> model.setKeyStoreFilePath(" "),
			"choose a file for the new key store"), NO_PASSWORD(model -> {
				model.setStorePassword(new char[0]);
				model.setStorePasswordRepeated(new char[0]);
			}, "enter a password for the new key store"), PASSWORD_NOT_REPEATED(
				model -> model.setStorePasswordRepeated(new char[0]),
				"the two passwords are not the same"), TWO_DIFFERENT_PASSWORDS(
					model -> model.setStorePasswordRepeated((PASSWORD + "?").toCharArray()),
					"the two passwords are not the same"), NO_ALIAS(model -> model.setAlias(" "),
						"enter an alias for the key pair"), NO_DISTINGUISHED_NAME(
							model -> model.setDistinguishedName(""),
							"enter a distinguished name for the key pair, for example CN=example.com"), NOT_A_DISTINGUISHED_NAME(
								model -> model.setDistinguishedName("example.com"),
								"'example.com' is not a valid distinguished name");

		private final Consumer<CreateKeyStoreWizardModel> change;

		private final String reason;

		Incomplete(final Consumer<CreateKeyStoreWizardModel> change, final String reason)
		{
			this.change = change;
			this.reason = reason;
		}
	}

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@ParameterizedTest
	@EnumSource
	@DisplayName("what is missing is named and no file is left behind")
	void anIncompleteWizard_createsNothing(final Incomplete incomplete)
	{
		CreateKeyStoreWizardModel model = completeModel();
		incomplete.change.accept(model);

		Exception refusal = assertThrows(Exception.class, () -> KeyStoreCreation.create(model));

		assertTrue(String.valueOf(refusal.getMessage()).startsWith(incomplete.reason),
			"" + refusal.getMessage());
		assertEquals(0, directory.list().length, "a file was left behind");
	}

	@Test
	@DisplayName("a refused name can be corrected, the second Finish creates the store")
	void aCorrectedWizard_createsTheStore() throws Exception
	{
		CreateKeyStoreWizardModel model = completeModel();
		model.setDistinguishedName("example.com");
		assertThrows(Exception.class, () -> KeyStoreCreation.create(model));

		model.setDistinguishedName("CN=example.com");
		KeyStoreCreation.create(model);

		assertEquals(List.of("server"), aliasesOf(storeFile()));
	}

	@Test
	@DisplayName("an empty file that was there before is there again after a refusal, and empty")
	void anEmptyFile_isEmptyAfterARefusal() throws Exception
	{
		assertTrue(storeFile().createNewFile());
		CreateKeyStoreWizardModel model = completeModel();
		model.setDistinguishedName("example.com");

		assertThrows(Exception.class, () -> KeyStoreCreation.create(model));

		assertEquals(0, Files.size(storeFile().toPath()));
	}

	@Test
	@DisplayName("without a key pair the alias and the name are not asked for")
	void aStoreWithoutAKeyPair_needsNoAlias() throws Exception
	{
		CreateKeyStoreWizardModel model = completeModel();
		model.setAddKeyPairNow(false);
		model.setAlias("");
		model.setDistinguishedName("");

		KeyStoreCreation.create(model);

		assertEquals(List.of(), aliasesOf(storeFile()));
	}

	@Test
	@DisplayName("a file that holds something is refused and stays as it is")
	void aFileThatHoldsSomething_isKept() throws Exception
	{
		Files.writeString(storeFile().toPath(), "already there");

		Exception refusal = assertThrows(IllegalStateException.class,
			() -> KeyStoreCreation.create(completeModel()));

		assertFalse(refusal.getMessage().isBlank());
		assertEquals("already there", Files.readString(storeFile().toPath()));
	}

	private File storeFile()
	{
		return new File(directory, "new.p12");
	}

	private CreateKeyStoreWizardModel completeModel()
	{
		CreateKeyStoreWizardModel model = new CreateKeyStoreWizardModel();
		model.setKeyStoreFilePath(storeFile().getAbsolutePath());
		model.setKeystoreType(KeystoreType.PKCS12);
		model.setStorePassword(PASSWORD.toCharArray());
		model.setStorePasswordRepeated(PASSWORD.toCharArray());
		model.setAddKeyPairNow(true);
		model.setAlias("server");
		model.setDistinguishedName("CN=example.com");
		return model;
	}

	private static List<String> aliasesOf(final File file) throws Exception
	{
		KeyStore keyStore = KeyStoreSupport.open(file, KeystoreType.PKCS12, PASSWORD.toCharArray());
		return Collections.list(keyStore.aliases());
	}
}
