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
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayKeyServer.Request;

/**
 * The interface of keys.openpgp.org, as its page about/api describes it, against a server of the
 * test's own
 */
class VksServerTest
{

	private static final String KEY = "-----BEGIN PGP PUBLIC KEY BLOCK-----\n\na+b/c==\n"
		+ "-----END PGP PUBLIC KEY BLOCK-----\n";

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String UPLOAD = "POST /vks/v1/upload";

	private static final String REQUEST_VERIFY = "POST /vks/v1/request-verify";

	private ThrowawayKeyServer server;

	private VksServer vks;

	@BeforeEach
	void startAKeyServer() throws IOException
	{
		server = ThrowawayKeyServer.start();
		vks = new VksServer(server.address());
	}

	@AfterEach
	void stopIt()
	{
		server.close();
	}

	private static String status(final Map<String, String> addresses)
	{
		return new Gson()
			.toJson(Map.of("key_fpr", FINGERPRINT, "token", "a token", "status", addresses));
	}

	@Test
	@DisplayName("after the upload a mail is asked for, for the addresses that never were confirmed")
	void publish_asksForTheMail() throws IOException
	{
		server
			.answering(UPLOAD, 200,
				status(Map.of("new@example.org", "unpublished", "known@example.org", "published")))
			.answering(REQUEST_VERIFY, 200,
				status(Map.of("new@example.org", "pending", "known@example.org", "published")));

		assertEquals(new Publication(List.of("new@example.org"), ""), vks.publish(KEY));

		List<Request> requests = server.requests();
		assertEquals(List.of(UPLOAD, REQUEST_VERIFY),
			requests.stream().map(Request::line).toList());
		assertEquals(List.of("application/json", "application/json"),
			requests.stream().map(Request::contentType).toList());
		assertEquals(KEY, new Gson().fromJson(requests.getFirst().body(), JsonObject.class)
			.get("keytext").getAsString());
		assertEquals(
			new Gson().fromJson("{\"token\":\"a token\",\"addresses\":[\"new@example.org\"]}",
				JsonObject.class),
			new Gson().fromJson(requests.getLast().body(), JsonObject.class));
	}

	@Test
	@DisplayName("no mail is asked for when every address is confirmed or a mail is on its way")
	void publish_asksForNoMailWithoutNeed() throws IOException
	{
		server.answering(UPLOAD, 200,
			status(Map.of("known@example.org", "published", "waiting@example.org", "pending")));

		assertEquals(new Publication(List.of("waiting@example.org"), ""), vks.publish(KEY));

		assertEquals(List.of(UPLOAD), server.requests().stream().map(Request::line).toList());
	}

	@Test
	@DisplayName("a key is published even when no mail could be asked for, and the reason is kept")
	void publish_saysThatNoMailWasSent() throws IOException
	{
		server.answering(UPLOAD, 200, status(Map.of("new@example.org", "unpublished")))
			.answering(REQUEST_VERIFY, 429, "{\"error\":\"ask again tomorrow\"}");

		assertEquals(
			new Publication(List.of(),
				server.address() + " answered with status 429: ask again tomorrow"),
			vks.publish(KEY));
	}

	@Test
	@DisplayName("a server that does not take the key is reported with its reason")
	void publish_reportsARefusal()
	{
		server.answering(UPLOAD, 503, "{\"error\":\"in maintenance\"}");

		IOException refused = assertThrows(IOException.class, () -> vks.publish(KEY));

		assertEquals(server.address() + " answered with status 503: in maintenance",
			refused.getMessage());
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "", "no reason", "[]", "null", "{}", "{\"error\":{}}" })
	@DisplayName("a refusal without a reason that can be read is reported by its status")
	void publish_reportsARefusalWithoutAReason(final String body)
	{
		server.answering(UPLOAD, 500, body);

		IOException refused = assertThrows(IOException.class, () -> vks.publish(KEY));

		assertEquals(server.address() + " answered with status 500", refused.getMessage());
	}

	@ParameterizedTest(name = "\"{0}\"")
	@ValueSource(strings = { "", "null", "[]", "{}", "no status", "{\"status\":5,\"token\":\"t\"}",
			"{\"status\":{}}", "{\"token\":\"t\"}" })
	@DisplayName("an answer that says nothing about the key is no success")
	void publish_refusesAnAnswerItCannotRead(final String body)
	{
		server.answering(UPLOAD, 200, body);

		IOException unreadable = assertThrows(IOException.class, () -> vks.publish(KEY));

		assertEquals(server.address() + " gave an answer that cannot be read",
			unreadable.getMessage());
	}

	@Test
	@DisplayName("the copy others get is asked for by the fingerprint, without 0x")
	void find_asksForTheFingerprint() throws IOException
	{
		server.answering("GET /vks/v1/by-fingerprint/" + FINGERPRINT, 200, KEY);

		assertArrayEquals(KEY.getBytes(StandardCharsets.UTF_8),
			vks.find(FINGERPRINT).orElseThrow());
	}

	@Test
	@DisplayName("a server without the key has none, and one that fails is not taken for that")
	void find_tellsMissingFromFailing() throws IOException
	{
		assertTrue(vks.find(FINGERPRINT).isEmpty());

		server.answering("GET /vks/v1/by-fingerprint/" + FINGERPRINT, 429, "too many");
		IOException failed = assertThrows(IOException.class, () -> vks.find(FINGERPRINT));
		assertEquals(server.address() + " answered with status 429", failed.getMessage());
	}

	@Test
	@DisplayName("it is named by its address")
	void address_isTheOneItWasMadeWith()
	{
		assertEquals(server.address().toString(), vks.address());
	}
}
