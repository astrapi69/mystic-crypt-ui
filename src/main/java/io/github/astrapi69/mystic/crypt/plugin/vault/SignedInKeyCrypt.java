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
package io.github.astrapi69.mystic.crypt.plugin.vault;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Optional;
import java.util.function.Supplier;

import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyStringDecryptor;
import io.github.astrapi69.mystic.crypt.key.PublicKeyStringEncryptor;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;

/**
 * The host's {@link VaultKeyCrypt}: encrypts with the public key derived from the signed-in vault's
 * key file and decrypts with the key file itself, the same keys and encryptors the obfuscation
 * plugin used directly before #678, so files it wrote then are read now
 */
public final class SignedInKeyCrypt implements VaultKeyCrypt
{

	private final Supplier<ApplicationModelBean> model;

	/**
	 * The encryption over the application's model, read at each call
	 *
	 * @param model
	 *            the application's model; it and its credentials may be null
	 */
	public SignedInKeyCrypt(final Supplier<ApplicationModelBean> model)
	{
		this.model = model;
	}

	@Override
	public boolean isAvailable()
	{
		return keyFile().isPresent();
	}

	@Override
	public byte[] encrypt(final String plainText)
	{
		PrivateKey privateKey = privateKey();
		PublicKey publicKey = RuntimeExceptionDecorator
			.decorate(() -> PrivateKeyExtensions.generatePublicKey(privateKey));
		PublicKeyStringEncryptor encryptor = new PublicKeyStringEncryptor(publicKey);
		return RuntimeExceptionDecorator.decorate(() -> encryptor.encrypt(plainText));
	}

	@Override
	public String decrypt(final byte[] encrypted)
	{
		PrivateKeyStringDecryptor decryptor = new PrivateKeyStringDecryptor(privateKey());
		return RuntimeExceptionDecorator.decorate(() -> decryptor.decrypt(encrypted));
	}

	private PrivateKey privateKey()
	{
		return KeyModelExtensions.toPrivateKey(keyFile().orElseThrow(
			() -> new VaultAccessRefusedException(Messages.getString("plugin.vault.key.none",
				"the signed-in vault has no key file to encrypt or decrypt with"))));
	}

	private Optional<KeyModel> keyFile()
	{
		ApplicationModelBean applicationModel = model.get();
		MasterPwFileModelBean credentials = applicationModel == null
			? null
			: applicationModel.getMasterPwFileModelBean();
		return Optional.ofNullable(credentials).map(MasterPwFileModelBean::getPrivateKeyInfo);
	}
}
