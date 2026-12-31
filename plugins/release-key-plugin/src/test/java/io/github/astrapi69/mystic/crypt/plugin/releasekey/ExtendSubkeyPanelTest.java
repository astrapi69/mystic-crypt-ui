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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JComboBox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyExtending.SubkeyExtender;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * The window that extends the expiry of a subkey: what it offers, what it asks and when, and what
 * it says. The last test extends one in the hardened process of the application, and gpg takes the
 * new expiry
 */
class ExtendSubkeyPanelTest
{

	private static final long TIMEOUT_SECONDS = 120;

	private static final String PROPOSED = "release-key-extended-public.asc";

	/** The day the tests extend the subkey to */
	private static final LocalDate NEW_DAY = LocalDate.now(ZoneOffset.UTC).plusYears(3);

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private ThrowawayGnuPgHome home;

	private String release;

	private ListedKey subkey;

	/** The offline copy, older than the subkey, as gpg wrote it */
	private Path primaryKeyFile;

	/** What the window asked, in the order it asked */
	private final List<String> asked = new ArrayList<>();

	@BeforeEach
	void writeTheHomeWithGpgAndConfigureIt() throws IOException
	{
		home = ThrowawayGnuPgHome.create(directory.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		primaryKeyFile = home.writeMedium(release, directory.resolve("medium"))
			.resolve(release.substring(release.length() - 16) + "-secret.asc");
		home.addSubkey(release, "ed25519", "sign", "1y");
		subkey = home.listKeys().getLast();
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.directory().toString(),
				ReleaseKeySettingsContribution.KEY_RELEASE_KEY, release));
	}

	@AfterEach
	void restoreTheConfigurationDirectoryAndStopTheAgent() throws IOException
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
		home.close();
	}

	/** For the cases in which nothing may be extended */
	private static SubkeyExtender extendingNothing()
	{
		return (request, passphrase) -> {
			throw new AssertionError("nothing is extended here");
		};
	}

	private ExtendSubkeyPanel window(final SubkeyExtender extender, final char[] passphrase)
		throws Exception
	{
		return EventThread.get(() -> new ExtendSubkeyPanel(extender, (parent, task) -> {
			asked.add("passphrase of " + task.primaryKey() + " to let "
				+ task.subkey().fingerprint() + " expire on " + task.expires());
			return Optional.ofNullable(passphrase);
		}));
	}

	private static Object chosenIn(final ExtendSubkeyPanel panel) throws Exception
	{
		return EventThread
			.get(() -> named(panel, "cmbExtendedSubkey", JComboBox.class).getSelectedItem());
	}

	@Test
	@DisplayName("the window opens with the only subkey of the configured release key and a day two "
		+ "years from now")
	void opening_choosesTheOnlySubkey() throws Exception
	{
		LocalDate before = LocalDate.now(ZoneOffset.UTC);
		ExtendSubkeyPanel panel = window(extendingNothing(), null);
		LocalDate after = LocalDate.now(ZoneOffset.UTC);

		ExtendSubkeyPanelModel model = panel.getModelObject();
		assertEquals(home.directory().toString(), model.getGnuPgHomePath());
		assertEquals(release, model.getPrimaryKey().fingerprint());
		assertEquals(subkey.fingerprint(), model.getSubkey().fingerprint());
		assertEquals(subkey.expires(), model.getSubkey().expires());
		assertEquals(model.getSubkey(), chosenIn(panel));
		assertEquals("1 subkey(s) that expire and are not revoked",
			EventThread.textOf(panel, "lblExtendedSubkeys"));
		assertTrue(List.of(before.plusYears(2).toString(), after.plusYears(2).toString()).contains(
			EventThread.textOf(panel, "txtNewExpiry")), "the test may run over midnight UTC");
		assertEquals(EventThread.textOf(panel, "txtNewExpiry"), model.getExpires());
	}

	@Test
	@DisplayName("of two subkeys none is chosen, and nothing is asked before one is")
	void opening_choosesNoneOfTwo() throws Exception
	{
		home.addSubkey(release, "ed25519", "sign", "1y");
		ExtendSubkeyPanel panel = window(extendingNothing(), null);

		assertNull(chosenIn(panel));
		assertNull(panel.getModelObject().getSubkey());

		EventThread.press(panel, "btnExtendSubkey");
		assertEquals("No expiry was extended", EventThread.textOf(panel, "lblExtensionResult"));
		assertEquals("choose the subkey that gets a later expiry",
			EventThread.textOf(panel, "txtExtensionDetails"));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("the new file is proposed beside the primary key's")
	void theNewFile_followsThePrimaryKey() throws Exception
	{
		ExtendSubkeyPanel panel = window(extendingNothing(), null);

		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		assertEquals(primaryKeyFile.resolveSibling(PROPOSED).toString(),
			EventThread.textOf(panel, "txtExtendedFile"));
		assertEquals(primaryKeyFile.resolveSibling(PROPOSED).toString(),
			panel.getModelObject().getExtendedFile());
	}

	@Test
	@DisplayName("a cancelled passphrase extends nothing")
	void cancelling_extendsNothing() throws Exception
	{
		ExtendSubkeyPanel panel = window(extendingNothing(), null);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		EventThread.type(panel, "txtNewExpiry", NEW_DAY.toString());

		EventThread.press(panel, "btnExtendSubkey");

		assertEquals(List.of("passphrase of " + release + " to let " + subkey.fingerprint()
			+ " expire on " + NEW_DAY), asked);
		assertEquals("No expiry was extended", EventThread.textOf(panel, "lblExtensionResult"));
		assertEquals("no passphrase was given", EventThread.textOf(panel, "txtExtensionDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnExtendSubkey"));
	}

	@Test
	@DisplayName("the button is off while the expiry is extended, and a failure is shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		ExtendSubkeyPanel panel = window((request, passphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, home.passphrase());
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		EventThread.press(panel, "btnExtendSubkey");
		assertEquals("Extending the expiry, this takes a few seconds",
			EventThread.textOf(panel, "lblExtensionResult"));
		assertFalse(EventThread.isEnabled(panel, "btnExtendSubkey"));
		looked.countDown();
		EventThread.awaitEnabled(panel, "btnExtendSubkey");

		assertEquals("No expiry was extended", EventThread.textOf(panel, "lblExtensionResult"));
		assertEquals("the process could not be started",
			EventThread.textOf(panel, "txtExtensionDetails"));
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

	private Instant expiryInTheHome() throws IOException
	{
		return home.listKeys().stream()
			.filter(key -> key.fingerprint().equals(subkey.fingerprint())).findFirst().orElseThrow()
			.expires();
	}

	@Test
	@DisplayName("the hardened process extends the expiry with an offline copy that is older than "
		+ "the subkey, gpg takes the new day, and nothing else changes")
	void extending_writesAnExpiryGpgTakes() throws Exception
	{
		home.takePrimaryOffline(release);
		byte[] before = Files.readAllBytes(primaryKeyFile);
		char[] passphrase = home.passphrase();
		ExtendSubkeyPanel panel = window(KeyMaintenanceOfTheApplication.load()::extendSubkey,
			passphrase);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		EventThread.type(panel, "txtNewExpiry", NEW_DAY.toString());

		EventThread.press(panel, "btnExtendSubkey");
		EventThread.awaitEnabled(panel, "btnExtendSubkey");

		Path extendedFile = primaryKeyFile.resolveSibling(PROPOSED);
		assertEquals("The public key with the new expiry is in " + extendedFile,
			EventThread.textOf(panel, "lblExtensionResult"),
			EventThread.textOf(panel, "txtExtensionDetails"));
		assertTrue(panel.getModelObject().getReport().done());
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
		assertArrayEquals(before, Files.readAllBytes(primaryKeyFile));
		assertEquals(subkey.expires(), expiryInTheHome(), "the home is not written to");
		home.importKeys(Files.readAllBytes(extendedFile));
		assertEquals(NEW_DAY.atStartOfDay(ZoneOffset.UTC).toInstant(), expiryInTheHome());
		EventThread.press(panel, "btnReadPrimaryKeys");
		assertEquals(expiryInTheHome(), panel.getModelObject().getSubkey().expires(),
			"the window reads the new day");
	}
}
