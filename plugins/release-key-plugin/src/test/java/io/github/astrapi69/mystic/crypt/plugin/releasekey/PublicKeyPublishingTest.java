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
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The public key of a home gpg wrote on its way into a file and onto two key servers of the test's
 * own, and what is said about each of them
 */
class PublicKeyPublishingTest
{

	private static final String USER_ID = "Release Test <release@example.org>";

	private static final String LOOKUP = "GET /pks/lookup";

	private static final String ADD = "POST /pks/add";

	private static final String UPLOAD = "POST /vks/v1/upload";

	private static final String CONFIRMED = "{\"token\":\"t\",\"status\":{\"release@example.org\":\"published\"}}";

	@TempDir
	Path directory;

	private ThrowawayGnuPgHome home;

	private String release;

	/** Speaks HKP */
	private ThrowawayKeyServer hkp;

	/** Has the interface of keys.openpgp.org */
	private ThrowawayKeyServer vks;

	@BeforeEach
	void makeAKeyAndStartTheServers() throws IOException
	{
		home = ThrowawayGnuPgHome.create(directory.resolve("home"));
		release = home.generate(USER_ID, "ed25519", "sign,cert", "0");
		hkp = ThrowawayKeyServer.start();
		vks = ThrowawayKeyServer.start();
	}

	@AfterEach
	void stopTheServersAndTheAgent() throws IOException
	{
		hkp.close();
		vks.close();
		home.close();
	}

	private ChosenPublicKey key() throws IOException
	{
		return ChosenPublicKey.in(home.directory(), release);
	}

	private List<KeyServer> servers()
	{
		return List.of(new HkpServer(hkp.address()), new VksServer(vks.address()));
	}

	private String lookupAtVks()
	{
		return "GET /vks/v1/by-fingerprint/" + release;
	}

	private List<String> keysTakenByAnotherHome(final byte[] publicKey) throws IOException
	{
		try (ThrowawayGnuPgHome other = ThrowawayGnuPgHome.create(directory.resolve("other")))
		{
			other.importKeys(publicKey);
			return other.listKeys().stream().map(ThrowawayGnuPgHome.ListedKey::fingerprint)
				.toList();
		}
	}

	@Test
	@DisplayName("the key is read with its user IDs, and one that is gone meanwhile is named")
	void in_readsTheKeyWithItsUserIds() throws IOException
	{
		assertEquals(release, key().fingerprint());
		assertEquals(List.of(USER_ID), key().userIds());

		IOException gone = assertThrows(IOException.class,
			() -> ChosenPublicKey.in(home.directory(), "0".repeat(40)));
		assertTrue(gone.getMessage().endsWith(" any more"), gone.getMessage());
	}

	@Test
	@DisplayName("the file holds what gpg imports, the subkey with it, and is never overwritten")
	void write_writesWhatGpgImports() throws IOException
	{
		home.addSubkey(release, "ed25519", "sign", "1y");
		String subkey = home.listKeys().getLast().fingerprint();
		Path file = directory.resolve("release-key-public.asc");

		assertEquals(new KeyReport(true, "The public key is in " + file, ""),
			PublicKeyPublishing.write(key(), file));

		byte[] written = Files.readAllBytes(file);
		assertTrue(new String(written, StandardCharsets.US_ASCII)
			.startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"));
		assertEquals(List.of(release, subkey), keysTakenByAnotherHome(written));
		assertThrows(IOException.class, () -> PublicKeyPublishing.write(key(), file));
		assertArrayEquals(written, Files.readAllBytes(file));
	}

	@Test
	@DisplayName("both servers get the key, each is compared, and the mail to confirm is named")
	void publish_sendsTheKeyToEachServer() throws IOException
	{
		hkp.answering(ADD, 200, "{}").answering(LOOKUP, 200, home.exportPublicKey(release));
		vks.answering(UPLOAD, 200,
			"{\"token\":\"t\",\"status\":{\"release@example.org\":\"unpublished\"}}")
			.answering("POST /vks/v1/request-verify", 200,
				"{\"token\":\"t\",\"status\":{\"release@example.org\":\"pending\"}}")
			.answering(lookupAtVks(), 200, home.exportPublicKey(release));

		KeyReport report = PublicKeyPublishing.publish(key(), servers());

		assertEquals(new KeyReport(true, "The key servers took the public key",
			hkp.address() + " took the key.\n" + hkp.address()
				+ " hands out the key as it is here.\n\n" + vks.address() + " took the key.\n"
				+ "It sent a mail to release@example.org: open the link in it. Until then others "
				+ "get the key without this address, and gpg takes no key without one.\n"
				+ vks.address() + " hands out the key as it is here."),
			report);
		String form = hkp.requests().getFirst().body();
		assertEquals(List.of(release),
			keysTakenByAnotherHome(
				URLDecoder.decode(form.substring("keytext=".length()), StandardCharsets.UTF_8)
					.getBytes(StandardCharsets.US_ASCII)));
	}

	@Test
	@DisplayName("a server that did not take the key is named with its reason, the other goes on")
	void publish_saysWhichServerDidNotTakeTheKey() throws IOException
	{
		hkp.answering(ADD, 500, "broken");
		vks.answering(UPLOAD, 200, CONFIRMED).answering(lookupAtVks(), 200,
			home.exportPublicKey(release));

		KeyReport report = PublicKeyPublishing.publish(key(), servers());

		assertFalse(report.done());
		assertEquals("Not every key server took the public key", report.message());
		assertEquals(hkp.address() + " did not take the key.\n" + hkp.address()
			+ " answered with status 500\n\n" + vks.address() + " took the key.\n" + vks.address()
			+ " hands out the key as it is here.", report.details());
	}

	@Test
	@DisplayName("a mail that could not be asked for is told with what to do")
	void publish_saysThatNoMailWasSent() throws IOException
	{
		vks.answering(UPLOAD, 200,
			"{\"token\":\"t\",\"status\":{\"release@example.org\":\"unpublished\"}}")
			.answering("POST /vks/v1/request-verify", 429, "{\"error\":\"too often\"}");

		KeyReport report = PublicKeyPublishing.publish(key(),
			List.of(new VksServer(vks.address())));

		assertTrue(report.done(), report.details());
		assertEquals(vks.address() + " took the key.\n"
			+ "It was not asked for the mail that confirms the addresses, publish the key again "
			+ "later: " + vks.address() + " answered with status 429: too often\n" + vks.address()
			+ " does not have the key.", report.details());
	}

	@Test
	@DisplayName("when no server took the key, it is not published")
	void publish_saysThatNothingWasPublished() throws IOException
	{
		hkp.answering(ADD, 503, "");
		vks.answering(UPLOAD, 503, "{\"error\":\"in maintenance\"}");

		KeyReport report = PublicKeyPublishing.publish(key(), servers());

		assertFalse(report.done());
		assertEquals("The public key was not published", report.message());
	}

	@Test
	@DisplayName("a copy from before the new subkey is not the same, and the subkey is named")
	void compare_namesTheSubkeyTheCopyLacks() throws IOException
	{
		byte[] before = home.exportPublicKey(release);
		home.addSubkey(release, "ed25519", "sign", "1y");
		String subkey = home.listKeys().getLast().fingerprint();
		hkp.answering(LOOKUP, 200, home.exportPublicKey(release));
		vks.answering(lookupAtVks(), 200, before);

		KeyReport report = PublicKeyPublishing.compare(key(), servers());

		assertEquals(new KeyReport(false, "Not every key server hands out the key as it is here",
			hkp.address() + " hands out the key as it is here.\n\n" + vks.address()
				+ " hands out something else than the key here:\nit does not have the subkey "
				+ KeyRows.grouped(subkey)),
			report);
		assertTrue(hkp.requests().stream().allMatch(request -> request.line().startsWith("GET ")),
			"a comparison sends no key");
	}

	@Test
	@DisplayName("servers with the current key are said to have it")
	void compare_saysThatNothingDiffers() throws IOException
	{
		hkp.answering(LOOKUP, 200, home.exportPublicKey(release));
		vks.answering(lookupAtVks(), 200, home.exportPublicKey(release));

		KeyReport report = PublicKeyPublishing.compare(key(), servers());

		assertTrue(report.done(), report.details());
		assertEquals("The key servers hand out the key as it is here", report.message());
	}

	@Test
	@DisplayName("a server without the key and one that hands out another key are told apart")
	void compare_tellsAMissingFromAnotherKey() throws IOException
	{
		String other = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert", "0");
		vks.answering(lookupAtVks(), 200, home.exportPublicKey(other));

		KeyReport report = PublicKeyPublishing.compare(key(), servers());

		assertFalse(report.done());
		assertTrue(report.details().startsWith(hkp.address() + " does not have the key.\n\nWhat "
			+ vks.address() + " hands out could not be compared.\n"), report.details());
	}

	@Test
	@DisplayName("without a chosen key and without a new file there is a refusal that says so")
	void refusals_sayWhatIsMissing()
	{
		PublicKeyPanelModel model = new PublicKeyPanelModel();

		assertEquals("choose the release key",
			assertThrows(IllegalArgumentException.class, () -> PublicKeyPublishing.chosenIn(model))
				.getMessage());
		assertEquals("choose the new file for the key",
			assertThrows(IllegalArgumentException.class, () -> PublicKeyPublishing.newFileIn(model))
				.getMessage());
	}
}
