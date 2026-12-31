/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;

/**
 * The signer of the plugin before and after the host connected it (#1092)
 */
class HostSignerTest
{

	private static final OpenPgpSigningRequest REQUEST = new OpenPgpSigningRequest(
		Path.of("notes.txt"), Path.of("gnupg"), "0".repeat(40), Path.of("notes.txt.asc"));

	private static char[] throwaway()
	{
		return UUID.randomUUID().toString().toCharArray();
	}

	@Test
	@DisplayName("as long as the host connected nothing, nothing is signed, and the passphrase is overwritten all the same")
	void sign_refusesAndOverwritesThePassphrase_whenNothingIsConnected()
	{
		char[] passphrase = throwaway();

		IOException refusal = assertThrows(IOException.class,
			() -> new HostSigner().sign(REQUEST, passphrase));

		assertEquals("the application did not hand this plugin the signing", refusal.getMessage());
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("what the host connected signs, with the request and the passphrase as they are")
	void sign_isTheConnectedSigners() throws IOException
	{
		char[] typed = throwaway();
		OpenPgpSigningAnswer answer = new OpenPgpSigningAnswer(OpenPgpSigningAnswer.Outcome.SIGNED,
			"signed", List.of());
		HostSigner signer = new HostSigner();
		signer.connect((request, passphrase) -> {
			assertSame(REQUEST, request);
			assertSame(typed, passphrase);
			return answer;
		});

		assertSame(answer, signer.sign(REQUEST, typed));
	}
}
