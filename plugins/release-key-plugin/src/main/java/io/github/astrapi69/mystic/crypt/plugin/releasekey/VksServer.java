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
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyServerConnection.Answer;

/**
 * A key server with the interface of keys.openpgp.org (https://keys.openpgp.org/about/api). It
 * hands out the keys of an upload at once, and a user ID only after whoever reads the mail to its
 * address has opened the link in it, so the mail is asked for right after the upload
 */
final class VksServer implements KeyServer
{

	private static final String JSON = "application/json";

	/** An address nobody has confirmed, and no mail is on its way to */
	private static final String UNPUBLISHED = "unpublished";

	/** An address a mail was sent to */
	private static final String PENDING = "pending";

	/** What is sent to upload a key; the names are the ones of the interface */
	private record Upload(String keytext) {
	}

	/** What is sent to ask for the mails */
	private record Verification(String token, List<String> addresses) {
	}

	/** The answer to both: what became of each mail address of the key */
	private record KeyStatus(String token, Map<String, String> status) {

		boolean isComplete()
		{
			return token != null && status != null;
		}

		List<String> addressesThatAre(final String state)
		{
			return status.entrySet().stream().filter(address -> state.equals(address.getValue()))
				.map(Map.Entry::getKey).toList();
		}
	}

	/** What a failure is explained with */
	private record Refusal(String error) {
	}

	private final Gson gson = new Gson();

	private final KeyServerConnection connection;

	/**
	 * The server at an address
	 *
	 * @param address
	 *            the address, without a path
	 */
	VksServer(final URI address)
	{
		this.connection = new KeyServerConnection(address);
	}

	@Override
	public String address()
	{
		return connection.address();
	}

	@Override
	public Publication publish(final String armoredKey) throws IOException
	{
		KeyStatus uploaded = send("/vks/v1/upload", new Upload(armoredKey));
		List<String> unconfirmed = uploaded.addressesThatAre(UNPUBLISHED);
		if (unconfirmed.isEmpty())
		{
			return new Publication(uploaded.addressesThatAre(PENDING), "");
		}
		try
		{
			return new Publication(
				send("/vks/v1/request-verify", new Verification(uploaded.token(), unconfirmed))
					.addressesThatAre(PENDING),
				"");
		}
		catch (IOException notAsked)
		{
			// the key is published all the same, and that is what whoever asked has to know first
			return new Publication(uploaded.addressesThatAre(PENDING), notAsked.getMessage());
		}
	}

	@Override
	public Optional<byte[]> find(final String fingerprint) throws IOException
	{
		return connection.keyAt("/vks/v1/by-fingerprint/" + fingerprint);
	}

	private KeyStatus send(final String path, final Object question) throws IOException
	{
		Answer answer = connection.post(path, JSON, gson.toJson(question));
		if (!answer.isOk())
		{
			throw connection.refused(answer.status(),
				read(answer, Refusal.class).map(Refusal::error).orElse(""));
		}
		return read(answer, KeyStatus.class).filter(KeyStatus::isComplete)
			.orElseThrow(() -> new IOException(
				String.format(ReleaseKeyMessages.getString("releasekey.server.unreadable",
					"%s gave an answer that cannot be read"), address())));
	}

	/** Reads an answer, which is empty when it is not what the interface says */
	private <T> Optional<T> read(final Answer answer, final Class<T> type)
	{
		try
		{
			return Optional
				.ofNullable(gson.fromJson(new String(answer.body(), StandardCharsets.UTF_8), type));
		}
		catch (JsonParseException notWhatTheInterfaceSays)
		{
			return Optional.empty();
		}
	}
}
