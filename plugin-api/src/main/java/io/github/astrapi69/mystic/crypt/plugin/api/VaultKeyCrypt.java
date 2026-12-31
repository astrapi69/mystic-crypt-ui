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
package io.github.astrapi69.mystic.crypt.plugin.api;

/**
 * Encryption and decryption with the key file of the vault that is signed in, for a plugin that
 * writes a file of its own only the same vault may read again (#678). The plugin never sees the
 * key: it hands over a text and gets bytes back, or the other way round.
 * <p>
 * A vault signed in with a master password alone has no key file; then {@link #isAvailable()} is
 * false and both operations refuse.
 */
public interface VaultKeyCrypt
{

	/**
	 * Whether the signed-in vault has a key file to encrypt and decrypt with
	 *
	 * @return true while there is one
	 */
	boolean isAvailable();

	/**
	 * Encrypts a text with the public key that belongs to the signed-in vault's key file
	 *
	 * @param plainText
	 *            the text to encrypt
	 * @return the encrypted bytes
	 * @throws VaultAccessRefusedException
	 *             when the signed-in vault has no key file
	 */
	byte[] encrypt(String plainText);

	/**
	 * Decrypts bytes that {@link #encrypt(String)} wrote with the same vault's key file
	 *
	 * @param encrypted
	 *            the encrypted bytes
	 * @return the text
	 * @throws VaultAccessRefusedException
	 *             when the signed-in vault has no key file
	 */
	String decrypt(byte[] encrypted);
}
