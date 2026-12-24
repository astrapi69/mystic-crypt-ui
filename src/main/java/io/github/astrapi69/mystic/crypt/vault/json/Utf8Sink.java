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
package io.github.astrapi69.mystic.crypt.vault.json;

import java.util.Arrays;

/**
 * A growing byte buffer that encodes characters as UTF-8 and overwrites every buffer it leaves
 * behind, so that a document holding secrets is never copied into an array that nobody wipes. The
 * caller owns the array {@link #toArray()} returns and the buffer is wiped by {@link #wipe()}.
 */
final class Utf8Sink
{

	private byte[] buffer = new byte[256];

	private int size;

	private final boolean secretsAllowed;

	Utf8Sink(final boolean secretsAllowed)
	{
		this.secretsAllowed = secretsAllowed;
	}

	boolean secretsAllowed()
	{
		return secretsAllowed;
	}

	void ascii(final String text)
	{
		for (int index = 0; index < text.length(); index++)
		{
			octet(text.charAt(index));
		}
	}

	void octet(final int value)
	{
		ensure(1);
		buffer[size++] = (byte)value;
	}

	/** Encodes one UTF-16 code unit that is no surrogate. */
	void unit(final char unit)
	{
		if (unit < 0x80)
		{
			octet(unit);
		}
		else if (unit < 0x800)
		{
			octet(0xC0 | unit >> 6);
			octet(0x80 | unit & 0x3F);
		}
		else
		{
			octet(0xE0 | unit >> 12);
			octet(0x80 | unit >> 6 & 0x3F);
			octet(0x80 | unit & 0x3F);
		}
	}

	/** Encodes a surrogate pair. */
	void pair(final char high, final char low)
	{
		int codePoint = Character.toCodePoint(high, low);
		octet(0xF0 | codePoint >> 18);
		octet(0x80 | codePoint >> 12 & 0x3F);
		octet(0x80 | codePoint >> 6 & 0x3F);
		octet(0x80 | codePoint & 0x3F);
	}

	int size()
	{
		return size;
	}

	/** Copies the content into an array of exactly its size and wipes the working buffer. */
	byte[] toArray()
	{
		byte[] result = Arrays.copyOf(buffer, size);
		wipe();
		return result;
	}

	void wipe()
	{
		Arrays.fill(buffer, (byte)0);
		size = 0;
	}

	private void ensure(final int more)
	{
		if (size + more > buffer.length)
		{
			byte[] grown = Arrays.copyOf(buffer, Math.max(buffer.length * 2, size + more));
			Arrays.fill(buffer, (byte)0);
			buffer = grown;
		}
	}
}
