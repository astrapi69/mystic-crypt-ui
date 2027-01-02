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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The window that publishes a public key: what it asks and when, what it sends, and what it says.
 * Its key servers are the test's own
 */
class PublicKeyPanelTest
{

	private static final List<String> BUTTONS = List.of("btnWritePublicKey", "btnComparePublicKey",
		"btnPublishPublicKey");

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private ThrowawayGnuPgHome home;

	private String release;

	private ThrowawayKeyServer server;

	/** What the window asked, in the order it asked */
	private final List<String> asked = new ArrayList<>();

	@BeforeEach
	void makeAKeyStartAServerAndConfigureBoth() throws IOException
	{
		home = ThrowawayGnuPgHome.create(directory.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		server = ThrowawayKeyServer.start();
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		configureTheServer(server.address().toString());
	}

	@AfterEach
	void stopTheServerAndTheAgent() throws IOException
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
		server.close();
		home.close();
	}

	/** One server that speaks HKP, and none of the other kind */
	private void configureTheServer(final String address) throws IOException
	{
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		Map<String, String> settings = new HashMap<>(contribution.getDefaults());
		settings.put(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.directory().toString());
		settings.put(ReleaseKeySettingsContribution.KEY_HKP_SERVER, address);
		settings.put(ReleaseKeySettingsContribution.KEY_VKS_SERVER, "");
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(), settings);
	}

	private PublicKeyPanel window(final boolean mayPublish) throws Exception
	{
		return EventThread.get(() -> new PublicKeyPanel((parent, key, servers) -> {
			asked.add(
				key.fingerprint() + " to " + servers.stream().map(KeyServer::address).toList());
			return mayPublish;
		}));
	}

	private static void pressAndWait(final PublicKeyPanel panel, final String button)
		throws Exception
	{
		EventThread.press(panel, button);
		EventThread.awaitEnabled(panel, button);
	}

	@Test
	@DisplayName("the window opens with the only release key of the configured home")
	void opening_readsTheHome() throws Exception
	{
		PublicKeyPanelModel model = window(false).getModelObject();

		assertEquals(home.directory().toString(), model.getGnuPgHomePath());
		assertEquals(release, model.getPrimaryKey().fingerprint());
		assertEquals("", model.getPublicKeyFile());
		assertEquals(List.of(), server.requests(), "nobody is asked before a click");
	}

	@Test
	@DisplayName("the public key is written into the new file")
	void writing_writesTheFile() throws Exception
	{
		PublicKeyPanel panel = window(false);
		Path file = directory.resolve("release-key-public.asc");
		EventThread.type(panel, "txtPublicKeyFile", file.toString());

		pressAndWait(panel, "btnWritePublicKey");

		assertEquals("The public key is in " + file,
			EventThread.textOf(panel, "lblPublishingResult"));
		assertTrue(panel.getModelObject().getReport().done());
		assertTrue(Files.readString(file).startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----"));
		assertEquals(List.of(), server.requests());
	}

	@Test
	@DisplayName("without a file name nothing is written, and the window says why")
	void writing_needsAFileName() throws Exception
	{
		PublicKeyPanel panel = window(false);

		EventThread.press(panel, "btnWritePublicKey");

		assertEquals("Nothing was done", EventThread.textOf(panel, "lblPublishingResult"));
		assertEquals("choose the new file for the key",
			EventThread.textOf(panel, "txtPublishingDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnWritePublicKey"));
	}

	@Test
	@DisplayName("a key the user does not want to publish is not sent")
	void publishing_sendsNothingWithoutAYes() throws Exception
	{
		PublicKeyPanel panel = window(false);

		EventThread.press(panel, "btnPublishPublicKey");

		assertEquals(List.of(release + " to [" + server.address() + "]"), asked);
		assertEquals("Nothing was done", EventThread.textOf(panel, "lblPublishingResult"));
		assertEquals("the key was not to be published",
			EventThread.textOf(panel, "txtPublishingDetails"));
		assertEquals(List.of(), server.requests());
	}

	@Test
	@DisplayName("a confirmed key is sent to the configured server and compared")
	void publishing_sendsTheKey() throws Exception
	{
		server.answering("POST /pks/add", 200, "{}").answering("GET /pks/lookup", 200,
			home.exportPublicKey(release));
		PublicKeyPanel panel = window(true);

		pressAndWait(panel, "btnPublishPublicKey");

		assertEquals("The key servers took the public key",
			EventThread.textOf(panel, "lblPublishingResult"),
			EventThread.textOf(panel, "txtPublishingDetails"));
		assertEquals(2, server.requests().size());
	}

	@Test
	@DisplayName("comparing asks nobody anything and sends no key")
	void comparing_sendsNoKey() throws Exception
	{
		PublicKeyPanel panel = window(true);

		pressAndWait(panel, "btnComparePublicKey");

		assertEquals(List.of(), asked);
		assertEquals("Not every key server hands out the key as it is here",
			EventThread.textOf(panel, "lblPublishingResult"));
		assertEquals(server.address() + " does not have the key.",
			EventThread.textOf(panel, "txtPublishingDetails"));
		assertEquals(List.of("GET /pks/lookup?op=get&options=mr&search=0x" + release),
			server.requests().stream().map(ThrowawayKeyServer.Request::line).toList());
	}

	@Test
	@DisplayName("no button starts more work while one is at it")
	void working_switchesEveryButtonOff() throws Exception
	{
		server.stallingAt("GET /pks/lookup");
		PublicKeyPanel panel = window(true);

		EventThread.press(panel, "btnComparePublicKey");

		for (String button : BUTTONS)
		{
			assertFalse(EventThread.isEnabled(panel, button), button);
		}
		assertEquals("Asking the key servers, this can take a minute",
			EventThread.textOf(panel, "lblPublishingResult"));
		server.close();
		for (String button : BUTTONS)
		{
			EventThread.awaitEnabled(panel, button);
		}
	}

	@Test
	@DisplayName("an address without encryption and no address at all are refused before the question")
	void publishing_needsAServer() throws Exception
	{
		PublicKeyPanel panel = window(true);

		configureTheServer("http://keyserver.ubuntu.com");
		EventThread.press(panel, "btnPublishPublicKey");
		assertEquals(
			"http://keyserver.ubuntu.com is not the address of a key server, which looks like "
				+ "https://keys.openpgp.org",
			EventThread.textOf(panel, "txtPublishingDetails"));

		configureTheServer("");
		EventThread.press(panel, "btnPublishPublicKey");
		assertEquals("the settings of this plugin name no key server",
			EventThread.textOf(panel, "txtPublishingDetails"));

		assertEquals(List.of(), asked);
	}
}
