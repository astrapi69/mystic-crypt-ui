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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JComboBox;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.openpgp.signing.OpenPgpSubkeyRevocations;
import io.github.astrapi69.mystic.crypt.openpgp.signing.SubkeyRevocationReason;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.SubkeyRevoking.SubkeyRevoker;

/**
 * The window that revokes a subkey: what it offers for which reason, what it asks and when, and
 * what it says. The last two tests revoke one in the hardened process of the application, and gpg
 * takes the revocation
 */
class RevokeSubkeyPanelTest
{

	private static final long TIMEOUT_SECONDS = 120;

	private static final String PROPOSED = "release-key-revoked-public.asc";

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private ThrowawayGnuPgHome home;

	private String release;

	private String replaced;

	private String current;

	/** The offline copy, older than both subkeys, as gpg wrote it */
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
		replaced = home.listKeys().getLast().fingerprint();
		home.addSubkey(release, "ed25519", "sign", "1y");
		current = home.listKeys().getLast().fingerprint();
		home.takePrimaryOffline(release);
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

	/** For the cases in which nothing may be revoked */
	private static SubkeyRevoker revokingNothing()
	{
		return (request, passphrase) -> {
			throw new AssertionError("nothing is revoked here");
		};
	}

	private RevokeSubkeyPanel window(final SubkeyRevoker revoker, final char[] passphrase)
		throws Exception
	{
		return EventThread.get(() -> new RevokeSubkeyPanel(revoker, (parent, task) -> {
			asked.add("passphrase of " + task.primaryKey() + " to revoke " + task.subkey());
			return Optional.ofNullable(passphrase);
		}));
	}

	@SuppressWarnings("unchecked")
	private static JComboBox<SigningKey> subkeysOf(final RevokeSubkeyPanel panel)
	{
		return named(panel, "cmbRevokedSubkey", JComboBox.class);
	}

	private static List<String> offeredIn(final RevokeSubkeyPanel panel) throws Exception
	{
		return EventThread.get(() -> {
			JComboBox<SigningKey> subkeys = subkeysOf(panel);
			List<String> offered = new ArrayList<>();
			for (int index = 0; index < subkeys.getItemCount(); index++)
			{
				offered.add(subkeys.getItemAt(index).fingerprint());
			}
			return offered;
		});
	}

	private static void choose(final RevokeSubkeyPanel panel, final int index) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> subkeysOf(panel).setSelectedIndex(index));
	}

	private static void choose(final RevokeSubkeyPanel panel, final RevocationReason reason)
		throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> named(panel, "cmbRevocationReason", JComboBox.class).setSelectedItem(reason));
	}

	/** How far the revocation of a subkey reaches, as the home says it now */
	private boolean nothingSignedCounts(final String subkey) throws IOException
	{
		return GnuPgHome.read(home.directory()).stream().flatMap(ring -> ring.keys().stream())
			.filter(key -> subkey.equals(key.fingerprint())).findFirst().orElseThrow()
			.revokedForEverythingSigned();
	}

	@Test
	@DisplayName("the window opens with the configured release key and its subkeys, and chooses none "
		+ "of them")
	void opening_choosesNoSubkey() throws Exception
	{
		RevokeSubkeyPanel panel = window(revokingNothing(), null);

		RevokeSubkeyPanelModel model = panel.getModelObject();
		assertEquals(home.directory().toString(), model.getGnuPgHomePath());
		assertEquals(release, model.getPrimaryKey().fingerprint());
		assertEquals(List.of(replaced, current), offeredIn(panel));
		assertNull(EventThread.get(() -> subkeysOf(panel).getSelectedItem()));
		assertNull(model.getSubkey());
		assertEquals(RevocationReason.REPLACED, model.getReason());
		assertEquals(RevocationReason.REPLACED, EventThread
			.get(() -> named(panel, "cmbRevocationReason", JComboBox.class).getSelectedItem()));
		assertEquals("2 subkey(s) that sign and are not revoked",
			EventThread.textOf(panel, "lblRevokedSubkeys"));

		EventThread.press(panel, "btnRevokeSubkey");
		assertEquals("No subkey was revoked", EventThread.textOf(panel, "lblRevocationResult"));
		assertEquals("choose the subkey to revoke",
			EventThread.textOf(panel, "txtRevocationDetails"));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("the reason decides which subkeys are offered, and the chosen one stays as long as it "
		+ "is among them")
	void theReason_decidesWhichSubkeysAreOffered() throws Exception
	{
		revokeInTheHome(replaced);
		RevokeSubkeyPanel panel = window(revokingNothing(), null);
		assertEquals(List.of(current), offeredIn(panel));
		choose(panel, 0);

		choose(panel, RevocationReason.IN_OTHER_HANDS);

		assertEquals(RevocationReason.IN_OTHER_HANDS, panel.getModelObject().getReason());
		assertEquals(List.of(replaced, current), offeredIn(panel));
		assertEquals("2 subkey(s) that sign and whose signatures still count",
			EventThread.textOf(panel, "lblRevokedSubkeys"));
		assertEquals(current, panel.getModelObject().getSubkey().fingerprint());
		assertEquals(1, EventThread.get(() -> subkeysOf(panel).getSelectedIndex()));

		choose(panel, 0);
		choose(panel, RevocationReason.REPLACED);

		assertEquals(List.of(current), offeredIn(panel));
		assertNull(panel.getModelObject().getSubkey(), "it is revoked for that reason already");
	}

	/** Revokes a subkey as replaced in the home, which holds only a stub of the primary key */
	private void revokeInTheHome(final String subkey) throws Exception
	{
		Path certificate = Files.write(directory.resolve("public.gpg"),
			home.exportPublicKey(release));
		Path revoked = directory.resolve("revoked-before.asc");
		OpenPgpSubkeyRevocations.revoke(primaryKeyFile, certificate, subkey,
			SubkeyRevocationReason.SUPERSEDED, revoked, home.passphrase());
		home.importKeys(Files.readAllBytes(revoked));
	}

	@Test
	@DisplayName("another release key brings its own subkeys and takes the chosen one away")
	void choosingAnotherReleaseKey_readsItsSubkeys() throws Exception
	{
		String other = home.generate("Other Test <other@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(other, "ed25519", "sign", "1y");
		String otherSubkey = home.listKeys().getLast().fingerprint();
		RevokeSubkeyPanel panel = window(revokingNothing(), null);
		choose(panel, 0);
		assertEquals(replaced, panel.getModelObject().getSubkey().fingerprint());

		SwingUtilities.invokeAndWait(() -> {
			JComboBox<?> keys = named(panel, "cmbPrimaryKey", JComboBox.class);
			keys.setSelectedItem(panel.getModelObject().getPrimaryKeys().keys().stream()
				.filter(key -> key.fingerprint().equals(other)).findFirst().orElseThrow());
		});

		assertEquals(other, panel.getModelObject().getPrimaryKey().fingerprint());
		assertEquals(List.of(otherSubkey), offeredIn(panel));
		assertNull(panel.getModelObject().getSubkey());
	}

	@Test
	@DisplayName("the new file is proposed beside the primary key's")
	void theNewFile_followsThePrimaryKey() throws Exception
	{
		RevokeSubkeyPanel panel = window(revokingNothing(), null);

		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());

		assertEquals(primaryKeyFile.resolveSibling(PROPOSED).toString(),
			EventThread.textOf(panel, "txtRevokedFile"));
		assertEquals(primaryKeyFile.resolveSibling(PROPOSED).toString(),
			panel.getModelObject().getRevokedFile());
	}

	@Test
	@DisplayName("a cancelled passphrase revokes nothing")
	void cancelling_revokesNothing() throws Exception
	{
		RevokeSubkeyPanel panel = window(revokingNothing(), null);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		choose(panel, 1);

		EventThread.press(panel, "btnRevokeSubkey");

		assertEquals(List.of("passphrase of " + release + " to revoke " + current), asked);
		assertEquals("No subkey was revoked", EventThread.textOf(panel, "lblRevocationResult"));
		assertEquals("no passphrase was given", EventThread.textOf(panel, "txtRevocationDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnRevokeSubkey"));
	}

	@Test
	@DisplayName("the button is off while the subkey is revoked, and a failure is shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		RevokeSubkeyPanel panel = window((request, passphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, home.passphrase());
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		choose(panel, 0);

		EventThread.press(panel, "btnRevokeSubkey");
		assertEquals("Revoking the subkey, this takes a few seconds",
			EventThread.textOf(panel, "lblRevocationResult"));
		assertFalse(EventThread.isEnabled(panel, "btnRevokeSubkey"));
		looked.countDown();
		EventThread.awaitEnabled(panel, "btnRevokeSubkey");

		assertEquals("No subkey was revoked", EventThread.textOf(panel, "lblRevocationResult"));
		assertEquals("the process could not be started",
			EventThread.textOf(panel, "txtRevocationDetails"));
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
	@DisplayName("the hardened process revokes the subkey with an offline copy that is older than "
		+ "it, gpg takes the revocation, and nothing else changes")
	void revoking_writesARevocationGpgTakes() throws Exception
	{
		byte[] before = Files.readAllBytes(primaryKeyFile);
		char[] passphrase = home.passphrase();
		RevokeSubkeyPanel panel = window(KeyMaintenanceOfTheApplication.load()::revokeSubkey,
			passphrase);
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		choose(panel, 0);

		EventThread.press(panel, "btnRevokeSubkey");
		EventThread.awaitEnabled(panel, "btnRevokeSubkey");

		Path revokedFile = primaryKeyFile.resolveSibling(PROPOSED);
		assertEquals("The public key with the revocation is in " + revokedFile,
			EventThread.textOf(panel, "lblRevocationResult"),
			EventThread.textOf(panel, "txtRevocationDetails"));
		assertTrue(panel.getModelObject().getReport().done());
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
		assertArrayEquals(before, Files.readAllBytes(primaryKeyFile));
		assertFalse("r".equals(home.validityOf(replaced)), "the home is not written to");
		home.importKeys(Files.readAllBytes(revokedFile));
		assertEquals("r", home.validityOf(replaced));
		assertFalse("r".equals(home.validityOf(current)), "the other subkey stays");
		assertFalse("r".equals(home.validityOf(release)), "the primary key stays");
		assertFalse(nothingSignedCounts(replaced), "what it signed before still counts");
		EventThread.press(panel, "btnReadPrimaryKeys");
		assertEquals(List.of(current), offeredIn(panel), "a revoked subkey is not offered again");
	}

	@Test
	@DisplayName("a replaced subkey that turns out to be in other hands is revoked once more, and "
		+ "then nothing it signed counts any more")
	void revokingOnceMore_reachesEverythingSigned() throws Exception
	{
		revokeInTheHome(replaced);
		RevokeSubkeyPanel panel = window(KeyMaintenanceOfTheApplication.load()::revokeSubkey,
			home.passphrase());
		EventThread.type(panel, "txtPrimaryKeyFile", primaryKeyFile.toString());
		choose(panel, RevocationReason.IN_OTHER_HANDS);
		choose(panel, 0);

		EventThread.press(panel, "btnRevokeSubkey");
		EventThread.awaitEnabled(panel, "btnRevokeSubkey");

		assertTrue(panel.getModelObject().getReport().done(),
			EventThread.textOf(panel, "txtRevocationDetails"));
		assertFalse(nothingSignedCounts(replaced), "the home is not written to");
		home.importKeys(Files.readAllBytes(primaryKeyFile.resolveSibling(PROPOSED)));
		assertEquals("r", home.validityOf(replaced));
		assertTrue(nothingSignedCounts(replaced));
		EventThread.press(panel, "btnReadPrimaryKeys");
		assertEquals(List.of(current), offeredIn(panel), "there is nothing left to say of it");
	}
}
