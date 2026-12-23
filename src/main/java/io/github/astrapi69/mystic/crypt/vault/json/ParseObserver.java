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
 * A hook of {@link StrictJsonReader} that sees every object key, every string and every array
 * element while the tree is built, so that a caller can hold a limit before the rest of the
 * document is read. What a method throws, normally a {@link JsonFormatException}, stops the parse.
 *
 * <p>
 * A path names a place in the document: {@code $} is the root, {@code .name} a member and
 * {@code [3]} an element. A shape is a path with every element index replaced by {@code []}, so
 * that all elements of all arrays at one place share it ({@code $.entries[].history}).
 */
public interface ParseObserver
{

	/**
	 * Called with each object key, before its value is read.
	 *
	 * @param path
	 *            the path of the object that holds the key
	 * @param key
	 *            the key
	 */
	void key(String path, String key);

	/**
	 * Called with each string value, before it is stored in the tree.
	 *
	 * @param path
	 *            the path of the string
	 * @param value
	 *            the string
	 */
	void string(String path, String value);

	/**
	 * Called before the element with the given index of an array is read.
	 *
	 * @param shape
	 *            the shape of the array
	 * @param path
	 *            the path of the element
	 * @param index
	 *            the index of the element, counted from 0
	 */
	void arrayElement(String shape, String path, int index);

	/**
	 * Called by {@link SecretScanner} with the length of each secret string, counted in UTF-16 code
	 * units, after the string is counted and before its characters are decoded, so a limit holds
	 * before the text is in memory; the text itself is never handed on.
	 *
	 * @param path
	 *            the path of the string
	 * @param length
	 *            the length of the decoded text
	 */
	default void secretString(final String path, final int length)
	{
	}
}
