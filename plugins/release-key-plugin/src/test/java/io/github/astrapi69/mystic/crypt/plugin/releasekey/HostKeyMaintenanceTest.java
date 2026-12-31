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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * The making of keys the application hands this plugin, before and after it does
 */
class HostKeyMaintenanceTest
{

	private final OpenPgpSubkeyRequest request = new OpenPgpSubkeyRequest(Path.of("primary.asc"),
		"0123456789ABCDEF0123456789ABCDEF01234567", Algorithm.RSA4096, LocalDate.of(2028, 12, 31),
		Path.of("subkey.asc"));

	private final char[] passphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();

	@Test
	@DisplayName("before the application connects it no key is made, and the passphrase is "
		+ "overwritten")
	void notConnected_refusesAndOverwritesThePassphrase()
	{
		IOException refusal = assertThrows(IOException.class,
			() -> new HostKeyMaintenance().makeSigningSubkey(request, passphrase));

		assertEquals("the application did not hand this plugin the making of keys",
			refusal.getMessage());
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("what the application hands over gets the request and the passphrase, and its "
		+ "answer comes back")
	void connected_handsTheRequestOn() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, "made",
			List.of());
		HostKeyMaintenance maintenance = new HostKeyMaintenance();
		maintenance.connect((asked, given) -> {
			assertSame(request, asked);
			assertSame(passphrase, given);
			return answer;
		});

		assertSame(answer, maintenance.makeSigningSubkey(request, passphrase));
	}

	@Test
	@DisplayName("the contribution connects the one the windows use")
	void theContribution_connectsTheCurrentOne() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = new OpenPgpKeyMaintenanceAnswer(Outcome.REFUSED, "no",
			List.of());
		try
		{
			new ReleaseKeyMaintenanceContribution().connect((asked, given) -> answer);

			assertSame(answer, HostKeyMaintenance.current().makeSigningSubkey(request, passphrase));
		}
		finally
		{
			HostKeyMaintenance.current().connect(null);
		}
	}
}
