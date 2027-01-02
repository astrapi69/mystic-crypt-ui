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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayKeyServer.Request;

/**
 * The protocol keyserver.ubuntu.com speaks, against a server of the test's own
 */
class HkpServerTest
{

	/** With the characters a form encodes: a plus, a slash, an equals sign and line ends */
	private static final String KEY = "-----BEGIN PGP PUBLIC KEY BLOCK-----\n\na+b/c==\n=AbC+\n"
		+ "-----END PGP PUBLIC KEY BLOCK-----\n";

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private ThrowawayKeyServer server;

	private HkpServer hkp;

	@BeforeEach
	void startAKeyServer() throws IOException
	{
		server = ThrowawayKeyServer.start();
		hkp = new HkpServer(server.address());
	}

	@AfterEach
	void stopIt()
	{
		server.close();
	}

	@Test
	@DisplayName("the key is sent as the field keytext of a form, and no mail has to be confirmed")
	void publish_sendsTheKey() throws IOException
	{
		server.answering("POST /pks/add", 200, "{}");

		assertEquals(new Publication(List.of(), ""), hkp.publish(KEY));

		assertEquals(1, server.requests().size());
		Request request = server.requests().getFirst();
		assertEquals("POST /pks/add", request.line());
		assertEquals("application/x-www-form-urlencoded", request.contentType());
		assertTrue(request.body().startsWith("keytext="), request.body());
		assertEquals(KEY, URLDecoder.decode(request.body().substring("keytext=".length()),
			StandardCharsets.UTF_8));
	}

	@Test
	@DisplayName("a server that does not take the key is reported")
	void publish_reportsARefusal()
	{
		server.answering("POST /pks/add", 422, "<html>no</html>");

		IOException refused = assertThrows(IOException.class, () -> hkp.publish(KEY));

		assertEquals(server.address() + " answered with status 422", refused.getMessage());
	}

	@Test
	@DisplayName("the copy others get is asked for by the fingerprint")
	void find_asksForTheFingerprint() throws IOException
	{
		server.answering("GET /pks/lookup", 200, KEY);

		assertArrayEquals(KEY.getBytes(StandardCharsets.UTF_8),
			hkp.find(FINGERPRINT).orElseThrow());

		assertEquals("GET /pks/lookup?op=get&options=mr&search=0x" + FINGERPRINT,
			server.requests().getFirst().line());
	}

	@Test
	@DisplayName("a server without the key has none, and one that fails is not taken for that")
	void find_tellsMissingFromFailing() throws IOException
	{
		server.answering("GET /pks/lookup", 404, "Not Found");
		assertTrue(hkp.find(FINGERPRINT).isEmpty());

		server.answering("GET /pks/lookup", 500, "broken");
		IOException failed = assertThrows(IOException.class, () -> hkp.find(FINGERPRINT));
		assertEquals(server.address() + " answered with status 500", failed.getMessage());
	}

	@Test
	@DisplayName("it is named by its address")
	void address_isTheOneItWasMadeWith()
	{
		assertEquals(server.address().toString(), hkp.address());
	}
}
