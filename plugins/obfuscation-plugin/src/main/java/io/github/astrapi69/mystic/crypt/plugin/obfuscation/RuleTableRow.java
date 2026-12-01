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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A row of a rule table: a character and the rule that replaces it. It takes the place of
 * {@code KeyValuePair} of the archived silly-bean library (#775).
 * <p>
 * An exported rule table names this class and its two fields: {@link ObfuscationRuleTableXml}
 * writes and reads it under the name the files on a user's disk hold. So the fields keep the names
 * {@code key} and {@code value}, and they are not final, because the XML reader fills them after it
 * made the object.
 *
 * @param <K>
 *            the type of the key, the character of the rule
 * @param <V>
 *            the type of the rule
 */
public final class RuleTableRow<K, V>
{

	private K key;

	private V value;

	/** For the XML reader, which fills the fields itself */
	private RuleTableRow()
	{
	}

	private RuleTableRow(final K key, final V value)
	{
		this.key = key;
		this.value = value;
	}

	/**
	 * A row of the given key and rule
	 *
	 * @param <K>
	 *            the type of the key
	 * @param <V>
	 *            the type of the rule
	 * @param key
	 *            the character of the rule
	 * @param value
	 *            the rule
	 * @return the row
	 */
	public static <K, V> RuleTableRow<K, V> of(final K key, final V value)
	{
		return new RuleTableRow<>(key, value);
	}

	/**
	 * One row for every entry of the given map, in the map's order
	 *
	 * @param <K>
	 *            the type of the keys
	 * @param <V>
	 *            the type of the rules
	 * @param rulesByKey
	 *            the rules by their key
	 * @return the rows
	 */
	public static <K, V> List<RuleTableRow<K, V>> rowsOf(final Map<K, V> rulesByKey)
	{
		List<RuleTableRow<K, V>> rows = new ArrayList<>();
		rulesByKey.forEach((key, value) -> rows.add(of(key, value)));
		return rows;
	}

	/**
	 * The rules of the given rows by their key; of two rows with the same key the later one stays
	 *
	 * @param <K>
	 *            the type of the keys
	 * @param <V>
	 *            the type of the rules
	 * @param rows
	 *            the rows
	 * @return the rules by their key
	 */
	public static <K, V> Map<K, V> toMap(final Collection<RuleTableRow<K, V>> rows)
	{
		Map<K, V> rulesByKey = new HashMap<>();
		rows.forEach(row -> rulesByKey.put(row.getKey(), row.getValue()));
		return rulesByKey;
	}

	/**
	 * The key of this row
	 *
	 * @return the character of the rule
	 */
	public K getKey()
	{
		return key;
	}

	/**
	 * The rule of this row
	 *
	 * @return the rule
	 */
	public V getValue()
	{
		return value;
	}

	@Override
	public boolean equals(final Object other)
	{
		return other instanceof RuleTableRow<?, ?> row && Objects.equals(key, row.key)
			&& Objects.equals(value, row.value);
	}

	@Override
	public int hashCode()
	{
		return Objects.hash(key, value);
	}

	@Override
	public String toString()
	{
		return "RuleTableRow(key=" + key + ", value=" + value + ")";
	}
}
