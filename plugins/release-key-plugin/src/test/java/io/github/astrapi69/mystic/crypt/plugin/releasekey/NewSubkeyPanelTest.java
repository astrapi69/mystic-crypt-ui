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

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * The window that makes a new signing subkey: what it proposes, what it asks and when, and what it
 * says. The last test makes one in the hardened process of the application, and gpg takes it
 */
class NewSubkeyPanelTest
{

	private static final long TIMEOUT_SECONDS = 120;

	private static final String PROPOSED = "release-key-signing-secret.asc";

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	/** The offline medium with the copy of the primary key, written by gpg */
	private static Path writtenMedium;

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private Path medium;

	private Path primaryKeyFile;

	/** What the window asked, in the order it asked */
	private final List<String> asked = new ArrayList<>();

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		writtenMedium = home.writeMedium(release, homes.resolve("written-medium"));
		home.takePrimaryOffline(release);
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@BeforeEach
	void mountTheMediumAndConfigureTheHome() throws IOException
	{
		medium = Files.createDirectory(directory.resolve("medium"));
		String name = release.substring(release.length() - 16) + "-secret.asc";
		primaryKeyFile = Files.copy(writtenMedium.resolve(name), medium.resolve(name));
		configure(Map.of());
	}

	private void configure(final Map<String, String> more) throws IOException
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		Map<String, String> settings = new HashMap<>(more);
		settings.putIfAbsent(ReleaseKeySettingsContribution.KEY_GNUPG_HOME,
			home.directory().toString());
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(), settings);
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/** Answers the question for the passphrase and writes down that it was asked */
	private SubkeyQuestions answering(final char[] passphrase)
	{
		return (parent, request) -> {
			asked.add("passphrase of " + request.primaryKeyFingerprint());
			return Optional.ofNullable(passphrase);
		};
	}

	/** For the cases in which no subkey may be made */
	private static OpenPgpKeyMaintenance makingNothing()
	{
		return (request, passphrase) -> {
			throw new AssertionError("no subkey is made here");
		};
	}

	private NewSubkeyPanel window(final OpenPgpKeyMaintenance keyMaintenance,
		final char[] passphrase) throws Exception
	{
		return EventThread.get(() -> new NewSubkeyPanel(keyMaintenance, answering(passphrase)));
	}

	@Test
	@DisplayName("the window opens with the only key of the configured home, rsa4096 and an expiry "
		+ "in two years")
	void opening_proposesWhatTheStepsDo() throws Exception
	{
		LocalDate before = LocalDate.now(ZoneOffset.UTC);
		NewSubkeyPanel panel = window(makingNothing(), null);
		LocalDate after = LocalDate.now(ZoneOffset.UTC);

		NewSubkeyPanelModel model = panel.getModelObject();
		assertEquals(home.directory().toString(), model.getGnuPgHomePath());
		assertEquals(release, model.getPrimaryKey().fingerprint());
		assertEquals(model.getPrimaryKey(), EventThread
			.get(() -> named(panel, "cmbPrimaryKey", JComboBox.class).getSelectedItem()));
		assertEquals("1 primary key(s) in " + home.directory(),
			EventThread.textOf(panel, "lblPrimaryKeys"));
		assertEquals(Algorithm.RSA4096, model.getAlgorithm());
		assertEquals("rsa4096", algorithmShown(panel, Algorithm.RSA4096));
		assertEquals("ed25519", algorithmShown(panel, Algorithm.ED25519));
		assertTrue(List.of(before.plusYears(2).toString(), after.plusYears(2).toString())
			.contains(EventThread.textOf(panel, "txtSubkeyExpires")));
		assertEquals("", EventThread.textOf(panel, "txtSubkeyFile"));
	}

	@SuppressWarnings("unchecked")
	private static String algorithmShown(final NewSubkeyPanel panel, final Algorithm algorithm)
		throws Exception
	{
		return EventThread.get(() -> {
			ListCellRenderer<Object> renderer = named(panel, "cmbSubkeyAlgorithm", JComboBox.class)
				.getRenderer();
			Component shown = renderer.getListCellRendererComponent(new JList<>(), algorithm, 0,
				false, false);
			return ((JLabel)shown).getText();
		});
	}

	@Test
	@DisplayName("of several keys the configured release key is chosen, and without one none")
	void severalKeys_chooseTheConfiguredOne() throws Exception
	{
		try (ThrowawayGnuPgHome several = ThrowawayGnuPgHome.create(directory.resolve("several")))
		{
			several.generate("Other Test <other@example.org>", "ed25519", "sign,cert", "0");
			several.importKeys(home.exportPublicKey(release));
			configure(Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME,
				several.directory().toString()));
			NewSubkeyPanel withoutOne = window(makingNothing(), null);

			assertNull(withoutOne.getModelObject().getPrimaryKey());
			EventThread.press(withoutOne, "btnMakeSubkey");
			assertEquals("choose the release key that gets the subkey",
				EventThread.textOf(withoutOne, "txtSubkeyDetails"));

			configure(Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME,
				several.directory().toString(), ReleaseKeySettingsContribution.KEY_RELEASE_KEY,
				release));
			assertEquals(release,
				window(makingNothing(), null).getModelObject().getPrimaryKey().fingerprint());
		}
	}

	@Test
	@DisplayName("reading another home shows its keys")
	void readingAnotherHome_showsItsKeys() throws Exception
	{
		NewSubkeyPanel panel = window(makingNothing(), null);
		Path empty = Files.createDirectory(directory.resolve("empty"));

		EventThread.type(panel, "txtSubkeyHome", empty.toString());
		EventThread.press(panel, "btnReadPrimaryKeys");

		assertNull(panel.getModelObject().getPrimaryKey());
		assertEquals("No key is in " + empty, EventThread.textOf(panel, "lblPrimaryKeys"));
	}

	@Test
	@DisplayName("the new file is proposed beside the primary key's, until the user names another "
		+ "one")
	void theNewFile_followsThePrimaryKeyUntilItIsNamed() throws Exception
	{
		NewSubkeyPanel panel = window(makingNothing(), null);

		EventThread.type(panel, "txtPrimaryKeyFile", "/first/primary.asc");
		assertEquals("/first/" + PROPOSED, EventThread.textOf(panel, "txtSubkeyFile"));
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		assertEquals(medium.resolve(PROPOSED).toString(),
			EventThread.textOf(panel, "txtSubkeyFile"));
		assertEquals(medium.resolve(PROPOSED).toString(), panel.getModelObject().getSubkeyFile());

		EventThread.type(panel, "txtSubkeyFile", "/mine/subkey.asc");
		EventThread.type(panel, "txtPrimaryKeyFile", "/second/primary.asc");
		assertEquals("/mine/subkey.asc", EventThread.textOf(panel, "txtSubkeyFile"));
	}

	@Test
	@DisplayName("something that is missing is said before anybody is asked for a passphrase")
	void missingFile_asksForNoPassphrase() throws Exception
	{
		NewSubkeyPanel panel = window(makingNothing(), home.passphrase());

		EventThread.press(panel, "btnMakeSubkey");

		assertEquals("No subkey was made", EventThread.textOf(panel, "lblSubkeyResult"));
		assertEquals("choose the file with the secret part of the primary key",
			EventThread.textOf(panel, "txtSubkeyDetails"));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("a cancelled passphrase makes nothing")
	void cancelling_makesNothing() throws Exception
	{
		NewSubkeyPanel panel = window(makingNothing(), null);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		EventThread.press(panel, "btnMakeSubkey");

		assertEquals(List.of("passphrase of " + release), asked);
		assertEquals("No subkey was made", EventThread.textOf(panel, "lblSubkeyResult"));
		assertEquals("no passphrase was given", EventThread.textOf(panel, "txtSubkeyDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnMakeSubkey"));
	}

	@Test
	@DisplayName("the button is off while the subkey is made, and a failure is shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		NewSubkeyPanel panel = window((request, passphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, home.passphrase());
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		EventThread.press(panel, "btnMakeSubkey");
		assertEquals("Making the subkey, this takes a few seconds",
			EventThread.textOf(panel, "lblSubkeyResult"));
		assertFalse(EventThread.isEnabled(panel, "btnMakeSubkey"));
		looked.countDown();
		EventThread.awaitEnabled(panel, "btnMakeSubkey");

		assertEquals("No subkey was made", EventThread.textOf(panel, "lblSubkeyResult"));
		assertEquals("the process could not be started",
			EventThread.textOf(panel, "txtSubkeyDetails"));
	}

	private static void await(final CountDownLatch latch) throws IOException
	{
		try
		{
			assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "the test looked in time");
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new IOException("interrupted while the test looked", interrupted);
		}
	}

	@Test
	@DisplayName("the hardened process makes the subkey beside the primary key, gpg takes it and "
		+ "signs with it, and the primary key's file stays as it is")
	void making_writesASubkeyGpgSignsWith() throws Exception
	{
		byte[] before = Files.readAllBytes(primaryKeyFile);
		char[] passphrase = home.passphrase();
		NewSubkeyPanel panel = window(keyMaintenanceOfTheApplication(), passphrase);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		SwingUtilities.invokeAndWait(() -> named(panel, "cmbSubkeyAlgorithm", JComboBox.class)
			.setSelectedItem(Algorithm.ED25519));

		EventThread.press(panel, "btnMakeSubkey");
		EventThread.awaitEnabled(panel, "btnMakeSubkey");

		Path subkeyFile = medium.resolve(PROPOSED);
		assertEquals("The new signing subkey is in " + subkeyFile,
			EventThread.textOf(panel, "lblSubkeyResult"),
			EventThread.textOf(panel, "txtSubkeyDetails"));
		assertTrue(panel.getModelObject().getReport().done());
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
		assertArrayEquals(before, Files.readAllBytes(primaryKeyFile));
		home.importKeys(Files.readAllBytes(subkeyFile));
		ListedKey subkey = home.listKeys().stream().filter(key -> !key.primary()).findFirst()
			.orElseThrow();
		assertTrue(subkey.secretHere(), "the secret part of the subkey arrived in the home");
		assertTrue(EventThread.textOf(panel, "txtSubkeyDetails").contains(subkey.fingerprint()),
			EventThread.textOf(panel, "txtSubkeyDetails"));
		Path file = Files.writeString(directory.resolve("notes.txt"), "what is signed\n");
		home.detachSign(subkey.fingerprint(), file, directory.resolve("notes.txt.asc"));
		home.verify(directory.resolve("notes.txt.asc"), file);
		assertFalse(
			home.listKeys().stream().filter(ListedKey::primary).anyMatch(ListedKey::secretHere),
			"the primary key stays offline");
	}

	/**
	 * What the application hands the plugin. The plugin's sources do not know the class, so the
	 * test loads it by its name as well
	 */
	private static OpenPgpKeyMaintenance keyMaintenanceOfTheApplication()
		throws ReflectiveOperationException
	{
		return (OpenPgpKeyMaintenance)Class
			.forName("io.github.astrapi69.mystic.crypt.signing.KeyMaintenanceForPlugins")
			.getDeclaredConstructor().newInstance();
	}
}
