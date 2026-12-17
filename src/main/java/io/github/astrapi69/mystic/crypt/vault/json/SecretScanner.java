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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Takes the secret strings of a UTF-8 JSON document out of its bytes, decoding them straight into
 * {@code char[]} without a {@link String} or any buffer that is not overwritten, and hands on a
 * copy of the document in which each of them is an empty string (docs/vault-content-9.0.md,
 * decision 18). The copy is read by {@link StrictJsonReader}, which holds everything else.
 *
 * <p>
 * A place is a shape: the list of the keys from the root, with {@link #ELEMENT} where an array
 * element stands. A key is a {@link String} and the marker is not, so no key, whatever characters
 * it holds, can pass for another place. A string is secret when the shape of its place satisfies
 * the given predicate. A value at a secret shape that is no string and no {@code null} is refused,
 * without quoting it. The scanner follows the structure of the document as strictly as a reader
 * must (brackets, commas, colons, keys decoded with their escapes), so that it and the reader see
 * the same places; numbers and literals elsewhere are copied as they are and left to the reader.
 * Invalid UTF-8, a control character, a malformed escape and a lone surrogate are refused, with a
 * message that names the path and never quotes the text.
 *
 * <p>
 * The observer is told every key and array element (so a limit holds before the strict reader sees
 * the document) and the length of each secret string after it is counted and before its characters
 * are decoded. The paths it gets are for messages: a key longer than {@value #SHOWN_KEY_LENGTH}
 * characters is shortened and the characters {@code . [ ] \\} of a key are escaped, so a path
 * cannot be forged by a key and its size does not grow with the length of the keys above it.
 */
public final class SecretScanner
{

	/** The marker of an array element in a shape; no key equals it. */
	public static final Object ELEMENT = new Object()
	{

		@Override
		public String toString()
		{
			return "[]";
		}
	};

	/**
	 * What a scan found.
	 *
	 * @param redacted
	 *            the document with every secret string replaced by an empty string; it holds
	 *            everything else, so the caller wipes it as well
	 * @param secrets
	 *            the decoded secret strings by path, escaped as in the messages but not shortened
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

	private static final int SHOWN_KEY_LENGTH = 64;

	private final byte[] input;

	private final Predicate<List<Object>> secretShape;

	private final ParseObserver observer;

	private final Consumer<char[]> decoded;

	private final Utf8Sink out = new Utf8Sink(true);

	private final Map<String, char[]> secrets = new LinkedHashMap<>();

	/** The keys and element markers from the root to the place being read. */
	private final List<Object> shape = new ArrayList<>();

	private final List<Object> shapeView = Collections.unmodifiableList(shape);

	/** The same places, with the index in place of the marker. */
	private final List<Object> where = new ArrayList<>();

	private int position;

	/** The units of the escape just read; primitives, so that no array holds a secret character. */
	private char firstUnit;

	private char secondUnit;

	private SecretScanner(final byte[] input, final Predicate<List<Object>> secretShape,
		final ParseObserver observer, final Consumer<char[]> decoded)
	{
		this.input = input;
		this.secretShape = secretShape;
		this.observer = observer;
		this.decoded = decoded;
	}

	/**
	 * Scans the document.
	 *
	 * @param utf8
	 *            the document, which the scan leaves as it is
	 * @param secretShape
	 *            tells whether the string value at a shape is secret
	 * @param observer
	 *            told every key and element, and the length of each secret string
	 * @return the redacted copy and the secrets
	 * @throws JsonFormatException
	 *             if the document is refused; every secret taken until then is overwritten
	 */
	public static Result scan(final byte[] utf8, final Predicate<List<Object>> secretShape,
		final ParseObserver observer)
	{
		return scan(utf8, secretShape, observer, array -> {
		});
	}

	/**
	 * Scans the document like {@link #scan(byte[], Predicate, ParseObserver)} and hands every
	 * decoded array to the hook as well, so that a test can prove that it is overwritten on a
	 * failure.
	 *
	 * @param utf8
	 *            the document
	 * @param secretShape
	 *            tells whether the string value at a shape is secret
	 * @param observer
	 *            told every key and element, and the length of each secret string
	 * @param decoded
	 *            told each array that holds a decoded secret, never a copy of one
	 * @return the redacted copy and the secrets
	 * @throws JsonFormatException
	 *             if the document is refused; every secret taken until then is overwritten
	 */
	public static Result scan(final byte[] utf8, final Predicate<List<Object>> secretShape,
		final ParseObserver observer, final Consumer<char[]> decoded)
	{
		SecretScanner scanner = new SecretScanner(utf8, secretShape, observer, decoded);
		boolean finished = false;
		try
		{
			Result result = scanner.run();
			finished = true;
			return result;
		}
		finally
		{
			scanner.firstUnit = 0;
			scanner.secondUnit = 0;
			if (!finished)
			{
				scanner.out.wipe();
				for (char[] secret : scanner.secrets.values())
				{
					Arrays.fill(secret, '\0');
				}
			}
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
		value();
		skipWhitespace();
		if (position < input.length)
		{
			throw new JsonFormatException("data after the end of the document");
		}
		return new Result(out.toArray(), secrets);
	}

	private void value()
	{
		skipWhitespace();
		switch (peek())
		{
			case '{' -> {
				refuseUnlessNotSecret();
				object();
			}
			case '[' -> {
				refuseUnlessNotSecret();
				array();
			}
			case '"' -> {
				if (secretShape.test(shapeView))
				{
					secret();
				}
				else
				{
					copyString();
				}
			}
			default -> literal();
		}
	}

	private void refuseUnlessNotSecret()
	{
		if (secretShape.test(shapeView))
		{
			throw notAString();
		}
	}

	private JsonFormatException notAString()
	{
		return new JsonFormatException("the member " + pathText() + " is not a string");
	}

	private void object()
	{
		checkNesting();
		copy();
		skipWhitespace();
		if (peek() == '}')
		{
			copy();
			return;
		}
		while (true)
		{
			skipWhitespace();
			if (peek() != '"')
			{
				throw notStrict();
			}
			String key = key();
			observer.key(pathText(), key);
			skipWhitespace();
			expect(':');
			shape.add(key);
			where.add(key);
			value();
			shape.remove(shape.size() - 1);
			where.remove(where.size() - 1);
			skipWhitespace();
			char next = peek();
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
				throw notStrict();
			}
		}
	}

	private void array()
	{
		checkNesting();
		copy();
		skipWhitespace();
		if (peek() == ']')
		{
			copy();
			return;
		}
		int index = 0;
		while (true)
		{
			String shown = pathText() + "[" + index + "]";
			observer.arrayElement(shapeText(), shown, index);
			shape.add(ELEMENT);
			where.add(index);
			value();
			shape.remove(shape.size() - 1);
			where.remove(where.size() - 1);
			index++;
			skipWhitespace();
			char next = peek();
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
				throw notStrict();
			}
		}
	}

	private void checkNesting()
	{
		if (shape.size() >= StrictJsonReader.MAX_NESTING)
		{
			throw new JsonFormatException(
				"the nesting at " + pathText() + " is deeper than " + StrictJsonReader.MAX_NESTING);
		}
	}

	private String key()
	{
		int start = position;
		int end = endOfString();
		char[] text = decode(start + 1, end - 1);
		try
		{
			for (int index = start; index < end; index++)
			{
				out.octet(input[index]);
			}
			position = end;
			return new String(text);
		}
		finally
		{
			Arrays.fill(text, '\0');
		}
	}

	private void secret()
	{
		int start = position;
		int end = endOfString();
		int length = walk(start + 1, end - 1, null);
		observer.secretString(pathText(), length);
		char[] text = new char[length];
		try
		{
			walk(start + 1, end - 1, text);
		}
		catch (RuntimeException e)
		{
			Arrays.fill(text, '\0');
			throw e;
		}
		decoded.accept(text);
		String exact = exactPath();
		if (secrets.containsKey(exact))
		{
			Arrays.fill(text, '\0');
			throw new JsonFormatException(
				"duplicate key at " + pathText() + "; RFC 7493 section 2.3 refuses it");
		}
		secrets.put(exact, text);
		position = end;
		out.octet('"');
		out.octet('"');
	}

	private void copyString()
	{
		int end = endOfString();
		for (int index = position; index < end; index++)
		{
			out.octet(input[index]);
		}
		position = end;
	}

	private void literal()
	{
		int start = position;
		while (position < input.length && !isDelimiter(input[position]))
		{
			position++;
		}
		if (position == start)
		{
			throw notStrict();
		}
		if (secretShape.test(shapeView) && !isNull(start, position))
		{
			throw notAString();
		}
		for (int index = start; index < position; index++)
		{
			out.octet(input[index]);
		}
	}

	private boolean isNull(final int from, final int to)
	{
		return to - from == 4 && input[from] == 'n' && input[from + 1] == 'u'
			&& input[from + 2] == 'l' && input[from + 3] == 'l';
	}

	private static boolean isDelimiter(final byte value)
	{
		return value == ',' || value == '}' || value == ']' || value == ' ' || value == '\t'
			|| value == '\n' || value == '\r' || value == ':' || value == '"' || value == '{'
			|| value == '[';
	}

	/** Returns the position after the closing quote of the string that starts at the position. */
	private int endOfString()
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

	/** The path for a message: keys shortened and escaped, so its size is bounded by the depth. */
	private String pathText()
	{
		return render(where, true, false);
	}

	private String exactPath()
	{
		return render(where, false, false);
	}

	private String shapeText()
	{
		return render(shape, true, true);
	}

	private static String render(final List<Object> segments, final boolean shorten,
		final boolean shape)
	{
		StringBuilder text = new StringBuilder("$");
		for (Object segment : segments)
		{
			if (segment instanceof String key)
			{
				text.append('.').append(shorten ? shown(key) : escaped(key));
			}
			else if (shape)
			{
				text.append("[]");
			}
			else
			{
				text.append('[').append(segment).append(']');
			}
		}
		return text.toString();
	}

	private static String shown(final String key)
	{
		if (key.length() > SHOWN_KEY_LENGTH)
		{
			return escaped(key.substring(0, SHOWN_KEY_LENGTH / 2)) + "..." + key.length();
		}
		return escaped(key);
	}

	private static String escaped(final String key)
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

	/**
	 * Decodes the bytes between two quotes: two passes, so no buffer is ever larger than its text.
	 */
	private char[] decode(final int from, final int to)
	{
		int length = walk(from, to, null);
		char[] text = new char[length];
		try
		{
			walk(from, to, text);
		}
		catch (RuntimeException e)
		{
			Arrays.fill(text, '\0');
			throw e;
		}
		return text;
	}

	private int walk(final int from, final int to, final char[] target)
	{
		int index = from;
		int count = 0;
		while (index < to)
		{
			int first = input[index] & 0xFF;
			if (first == '\\')
			{
				index = escape(index, to);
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
				throw notStrict();
			}
			else if (first < 0x80)
			{
				count = put(target, count, (char)first);
				index++;
			}
			else
			{
				int codePoint = codePoint(index, to);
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
	private int escape(final int index, final int to)
	{
		if (index + 1 >= to)
		{
			throw notStrict();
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
				return unicode(index, to);
			}
			default -> throw notStrict();
		}
		return index + 2;
	}

	private int unicode(final int index, final int to)
	{
		firstUnit = (char)hex(index + 2, to);
		if (Character.isLowSurrogate(firstUnit))
		{
			throw loneSurrogate();
		}
		if (!Character.isHighSurrogate(firstUnit))
		{
			return index + 6;
		}
		boolean followed = index + 12 <= to && input[index + 6] == '\\' && input[index + 7] == 'u';
		secondUnit = followed ? (char)hex(index + 8, to) : 0;
		if (!Character.isLowSurrogate(secondUnit))
		{
			throw loneSurrogate();
		}
		return index + 12;
	}

	private JsonFormatException loneSurrogate()
	{
		return new JsonFormatException("the string at " + pathText()
			+ " holds a lone surrogate; RFC 8785 section 3.2.2.2 refuses it");
	}

	private int hex(final int from, final int to)
	{
		if (from + 4 > to)
		{
			throw notStrict();
		}
		int value = 0;
		for (int index = from; index < from + 4; index++)
		{
			int digit = Character.digit((char)input[index], 16);
			if (digit < 0 || input[index] < 0)
			{
				throw notStrict();
			}
			value = value * 16 + digit;
		}
		return value;
	}

	/** Returns the code point in the low 24 bits and the number of bytes it took above them. */
	private int codePoint(final int index, final int to)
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
			throw notUtf8();
		}
		for (int offset = 1; offset <= needed; offset++)
		{
			if (index + offset >= to)
			{
				throw notUtf8();
			}
			int next = input[index + offset] & 0xFF;
			if ((next & 0xC0) != 0x80)
			{
				throw notUtf8();
			}
			codePoint = codePoint << 6 | next & 0x3F;
		}
		if (codePoint < minimum || codePoint > Character.MAX_CODE_POINT
			|| codePoint >= 0xD800 && codePoint <= 0xDFFF)
		{
			throw notUtf8();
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

	private char peek()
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

	private void expect(final char expected)
	{
		if (peek() != expected)
		{
			throw notStrict();
		}
		copy();
	}

	private JsonFormatException notStrict()
	{
		return new JsonFormatException("the document is not strict JSON, at " + pathText());
	}

	private JsonFormatException notUtf8()
	{
		return new JsonFormatException("the string at " + pathText() + " is not valid UTF-8");
	}
}
