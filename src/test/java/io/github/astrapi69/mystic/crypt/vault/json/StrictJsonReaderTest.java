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
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests the strict reader: RFC 7493 (I-JSON) section 2.3 refuses a duplicate member name, the
 * record's section 4 (docs/decisions/vault-content-format-9.0-2026-11-10.md) admits integers of at
 * most 2^53 - 1 in absolute value, and RFC 8259 syntax holds without Gson's lenient extensions.
 */
class StrictJsonReaderTest
{

	private static JsonFormatException refusal(final String text)
	{
		return assertThrows(JsonFormatException.class, () -> StrictJsonReader.parse(text));
	}

	@Test
	@DisplayName("every JSON type is read into the tree")
	void parse_everyType_buildsTheTree()
	{
		JsonValue parsed = StrictJsonReader.parse(
			"{\"s\":\"x\",\"n\":-5,\"t\":true,\"f\":false,\"z\":null,\"a\":[1,\"b\"],\"o\":{}}");

		JsonValue.JsonObject root = (JsonValue.JsonObject)parsed;
		assertEquals(new JsonValue.JsonString("x"), root.members().get("s"));
		assertEquals(new JsonValue.JsonNumber(-5), root.members().get("n"));
		assertEquals(new JsonValue.JsonBoolean(true), root.members().get("t"));
		assertEquals(new JsonValue.JsonBoolean(false), root.members().get("f"));
		assertEquals(JsonValue.JsonNull.INSTANCE, root.members().get("z"));
		assertEquals(
			new JsonValue.JsonArray(
				List.of(new JsonValue.JsonNumber(1), new JsonValue.JsonString("b"))),
			root.members().get("a"));
		assertEquals(new JsonValue.JsonObject(Map.of()), root.members().get("o"));
	}

	@ParameterizedTest(name = "{0} is accepted (RFC 8785 Appendix B: largest safe integer 2^53 - 1)")
	@ValueSource(strings = { "9007199254740991", "-9007199254740991", "0", "-1" })
	void parse_integerInTheSafeRange_isAccepted(final String token)
	{
		assertEquals(Long.parseLong(token),
			((JsonValue.JsonNumber)StrictJsonReader.parse(token)).value());
	}

	@ParameterizedTest(name = "{0} is refused as outside 2^53 - 1")
	@ValueSource(strings = { "9007199254740992", "-9007199254740992", "9223372036854775808",
			"123456789012345678901234567890" })
	void parse_integerOutsideTheSafeRange_isRefusedAndNamed(final String token)
	{
		JsonFormatException refused = refusal("{\"big\":" + token + "}");

		assertTrue(refused.getMessage().contains("$.big"), refused.getMessage());
		assertTrue(refused.getMessage().contains("2^53"), refused.getMessage());
	}

	@ParameterizedTest(name = "{0} is refused as no integer literal")
	@ValueSource(strings = { "1.0", "1e3", "1E3", "0.5", "-0.0", "1e-2", "4.50", "1E30", "2e-3",
			"333333333.33333329", "0.000000000000000000000000001", "1e400" })
	void parse_numberWithFractionOrExponent_isRefused(final String token)
	{
		// the format admits integers only (record, section 4 as clarified with #865); RFC 8785
		// would write 1.0 as 1, but a
		// 9.0 writer never emits either form, so a document that holds one did not come from a 9.0
		// writer
		JsonFormatException refused = refusal("[" + token + "]");

		assertTrue(refused.getMessage().contains("integer"), refused.getMessage());
		assertTrue(refused.getMessage().contains("$[0]"), refused.getMessage());
	}

	@Test
	@DisplayName("RFC 8785 Appendix B: minus zero is the integer zero, written as 0")
	void parse_minusZero_isZero()
	{
		JsonValue parsed = StrictJsonReader.parse("-0");

		assertEquals(new JsonValue.JsonNumber(0), parsed);
		assertEquals("0", CanonicalJsonWriter.write(parsed));
	}

	@ParameterizedTest(name = "lenient or malformed syntax is refused: {0}")
	@ValueSource(strings = { "{'a':1}", "{a:1}", "{\"a\":1,}", "[1,]", "[1 2]", "{\"a\" 1}",
			"// c\n[1]", "/* c */[1]", "# c\n[1]", "[NaN]", "[Infinity]", "[01]", "[+1]", "[.5]",
			"[1.]", "[0x10]", "{\"a\":1;\"b\":2}", "[\"a\nb\"]", "[\"\\x41\"]", "", "   ", "[",
			"{\"a\":", "\"abc", "nul", "[tru]", ")]}'\n[1]" })
	void parse_lenientOrMalformedSyntax_isRefused(final String text)
	{
		refusal(text);
	}

	@ParameterizedTest(name = "data after the document is refused: {0}")
	@ValueSource(strings = { "{\"a\":1} x", "{\"a\":1}{\"b\":2}", "[] []", "1 2", "null null",
			"{} ,", "[1]]", "{}}" })
	void parse_trailingData_isRefused(final String text)
	{
		refusal(text);
	}

	@Test
	@DisplayName("whitespace around the document is no trailing data")
	void parse_surroundingWhitespace_isAccepted()
	{
		assertEquals(new JsonValue.JsonObject(Map.of()), StrictJsonReader.parse(" \n\t{} \r\n"));
	}

	@Test
	@DisplayName("RFC 7493 2.3: a duplicate key at the top level is refused, the key and its path named")
	void parse_duplicateKeyAtTopLevel_isRefusedAndNamed()
	{
		JsonFormatException refused = refusal("{\"vaultId\":\"a\",\"x\":1,\"vaultId\":\"b\"}");

		assertTrue(refused.getMessage().contains("duplicate key"), refused.getMessage());
		assertTrue(refused.getMessage().contains("\"vaultId\""), refused.getMessage());
		assertTrue(refused.getMessage().contains("$.vaultId"), refused.getMessage());
	}

	@Test
	@DisplayName("RFC 7493 2.3: a duplicate key nested in objects and arrays is refused, the path named")
	void parse_duplicateKeyNested_isRefusedAndNamed()
	{
		JsonFormatException refused = refusal("{\"x\":{\"k\":[1,{\"d\":1,\"e\":2,\"d\":3}]}}");

		assertTrue(refused.getMessage().contains("duplicate key"), refused.getMessage());
		assertTrue(refused.getMessage().contains("\"d\""), refused.getMessage());
		assertTrue(refused.getMessage().contains("$.x.k[1].d"), refused.getMessage());
	}

	@Test
	@DisplayName("RFC 7493 2.3: names are compared unescaped, so a and its escape are the same key")
	void parse_duplicateKeyInEscapedForm_isRefused()
	{
		JsonFormatException refused = refusal("{\"a\":1,\"\\u0061\":2}");

		assertTrue(refused.getMessage().contains("duplicate key"), refused.getMessage());
	}

	@Test
	@DisplayName("the same key in different objects is no duplicate")
	void parse_sameKeyInDifferentObjects_isAccepted()
	{
		JsonValue parsed = StrictJsonReader
			.parse("{\"a\":{\"k\":1},\"b\":{\"k\":2},\"c\":[{\"k\":3},{\"k\":4}]}");

		assertEquals("{\"a\":{\"k\":1},\"b\":{\"k\":2},\"c\":[{\"k\":3},{\"k\":4}]}",
			CanonicalJsonWriter.write(parsed));
	}

	@ParameterizedTest(name = "RFC 8785 3.2.2.2: lone surrogate case {index} is refused")
	@ValueSource(strings = { "{\"k\":\"\\ud800\"}", "{\"k\":\"\\udead\"}", "{\"k\":\"a\\udc00\"}",
			"{\"\\udead\":1}", "{\"k\":\"\\ud83dx\"}" })
	void parse_loneSurrogateEscape_isRefused(final String text)
	{
		// Gson 2.15.0 in strict mode refuses these itself (JsonReader.validateString)
		refusal(text);
	}

	@Test
	@DisplayName("a refusal does not quote document text: a malformed escape's characters stay out of the message")
	void parse_malformedEscape_messageDoesNotQuoteTheText()
	{
		JsonFormatException refused = refusal("{\"password\":\"x\\uSECRet\"}");

		assertTrue(!refused.getMessage().contains("SECR"), refused.getMessage());
		assertTrue(refused.getMessage().contains("not strict JSON"), refused.getMessage());
	}

	@Test
	@DisplayName("255 nested arrays are read and written, 256 are refused at write as the reader would")
	void nesting_atTheLimit_roundTripsAndPastItIsRefusedAtWrite()
	{
		JsonValue atLimit = StrictJsonReader.parse("[".repeat(255) + "]".repeat(255));
		JsonValue deeper = new JsonValue.JsonArray(List.of(atLimit));

		assertEquals(atLimit, StrictJsonReader.parse(CanonicalJsonWriter.write(atLimit)));
		assertThrows(JsonFormatException.class, () -> CanonicalJsonWriter.write(deeper));
		refusal("[".repeat(256) + "]".repeat(256));
	}

	@Test
	@DisplayName("an object member without a value is refused at construction, like an array element")
	void jsonObject_nullMemberValue_isRefused()
	{
		Map<String, JsonValue> members = new java.util.HashMap<>();
		members.put("a", null);

		assertThrows(NullPointerException.class, () -> new JsonValue.JsonObject(members));
	}

	@ParameterizedTest(name = "RFC 7493 2.1 noncharacter case {index} is accepted, a documented deviation")
	@ValueSource(strings = { "[\"\\uffff\"]", "[\"\\ufdd0\"]", "[\"\\udbff\\udfff\"]" })
	void parse_noncharacter_isAccepted(final String text)
	{
		JsonValue parsed = StrictJsonReader.parse(text);

		assertEquals(parsed, StrictJsonReader.parse(CanonicalJsonWriter.write(parsed)));
	}

	@Test
	@DisplayName("a surrogate pair written as two escapes is one character")
	void parse_surrogatePairEscapes_areRead()
	{
		assertEquals(new JsonValue.JsonString("\ud83d\ude00"),
			StrictJsonReader.parse("\"\\ud83d\\ude00\""));
	}

	@Test
	@DisplayName("a nesting past the limit is refused with a message, not a stack overflow")
	void parse_veryDeepNesting_isRefusedWithAMessage()
	{
		String deep = "[".repeat(5000) + "]".repeat(5000);

		refusal(deep);
	}

	@Test
	@DisplayName("a byte order mark is refused: the record says UTF-8 without BOM")
	void parse_byteOrderMark_isRefused()
	{
		refusal("\ufeff{}");
		assertThrows(JsonFormatException.class, () -> StrictJsonReader
			.parseUtf8(new byte[] { (byte)0xef, (byte)0xbb, (byte)0xbf, '{', '}' }));
	}

	@Test
	@DisplayName("parseUtf8 refuses bytes that are no UTF-8")
	void parseUtf8_invalidUtf8_isRefused()
	{
		assertThrows(JsonFormatException.class,
			() -> StrictJsonReader.parseUtf8(new byte[] { '"', (byte)0xff, '"' }));
	}

	@Test
	@DisplayName("parseUtf8 reads multi-byte characters")
	void parseUtf8_multiByteCharacters_areRead()
	{
		byte[] bytes = "[\"\u00f6\u20ac\ud83d\ude00\"]".getBytes(StandardCharsets.UTF_8);

		assertEquals(
			new JsonValue.JsonArray(List.of(new JsonValue.JsonString("\u00f6\u20ac\ud83d\ude00"))),
			StrictJsonReader.parseUtf8(bytes));
	}

	@ParameterizedTest(name = "round trip of {0}")
	@ValueSource(strings = { "null", "true", "0", "-9007199254740991", "\"\"", "[]", "{}",
			"{\"b\":[1,2,{\"z\":null,\"a\":\"\\u0000\\u001f\\\"\\\\\"}],\"a\":{\"\\ud83d\\ude00\":9007199254740991}}",
			"{\"\\u20ac\":1,\"\\r\":2,\"\\ufb33\":3,\"1\":4,\"\\u0080\":5,\"\\u00f6\":6}",
			"[\"\\u2028\\u2029\\u007f\\u0085\",\"a b\\tc\",\"\\/\"]",
			"{ \"extensions\" : { \"plugin.x\" : [ 1 , -0 , \"9223372036854775807\" ] } }" })
	void roundTrip_parseOfWrite_equalsTheValue_andRewriteIsByteIdentical(final String text)
	{
		JsonValue original = StrictJsonReader.parse(text);

		byte[] firstWrite = CanonicalJsonWriter.writeUtf8(original);
		JsonValue reparsed = StrictJsonReader.parseUtf8(firstWrite);
		byte[] secondWrite = CanonicalJsonWriter.writeUtf8(reparsed);

		assertEquals(original, reparsed);
		assertArrayEquals(firstWrite, secondWrite);
	}

	@Test
	@DisplayName("key order in the input does not change the value, nor the canonical output")
	void parse_differentKeyOrder_isTheSameValueAndTheSameBytes()
	{
		JsonValue one = StrictJsonReader.parse("{\"a\":1,\"b\":{\"c\":2,\"d\":3}}");
		JsonValue other = StrictJsonReader.parse("{\"b\":{\"d\":3,\"c\":2},\"a\":1}");

		assertEquals(one, other);
		assertArrayEquals(CanonicalJsonWriter.writeUtf8(one), CanonicalJsonWriter.writeUtf8(other));
	}
}
