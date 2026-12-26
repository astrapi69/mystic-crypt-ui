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

import java.io.File;
import java.security.KeyStore;

import io.github.astrapi69.mystic.crypt.plugin.keystore.KeyStoreSupport;

/**
 * What the "Create Key Store..." wizard does on Finish
 */
public final class KeyStoreCreation
{

	private KeyStoreCreation()
	{
	}

	/**
	 * Creates the key store the wizard was filled in for, with its first key pair when one was
	 * asked for. A file that holds something is refused through the shared
	 * {@link KeyStoreSupport#requireFreeFile(File)} guard
	 *
	 * @param model
	 *            what the wizard has collected
	 * @throws Exception
	 *             if the store cannot be created
	 */
	public static void create(final CreateKeyStoreWizardModel model) throws Exception
	{
		File file = new File(model.getKeyStoreFilePath().trim());
		KeyStoreSupport.requireFreeFile(file);
		String password = new String(model.getStorePassword());
		KeyStore keyStore = KeyStoreSupport.create(file, model.getKeystoreType(), password);
		if (model.isAddKeyPairNow())
		{
			KeyStoreSupport.addKeyPair(keyStore, file, password, model.getAlias(),
				model.getDistinguishedName(), model.getKeyAlgorithm());
		}
	}
}
