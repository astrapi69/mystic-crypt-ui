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
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.InvalidKeyException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import io.github.astrapi69.mystic.crypt.gnupg.PublicKeyComparison;
import io.github.astrapi69.mystic.crypt.gnupg.PublicKeys;
import io.github.astrapi69.mystic.crypt.io.OwnersFile;
import io.github.astrapi69.mystic.crypt.plugin.api.PrintableText;

/**
 * Brings the public key of a release key to others (#642): into a file, and onto the key servers,
 * whose copies are compared with it. Only that copy counts for whoever checks a signature. Nothing
 * secret is read, and no GnuPG home is written to
 */
final class PublicKeyPublishing
{

	/**
	 * The name the new file is proposed with. The reader of an offline medium knows a public copy
	 * by it
	 */
	static final String PROPOSED_NAME = "release-key-public.asc";

	/**
	 * What became of the key on one server
	 *
	 * @param done
	 *            whether the server did what it was asked for
	 * @param lines
	 *            what the window says about it
	 */
	private record ServerReport(boolean done, List<String> lines) {
	}

	/** One step with one server */
	@FunctionalInterface
	private interface ServerStep
	{

		ServerReport with(KeyServer server);
	}

	private PublicKeyPublishing()
	{
	}

	/**
	 * Reads the key the window has chosen
	 *
	 * @param model
	 *            what the window holds
	 * @return the key
	 * @throws IOException
	 *             if the home cannot be read or does not hold the key any more
	 * @throws IllegalArgumentException
	 *             when none is chosen, with a message that says so
	 */
	static ChosenPublicKey chosenIn(final PublicKeyPanelModel model) throws IOException
	{
		if (model.getPrimaryKey() == null)
		{
			throw new IllegalArgumentException(ReleaseKeyMessages
				.getString("releasekey.publish.refusal.key", "choose the release key"));
		}
		return ChosenPublicKey.in(ReleaseKeySettingsContribution.homeOf(model.getGnuPgHomePath()),
			model.getPrimaryKey().fingerprint());
	}

	/**
	 * The configured key servers, of which there has to be one
	 *
	 * @return the servers
	 * @throws IllegalArgumentException
	 *             when none is configured or an address is wrong, with a message that says so
	 */
	static List<KeyServer> servers()
	{
		List<KeyServer> servers = ReleaseKeySettingsContribution.keyServers();
		if (servers.isEmpty())
		{
			throw new IllegalArgumentException(
				ReleaseKeyMessages.getString("releasekey.publish.refusal.servers",
					"the settings of this plugin name no key server"));
		}
		return servers;
	}

	/**
	 * The file the window names for the key
	 *
	 * @param model
	 *            what the window holds
	 * @return the file, which is not there yet
	 * @throws IllegalArgumentException
	 *             when it cannot be written, with a message that says so
	 */
	static Path newFileIn(final PublicKeyPanelModel model)
	{
		return KeyFiles
			.inAFolderThatIsThere(KeyFiles.unused(model.getPublicKeyFile(), ReleaseKeyMessages
				.getString("releasekey.publish.refusal.file", "choose the new file for the key")));
	}

	/**
	 * Writes the key into a new file
	 *
	 * @param key
	 *            the key
	 * @param file
	 *            the file
	 * @return what the window says
	 * @throws IOException
	 *             if it cannot be written
	 */
	static KeyReport write(final ChosenPublicKey key, final Path file) throws IOException
	{
		OwnersFile.writeNew(file, PublicKeys.armored(key.certificate()));
		return new KeyReport(true,
			String.format(ReleaseKeyMessages.getString("releasekey.publish.result.written",
				"The public key is in %s"), PrintableText.neutralize(file.toString())),
			"");
	}

	/**
	 * Sends the key to the servers and compares what each of them hands out afterwards
	 *
	 * @param key
	 *            the key
	 * @param servers
	 *            the servers
	 * @return what the window says, done only when every server took it
	 * @throws IOException
	 *             if the key cannot be encoded
	 */
	static KeyReport publish(final ChosenPublicKey key, final List<KeyServer> servers)
		throws IOException
	{
		String armoredKey = new String(PublicKeys.armored(key.certificate()),
			StandardCharsets.US_ASCII);
		List<ServerReport> reports = withEach(servers,
			server -> published(key, armoredKey, server));
		return new KeyReport(reports.stream().allMatch(ServerReport::done),
			headlineOfPublishing(reports), detailsOf(reports));
	}

	/**
	 * Compares what the servers hand out with the key
	 *
	 * @param key
	 *            the key
	 * @param servers
	 *            the servers
	 * @return what the window says, done only when every server hands out the key as it is here
	 */
	static KeyReport compare(final ChosenPublicKey key, final List<KeyServer> servers)
	{
		List<ServerReport> reports = withEach(servers, server -> compared(key, server));
		boolean same = reports.stream().allMatch(ServerReport::done);
		return new KeyReport(same,
			same
				? ReleaseKeyMessages.getString("releasekey.publish.result.same",
					"The key servers hand out the key as it is here")
				: ReleaseKeyMessages.getString("releasekey.publish.result.differs",
					"Not every key server hands out the key as it is here"),
			detailsOf(reports));
	}

	/**
	 * The report of a step that did not even begin
	 *
	 * @param details
	 *            why
	 * @return the report
	 */
	static KeyReport nothingDone(final String details)
	{
		return new KeyReport(false,
			ReleaseKeyMessages.getString("releasekey.publish.result.nothing", "Nothing was done"),
			details);
	}

	private static List<ServerReport> withEach(final List<KeyServer> servers, final ServerStep step)
	{
		return servers.stream().map(step::with).toList();
	}

	private static String headlineOfPublishing(final List<ServerReport> reports)
	{
		long taken = reports.stream().filter(ServerReport::done).count();
		if (taken == reports.size())
		{
			return ReleaseKeyMessages.getString("releasekey.publish.result.published",
				"The key servers took the public key");
		}
		return taken == 0
			? ReleaseKeyMessages.getString("releasekey.publish.result.not.published",
				"The public key was not published")
			: ReleaseKeyMessages.getString("releasekey.publish.result.partly",
				"Not every key server took the public key");
	}

	private static String detailsOf(final List<ServerReport> reports)
	{
		return reports.stream().map(report -> String.join("\n", report.lines()))
			.collect(Collectors.joining("\n\n"));
	}

	private static ServerReport published(final ChosenPublicKey key, final String armoredKey,
		final KeyServer server)
	{
		Publication publication;
		try
		{
			publication = server.publish(armoredKey);
		}
		catch (IOException notTaken)
		{
			return new ServerReport(false,
				List.of(
					String.format(ReleaseKeyMessages.getString("releasekey.publish.not.taken",
						"%s did not take the key."), server.address()),
					KeyAnswerText.reasonOf(notTaken)));
		}
		List<String> lines = new ArrayList<>();
		lines.add(String.format(
			ReleaseKeyMessages.getString("releasekey.publish.taken", "%s took the key."),
			server.address()));
		lines.addAll(toConfirm(publication));
		lines.addAll(compared(key, server).lines());
		return new ServerReport(true, lines);
	}

	private static List<String> toConfirm(final Publication publication)
	{
		List<String> lines = new ArrayList<>();
		publication.mailed().stream().map(PrintableText::neutralize)
			.map(ReleaseKeyMessages.getString("releasekey.publish.mailed",
				"It sent a mail to %s: open the link in it. Until then others get the key without "
					+ "this address, and gpg takes no key without one.")::formatted)
			.forEach(lines::add);
		if (!publication.notMailed().isEmpty())
		{
			lines.add(String.format(ReleaseKeyMessages.getString("releasekey.publish.not.mailed",
				"It was not asked for the mail that confirms the addresses, publish the key again "
					+ "later: %s"),
				publication.notMailed()));
		}
		return lines;
	}

	private static ServerReport compared(final ChosenPublicKey key, final KeyServer server)
	{
		try
		{
			Optional<byte[]> copy = server.find(key.fingerprint());
			if (copy.isEmpty())
			{
				return new ServerReport(false,
					List.of(String.format(ReleaseKeyMessages
						.getString("releasekey.publish.compare.none", "%s does not have the key."),
						server.address())));
			}
			PublicKeyComparison comparison = PublicKeys.compare(key.certificate(), copy.get());
			return new ServerReport(comparison.isUpToDate(),
				PublicKeyComparisonText.of(server.address(), comparison));
		}
		catch (IOException | InvalidKeyException notCompared)
		{
			return new ServerReport(false,
				List.of(
					String.format(ReleaseKeyMessages.getString("releasekey.publish.compare.failed",
						"What %s hands out could not be compared."), server.address()),
					KeyAnswerText.reasonOf(notCompared)));
		}
	}
}
