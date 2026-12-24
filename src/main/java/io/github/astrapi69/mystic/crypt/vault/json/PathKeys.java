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

/**
 * How an object key stands in a path or a shape of {@link ParseObserver}, for
 * {@link StrictJsonReader} and {@link SecretScanner} alike: the characters that structure a path
 * are escaped, so that a key cannot spell another place, and a long key is cut to its first
 * {@value #SHOWN_KEY_LENGTH} / 2 characters and its length, so that a deep document of long keys
 * cannot make a path grow with the square of its size.
 */
final class PathKeys
{

	/** Keys longer than this are cut where they are shown. */
	static final int SHOWN_KEY_LENGTH = 64;

	private PathKeys()
	{
	}

	/**
	 * The key as a path or a shape shows it: escaped, and cut when it is longer than
	 * {@value #SHOWN_KEY_LENGTH} characters.
	 *
	 * @param key
	 *            the key as it stands in the document
	 * @return the key escaped, or its first {@value #SHOWN_KEY_LENGTH} / 2 characters escaped,
	 *         followed by {@code ...} and its length
	 */
	static String shown(final String key)
	{
		if (key.length() > SHOWN_KEY_LENGTH)
		{
			return escaped(key.substring(0, SHOWN_KEY_LENGTH / 2)) + "..." + key.length();
		}
		return escaped(key);
	}

	/**
	 * The whole key with {@code .}, {@code [}, {@code ]} and {@code \} escaped by a backslash, so
	 * that two different keys never give the same text.
	 *
	 * @param key
	 *            the key as it stands in the document
	 * @return the escaped key
	 */
	static String escaped(final String key)
	{
		StringBuilder text = new StringBuilder(key.length());
		for (int index = 0; index < key.length(); index++)
		{
			char unit = key.charAt(index);
			if (unit == '.' || unit == '[' || unit == ']' || unit == '\\')
			{
				text.append('\\');
			}
			text.append(unit);
		}
		return text.toString();
	}
}
