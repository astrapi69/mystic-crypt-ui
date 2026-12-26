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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation.character;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * What stands in the Indexes field of an operated rule: the positions, and what is none
 *
 * @param positions
 *            the positions, in ascending order
 * @param unreadable
 *            the parts that are no position in a text, as they were typed
 */
record RuleIndexes(SortedSet<Integer> positions, List<String> unreadable) {

	/** The two signs the field takes besides digits */
	private static final String SEPARATORS = "[,;]";

	/**
	 * Reads the field
	 *
	 * @param typed
	 *            the text of the field; nothing between two separators is skipped
	 * @return the positions, and the parts that are none
	 */
	static RuleIndexes of(final String typed)
	{
		RuleIndexes indexes = new RuleIndexes(new TreeSet<>(), new ArrayList<>());
		for (String part : typed.split(SEPARATORS))
		{
			if (!part.isEmpty())
			{
				indexes.add(part);
			}
		}
		return indexes;
	}

	private void add(final String part)
	{
		try
		{
			positions.add(Integer.valueOf(part));
		}
		catch (NumberFormatException tooLarge)
		{
			unreadable.add(part);
		}
	}
}
