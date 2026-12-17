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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * An immutable JSON value tree, the shape the 9.0 vault content has between the reader and the
 * hand-written mapper (docs/decisions/vault-content-format-9.0-2026-11-10.md, section 4). Numbers
 * are {@code long}s: the format admits integers only, and {@link CanonicalJsonWriter} refuses any
 * outside the safe range. Equality is by value, so two trees that differ only in the order the
 * object members were read in are equal.
 */
public sealed interface JsonValue permits JsonValue.JsonNull,JsonValue.JsonBoolean,JsonValue.JsonNumber,JsonValue.JsonString,JsonValue.JsonSecret,JsonValue.JsonArray,JsonValue.JsonObject
{

	/** The JSON literal {@code null}. */
	record JsonNull() implements JsonValue {
		/** The only instance needed; equality holds for any. */
		public static final JsonNull INSTANCE = new JsonNull();
	}

	/**
	 * A JSON boolean.
	 *
	 * @param value
	 *            the boolean
	 */
	record JsonBoolean(boolean value) implements JsonValue {
	}

	/**
	 * A JSON integer.
	 *
	 * @param value
	 *            the integer; the writer refuses one whose absolute value exceeds 2^53 - 1
	 */
	record JsonNumber(long value) implements JsonValue {
	}

	/**
	 * A JSON string.
	 *
	 * @param value
	 *            the text, unescaped
	 */
	record JsonString(String value) implements JsonValue {
		/** Creates the string. */
		public JsonString {
			if (value == null)
			{
				throw new NullPointerException("a JSON string needs a text");
			}
		}
	}

	/**
	 * A JSON string whose text is a secret and is held as characters that can be overwritten, never
	 * as a {@link String}. Equality is by the content of the characters, and {@link #toString()}
	 * names the length only. The value is not copied: whoever holds the node holds the array, and
	 * {@link #wipe()} zero-fills it.
	 *
	 * @param value
	 *            the characters, unescaped
	 */
	record JsonSecret(char[] value) implements JsonValue {
		/** Creates the node. */
		public JsonSecret {
			if (value == null)
			{
				throw new NullPointerException("a JSON secret needs characters");
			}
		}

		/** Overwrites the characters with zeros. */
		public void wipe()
		{
			java.util.Arrays.fill(value, '\0');
		}

		@Override
		public boolean equals(final Object other)
		{
			return other instanceof JsonSecret secret
				&& java.util.Arrays.equals(value, secret.value);
		}

		@Override
		public int hashCode()
		{
			return java.util.Arrays.hashCode(value);
		}

		@Override
		public String toString()
		{
			return "JsonSecret[" + value.length + " characters]";
		}
	}

	/**
	 * A JSON array.
	 *
	 * @param elements
	 *            the elements in document order, copied on creation
	 */
	record JsonArray(List<JsonValue> elements) implements JsonValue {
		/** Creates the array with an unmodifiable copy of the elements. */
		public JsonArray {
			elements = List.copyOf(elements);
		}
	}

	/**
	 * A JSON object. The members are kept sorted by their keys as UTF-16 code units, the order RFC
	 * 8785 section 3.2.3 prescribes, which is {@link String#compareTo(String)}.
	 *
	 * @param members
	 *            the members, copied on creation
	 */
	record JsonObject(Map<String, JsonValue> members) implements JsonValue {
		/** Creates the object with an unmodifiable, sorted copy of the members. */
		public JsonObject {
			TreeMap<String, JsonValue> sorted = new TreeMap<>(members);
			sorted.forEach((key, member) -> java.util.Objects.requireNonNull(member,
				"the member " + key + " has no value"));
			members = Collections.unmodifiableSortedMap(sorted);
		}
	}
}
