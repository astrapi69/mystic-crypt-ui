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
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.PrivateKey;
import java.security.Security;
import java.util.stream.Stream;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The frozen reader (#866) against the reader the application uses: the same model for every vault
 * a release wrote, and the same answer for what is no vault. The models are compared through the
 * xml the application writes from them, which names every stored field
 */
class FrozenVaultReaderTest
{

	private static final String ROOT = "io.github.astrapi69.mystic.crypt.ApplicationModelBean";

	private record Fixture(String file, String password, boolean keyFile) {
	}

	static Stream<Fixture> vaultsOfEveryRelease()
	{
		String sevenX = TestPasswords.VAULTS_OF_7X_FIXTURE;
		String everyVariant = TestPasswords.VAULTS_OF_EVERY_VARIANT_FIXTURE;
		String eight = TestPasswords.VAULT_OF_8_FIXTURE;
		String eightFourteen = TestPasswords.VAULT_OF_8_14_FIXTURE;
		return Stream.of(new Fixture("vault-7.2", sevenX, false),
			new Fixture("vault-7.3", sevenX, false), new Fixture("vault-7.2-key-file", null, true),
			new Fixture("vault-7.3-key-file", null, true),
			new Fixture("vault-7.2-password-and-key-file", everyVariant, true),
			new Fixture("vault-7.3-password-and-key-file", everyVariant, true),
			new Fixture("vault-8", everyVariant, false),
			new Fixture("vault-8-key-file", null, true),
			new Fixture("vault-8-password-and-key-file", eight, true),
			new Fixture("vault-8.1.1", everyVariant, false),
			new Fixture("vault-8.1.1-key-file", null, true),
			new Fixture("vault-8.1.1-password-and-key-file", everyVariant, true),
			new Fixture("vault-8.14", eightFourteen, false),
			new Fixture("vault-8.14-keepass-import", eightFourteen, false),
			new Fixture("vault-8.14-lethenon-wallet", eightFourteen, false));
	}

	@BeforeAll
	static void bouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	private static File copyOf(final String resource, final File directory) throws IOException
	{
		File target = new File(directory, new File(resource).getName());
		try (InputStream in = FrozenVaultReaderTest.class.getResourceAsStream(resource))
		{
			assertTrue(in != null, resource + " is on the class path");
			Files.copy(in, target.toPath());
		}
		return target;
	}

	/** The xml in a checked-in vault, decrypted the way the application decrypts its variant */
	private static String xmlIn(final Fixture fixture, final File directory) throws Exception
	{
		File vault = copyOf("/compat/vaults/" + fixture.file() + ".mcrdb", directory);
		if (!fixture.keyFile())
		{
			return new String(PasswordVaultFormat.decrypt(vault, fixture.password().toCharArray()));
		}
		PrivateKey key = KeyFileOnDisk.readKey(copyOf("/pem/private.pem", directory), false);
		String behindTheKey = ApplicationXmlFileReader.decryptedWithKeyFile(key,
			Files.readAllBytes(vault.toPath()));
		return fixture.password() == null
			? behindTheKey
			: ApplicationXmlFileReader.decryptedWithPassword(behindTheKey, fixture.password());
	}

	private static String written(final ApplicationModelBean model)
	{
		return new String(VaultXmlCodec.toXml(model));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("vaultsOfEveryRelease")
	@DisplayName("a vault of every release and variant gives the same model through the frozen copies")
	void aVaultOfEveryRelease_givesTheSameModel(final Fixture fixture,
		@TempDir final File directory) throws Exception
	{
		String xml = xmlIn(fixture, directory);

		ApplicationModelBean read = FrozenVaultReader.toModel(xml.toCharArray());

		ApplicationModelBean expected = VaultXmlCodec.toModel(xml.toCharArray());
		assertEquals(expected.getFormatVersion(), read.getFormatVersion());
		String readAndWritten = written(read);
		assertEquals(written(expected), readAndWritten);
		assertTrue(readAndWritten.contains("<title>"), "the vault holds entries");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "", "no xml at all", "<" + ROOT + "><lastId>", "<java.io.File/>",
			"<string>another root</string>",
			"<" + ROOT + "><lastId>no number</lastId></" + ROOT + ">",
			"<" + ROOT + "><rootTreeAsMap class=\"java.io.File\"/></" + ROOT + ">",
			"<" + ROOT + "><rootTreeAsMap class=\"of.no.Library\"/></" + ROOT + ">" })
	@DisplayName("what is no vault, or one that cannot be built, gets the answer the application's reader gives")
	void whatCannotBeRead_getsTheSameAnswer(final String xml)
	{
		RuntimeException expected = assertThrows(RuntimeException.class,
			() -> VaultXmlCodec.toModel(xml.toCharArray()));

		RuntimeException told = assertThrows(expected.getClass(),
			() -> FrozenVaultReader.toModel(xml.toCharArray()));

		assertEquals(expected.getMessage(), told.getMessage());
		assertEquals(whatTheSignInAsks(expected), whatTheSignInAsks(told));
	}

	/** What decides whether a failure is what a wrong key leaves (#1188) */
	private static String whatTheSignInAsks(final RuntimeException failure)
	{
		return switch (failure)
		{
			case VaultContentUnreadableException unreadable -> "no xml " + unreadable.isNoXml()
				+ ", at the root " + unreadable.isAtTheRoot();
			case VaultHoldsAForeignTypeException foreign -> "at the root " + foreign.isAtTheRoot();
			default -> throw new AssertionError("neither of the reader's exceptions", failure);
		};
	}

	@Test
	@DisplayName("the characters handed over are read and stay as they are, for the caller to overwrite")
	void theCharacters_stayTheCallers()
	{
		char[] xml = ("<" + ROOT + "><lastId>7</lastId></" + ROOT + ">").toCharArray();
		char[] before = xml.clone();

		assertEquals(7L, FrozenVaultReader.toModel(xml).getLastId());

		assertArrayEquals(before, xml);
	}
}
