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

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A key server of the test's own, on the loopback interface: it answers what the test told it to
 * and keeps what it was asked. No test talks to a real key server, which never forgets a key
 */
final class ThrowawayKeyServer implements AutoCloseable
{

	/**
	 * What the server was asked
	 *
	 * @param line
	 *            the method and the path with its query
	 * @param contentType
	 *            the type of the body, null without one
	 * @param body
	 *            the body
	 */
	record Request(String line, String contentType, String body) {
	}

	/** What the server does with an exchange whose body was read */
	@FunctionalInterface
	private interface Reaction
	{

		void to(HttpExchange exchange) throws IOException;
	}

	private final HttpServer server;

	private final ExecutorService threads = Executors.newCachedThreadPool();

	private final CountDownLatch closed = new CountDownLatch(1);

	private final Map<String, Reaction> reactions = new ConcurrentHashMap<>();

	private final List<Request> requests = new CopyOnWriteArrayList<>();

	private ThrowawayKeyServer(final HttpServer server)
	{
		this.server = server;
	}

	static ThrowawayKeyServer start() throws IOException
	{
		ThrowawayKeyServer started = new ThrowawayKeyServer(
			HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0));
		started.server.setExecutor(started.threads);
		started.server.createContext("/", started::react);
		started.server.start();
		return started;
	}

	/** Answers a request, named by its method and its path without the query */
	ThrowawayKeyServer answering(final String request, final int status, final byte[] body)
	{
		reactions.put(request, exchange -> answer(exchange, status, body));
		return this;
	}

	ThrowawayKeyServer answering(final String request, final int status, final String body)
	{
		return answering(request, status, body.getBytes(StandardCharsets.UTF_8));
	}

	/** Sends whoever asks to another path of this server */
	ThrowawayKeyServer sendingOn(final String request, final String path)
	{
		reactions.put(request, exchange -> {
			exchange.getResponseHeaders().add("Location", address() + path);
			answer(exchange, 302, new byte[0]);
		});
		return this;
	}

	/** Starts an answer and never ends it */
	ThrowawayKeyServer stallingAt(final String request)
	{
		reactions.put(request, exchange -> {
			exchange.sendResponseHeaders(200, 2);
			exchange.getResponseBody().write('a');
			exchange.getResponseBody().flush();
			awaitTheEnd();
		});
		return this;
	}

	URI address()
	{
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
	}

	List<Request> requests()
	{
		return List.copyOf(requests);
	}

	private void react(final HttpExchange exchange) throws IOException
	{
		String method = exchange.getRequestMethod();
		requests.add(new Request(method + " " + exchange.getRequestURI(),
			exchange.getRequestHeaders().getFirst("Content-Type"),
			new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
		reactions.getOrDefault(method + " " + exchange.getRequestURI().getPath(),
			unknown -> answer(unknown, 404, new byte[0])).to(exchange);
	}

	private static void answer(final HttpExchange exchange, final int status, final byte[] body)
		throws IOException
	{
		exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
		try (OutputStream out = exchange.getResponseBody())
		{
			if (body.length > 0)
			{
				out.write(body);
			}
		}
	}

	private void awaitTheEnd()
	{
		try
		{
			closed.await();
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
		}
	}

	@Override
	public void close()
	{
		closed.countDown();
		server.stop(0);
		threads.shutdownNow();
	}
}
