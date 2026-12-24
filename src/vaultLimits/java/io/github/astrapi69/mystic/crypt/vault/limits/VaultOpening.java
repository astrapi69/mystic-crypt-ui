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
package io.github.astrapi69.mystic.crypt.vault.limits;

import java.io.File;
import java.security.Security;

import org.bouncycastle.jce.provider.BouncyCastleProvider;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileReader;
import io.github.astrapi69.mystic.crypt.panel.signin.PasswordType;

/**
 * Opens a vault the way the application's sign-in does, for every way of signing in, and so for
 * every format {@link ApplicationXmlFileReader} reads (the legacy formats of 7.2 to 8.14 among
 * them): it calls the very methods {@link ApplicationXmlFileReader#read} dispatches to by the
 * credentials, and writes no second reader.
 *
 * <p>
 * It does not call {@code read} itself because {@code read} also removes the backup file that a
 * save of the application keeps beside the vault ({@code discardTheBackup}): a measurement writes
 * and deletes nothing.
 */
final class VaultOpening
{

	private VaultOpening()
	{
	}

	/**
	 * Opens the vault.
	 *
	 * @param vault
	 *            the vault file
	 * @param password
	 *            the master password, null or empty when the vault is protected by its key file
	 *            alone; the caller overwrites it
	 * @param keyFile
	 *            the key file, null when the vault has none
	 * @return the model the application would hold after signing in, which holds the secrets of the
	 *         vault and which the caller closes
	 * @throws Exception
	 *             whatever the reader throws, which the caller reports by its types only
	 */
	static ApplicationModelBean open(final File vault, final char[] password, final File keyFile)
		throws Exception
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
		boolean withPassword = password != null && password.length > 0;
		return switch (PasswordType.resolve(withPassword, keyFile != null))
		{
			case PASSWORD_WITH_PRIVATE_KEY -> ApplicationXmlFileReader
				.getApplicationModelBean(vault, password, keyFile);
			case PASSWORD -> ApplicationXmlFileReader.getApplicationModelBean(vault, password);
			default -> ApplicationXmlFileReader.getApplicationModelBean(vault, keyFile);
		};
	}
}
