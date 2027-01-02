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
package io.github.astrapi69.mystic.crypt.plugin.filecrypt;

import java.util.Arrays;

import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;

/**
 * The passphrase one operation runs with. It is a copy of what the fields hold, because the
 * operation runs on a thread of its own while the fields can be typed into, and it is overwritten
 * when the operation closes it
 */
final class EnteredPassphrase implements AutoCloseable
{

	private final char[] entered;

	private final char[] repeated;

	private EnteredPassphrase(final char[] entered, final char[] repeated)
	{
		this.entered = entered.clone();
		this.repeated = repeated.clone();
	}

	/**
	 * A passphrase that is typed once, because a wrong one is refused by the cipher
	 *
	 * @param entered
	 *            what the field holds
	 * @return the passphrase
	 */
	static EnteredPassphrase typedOnce(final char[] entered)
	{
		return new EnteredPassphrase(entered, entered);
	}

	/**
	 * A passphrase that is typed twice - a typo in a passphrase that nothing checks means the
	 * content cannot be got back
	 *
	 * @param entered
	 *            what the first field holds
	 * @param repeated
	 *            what the second field holds
	 * @return the passphrase
	 */
	static EnteredPassphrase typedTwice(final char[] entered, final char[] repeated)
	{
		return new EnteredPassphrase(entered, repeated);
	}

	/**
	 * The characters of the passphrase, which are overwritten by {@link #close()}
	 *
	 * @return the characters, not a copy
	 * @throws IllegalArgumentException
	 *             if the two that were typed are not the same
	 */
	char[] characters()
	{
		if (!Arrays.equals(entered, repeated))
		{
			throw new IllegalArgumentException(FileCryptMessages.getString(
				"filecrypt.refusal.passphrases.differ", "the two passphrases are not the same"));
		}
		return entered;
	}

	@Override
	public void close()
	{
		SecretBuffers.wipe(entered);
		SecretBuffers.wipe(repeated);
	}
}
