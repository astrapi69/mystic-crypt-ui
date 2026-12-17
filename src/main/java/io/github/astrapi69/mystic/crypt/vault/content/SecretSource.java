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
package io.github.astrapi69.mystic.crypt.vault.content;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The character arrays the secret scanner decoded, by the exact path of their member, and the
 * record of which of them the reader took. An array the reader did not take belongs to nobody
 * afterwards, so {@link #wipeUntaken()} overwrites it; {@link #wipeAll()} is for a failure, when
 * even the taken ones are not handed on.
 */
final class SecretSource
{

	private static final SecretSource NONE = new SecretSource(Map.of());

	private final Map<String, char[]> secrets;

	private final Set<String> taken = new HashSet<>();

	/**
	 * Creates a source over the decoded arrays.
	 *
	 * @param secrets
	 *            the arrays by the exact path of their member
	 */
	SecretSource(final Map<String, char[]> secrets)
	{
		this.secrets = secrets;
	}

	/**
	 * A source without any array, for a tree that was built by other means.
	 *
	 * @return the source that holds nothing
	 */
	static SecretSource none()
	{
		return NONE;
	}

	/**
	 * Hands the array of a path to the caller, which owns it from now on.
	 *
	 * @param path
	 *            the exact path of the member
	 * @return the array, or null when the scan decoded none there
	 */
	char[] take(final String path)
	{
		char[] array = secrets.get(path);
		if (array != null)
		{
			taken.add(path);
		}
		return array;
	}

	/** Overwrites every array that was not taken. */
	void wipeUntaken()
	{
		secrets.forEach((path, array) -> {
			if (!taken.contains(path))
			{
				Arrays.fill(array, '\0');
			}
		});
	}

	/** Overwrites every array, taken or not. */
	void wipeAll()
	{
		secrets.values().forEach(array -> Arrays.fill(array, '\0'));
	}
}
