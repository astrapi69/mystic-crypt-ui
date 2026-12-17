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

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

/**
 * Writes a {@link JsonValue} tree as canonical JSON after RFC 8785 (JSON Canonicalization Scheme),
 * restricted as section 4 of docs/decisions/vault-content-format-9.0-2026-11-10.md says: object
 * keys sorted by UTF-16 code units (RFC 8785 section 3.2.3), no whitespace (3.2.1), strings escaped
 * as in 3.2.2.2 and encoded as UTF-8 (3.2.4), and numbers only as integers whose absolute value is
 * at most 2^53 - 1. For such integers RFC 8785 section 3.2.2.3 (ECMAScript number serialization) is
 * the plain decimal form, so none of the algorithm beyond that is needed; a larger integer is
 * refused, naming it and its path, and belongs in the document as a string.
 */
public final class CanonicalJsonWriter
{

	/** The largest absolute value of an integer the format admits: 2^53 - 1. */
	public static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;

	private CanonicalJsonWriter()
	{
	}

	/**
	 * Writes the tree as canonical JSON text.
	 *
	 * @param root
	 *            the tree
	 * @return the canonical text
	 * @throws JsonFormatException
	 *             if a number is outside the safe range or a string holds a lone surrogate
	 * @throws IllegalArgumentException
	 *             if the tree holds a {@link JsonValue.JsonSecret}, which never becomes a
	 *             {@link String}: use {@link #writeUtf8(JsonValue)}
	 */
	public static String write(final JsonValue root)
	{
		Utf8Sink out = new Utf8Sink(false);
		try
		{
			append(out, root, "$");
			return new String(out.toArray(), StandardCharsets.UTF_8);
		}
		finally
		{
			out.wipe();
		}
	}

	/**
	 * Writes the tree as canonical JSON in UTF-8, without a byte order mark (RFC 8785 section
	 * 3.2.4). The text is encoded straight into a buffer that is overwritten whenever it is left
	 * behind, so a {@link JsonValue.JsonSecret} never becomes a {@link String}; the returned array
	 * holds the secrets and is the caller's to wipe.
	 *
	 * @param root
	 *            the tree
	 * @return the canonical bytes
	 * @throws JsonFormatException
	 *             if a number is outside the safe range or a string holds a lone surrogate
	 */
	public static byte[] writeUtf8(final JsonValue root)
	{
		Utf8Sink out = new Utf8Sink(true);
		try
		{
			append(out, root, "$");
			return out.toArray();
		}
		finally
		{
			out.wipe();
		}
	}

	private static void append(final Utf8Sink out, final JsonValue node, final String path)
	{
		append(out, node, path, 1);
	}

	private static void append(final Utf8Sink out, final JsonValue node, final String path,
		final int depth)
	{
		if (depth > StrictJsonReader.MAX_NESTING
			&& (node instanceof JsonValue.JsonArray || node instanceof JsonValue.JsonObject))
		{
			throw new JsonFormatException("the nesting at " + path + " is deeper than "
				+ StrictJsonReader.MAX_NESTING + ", which the reader would refuse");
		}
		switch (node)
		{
			case JsonValue.JsonNull ignored -> out.ascii("null");
			case JsonValue.JsonBoolean flag -> out.ascii(flag.value() ? "true" : "false");
			case JsonValue.JsonNumber number -> appendNumber(out, number.value(), path);
			case JsonValue.JsonString text -> appendString(out, text.value(), path);
			case JsonValue.JsonSecret secret -> appendSecret(out, secret, path);
			case JsonValue.JsonArray array -> appendArray(out, array, path, depth);
			case JsonValue.JsonObject object -> appendObject(out, object, path, depth);
		}
	}

	private static void appendNumber(final Utf8Sink out, final long number, final String path)
	{
		if (number > MAX_SAFE_INTEGER || number < -MAX_SAFE_INTEGER)
		{
			throw new JsonFormatException("the integer " + number + " at " + path
				+ " is outside the safe range of -(2^53 - 1) to 2^53 - 1; write it as a string");
		}
		out.ascii(Long.toString(number));
	}

	private static void appendArray(final Utf8Sink out, final JsonValue.JsonArray array,
		final String path, final int depth)
	{
		out.octet('[');
		for (int index = 0; index < array.elements().size(); index++)
		{
			if (index > 0)
			{
				out.octet(',');
			}
			append(out, array.elements().get(index), path + "[" + index + "]", depth + 1);
		}
		out.octet(']');
	}

	private static void appendObject(final Utf8Sink out, final JsonValue.JsonObject object,
		final String path, final int depth)
	{
		out.octet('{');
		boolean first = true;
		for (Map.Entry<String, JsonValue> member : object.members().entrySet())
		{
			if (!first)
			{
				out.octet(',');
			}
			first = false;
			String memberPath = path + "." + member.getKey();
			appendString(out, member.getKey(), memberPath);
			out.octet(':');
			append(out, member.getValue(), memberPath, depth + 1);
		}
		out.octet('}');
	}

	private static void appendString(final Utf8Sink out, final String text, final String path)
	{
		char[] characters = text.toCharArray();
		try
		{
			appendCharacters(out, characters, path, false);
		}
		finally
		{
			Arrays.fill(characters, '\0');
		}
	}

	private static void appendSecret(final Utf8Sink out, final JsonValue.JsonSecret secret,
		final String path)
	{
		if (!out.secretsAllowed())
		{
			throw new IllegalArgumentException("the value at " + path
				+ " is a secret, which is never turned into a String; use writeUtf8");
		}
		appendCharacters(out, secret.value(), path, true);
	}

	private static void appendCharacters(final Utf8Sink out, final char[] text, final String path,
		final boolean secret)
	{
		out.octet('"');
		for (int index = 0; index < text.length; index++)
		{
			char unit = text[index];
			if (Character.isHighSurrogate(unit) && index + 1 < text.length
				&& Character.isLowSurrogate(text[index + 1]))
			{
				out.pair(unit, text[++index]);
			}
			else if (Character.isSurrogate(unit))
			{
				throw secret
					? new JsonFormatException("the string at " + path
						+ " holds a lone surrogate; RFC 8785 section 3.2.2.2 refuses it")
					: new JsonFormatException("the string at " + path + " holds the lone surrogate "
						+ String.format("U+%04X", (int)unit) + " at index " + index
						+ "; RFC 8785 section 3.2.2.2 refuses it");
			}
			else
			{
				appendCharacter(out, unit);
			}
		}
		out.octet('"');
	}

	private static void appendCharacter(final Utf8Sink out, final char unit)
	{
		switch (unit)
		{
			case '"' -> out.ascii("\\\"");
			case '\\' -> out.ascii("\\\\");
			case '\b' -> out.ascii("\\b");
			case '\t' -> out.ascii("\\t");
			case '\n' -> out.ascii("\\n");
			case '\f' -> out.ascii("\\f");
			case '\r' -> out.ascii("\\r");
			default -> {
				if (unit < 0x20)
				{
					out.ascii("\\u00");
					out.octet(Character.forDigit(unit >> 4, 16));
					out.octet(Character.forDigit(unit & 0xf, 16));
				}
				else
				{
					out.unit(unit);
				}
			}
		}
	}
}
