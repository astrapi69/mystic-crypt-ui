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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Which addresses are taken as those of a key server: encrypted ones, and one on this computer
 */
class KeyServerAddressTest
{

	@ParameterizedTest(name = "\"{0}\"")
	@CsvSource({ "https://keys.openpgp.org, https://keys.openpgp.org",
			"'  https://keys.openpgp.org/ ', https://keys.openpgp.org",
			"HTTPS://keys.openpgp.org:8443, https://keys.openpgp.org:8443",
			"http://localhost:11371, http://localhost:11371",
			"http://127.0.0.1:8080, http://127.0.0.1:8080",
			"http://[::1]:8080, http://[::1]:8080" })
	@DisplayName("an https address is taken, and an http one of this computer")
	void of_takesTheAddress(final String typed, final String expected)
	{
		assertEquals(URI.create(expected), KeyServerAddress.of(typed));
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "http://keys.openpgp.org", "http://localhost.example.org",
			"http://127.0.0.1.example.org", "http://localhost@example.org",
			"hkps://keys.openpgp.org", "keys.openpgp.org", "https://", "https:keys.openpgp.org",
			"https://somebody@keys.openpgp.org", "https://keys.openpgp.org/path",
			"https://keys.openpgp.org?query", "https://keys.openpgp.org#fragment",
			"file:///etc/hosts", "not an address" })
	@DisplayName("anything else is refused, an unencrypted address of another computer above all")
	void of_refuses(final String typed)
	{
		IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
			() -> KeyServerAddress.of(typed));

		assertEquals(typed + " is not the address of a key server, which looks like "
			+ "https://keys.openpgp.org", refusal.getMessage());
	}
}
