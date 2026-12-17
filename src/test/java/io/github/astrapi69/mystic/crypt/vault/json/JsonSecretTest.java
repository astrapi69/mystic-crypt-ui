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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * {@link JsonValue.JsonSecret} holds characters that can be overwritten, and
 * {@link CanonicalJsonWriter} writes them without a {@link String}.
 */
class JsonSecretTest
{

	@Test
	@DisplayName("two secrets with the same characters are equal and hash alike, one more character differs")
	void equals_isByTheContentOfTheCharacters()
	{
		JsonValue.JsonSecret first = new JsonValue.JsonSecret("abc".toCharArray());
		JsonValue.JsonSecret second = new JsonValue.JsonSecret("abc".toCharArray());

		assertEquals(first, second);
		assertEquals(first.hashCode(), second.hashCode());
		assertNotEquals(first, new JsonValue.JsonSecret("abd".toCharArray()));
		assertNotEquals(first, new JsonValue.JsonString("abc"));
	}

	@Test
	@DisplayName("toString names the length and never a character")
	void toString_neverPrintsTheCharacters()
	{
		String text = new JsonValue.JsonSecret("hunter2hunter2".toCharArray()).toString();

		assertFalse(text.contains("hunter"), text);
		assertTrue(text.contains("14"), text);
	}

	@Test
	@DisplayName("wipe overwrites the characters the node holds")
	void wipe_overwritesTheCharacters()
	{
		char[] characters = "abc".toCharArray();

		new JsonValue.JsonSecret(characters).wipe();

		assertArrayEquals(new char[3], characters);
	}

	@Test
	@DisplayName("a secret needs characters")
	void constructor_null_isRefused()
	{
		assertThrows(NullPointerException.class, () -> new JsonValue.JsonSecret(null));
	}

	static Stream<Arguments> texts()
	{
		return Stream.of(Arguments.of("plain", "abc"), Arguments.of("empty", ""),
			Arguments.of("escapes", "a\"b\\c\n\t\u0001"), Arguments.of("two bytes", "äß"),
			Arguments.of("three bytes", "€"), Arguments.of("four bytes", "😀 x"));
	}

	@ParameterizedTest(name = "{0}")
	@DisplayName("a secret is written as the string with the same text is, byte for byte")
	@MethodSource("texts")
	void writeUtf8_secret_equalsTheStringForm(final String name, final String text)
	{
		byte[] asString = CanonicalJsonWriter
			.writeUtf8(new JsonValue.JsonObject(Map.of("k", new JsonValue.JsonString(text))));

		byte[] asSecret = CanonicalJsonWriter.writeUtf8(
			new JsonValue.JsonObject(Map.of("k", new JsonValue.JsonSecret(text.toCharArray()))));

		assertArrayEquals(asString, asSecret);
	}

	@Test
	@DisplayName("write, which returns a String, refuses a tree that holds a secret")
	void write_secret_isRefused()
	{
		JsonValue tree = new JsonValue.JsonSecret("abc".toCharArray());

		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> CanonicalJsonWriter.write(tree));

		assertTrue(refusal.getMessage().contains("writeUtf8"), refusal.getMessage());
		assertFalse(refusal.getMessage().contains("abc"), refusal.getMessage());
	}

	@Test
	@DisplayName("a lone surrogate in a secret is refused with its path and without the text")
	void writeUtf8_loneSurrogateInSecret_isRefused()
	{
		JsonValue tree = new JsonValue.JsonObject(
			Map.of("k", new JsonValue.JsonSecret("SECRET\ud83d".toCharArray())));

		JsonFormatException refusal = assertThrows(JsonFormatException.class,
			() -> CanonicalJsonWriter.writeUtf8(tree));

		assertTrue(refusal.getMessage().contains("$.k"), refusal.getMessage());
		assertFalse(refusal.getMessage().contains("SECRET"), refusal.getMessage());
	}

	@Test
	@DisplayName("a long secret is written whole, across the growth of the buffer")
	void writeUtf8_longSecret_isWrittenWhole()
	{
		String text = "x".repeat(100_000);

		byte[] written = CanonicalJsonWriter
			.writeUtf8(new JsonValue.JsonSecret(text.toCharArray()));

		assertEquals("\"" + text + "\"", new String(written, StandardCharsets.UTF_8));
	}
}
