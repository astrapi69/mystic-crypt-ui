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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;

/**
 * The encryption by the signed-in vault's key file the host connected this plugin with (#678): the
 * rule tables' export and import use it, and the plugin never holds the key. Until the host
 * connects it, as in a panel test without a running application, there is no key.
 */
public final class ObfuscationVaultKey
{

	private static final ObfuscationVaultKey CURRENT = new ObfuscationVaultKey();

	private volatile VaultKeyCrypt crypt;

	private ObfuscationVaultKey()
	{
	}

	/**
	 * @return the one instance of this plugin
	 */
	public static ObfuscationVaultKey current()
	{
		return CURRENT;
	}

	/**
	 * Takes the encryption the host hands over
	 *
	 * @param crypt
	 *            the encryption by the signed-in vault's key file
	 */
	void connect(final VaultKeyCrypt crypt)
	{
		this.crypt = crypt;
	}

	/**
	 * @return whether the signed-in vault has a key file to export and import with
	 */
	public boolean isAvailable()
	{
		VaultKeyCrypt connected = crypt;
		return connected != null && connected.isAvailable();
	}

	/**
	 * Encrypts an exported rule table
	 *
	 * @param ruleTableXml
	 *            the rule table as XML
	 * @return the encrypted bytes
	 */
	public byte[] encrypt(final String ruleTableXml)
	{
		return connected().encrypt(ruleTableXml);
	}

	/**
	 * Decrypts an imported rule table
	 *
	 * @param encrypted
	 *            the bytes of the file
	 * @return the rule table as XML
	 */
	public String decrypt(final byte[] encrypted)
	{
		return connected().decrypt(encrypted);
	}

	private VaultKeyCrypt connected()
	{
		VaultKeyCrypt connected = crypt;
		if (connected == null)
		{
			throw new VaultAccessRefusedException(
				"the host has not connected the obfuscation plugin with the vault's key file");
		}
		return connected;
	}
}
