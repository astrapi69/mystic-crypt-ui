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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * {@link SecretScanner} takes the secret strings out of the bytes of a document into characters and
 * leaves the rest to the strict reader (docs/vault-content-9.0.md, decision 18).
 */
class SecretScannerTest
{

	private static final Set<String> SHAPES = Set.of("$.entries[].password", "$.entries[].title");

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

	private static SecretScanner.Result scan(final byte[] document)
	{
		return SecretScanner.scan(document, SHAPES::contains, NO_OBSERVER);
	}

	private static SecretScanner.Result scan(final String document)
	{
		return scan(document.getBytes(StandardCharsets.UTF_8));
	}

	private static String redacted(final SecretScanner.Result result)
	{
		return new String(result.redacted(), StandardCharsets.UTF_8);
	}

	private static JsonFormatException refused(final byte[] document)
	{
		return assertThrows(JsonFormatException.class, () -> scan(document));
	}

	@Test
	@DisplayName("the strings at the secret shapes are taken out, the rest of the document is copied as it is")
	void scan_secretShapes_areTakenAndTheRestIsKept()
	{
		String document = "{ \"entries\" : [ {\"id\":\"a\",\"password\":\"p1\",\"title\":\"t1\",\"note\":\"n\"},"
			+ "{\"password\":\"p2\"} ], \"password\":\"top\", \"n\":[1, true, null] }";

		SecretScanner.Result result = scan(document);

		assertEquals(Set.of("$.entries[0].password", "$.entries[0].title", "$.entries[1].password"),
			result.secrets().keySet());
		assertArrayEquals("p1".toCharArray(), result.secrets().get("$.entries[0].password"));
		assertArrayEquals("t1".toCharArray(), result.secrets().get("$.entries[0].title"));
		assertArrayEquals("p2".toCharArray(), result.secrets().get("$.entries[1].password"));
		assertEquals(
			"{ \"entries\" : [ {\"id\":\"a\",\"password\":\"\",\"title\":\"\",\"note\":\"n\"},"
				+ "{\"password\":\"\"} ], \"password\":\"top\", \"n\":[1, true, null] }",
			redacted(result));
	}

	@Test
	@DisplayName("a key written with an escape is the key it spells, so its string is taken as well")
	void scan_escapedKey_isMatchedByItsDecodedName()
	{
		SecretScanner.Result result = scan("{\"entries\":[{\"pass\\u0077ord\":\"x\"}]}");

		assertArrayEquals("x".toCharArray(), result.secrets().get("$.entries[0].password"));
		assertFalse(redacted(result).contains("\"x\""), redacted(result));
	}

	static Stream<Arguments> texts()
	{
		return Stream.of(Arguments.of("an empty string", "", ""),
			Arguments.of("plain text", "abc DEF 123", "abc DEF 123"),
			Arguments.of("the short escapes", "\\\" \\\\ \\/ \\b \\f \\n \\r \\t",
				"\" \\ / \b \f \n \r \t"),
			Arguments.of("a unicode escape", "\\u00e4\\u0041\\u0000", "äA\u0000"),
			Arguments.of("two bytes", "äöüß", "äöüß"), Arguments.of("three bytes", "€ 中", "€ 中"),
			Arguments.of("four bytes, two code units", "😀", "😀"),
			Arguments.of("an escaped surrogate pair", "\\ud83d\\ude00", "😀"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a secret is decoded into the characters the text spells")
	@MethodSource("texts")
	void scan_secretText_isDecoded(final String name, final String json, final String expected)
	{
		SecretScanner.Result result = scan("{\"entries\":[{\"title\":\"" + json + "\"}]}");

		assertArrayEquals(expected.toCharArray(), result.secrets().get("$.entries[0].title"));
	}

	@Test
	@DisplayName("the observer is told the length in UTF-16 code units, not the text")
	void scan_secretString_isReportedByLength()
	{
		List<String> told = new ArrayList<>();
		ParseObserver observer = new ParseObserver()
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

			@Override
			public void secretString(final String path, final int length)
			{
				told.add(path + "=" + length);
			}
		};

		SecretScanner.scan("{\"entries\":[{\"title\":\"a😀\"}]}".getBytes(StandardCharsets.UTF_8),
			SHAPES::contains, observer);

		assertEquals(List.of("$.entries[0].title=3"), told);
	}

	@Test
	@DisplayName("wiping the result overwrites the redacted copy and every secret")
	void wipe_result_overwritesTheBuffers()
	{
		SecretScanner.Result result = scan("{\"entries\":[{\"title\":\"abc\",\"x\":\"keep\"}]}");
		char[] title = result.secrets().get("$.entries[0].title");

		result.wipeRedacted();
		result.wipeSecrets();

		assertArrayEquals(new char[3], title);
		for (byte value : result.redacted())
		{
			assertEquals(0, value);
		}
	}

	static Stream<Arguments> brokenSecrets()
	{
		return Stream.of(
			Arguments.of("an overlong two byte form", new byte[] { (byte)0xC0, (byte)0x80 }),
			Arguments.of("an encoded surrogate", new byte[] { (byte)0xED, (byte)0xA0, (byte)0x80 }),
			Arguments.of("a byte above U+10FFFF",
				new byte[] { (byte)0xF4, (byte)0x90, (byte)0x80, (byte)0x80 }),
			Arguments.of("a lone continuation byte", new byte[] { (byte)0x80 }),
			Arguments.of("a cut sequence", new byte[] { (byte)0xE2, (byte)0x82 }),
			Arguments.of("a control character", new byte[] { 0x01 }),
			Arguments.of("a newline", new byte[] { '\n' }),
			Arguments.of("a lone high surrogate escape",
				"\\ud83d".getBytes(StandardCharsets.UTF_8)),
			Arguments.of("a lone low surrogate escape", "\\ude00".getBytes(StandardCharsets.UTF_8)),
			Arguments.of("a high surrogate with no low",
				"\\ud83d\\u0041".getBytes(StandardCharsets.UTF_8)),
			Arguments.of("a bad escape", "\\x".getBytes(StandardCharsets.UTF_8)),
			Arguments.of("a short unicode escape", "\\u12".getBytes(StandardCharsets.UTF_8)));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a secret that is no strict JSON string is refused, naming the path and never the text")
	@MethodSource("brokenSecrets")
	void scan_brokenSecret_isRefused(final String name, final byte[] inside)
	{
		byte[] head = "{\"entries\":[{\"title\":\"".getBytes(StandardCharsets.UTF_8);
		byte[] tail = "\"}]}".getBytes(StandardCharsets.UTF_8);
		byte[] document = new byte[head.length + inside.length + tail.length];
		System.arraycopy(head, 0, document, 0, head.length);
		System.arraycopy(inside, 0, document, head.length, inside.length);
		System.arraycopy(tail, 0, document, head.length + inside.length, tail.length);

		JsonFormatException refusal = refused(document);

		assertTrue(refusal.getMessage().contains("$.entries[0].title"), refusal.getMessage());
	}

	@Test
	@DisplayName("a refusal quotes no character of a secret, whatever it refuses")
	void scan_refusal_neverQuotesTheSecret()
	{
		JsonFormatException refusal = refused(
			"{\"entries\":[{\"title\":\"SECRETWORD\\ud83d\"}]}".getBytes(StandardCharsets.UTF_8));

		assertFalse(refusal.getMessage().contains("SECRETWORD"), refusal.getMessage());
	}

	@Test
	@DisplayName("the same secret path twice is refused as a duplicate key")
	void scan_duplicateSecretKey_isRefused()
	{
		JsonFormatException refusal = refused(
			"{\"entries\":[{\"title\":\"a\",\"title\":\"b\"}]}".getBytes(StandardCharsets.UTF_8));

		assertTrue(refusal.getMessage().contains("duplicate key"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("$.entries[0].title"), refusal.getMessage());
	}

	static Stream<Arguments> brokenStructure()
	{
		return Stream.of(Arguments.of("an empty document", ""),
			Arguments.of("a missing colon", "{\"a\" 1}"),
			Arguments.of("a missing value", "{\"a\":}"), Arguments.of("a trailing comma", "[1,]"),
			Arguments.of("a double comma", "[1,,2]"),
			Arguments.of("an unclosed object", "{\"a\":1"), Arguments.of("an unclosed array", "[1"),
			Arguments.of("an unclosed string", "{\"a\":\"b"),
			Arguments.of("data after the document", "{} 1"),
			Arguments.of("a key that is no string", "{1:2}"),
			Arguments.of("mismatched brackets", "{\"a\":[1}]"),
			Arguments.of("a nesting of 300", "[".repeat(300) + "]".repeat(300)));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a document that is not structured as JSON is refused")
	@MethodSource("brokenStructure")
	void scan_brokenStructure_isRefused(final String name, final String document)
	{
		assertThrows(JsonFormatException.class, () -> scan(document));
	}

	@Test
	@DisplayName("a byte order mark is refused like the strict reader refuses it")
	void scan_byteOrderMark_isRefused()
	{
		byte[] document = new byte[] { (byte)0xEF, (byte)0xBB, (byte)0xBF, '{', '}' };

		JsonFormatException refusal = refused(document);

		assertTrue(refusal.getMessage().contains("byte order mark"), refusal.getMessage());
	}

	@Test
	@DisplayName("a nesting of 255 is scanned, so the strict reader and the scanner agree on the line")
	void scan_deepestNesting_isAccepted()
	{
		String document = "[".repeat(255) + "]".repeat(255);

		assertEquals(document, redacted(scan(document)));
	}
}
