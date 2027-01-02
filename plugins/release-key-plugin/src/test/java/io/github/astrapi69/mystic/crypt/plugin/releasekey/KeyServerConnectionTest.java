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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyServerConnection.Answer;

/**
 * One question to a key server and its answer, however the server behaves
 */
class KeyServerConnectionTest
{

	private ThrowawayKeyServer server;

	private KeyServerConnection connection;

	@BeforeEach
	void startAKeyServer() throws IOException
	{
		server = ThrowawayKeyServer.start();
		connection = new KeyServerConnection(server.address());
	}

	@AfterEach
	void stopIt()
	{
		server.close();
	}

	@Test
	@DisplayName("the status and the body come back, whatever the status is")
	void get_givesStatusAndBody() throws IOException
	{
		server.answering("GET /key", 503, "in maintenance");

		Answer answer = connection.get("/key?search=1");

		assertEquals(503, answer.status());
		assertEquals("in maintenance", new String(answer.body(), StandardCharsets.UTF_8));
		assertEquals(List.of("GET /key?search=1"),
			server.requests().stream().map(ThrowawayKeyServer.Request::line).toList());
	}

	@Test
	@DisplayName("the body and its type arrive")
	void post_sendsTheBody() throws IOException
	{
		server.answering("POST /add", 200, "taken");

		assertEquals(200, connection.post("/add", "text/plain", "a key").status());

		assertEquals(List.of(new ThrowawayKeyServer.Request("POST /add", "text/plain", "a key")),
			server.requests());
	}

	@Test
	@DisplayName("a server that sends the question to another place is not followed")
	void get_doesNotFollow() throws IOException
	{
		server.sendingOn("GET /key", "/elsewhere").answering("GET /elsewhere", 200, "a key");

		assertEquals(302, connection.get("/key").status());

		assertEquals(1, server.requests().size());
	}

	@Test
	@DisplayName("an answer of the most bytes a public key has is taken, and none that is larger")
	void get_boundsTheAnswer() throws IOException
	{
		server.answering("GET /large", 200, new byte[KeyServerConnection.MAXIMUM_ANSWER])
			.answering("GET /larger", 200, new byte[KeyServerConnection.MAXIMUM_ANSWER + 1]);

		assertArrayEquals(new byte[KeyServerConnection.MAXIMUM_ANSWER],
			connection.get("/large").body());
		IOException tooLarge = assertThrows(IOException.class, () -> connection.get("/larger"));
		assertTrue(tooLarge.getMessage().startsWith("No answer from " + server.address() + ": "),
			tooLarge.getMessage());
	}

	@Test
	@DisplayName("an answer that never ends is given up")
	void get_doesNotWaitForEver()
	{
		server.stallingAt("GET /key");
		KeyServerConnection impatient = new KeyServerConnection(server.address(),
			Duration.ofSeconds(1));

		IOException late = assertThrows(IOException.class, () -> impatient.get("/key"));

		assertEquals("No answer from " + server.address() + ": it took more than 1 second(s)",
			late.getMessage());
	}

	@Test
	@DisplayName("a server that is not there is named")
	void get_namesTheServerThatIsNotThere()
	{
		URI address = server.address();
		server.close();

		IOException nobody = assertThrows(IOException.class, () -> connection.get("/key"));

		assertTrue(nobody.getMessage().startsWith("No answer from " + address + ": "),
			nobody.getMessage());
	}

	@Test
	@DisplayName("waiting for an answer can be interrupted")
	void get_canBeInterrupted()
	{
		server.stallingAt("GET /key");
		Thread.currentThread().interrupt();

		assertThrows(IOException.class, () -> connection.get("/key"));

		assertTrue(Thread.interrupted(), "whoever asked still sees the interruption");
		assertFalse(Thread.currentThread().isInterrupted());
	}

	@Test
	@DisplayName("a refusal says the status, and the reason of the server where it gave one")
	void refused_saysWhatTheServerSaid()
	{
		assertEquals(server.address() + " answered with status 429",
			connection.refused(429, "").getMessage());
		assertEquals(server.address() + " answered with status 503: closed for today",
			connection.refused(503, "closed for today").getMessage());
	}

	@Test
	@DisplayName("a long reason is cut, and what would change the display is made visible")
	void refused_boundsTheReason()
	{
		String message = connection.refused(500, "\u202E" + "a".repeat(5000)).getMessage();

		assertFalse(message.contains("\u202E"), message);
		assertTrue(message.length() < 400, "length " + message.length());
	}
}
