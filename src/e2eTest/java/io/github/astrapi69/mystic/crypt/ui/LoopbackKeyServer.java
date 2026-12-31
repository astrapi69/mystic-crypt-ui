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
package io.github.astrapi69.mystic.crypt.ui;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * A key server of the test's own on the loopback interface, with the two interfaces the release key
 * plugin speaks: HKP and the one of keys.openpgp.org. It keeps the key it was sent last and hands
 * it out, whichever key it is asked for. No test talks to a real key server, which never forgets a
 * key
 */
final class LoopbackKeyServer implements AutoCloseable
{

	/** What the owner of the address in the key has to confirm on the second interface */
	private static final String STATUS = "{\"token\":\"made-up\",\"status\":{\"%s\":\"%s\"}}";

	private final HttpServer server;

	private final String mailAddress;

	private final AtomicReference<String> published = new AtomicReference<>();

	private LoopbackKeyServer(final HttpServer server, final String mailAddress)
	{
		this.server = server;
		this.mailAddress = mailAddress;
	}

	static LoopbackKeyServer start(final String mailAddress) throws IOException
	{
		LoopbackKeyServer started = new LoopbackKeyServer(
			HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0),
			mailAddress);
		started.server.createContext("/", started::react);
		started.server.start();
		return started;
	}

	String address()
	{
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	/** The key this server was sent last, null when it was sent none */
	String published()
	{
		return published.get();
	}

	private void react(final HttpExchange exchange) throws IOException
	{
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		switch (exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath())
		{
			case "POST /pks/add" -> {
				published.set(
					URLDecoder.decode(body.substring("keytext=".length()), StandardCharsets.UTF_8));
				answer(exchange, 200, "taken");
			}
			case "POST /vks/v1/upload" -> {
				published.set(
					JsonParser.parseString(body).getAsJsonObject().get("keytext").getAsString());
				answer(exchange, 200, STATUS.formatted(mailAddress, "unpublished"));
			}
			case "POST /vks/v1/request-verify" -> answer(exchange, 200,
				STATUS.formatted(mailAddress, "pending"));
			default -> handOut(exchange);
		}
	}

	private void handOut(final HttpExchange exchange) throws IOException
	{
		String key = published.get();
		answer(exchange, key == null ? 404 : 200, key == null ? "no key" : key);
	}

	private static void answer(final HttpExchange exchange, final int status, final String body)
		throws IOException
	{
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream out = exchange.getResponseBody())
		{
			out.write(bytes);
		}
	}

	@Override
	public void close()
	{
		server.stop(0);
	}
}
