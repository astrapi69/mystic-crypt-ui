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

import java.io.EOFException;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

/**
 * Reads JSON into a {@link JsonValue} tree through Gson's streaming {@link JsonReader}, which sees
 * every object key, and refuses what the 9.0 vault content format does not admit: a duplicate
 * object key (RFC 7493 section 2.3, naming the key and its path), a number that is not an integer
 * literal or whose absolute value exceeds 2^53 - 1 (section 4 of
 * docs/decisions/vault-content-format-9.0-2026-11-10.md), data after the document, lenient syntax
 * (Gson's strict mode: no comments, quotes, unquoted names, NaN, trailing commas), a byte order
 * mark, a lone surrogate (RFC 8785 section 3.2.2.2, which Gson's strict mode refuses itself,
 * measured with 2.15.0) and a nesting deeper than {@value #MAX_NESTING}.
 *
 * <p>
 * Only integer literals are admitted, so {@code 1.0} and {@code 1e3} are refused although RFC 8785
 * would write them as {@code 1} and {@code 1000}: the format's writer never emits them. Minus zero
 * is the integer zero (RFC 8785 Appendix B writes it as {@code 0}). RFC 7493 section 2.1 also
 * excludes noncharacters such as U+FFFF; this reader does not refuse them, so that a note that
 * holds one can still be saved (a deliberate deviation).
 */
public final class StrictJsonReader
{

	/** The deepest nesting of arrays and objects the reader accepts. */
	public static final int MAX_NESTING = 255;

	private static final ParseObserver NO_OBSERVER = new ParseObserver()
	{

		@Override
		public void key(final String path, final String key)
		{
		}

		@Override
		public void string(final String path, final String value)
		{
		}

		@Override
		public void arrayElement(final String shape, final String path, final int index)
		{
		}
	};

	/** Longer keys are cut in paths and shapes. */
	private static final int SHOWN_KEY_LENGTH = 64;

	private static final char BYTE_ORDER_MARK = 0xFEFF;

	private static final Pattern INTEGER_LITERAL = Pattern.compile("-?(0|[1-9][0-9]*)");

	/** Longer than any safe integer literal (16 digits and a sign), so refused before parsing. */
	private static final int LONGEST_REASONABLE_LITERAL = 17;

	private StrictJsonReader()
	{
	}

	/**
	 * Reads one JSON document from UTF-8 bytes, refusing bytes that are no UTF-8 and a leading byte
	 * order mark.
	 *
	 * @param utf8
	 *            the bytes of the document
	 * @return the tree
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static JsonValue parseUtf8(final byte[] utf8)
	{
		return parseUtf8(utf8, NO_OBSERVER);
	}

	/**
	 * Reads one JSON document from UTF-8 bytes like {@link #parseUtf8(byte[])}, and tells the
	 * observer of every key, string and array element while the tree is built.
	 *
	 * @param utf8
	 *            the bytes of the document
	 * @param observer
	 *            the hook, whose exceptions stop the parse
	 * @return the tree
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static JsonValue parseUtf8(final byte[] utf8, final ParseObserver observer)
	{
		String text;
		try
		{
			text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(utf8))
				.toString();
		}
		catch (CharacterCodingException e)
		{
			throw new JsonFormatException("the document is not valid UTF-8", e);
		}
		return parse(text, observer);
	}

	/**
	 * Reads one JSON document from text.
	 *
	 * @param text
	 *            the document
	 * @return the tree
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static JsonValue parse(final String text)
	{
		return parse(text, NO_OBSERVER);
	}

	/**
	 * Reads one JSON document from text like {@link #parse(String)}, and tells the observer of
	 * every key, string and array element while the tree is built.
	 *
	 * @param text
	 *            the document
	 * @param observer
	 *            the hook, whose exceptions stop the parse
	 * @return the tree
	 * @throws JsonFormatException
	 *             if the document is refused
	 */
	public static JsonValue parse(final String text, final ParseObserver observer)
	{
		if (!text.isEmpty() && text.charAt(0) == BYTE_ORDER_MARK)
		{
			throw new JsonFormatException(
				"the document starts with a byte order mark; " + "the format is UTF-8 without one");
		}
		JsonReader reader = new JsonReader(new StringReader(text));
		try (reader)
		{
			reader.setStrictness(Strictness.STRICT);
			reader.setNestingLimit(MAX_NESTING);
			JsonValue root = readValue(reader, "$", "$", observer);
			if (reader.peek() != JsonToken.END_DOCUMENT)
			{
				throw new JsonFormatException("data after the end of the document");
			}
			return root;
		}
		catch (EOFException e)
		{
			throw new JsonFormatException("the document ends before it is complete", e);
		}
		catch (IOException | IllegalStateException | NumberFormatException e)
		{
			// Gson's message can quote document text (a malformed escape), so it is not copied
			throw new JsonFormatException("the document is not strict JSON, at " + reader.getPath(),
				e);
		}
	}

	private static JsonValue readValue(final JsonReader reader, final String path,
		final String shape, final ParseObserver observer) throws IOException
	{
		JsonToken token = reader.peek();
		return switch (token)
		{
			case BEGIN_OBJECT -> readObject(reader, path, shape, observer);
			case BEGIN_ARRAY -> readArray(reader, path, shape, observer);
			case STRING -> readString(reader, path, observer);
			case NUMBER -> readNumber(reader.nextString(), path);
			case BOOLEAN -> new JsonValue.JsonBoolean(reader.nextBoolean());
			case NULL ->
			{
				reader.nextNull();
				yield JsonValue.JsonNull.INSTANCE;
			}
			default -> throw new JsonFormatException("unexpected " + token + " at " + path);
		};
	}

	private static JsonValue readString(final JsonReader reader, final String path,
		final ParseObserver observer) throws IOException
	{
		String value = reader.nextString();
		observer.string(path, value);
		return new JsonValue.JsonString(value);
	}

	private static JsonValue readObject(final JsonReader reader, final String path,
		final String shape, final ParseObserver observer) throws IOException
	{
		Map<String, JsonValue> members = new TreeMap<>();
		reader.beginObject();
		while (reader.hasNext())
		{
			String name = reader.nextName();
			observer.key(path, name);
			String shown = shown(name);
			String memberPath = path + "." + shown;
			if (members.containsKey(name))
			{
				throw new JsonFormatException("duplicate key \"" + name + "\" at " + memberPath
					+ "; RFC 7493 section 2.3 refuses it");
			}
			members.put(name, readValue(reader, memberPath, shape + "." + shown, observer));
		}
		reader.endObject();
		return new JsonValue.JsonObject(members);
	}

	/**
	 * A key as it stands in a path or a shape: the characters that structure a path are escaped, so
	 * that a key cannot spell another place, and a long key is cut to its first 32 characters and
	 * its length, so that a deep document of long keys cannot make a path grow with the square of
	 * its size.
	 */
	private static String shown(final String key)
	{
		String head = key.length() > SHOWN_KEY_LENGTH
			? key.substring(0, SHOWN_KEY_LENGTH / 2)
			: key;
		StringBuilder text = new StringBuilder(head.length() + 8);
		for (int index = 0; index < head.length(); index++)
		{
			char unit = head.charAt(index);
			if (unit == '.' || unit == '[' || unit == ']' || unit == '\\')
			{
				text.append('\\');
			}
			text.append(unit);
		}
		return key.length() > SHOWN_KEY_LENGTH ? text + "..." + key.length() : text.toString();
	}

	private static JsonValue readArray(final JsonReader reader, final String path,
		final String shape, final ParseObserver observer) throws IOException
	{
		List<JsonValue> elements = new ArrayList<>();
		reader.beginArray();
		while (reader.hasNext())
		{
			String elementPath = path + "[" + elements.size() + "]";
			observer.arrayElement(shape, elementPath, elements.size());
			elements.add(readValue(reader, elementPath, shape + "[]", observer));
		}
		reader.endArray();
		return new JsonValue.JsonArray(elements);
	}

	private static JsonValue readNumber(final String literal, final String path)
	{
		if (!INTEGER_LITERAL.matcher(literal).matches())
		{
			throw new JsonFormatException("the number " + literal + " at " + path
				+ " is not an integer literal; the format admits integers only");
		}
		if (literal.length() > LONGEST_REASONABLE_LITERAL)
		{
			throw outsideTheSafeRange(literal, path);
		}
		long number = Long.parseLong(literal);
		if (number > CanonicalJsonWriter.MAX_SAFE_INTEGER
			|| number < -CanonicalJsonWriter.MAX_SAFE_INTEGER)
		{
			throw outsideTheSafeRange(literal, path);
		}
		return new JsonValue.JsonNumber(number);
	}

	private static JsonFormatException outsideTheSafeRange(final String literal, final String path)
	{
		return new JsonFormatException("the integer " + literal + " at " + path
			+ " is outside the safe range of -(2^53 - 1) to 2^53 - 1; the format writes it as a string");
	}
}
