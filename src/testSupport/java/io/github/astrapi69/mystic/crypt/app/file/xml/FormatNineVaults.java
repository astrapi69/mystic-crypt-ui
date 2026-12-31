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

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.security.PublicKey;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.key.PublicKeyEncryptor;
import io.github.astrapi69.mystic.crypt.pw.PassphraseEnvelope;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerWriter;
import io.github.astrapi69.mystic.crypt.vault.content.MappingContext;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultSidecar;

/**
 * Databases of format 9.0 (docs/vault-container-9.0.md), which this build reads and does not write:
 * the container is written by this build's own container writer, and put into the envelope of its
 * sign-in variant by the library, as the document says it will be. The version is changed in the
 * header, where a newer version names itself.
 */
public final class FormatNineVaults
{

	/** The offset of the major version in the header, after the six bytes of the magic */
	private static final int MAJOR = 6;

	/** The offset of the minor version in the header */
	private static final int MINOR = 8;

	private FormatNineVaults()
	{
	}

	/**
	 * The container of a vault
	 *
	 * @param model
	 *            the vault
	 * @return the bytes of the container, in version 9.0
	 */
	public static byte[] containerOf(final ApplicationModelBean model)
	{
		MappingContext context = MappingContext.now();
		return ContainerWriter.write(VaultSidecar.forMigration(context).toDocument(model, context),
			VaultContentLimits.STARTING_VALUES);
	}

	/**
	 * The same container under the name of another version
	 *
	 * @param container
	 *            the container
	 * @param major
	 *            the major version its header names
	 * @param minor
	 *            the minor version its header names
	 * @return a changed copy
	 */
	public static byte[] ofVersion(final byte[] container, final int major, final int minor)
	{
		byte[] changed = container.clone();
		ByteBuffer.wrap(changed).putShort(MAJOR, (short)major).putShort(MINOR, (short)minor);
		return changed;
	}

	/**
	 * Writes a container the way a database of the master password alone holds it
	 *
	 * @param vault
	 *            the file to write
	 * @param container
	 *            the container
	 * @param password
	 *            the master password; read, not modified
	 * @return the file written
	 * @throws Exception
	 *             if it cannot be written
	 */
	public static File withThePassword(final File vault, final byte[] container,
		final char[] password) throws Exception
	{
		Files.write(vault.toPath(),
			PassphraseEnvelope.encrypt(PasswordVaultFormat.MAGIC, container, password));
		return vault;
	}

	/**
	 * Writes a container the way a database of the key file alone holds it
	 *
	 * @param vault
	 *            the file to write
	 * @param container
	 *            the container
	 * @param publicKey
	 *            the public half of the key in the key file
	 * @return the file written
	 * @throws Exception
	 *             if it cannot be written
	 */
	public static File withTheKeyFile(final File vault, final byte[] container,
		final PublicKey publicKey) throws Exception
	{
		Files.write(vault.toPath(), new PublicKeyEncryptor(publicKey).encrypt(container));
		return vault;
	}

	/**
	 * Writes a container the way a database with a master password and a key file holds it: in the
	 * layer of the password, and that in the envelope of the key file
	 *
	 * @param vault
	 *            the file to write
	 * @param container
	 *            the container
	 * @param password
	 *            the master password; read, not modified
	 * @param publicKey
	 *            the public half of the key in the key file
	 * @return the file written
	 * @throws Exception
	 *             if it cannot be written
	 */
	public static File withBoth(final File vault, final byte[] container, final char[] password,
		final PublicKey publicKey) throws Exception
	{
		return withTheKeyFile(vault,
			PassphraseEnvelope.encrypt(PasswordVaultFormat.MAGIC, container, password), publicKey);
	}
}
