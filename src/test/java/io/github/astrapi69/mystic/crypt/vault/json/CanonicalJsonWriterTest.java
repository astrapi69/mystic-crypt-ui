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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the canonical writer against RFC 8785 (https://www.rfc-editor.org/rfc/rfc8785.txt, read
 * 2026-12-11): sections 3.2.1 (no whitespace), 3.2.2.2 (strings), 3.2.3 (sorting), 3.2.4 (UTF-8)
 * and Appendix B (numbers), and against section 4 of
 * docs/decisions/vault-content-format-9.0-2026-11-10.md (integers only, |n| at most 2^53 - 1).
 */
class CanonicalJsonWriterTest
{

	private static final long MAX_SAFE = 9_007_199_254_740_991L;

	private static JsonValue.JsonObject objectOf(final String key, final JsonValue member)
	{
		Map<String, JsonValue> members = new LinkedHashMap<>();
		members.put(key, member);
		return new JsonValue.JsonObject(members);
	}

	@Test
	@DisplayName("RFC 8785 3.2.2 and 3.2.3: the sample's string and literals, as the RFC prints them canonical")
	void write_rfcSampleStringAndLiterals_matchesTheRfcOutput()
	{
		// the sample of section 3.2.2 without its "numbers" member (1E30 and 4.50 are no integers,
		// which section 4 of the record excludes); the expected text is section 3.2.3's, member by
		// member
		String sample = "{\"string\":\"\\u20ac$\\u000F\\u000aA'\\u0042\\u0022\\u005c\\\\\\\"\\/\","
			+ "\"literals\":[null,true,false]}";
		String expected = "{\"literals\":[null,true,false],\"string\":\"\u20ac$\\u000f\\nA'B\\\"\\\\\\\\\\\"/\"}";

		assertEquals(expected, CanonicalJsonWriter.write(StrictJsonReader.parse(sample)));
	}

	@Test
	@DisplayName("RFC 8785 3.2.4: the UTF-8 bytes of the sample's string member")
	void writeUtf8_rfcSampleStringMember_matchesTheRfcHexDump()
	{
		// the bytes of section 3.2.4 from the opening quote of the string to its closing one
		byte[] rfcBytes = hex(
			"22 e2 82 ac 24 5c 75 30 30 30 66 5c 6e 41 27 42 5c 22 5c 5c 5c 5c 5c 22 2f 22");
		JsonValue string = StrictJsonReader
			.parse("\"\\u20ac$\\u000F\\u000aA'\\u0042\\u0022\\u005c\\\\\\\"\\/\"");

		assertArrayEquals(rfcBytes, CanonicalJsonWriter.writeUtf8(string));
	}

	@Test
	@DisplayName("RFC 8785 3.2.3: the sorting sample comes out in UTF-16 code unit order, the surrogate pair before U+FB33")
	void write_rfcSortingSample_sortsByUtf16CodeUnits()
	{
		String sample = "{\"\\u20ac\":\"Euro Sign\",\"\\r\":\"Carriage Return\","
			+ "\"\\ufb33\":\"Hebrew Letter Dalet With Dagesh\",\"1\":\"One\","
			+ "\"\\ud83d\\ude00\":\"Emoji: Grinning Face\",\"\\u0080\":\"Control\","
			+ "\"\\u00f6\":\"Latin Small Letter O With Diaeresis\"}";
		String expected = "{\"\\r\":\"Carriage Return\",\"1\":\"One\",\"\u0080\":\"Control\","
			+ "\"\u00f6\":\"Latin Small Letter O With Diaeresis\",\"\u20ac\":\"Euro Sign\","
			+ "\"\ud83d\ude00\":\"Emoji: Grinning Face\",\"\ufb33\":\"Hebrew Letter Dalet With Dagesh\"}";

		assertEquals(expected, CanonicalJsonWriter.write(StrictJsonReader.parse(sample)));
	}

	@Test
	@DisplayName("RFC 8785 3.2.3: a prefix sorts before its extensions, \"\" first, and the sort is recursive and leaves arrays alone")
	void write_nestedObjects_sortsRecursivelyAndKeepsArrayOrder()
	{
		String sample = "{\"ab\":1,\"aa\":2,\"a\":3,\"\":4,\"z\":[{\"y\":1,\"x\":2},3,2,1]}";

		assertEquals("{\"\":4,\"a\":3,\"aa\":2,\"ab\":1,\"z\":[{\"x\":2,\"y\":1},3,2,1]}",
			CanonicalJsonWriter.write(StrictJsonReader.parse(sample)));
	}

	static Stream<Arguments> controlCharacters()
	{
		return IntStream.rangeClosed(0, 0x1f)
			.mapToObj(code -> Arguments.of(code, expectedEscape(code)));
	}

	private static String expectedEscape(final int code)
	{
		return switch (code)
		{
			case 0x08 -> "\\b";
			case 0x09 -> "\\t";
			case 0x0a -> "\\n";
			case 0x0c -> "\\f";
			case 0x0d -> "\\r";
			default -> "\\u00" + Character.forDigit(code >> 4, 16)
				+ Character.forDigit(code & 15, 16);
		};
	}

	@ParameterizedTest(name = "RFC 8785 3.2.2.2: code {0} is written as {1}")
	@MethodSource("controlCharacters")
	void write_controlCharacter_usesTheRfcEscape(final int code, final String expectedEscape)
	{
		String written = CanonicalJsonWriter
			.write(new JsonValue.JsonString(String.valueOf((char)code)));

		assertEquals("\"" + expectedEscape + "\"", written);
	}

	static Stream<Arguments> charactersWrittenAsIs()
	{
		return Stream.of(Arguments.of("slash", "/"), Arguments.of("delete U+007F", "\u007f"),
			Arguments.of("next line U+0085", "\u0085"),
			Arguments.of("line separator U+2028", "\u2028"),
			Arguments.of("paragraph separator U+2029", "\u2029"),
			Arguments.of("euro sign", "\u20ac"), Arguments.of("surrogate pair", "\ud83d\ude00"));
	}

	@ParameterizedTest(name = "RFC 8785 3.2.2.2: {0} is written as is, outside the ASCII control range")
	@MethodSource("charactersWrittenAsIs")
	void write_characterOutsideTheControlRange_isWrittenAsIs(final String name, final String text)
	{
		assertEquals("\"" + text + "\"", CanonicalJsonWriter.write(new JsonValue.JsonString(text)));
	}

	@Test
	@DisplayName("RFC 8785 3.2.2.2: quotation mark and reverse solidus are escaped")
	void write_quoteAndBackslash_areEscaped()
	{
		assertEquals("\"\\\"\\\\\"", CanonicalJsonWriter.write(new JsonValue.JsonString("\"\\")));
	}

	@ParameterizedTest(name = "RFC 8785 3.2.2.2: lone surrogate case {index} is refused")
	@ValueSource(strings = { "\ud800", "\udead", "a\udc00", "\ud83dx", "\ud83d" })
	void write_loneSurrogateInAString_isRefused(final String text)
	{
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> CanonicalJsonWriter.write(objectOf("k", new JsonValue.JsonString(text))));

		assertTrue(refusal.getMessage().contains("lone surrogate"), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("$.k"), refusal.getMessage());
	}

	@Test
	@DisplayName("RFC 8785 3.2.2.2: a lone surrogate in an object key is refused too")
	void write_loneSurrogateInAKey_isRefused()
	{
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> CanonicalJsonWriter.write(objectOf("\ud800", JsonValue.JsonNull.INSTANCE)));

		assertTrue(refusal.getMessage().contains("lone surrogate"), refusal.getMessage());
	}

	static Stream<Arguments> acceptedNumbers()
	{
		return Stream.of(Arguments.of(0L, "0"), Arguments.of(-1L, "-1"), Arguments.of(42L, "42"),
			Arguments.of(MAX_SAFE, "9007199254740991"),
			Arguments.of(-MAX_SAFE, "-9007199254740991"));
	}

	@ParameterizedTest(name = "{0} is written as {1}")
	@MethodSource("acceptedNumbers")
	void write_integerInTheSafeRange_isWrittenInDecimal(final long number, final String expected)
	{
		assertEquals(expected, CanonicalJsonWriter.write(new JsonValue.JsonNumber(number)));
	}

	static Stream<Arguments> refusedNumbers()
	{
		return Stream.of(Arguments.of(MAX_SAFE + 1, "9007199254740992"),
			Arguments.of(-MAX_SAFE - 1, "-9007199254740992"),
			Arguments.of(Long.MAX_VALUE, "9223372036854775807"),
			Arguments.of(Long.MIN_VALUE, "-9223372036854775808"));
	}

	@ParameterizedTest(name = "{1} is refused at write: RFC 8785 Appendix B row 9007199254740992 is past 2^53 - 1")
	@MethodSource("refusedNumbers")
	void write_integerOutsideTheSafeRange_isRefusedAndNamed(final long number, final String named)
	{
		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> CanonicalJsonWriter.write(objectOf("count", new JsonValue.JsonNumber(number))));

		assertTrue(refusal.getMessage().contains(named), refusal.getMessage());
		assertTrue(refusal.getMessage().contains("$.count"), refusal.getMessage());
	}

	@Test
	@DisplayName("RFC 8785 3.2.1: no whitespace anywhere, empty containers stay empty")
	void write_document_hasNoWhitespaceBetweenTokens()
	{
		JsonValue document = StrictJsonReader
			.parse(" { \"b\" : [ 1 , { } , [ ] ] ,\n\t\"a\" : null } ");

		assertEquals("{\"a\":null,\"b\":[1,{},[]]}", CanonicalJsonWriter.write(document));
	}

	@Test
	@DisplayName("a string with a space and a tab inside keeps them, only the tokens lose whitespace")
	void write_whitespaceInsideAString_isKept()
	{
		assertEquals("\"a b\\tc\"", CanonicalJsonWriter.write(new JsonValue.JsonString("a b\tc")));
	}

	@Test
	@DisplayName("writeUtf8 is the UTF-8 of write, without a byte order mark")
	void writeUtf8_isTheUtf8OfWrite()
	{
		JsonValue document = new JsonValue.JsonArray(
			List.of(new JsonValue.JsonString("\u20ac\ud83d\ude00"), new JsonValue.JsonNumber(7)));

		byte[] bytes = CanonicalJsonWriter.writeUtf8(document);

		assertArrayEquals(CanonicalJsonWriter.write(document).getBytes(StandardCharsets.UTF_8),
			bytes);
		assertEquals('[', bytes[0]);
	}

	private static byte[] hex(final String spaced)
	{
		String[] parts = spaced.split(" ");
		byte[] bytes = new byte[parts.length];
		for (int i = 0; i < parts.length; i++)
		{
			bytes[i] = (byte)Integer.parseInt(parts[i], 16);
		}
		return bytes;
	}
}
