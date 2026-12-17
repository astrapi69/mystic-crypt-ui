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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Takes the secret strings of a UTF-8 JSON document out of its bytes, decoding them straight into
 * {@code char[]} without a {@link String} or any buffer that is not overwritten, and hands on a
 * copy of the document in which each of them is an empty string (docs/vault-content-9.0.md,
 * decision 18). The copy is read by {@link StrictJsonReader}, which holds everything else.
 *
 * <p>
 * A string is secret when the shape of its place (a path with every element index replaced by
 * {@code []}) satisfies the given predicate, and the string is a member value of an object. The
 * scanner follows the structure of the document as strictly as a reader must (brackets, commas,
 * colons, keys decoded with their escapes), so that it and the reader see the same places; numbers
 * and literals are copied as they are and left to the reader. Invalid UTF-8, a control character, a
 * malformed escape and a lone surrogate inside a secret string are refused, with a message that
 * names the path and never quotes the text.
 */
public final class SecretScanner
{

	/**
	 * What a scan found.
	 *
	 * @param redacted
	 *            the document with every secret string replaced by an empty string; it holds
	 *            everything else, so the caller wipes it as well
	 * @param secrets
	 *            the decoded secret strings by path
	 */
	public record Result(byte[] redacted, Map<String, char[]> secrets) {

		/** Overwrites the redacted copy of the document. */
		public void wipeRedacted()
		{
			Arrays.fill(redacted, (byte)0);
		}

		/** Overwrites every secret, for the failure path of a caller that took none. */
		public void wipeSecrets()
		{
			for (char[] secret : secrets.values())
			{
				Arrays.fill(secret, '\0');
			}
		}
	}

	private static final int BYTE_ORDER_MARK_LENGTH = 3;

	private final byte[] input;

	private final Predicate<String> secretShape;

	private final ParseObserver observer;

	private final Utf8Sink out = new Utf8Sink(true);

	private final Map<String, char[]> secrets = new LinkedHashMap<>();

	private int position;

	/** The units of the escape just read; primitives, so that no array holds a secret character. */
	private char firstUnit;

	private char secondUnit;

	private SecretScanner(final byte[] input, final Predicate<String> secretShape,
		final ParseObserver observer)
	{
		this.input = input;
		this.secretShape = secretShape;
		this.observer = observer;
	}

	/**
	 * Scans the document.
	 *
	 * @param utf8
	 *            the document, which the scan leaves as it is
	 * @param secretShape
	 *            tells whether the string value at a shape is secret
	 * @param observer
	 *            told the length of each secret string
	 * @return the redacted copy and the secrets
	 * @throws JsonFormatException
	 *             if the document is refused; every secret taken until then is overwritten
	 */
	public static Result scan(final byte[] utf8, final Predicate<String> secretShape,
		final ParseObserver observer)
	{
		SecretScanner scanner = new SecretScanner(utf8, secretShape, observer);
		try
		{
			return scanner.run();
		}
		catch (RuntimeException e)
		{
			scanner.out.wipe();
			for (char[] secret : scanner.secrets.values())
			{
				Arrays.fill(secret, '\0');
			}
			throw e;
		}
	}

	private Result run()
	{
		if (input.length >= BYTE_ORDER_MARK_LENGTH && (input[0] & 0xFF) == 0xEF
			&& (input[1] & 0xFF) == 0xBB && (input[2] & 0xFF) == 0xBF)
		{
			throw new JsonFormatException(
				"the document starts with a byte order mark; the format is UTF-8 without one");
		}
		value("$", "$", 1);
		skipWhitespace();
		if (position < input.length)
		{
			throw new JsonFormatException("data after the end of the document");
		}
		return new Result(out.toArray(), secrets);
	}

	private void value(final String path, final String shape, final int depth)
	{
		skipWhitespace();
		switch (peek(path))
		{
			case '{' -> object(path, shape, depth);
			case '[' -> array(path, shape, depth);
			case '"' -> {
				if (secretShape.test(shape))
				{
					secret(path);
				}
				else
				{
					copyString(path);
				}
			}
			default -> literal(path);
		}
	}

	private void object(final String path, final String shape, final int depth)
	{
		checkNesting(path, depth);
		copy();
		skipWhitespace();
		if (peek(path) == '}')
		{
			copy();
			return;
		}
		while (true)
		{
			skipWhitespace();
			if (peek(path) != '"')
			{
				throw notStrict(path);
			}
			String key = key(path);
			observer.key(path, key);
			skipWhitespace();
			expect(':', path);
			value(path + "." + key, shape + "." + key, depth + 1);
			skipWhitespace();
			char next = peek(path);
			if (next == ',')
			{
				copy();
			}
			else if (next == '}')
			{
				copy();
				return;
			}
			else
			{
				throw notStrict(path);
			}
		}
	}

	private void array(final String path, final String shape, final int depth)
	{
		checkNesting(path, depth);
		copy();
		skipWhitespace();
		if (peek(path) == ']')
		{
			copy();
			return;
		}
		int index = 0;
		while (true)
		{
			observer.arrayElement(shape, path + "[" + index + "]", index);
			value(path + "[" + index++ + "]", shape + "[]", depth + 1);
			skipWhitespace();
			char next = peek(path);
			if (next == ',')
			{
				copy();
			}
			else if (next == ']')
			{
				copy();
				return;
			}
			else
			{
				throw notStrict(path);
			}
		}
	}

	private static void checkNesting(final String path, final int depth)
	{
		if (depth > StrictJsonReader.MAX_NESTING)
		{
			throw new JsonFormatException(
				"the nesting at " + path + " is deeper than " + StrictJsonReader.MAX_NESTING);
		}
	}

	private String key(final String path)
	{
		int start = position;
		int end = endOfString(path);
		char[] decoded = decode(start + 1, end - 1, path);
		try
		{
			for (int index = start; index < end; index++)
			{
				out.octet(input[index]);
			}
			position = end;
			return new String(decoded);
		}
		finally
		{
			Arrays.fill(decoded, '\0');
		}
	}

	private void secret(final String path)
	{
		int start = position;
		int end = endOfString(path);
		char[] decoded = decode(start + 1, end - 1, path);
		if (secrets.containsKey(path))
		{
			Arrays.fill(decoded, '\0');
			throw new JsonFormatException(
				"duplicate key at " + path + "; RFC 7493 section 2.3 refuses it");
		}
		secrets.put(path, decoded);
		observer.secretString(path, decoded.length);
		position = end;
		out.octet('"');
		out.octet('"');
	}

	private void copyString(final String path)
	{
		int end = endOfString(path);
		for (int index = position; index < end; index++)
		{
			out.octet(input[index]);
		}
		position = end;
	}

	private void literal(final String path)
	{
		int start = position;
		while (position < input.length && !isDelimiter(input[position]))
		{
			position++;
		}
		if (position == start)
		{
			throw notStrict(path);
		}
		for (int index = start; index < position; index++)
		{
			out.octet(input[index]);
		}
	}

	private static boolean isDelimiter(final byte value)
	{
		return value == ',' || value == '}' || value == ']' || value == ' ' || value == '\t'
			|| value == '\n' || value == '\r' || value == ':' || value == '"' || value == '{'
			|| value == '[';
	}

	/** Returns the position after the closing quote of the string that starts at the position. */
	private int endOfString(final String path)
	{
		int index = position + 1;
		while (index < input.length)
		{
			byte value = input[index];
			if (value == '"')
			{
				return index + 1;
			}
			index += value == '\\' ? 2 : 1;
		}
		throw new JsonFormatException("the document ends before it is complete");
	}

	/**
	 * Decodes the bytes between two quotes: two passes, so no buffer is ever larger than its text.
	 */
	private char[] decode(final int from, final int to, final String path)
	{
		int length = walk(from, to, null, path);
		char[] text = new char[length];
		try
		{
			walk(from, to, text, path);
		}
		catch (RuntimeException e)
		{
			Arrays.fill(text, '\0');
			throw e;
		}
		return text;
	}

	private int walk(final int from, final int to, final char[] target, final String path)
	{
		int index = from;
		int count = 0;
		while (index < to)
		{
			int first = input[index] & 0xFF;
			if (first == '\\')
			{
				index = escape(index, to, path);
				count = put(target, count, firstUnit);
				if (secondUnit != 0)
				{
					count = put(target, count, secondUnit);
				}
				firstUnit = 0;
				secondUnit = 0;
			}
			else if (first < 0x20)
			{
				throw notStrict(path);
			}
			else if (first < 0x80)
			{
				count = put(target, count, (char)first);
				index++;
			}
			else
			{
				int codePoint = codePoint(index, to, path);
				index += codePoint >> 24;
				codePoint &= 0xFFFFFF;
				if (Character.isSupplementaryCodePoint(codePoint))
				{
					count = put(target, count, Character.highSurrogate(codePoint));
					count = put(target, count, Character.lowSurrogate(codePoint));
				}
				else
				{
					count = put(target, count, (char)codePoint);
				}
			}
		}
		return count;
	}

	private static int put(final char[] target, final int count, final char unit)
	{
		if (target != null)
		{
			target[count] = unit;
		}
		return count + 1;
	}

	/** Reads an escape into the two unit fields and returns the index after it. */
	private int escape(final int index, final int to, final String path)
	{
		if (index + 1 >= to)
		{
			throw notStrict(path);
		}
		char kind = (char)input[index + 1];
		secondUnit = 0;
		switch (kind)
		{
			case '"', '\\', '/' -> firstUnit = kind;
			case 'b' -> firstUnit = '\b';
			case 'f' -> firstUnit = '\f';
			case 'n' -> firstUnit = '\n';
			case 'r' -> firstUnit = '\r';
			case 't' -> firstUnit = '\t';
			case 'u' -> {
				return unicode(index, to, path);
			}
			default -> throw notStrict(path);
		}
		return index + 2;
	}

	private int unicode(final int index, final int to, final String path)
	{
		firstUnit = (char)hex(index + 2, to, path);
		if (Character.isLowSurrogate(firstUnit))
		{
			throw loneSurrogate(path);
		}
		if (!Character.isHighSurrogate(firstUnit))
		{
			return index + 6;
		}
		boolean followed = index + 12 <= to && input[index + 6] == '\\' && input[index + 7] == 'u';
		secondUnit = followed ? (char)hex(index + 8, to, path) : 0;
		if (!Character.isLowSurrogate(secondUnit))
		{
			throw loneSurrogate(path);
		}
		return index + 12;
	}

	private static JsonFormatException loneSurrogate(final String path)
	{
		return new JsonFormatException("the string at " + path
			+ " holds a lone surrogate; RFC 8785 section 3.2.2.2 refuses it");
	}

	private int hex(final int from, final int to, final String path)
	{
		if (from + 4 > to)
		{
			throw notStrict(path);
		}
		int value = 0;
		for (int index = from; index < from + 4; index++)
		{
			int digit = Character.digit((char)input[index], 16);
			if (digit < 0 || input[index] < 0)
			{
				throw notStrict(path);
			}
			value = value * 16 + digit;
		}
		return value;
	}

	/** Returns the code point in the low 24 bits and the number of bytes it took above them. */
	private int codePoint(final int index, final int to, final String path)
	{
		int first = input[index] & 0xFF;
		int needed;
		int minimum;
		int codePoint;
		if (first >= 0xC2 && first <= 0xDF)
		{
			needed = 1;
			minimum = 0x80;
			codePoint = first & 0x1F;
		}
		else if (first >= 0xE0 && first <= 0xEF)
		{
			needed = 2;
			minimum = 0x800;
			codePoint = first & 0x0F;
		}
		else if (first >= 0xF0 && first <= 0xF4)
		{
			needed = 3;
			minimum = 0x10000;
			codePoint = first & 0x07;
		}
		else
		{
			throw notUtf8(path);
		}
		for (int offset = 1; offset <= needed; offset++)
		{
			if (index + offset >= to)
			{
				throw notUtf8(path);
			}
			int next = input[index + offset] & 0xFF;
			if ((next & 0xC0) != 0x80)
			{
				throw notUtf8(path);
			}
			codePoint = codePoint << 6 | next & 0x3F;
		}
		if (codePoint < minimum || codePoint > Character.MAX_CODE_POINT
			|| codePoint >= 0xD800 && codePoint <= 0xDFFF)
		{
			throw notUtf8(path);
		}
		return needed + 1 << 24 | codePoint;
	}

	private void skipWhitespace()
	{
		while (position < input.length)
		{
			byte value = input[position];
			if (value != ' ' && value != '\t' && value != '\n' && value != '\r')
			{
				return;
			}
			out.octet(value);
			position++;
		}
	}

	private char peek(final String path)
	{
		if (position >= input.length)
		{
			throw new JsonFormatException("the document ends before it is complete");
		}
		return (char)(input[position] & 0xFF);
	}

	private void copy()
	{
		out.octet(input[position++]);
	}

	private void expect(final char expected, final String path)
	{
		if (peek(path) != expected)
		{
			throw notStrict(path);
		}
		copy();
	}

	private static JsonFormatException notStrict(final String path)
	{
		return new JsonFormatException("the document is not strict JSON, at " + path);
	}

	private static JsonFormatException notUtf8(final String path)
	{
		return new JsonFormatException("the string at " + path + " is not valid UTF-8");
	}
}
