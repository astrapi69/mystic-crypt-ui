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
package io.github.astrapi69.mystic.crypt.plugin.keystore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.Security;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.type.KeystoreType;

/** Deleting an alias works for every type of store the window offers, and says when it did not */
class KeyStoreDeleteAliasTest
{

	private static final String PASSWORD = "throwaway-" + UUID.randomUUID();

	@TempDir
	File directory;

	private File storeFile;

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@BeforeEach
	void nameTheStore()
	{
		storeFile = new File(directory, "store");
	}

	@ParameterizedTest
	@EnumSource(value = KeystoreType.class, names = { "PKCS12", "JKS", "JCEKS" })
	@DisplayName("the alias is gone, the other entry and the type of the store stay")
	void deletesTheAliasAndKeepsTheRest(final KeystoreType type) throws Exception
	{
		storeWith(type, "server", "backup");

		KeyStore afterwards = KeyStoreSupport.deleteAlias(storeFile, type, PASSWORD.toCharArray(),
			"backup");

		assertEquals(List.of("server"), Collections.list(afterwards.aliases()));
		KeyStore reopened = KeyStoreSupport.open(storeFile, type, PASSWORD.toCharArray());
		assertEquals(List.of("server"), Collections.list(reopened.aliases()));
		assertEquals("RSA",
			KeyStoreSupport.privateKey(reopened, "server", PASSWORD.toCharArray()).getAlgorithm());
		assertEquals(type, KeyStoreSupport.detectType(storeFile, PASSWORD.toCharArray()));
	}

	@ParameterizedTest
	@EnumSource(value = KeystoreType.class, names = { "PKCS12", "JKS", "JCEKS" })
	@DisplayName("an alias the store does not hold is refused and the file stays as it is")
	void refusesAnAliasTheStoreDoesNotHold(final KeystoreType type) throws Exception
	{
		storeWith(type, "server");
		byte[] before = Files.readAllBytes(storeFile.toPath());

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> KeyStoreSupport.deleteAlias(storeFile, type, PASSWORD.toCharArray(), "sever"));

		assertEquals("'sever' does not exist in store", refusal.getMessage());
		assertArrayEquals(before, Files.readAllBytes(storeFile.toPath()));
	}

	private void storeWith(final KeystoreType type, final String... aliases) throws Exception
	{
		KeyStore keyStore = KeyStoreSupport.create(storeFile, type, PASSWORD.toCharArray());
		for (String alias : aliases)
		{
			KeyStoreSupport.addKeyPair(keyStore, storeFile, PASSWORD.toCharArray(), alias,
				"CN=" + alias, KeyPairGeneratorAlgorithm.RSA);
		}
	}
}
