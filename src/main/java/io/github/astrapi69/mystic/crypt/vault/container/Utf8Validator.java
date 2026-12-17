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

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CoderResult;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Tells whether bytes are valid UTF-8, without ever holding their characters.
 *
 * <p>
 * The verdict {@code JSON_NOT_UTF8} comes before {@code TRUNCATED_ATTACHMENT} in the table of the
 * container, so the JSON is judged before the area is walked. The JSON holds the secrets of the
 * vault, and a decoded {@link String} of it, or a char buffer that survives, would put them where
 * they cannot be overwritten (#1383: a secret exists only as {@code char[]} from the scanner of the
 * content layer on). This validator decodes in chunks into one small scratch array, so no more than
 * {@link #SCRATCH_CHARS} characters exist at any time. Every chunk is decoded from position 0 of
 * the array, over the previous one, and the array is overwritten in a {@code finally}, so the last
 * chunk does not outlive the call either, whether the bytes are valid or not.
 */
final class Utf8Validator
{

	/** The size of the scratch array in chars. */
	static final int SCRATCH_CHARS = 256;

	private Utf8Validator()
	{
	}

	/**
	 * Judges the bytes.
	 *
	 * @param bytes
	 *            the array that holds them
	 * @param offset
	 *            where they start
	 * @param length
	 *            how many there are
	 * @param scratchHook
	 *            told of the scratch array once, so that a test can prove it is overwritten
	 * @return true if the bytes are valid UTF-8
	 */
	static boolean isValid(final byte[] bytes, final int offset, final int length,
		final Consumer<char[]> scratchHook)
	{
		CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
			.onMalformedInput(CodingErrorAction.REPORT)
			.onUnmappableCharacter(CodingErrorAction.REPORT);
		ByteBuffer input = ByteBuffer.wrap(bytes, offset, length);
		char[] scratch = new char[SCRATCH_CHARS];
		scratchHook.accept(scratch);
		CharBuffer output = CharBuffer.wrap(scratch);
		try
		{
			return decodeAll(decoder, input, output);
		}
		finally
		{
			Arrays.fill(scratch, '\0');
		}
	}

	private static boolean decodeAll(final CharsetDecoder decoder, final ByteBuffer input,
		final CharBuffer output)
	{
		CoderResult result;
		do
		{
			output.clear();
			result = decoder.decode(input, output, true);
			if (result.isError())
			{
				return false;
			}
		}
		while (result.isOverflow());
		output.clear();
		return !decoder.flush(output).isError();
	}
}
