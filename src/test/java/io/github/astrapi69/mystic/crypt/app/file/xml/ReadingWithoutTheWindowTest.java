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

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Files;
import java.security.Security;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.file.search.PathFinder;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * Reading a database belongs to the persistence layer, which the command line and the tests reach
 * without the application's window.
 * {@link ApplicationXmlFileReader#readApplicationFileWithPrivateKey} registers Bouncy Castle when
 * it is missing, through the library's guard and not through the window.
 * <p>
 * The provider is removed for the test and registered again after it: the unit tests share one JVM,
 * and the library classes that register it from their static initializers have run already.
 */
class ReadingWithoutTheWindowTest
{

	@BeforeEach
	void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@AfterEach
	void registerBouncyCastleAgain()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@Test
	@DisplayName("a key-only database read without the window, while Bouncy Castle is not registered, opens and registers it")
	void aKeyOnlyDatabase_opensWithoutTheWindow_andRegistersBouncyCastle(@TempDir File directory)
		throws Exception
	{
		File vault = new File(directory, "key-only.mcrdb");
		Files.createFile(vault.toPath());
		ApplicationXmlFileFactory.newApplicationFileWithPrivateKey(keyOnly(vault));
		assertNull(MysticCryptApplicationFrame.getInstance(), "this test runs without the window");
		Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME);

		ApplicationModelBean opened = ApplicationXmlFileReader
			.readApplicationFileWithPrivateKey(keyOnly(vault));

		assertNotNull(opened, "the database did not open without the window");
		assertNotNull(Security.getProvider(BouncyCastleProvider.PROVIDER_NAME),
			"the reader did not register the provider it reads with");
	}

	private static MasterPwFileModelBean keyOnly(final File vault)
	{
		File keyFile = new File(new File(PathFinder.getSrcTestResourcesDir(), "pem"),
			"private.pem");
		MasterPwFileModelBean credentials = MasterPwFileModelBean.builder()
			.applicationFileInfo(FileInfo.toFileInfo(vault))
			.selectedApplicationFilePath(vault.getAbsolutePath()).withKeyFile(true)
			.withMasterPw(false).minPasswordLength(6).build();
		credentials.setKeyFileInfo(FileInfo.toFileInfo(keyFile));
		credentials.setSelectedKeyFilePath(keyFile.getAbsolutePath());
		return credentials;
	}
}
