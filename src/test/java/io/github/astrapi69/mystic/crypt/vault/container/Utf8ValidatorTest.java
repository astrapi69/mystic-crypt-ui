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
package io.github.astrapi69.mystic.crypt.vault.container;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The validator that judges UTF-8 without keeping characters: its verdicts at the edges of the
 * scratch array, and that the scratch is zero afterwards, valid input or not.
 */
class Utf8ValidatorTest
{

	private static byte[] ascii(final int length)
	{
		byte[] bytes = new byte[length];
		Arrays.fill(bytes, (byte)'a');
		return bytes;
	}

	private static byte[] emojiAfter(final int asciiLength)
	{
		byte[] head = ascii(asciiLength);
		byte[] emoji = "😀".getBytes(StandardCharsets.UTF_8);
		byte[] all = Arrays.copyOf(head, head.length + emoji.length);
		System.arraycopy(emoji, 0, all, head.length, emoji.length);
		return all;
	}

	static Stream<Arguments> valid()
	{
		int chunk = Utf8Validator.SCRATCH_CHARS;
		return Stream.of(Arguments.of("empty", new byte[0]),
			Arguments.of("one chunk less one char", ascii(chunk - 1)),
			Arguments.of("exactly one chunk", ascii(chunk)),
			Arguments.of("one chunk and one char", ascii(chunk + 1)),
			Arguments.of("many chunks", ascii(chunk * 40 + 7)),
			Arguments.of("a surrogate pair that ends the first chunk", emojiAfter(chunk - 2)),
			Arguments.of("a surrogate pair that straddles the first chunk", emojiAfter(chunk - 1)),
			Arguments.of("German letters", "äöüß".getBytes(StandardCharsets.UTF_8)));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("valid")
	@DisplayName("valid UTF-8 passes, whatever its position against the scratch array's size")
	void isValid_validBytes_isTrue(final String name, final byte[] bytes)
	{
		assertTrue(Utf8Validator.isValid(bytes, 0, bytes.length, scratch -> {
		}));
	}

	static Stream<Arguments> invalid()
	{
		int chunk = Utf8Validator.SCRATCH_CHARS;
		byte[] late = ascii(chunk * 3);
		late = Arrays.copyOf(late, late.length + 1);
		late[late.length - 1] = (byte)0xff;
		return Stream.of(Arguments.of("ff", new byte[] { (byte)0xff }),
			Arguments.of("ff after three chunks", late),
			Arguments.of("a lead byte at the end", new byte[] { 'a', (byte)0xe2, (byte)0x82 }),
			Arguments.of("a continuation byte alone", new byte[] { (byte)0x80 }),
			Arguments.of("an overlong slash", new byte[] { (byte)0xc0, (byte)0xaf }), Arguments
				.of("an encoded surrogate", new byte[] { (byte)0xed, (byte)0xa0, (byte)0x80 }));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalid")
	@DisplayName("bytes that are not UTF-8 fail, also at the end of the input")
	void isValid_invalidBytes_isFalse(final String name, final byte[] bytes)
	{
		assertFalse(Utf8Validator.isValid(bytes, 0, bytes.length, scratch -> {
		}));
	}

	@Test
	@DisplayName("the range is honoured: a bad byte outside it does not count")
	void isValid_onlyLooksAtItsRange()
	{
		byte[] bytes = { (byte)0xff, 'a', 'b', (byte)0xff };

		assertTrue(Utf8Validator.isValid(bytes, 1, 2, scratch -> {
		}));
	}

	@Test
	@DisplayName("the scratch array is the size of one chunk and zero after valid and invalid input")
	void isValid_leavesTheScratchOverwritten()
	{
		List<char[]> told = new ArrayList<>();
		byte[] secret = "password-like text ä".getBytes(StandardCharsets.UTF_8);
		byte[] broken = Arrays.copyOf(secret, secret.length + 1);
		broken[secret.length] = (byte)0xff;

		Utf8Validator.isValid(secret, 0, secret.length, told::add);
		Utf8Validator.isValid(broken, 0, broken.length, told::add);

		assertEquals(2, told.size());
		for (char[] scratch : told)
		{
			assertEquals(Utf8Validator.SCRATCH_CHARS, scratch.length);
			for (char unit : scratch)
			{
				assertEquals(0, unit);
			}
		}
	}
}
