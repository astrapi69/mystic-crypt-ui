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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Asks one key server. An answer is bounded in size and in time, and a server that sends the
 * question on to another place is not followed, so nobody but the configured server is asked
 */
final class KeyServerConnection
{

	/** The most bytes an answer may have, which is what keys.openpgp.org takes for a key at most */
	static final int MAXIMUM_ANSWER = 1024 * 1024;

	/** How long an answer may take, from the first byte sent to the last one received */
	private static final Duration PATIENCE = Duration.ofSeconds(30);

	private static final int MAXIMUM_REASON = 200;

	private static final int OK = 200;

	private static final int NOT_FOUND = 404;

	/**
	 * What a server answered
	 *
	 * @param status
	 *            the HTTP status
	 * @param body
	 *            the body
	 */
	record Answer(int status, byte[] body) {

		/** Whether the server did what it was asked to */
		boolean isOk()
		{
			return status == OK;
		}
	}

	private final URI address;

	private final Duration patience;

	/**
	 * A connection to the given server
	 *
	 * @param address
	 *            its address, without a path
	 */
	KeyServerConnection(final URI address)
	{
		this(address, PATIENCE);
	}

	/**
	 * A connection to the given server
	 *
	 * @param address
	 *            its address, without a path
	 * @param patience
	 *            how long an answer may take
	 */
	KeyServerConnection(final URI address, final Duration patience)
	{
		this.address = address;
		this.patience = patience;
	}

	/**
	 * The server
	 *
	 * @return its address
	 */
	String address()
	{
		return address.toString();
	}

	/**
	 * Asks for what is at a path
	 *
	 * @param path
	 *            the path with its query
	 * @return the answer
	 * @throws IOException
	 *             if there is none
	 */
	Answer get(final String path) throws IOException
	{
		return answerTo(HttpRequest.newBuilder(address.resolve(path)).GET().build());
	}

	/**
	 * Sends something
	 *
	 * @param path
	 *            the path
	 * @param contentType
	 *            what the body is
	 * @param body
	 *            the body
	 * @return the answer
	 * @throws IOException
	 *             if there is none
	 */
	Answer post(final String path, final String contentType, final String body) throws IOException
	{
		return answerTo(HttpRequest.newBuilder(address.resolve(path))
			.header("Content-Type", contentType).POST(BodyPublishers.ofString(body)).build());
	}

	/**
	 * Asks for the public key at a path
	 *
	 * @param path
	 *            the path with its query
	 * @return the key, empty when the server has none there
	 * @throws IOException
	 *             if the server fails or gives no answer
	 */
	Optional<byte[]> keyAt(final String path) throws IOException
	{
		Answer answer = get(path);
		if (answer.status() == NOT_FOUND)
		{
			return Optional.empty();
		}
		if (!answer.isOk())
		{
			throw refused(answer.status(), "");
		}
		return Optional.of(answer.body());
	}

	/**
	 * The failure of a server that answered, but did not do what it was asked to
	 *
	 * @param status
	 *            the HTTP status
	 * @param reason
	 *            the reason the server gave, empty when it gave none
	 * @return the failure, with a message that is safe to show
	 */
	IOException refused(final int status, final String reason)
	{
		if (reason.isBlank())
		{
			return new IOException(String.format(ReleaseKeyMessages.getString(
				"releasekey.server.refused", "%s answered with status %d"), address, status));
		}
		String said = reason.length() > MAXIMUM_REASON
			? reason.substring(0, MAXIMUM_REASON) + "..."
			: reason;
		return new IOException(
			String.format(
				ReleaseKeyMessages.getString("releasekey.server.refused.reason",
					"%s answered with status %d: %s"),
				address, status, KeyAnswerText.printable(said)));
	}

	private Answer answerTo(final HttpRequest request) throws IOException
	{
		HttpClient client = HttpClient.newBuilder().followRedirects(Redirect.NEVER).build();
		try
		{
			// waited for from outside, because the time limit of a request ends with the headers of
			// the answer, and a body can take for ever
			HttpResponse<byte[]> response = client
				.sendAsync(request,
					BodyHandlers.limiting(BodyHandlers.ofByteArray(), MAXIMUM_ANSWER))
				.get(patience.toMillis(), TimeUnit.MILLISECONDS);
			return new Answer(response.statusCode(), response.body());
		}
		catch (TimeoutException late)
		{
			throw noAnswer(String.format(ReleaseKeyMessages.getString("releasekey.server.late",
				"it took more than %d second(s)"), patience.toSeconds()), late);
		}
		catch (ExecutionException failed)
		{
			throw noAnswer(KeyAnswerText.reasonOf(failed.getCause()), failed.getCause());
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw noAnswer(KeyAnswerText.reasonOf(interrupted), interrupted);
		}
		finally
		{
			client.shutdownNow();
		}
	}

	private IOException noAnswer(final String reason, final Throwable cause)
	{
		return new IOException(String.format(
			ReleaseKeyMessages.getString("releasekey.server.no.answer", "No answer from %s: %s"),
			address, reason), cause);
	}
}
