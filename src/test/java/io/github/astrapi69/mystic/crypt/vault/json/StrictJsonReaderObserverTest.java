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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Tests the hook of {@link StrictJsonReader}: an observer sees every key, string and array element
 * while the tree is built, and what it throws stops the parse at that point.
 */
class StrictJsonReaderObserverTest
{

	/** Records every call, and refuses the element with the given index of the given shape. */
	private static final class Recorder implements ParseObserver
	{

		final List<String> events = new ArrayList<>();

		int elementCalls;

		private final String refusedShape;

		private final int refusedIndex;

		Recorder(final String refusedShape, final int refusedIndex)
		{
			this.refusedShape = refusedShape;
			this.refusedIndex = refusedIndex;
		}

		@Override
		public void key(final String path, final String key)
		{
			events.add("key " + path + " " + key);
		}

		@Override
		public void string(final String path, final String value)
		{
			events.add("string " + path + " " + value);
		}

		@Override
		public void arrayElement(final String shape, final String path, final int index)
		{
			elementCalls++;
			events.add("element " + shape + " " + path + " " + index);
			if (shape.equals(refusedShape) && index == refusedIndex)
			{
				throw new JsonFormatException("refused " + path);
			}
		}
	}

	private static byte[] utf8(final String text)
	{
		return text.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	@DisplayName("the observer sees each key, each string and each array element with its path and its shape")
	void parseUtf8_withAnObserver_reportsKeysStringsAndElements()
	{
		Recorder recorder = new Recorder("none", -1);

		StrictJsonReader.parseUtf8(utf8("{\"a\":[\"x\",{\"b\":\"y\"}],\"c\":[[1]]}"), recorder);

		assertEquals(List.of("key $ a", "element $.a $.a[0] 0", "string $.a[0] x",
			"element $.a $.a[1] 1", "key $.a[1] b", "string $.a[1].b y", "key $ c",
			"element $.c $.c[0] 0", "element $.c[] $.c[0][0] 0"), recorder.events);
	}

	@Test
	@DisplayName("an observer that refuses the fourth element stops the parse before the other 996 are read")
	void parseUtf8_observerRefusesAnElement_stopsBeforeTheTreeIsComplete()
	{
		StringBuilder document = new StringBuilder("{\"list\":[");
		for (int index = 0; index < 1000; index++)
		{
			document.append(index == 0 ? "" : ",").append(index);
		}
		document.append("]}");
		Recorder recorder = new Recorder("$.list", 3);

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> StrictJsonReader.parseUtf8(utf8(document.toString()), recorder));

		assertTrue(refusal.getMessage().contains("$.list[3]"), refusal.getMessage());
		assertEquals(4, recorder.elementCalls);
	}

	@Test
	@DisplayName("without an observer the document is read as before")
	void parseUtf8_withoutAnObserver_readsTheDocument()
	{
		JsonValue parsed = StrictJsonReader.parseUtf8(utf8("{\"a\":[\"x\"]}"));

		assertEquals(StrictJsonReader.parse("{\"a\":[\"x\"]}"), parsed);
	}

	private static List<String> shapesOf(final String document)
	{
		List<String> shapes = new ArrayList<>();
		StrictJsonReader.parse(document, new ParseObserver()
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
				shapes.add(shape);
			}
		});
		return shapes;
	}

	@Test
	@DisplayName("a key that spells brackets does not give an array the shape of another place")
	void parse_keyWithBrackets_hasAShapeOfItsOwn()
	{
		List<String> forged = shapesOf("{\"a[]\":[1]}");
		List<String> real = shapesOf("{\"a\":[[1]]}");

		assertTrue(real.contains("$.a[]"), real.toString());
		assertTrue(!forged.contains("$.a[]"), forged.toString());
	}

	@Test
	@DisplayName("the paths and shapes the observer gets stay small however long the keys above them are")
	void parse_deepDocumentWithLongKeys_keepsPathsBounded()
	{
		String key = "k".repeat(10_000);
		StringBuilder document = new StringBuilder();
		for (int level = 0; level < 100; level++)
		{
			document.append("{\"").append(key).append("\":[");
		}
		document.append("1").append("]}".repeat(100));
		int[] longest = new int[1];

		StrictJsonReader.parse(document.toString(), new ParseObserver()
		{

			@Override
			public void key(final String path, final String name)
			{
				longest[0] = Math.max(longest[0], path.length());
			}

			@Override
			public void string(final String path, final String value)
			{
			}

			@Override
			public void arrayElement(final String shape, final String path, final int index)
			{
				longest[0] = Math.max(longest[0], Math.max(shape.length(), path.length()));
			}
		});

		assertTrue(longest[0] < 20_000,
			"the longest path or shape has " + longest[0] + " characters");
	}
}
