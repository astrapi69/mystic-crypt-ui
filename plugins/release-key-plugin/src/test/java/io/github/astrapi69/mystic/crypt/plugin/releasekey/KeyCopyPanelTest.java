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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyCopying.KeyCopier;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.ThrowawayGnuPgHome.ListedKey;

/**
 * The window that copies secret keys: what it proposes, what it asks and when, and what it says.
 * The last two tests copy keys in the hardened process of the application, and gpg takes them
 */
class KeyCopyPanelTest
{

	private static final long TIMEOUT_SECONDS = 120;

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String subkey;

	/** The copy of the whole key gpg wrote onto a medium */
	private static Path secretKeyFile;

	@TempDir
	Path directory;

	private Path userHome;

	/** The GnuPG home the window looks the keys up in; not there, unless a test names one */
	private Path gnuPgHome;

	/** What the window asked for, in the order it asked */
	private final List<KeyCopyTask> asked = new ArrayList<>();

	@BeforeAll
	static void writeTheKeyWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		subkey = home.listKeys().stream().filter(key -> !key.primary()).findFirst().orElseThrow()
			.fingerprint();
		secretKeyFile = home.writeMedium(release, homes.resolve("medium"))
			.resolve(release.substring(release.length() - 16) + "-secret.asc");
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@BeforeEach
	void makeTheHomeOfTheUser() throws IOException
	{
		userHome = Files.createDirectory(directory.resolve("user"));
		gnuPgHome = userHome.resolve(".gnupg");
	}

	private CopyQuestions answering(final CopyPassphrases passphrases)
	{
		return (parent, task) -> {
			asked.add(task);
			return Optional.ofNullable(passphrases);
		};
	}

	/** For the cases in which no key may be copied */
	private static KeyCopier copyingNothing()
	{
		return (request, passphrase, copyPassphrase) -> {
			throw new AssertionError("no key is copied here");
		};
	}

	private KeyCopyPanel window(final KeyCopier copier, final CopyPassphrases passphrases)
		throws Exception
	{
		return window(copier, new CopyTrial((file, fingerprint, passphrase) -> {
			throw new AssertionError("no copy is tried here");
		}, new GnuPgProgram()), passphrases);
	}

	private KeyCopyPanel window(final KeyCopier copier, final CopyTrial trial,
		final CopyPassphrases passphrases) throws Exception
	{
		return EventThread.get(
			() -> new KeyCopyPanel(copier, trial, answering(passphrases), userHome, gnuPgHome));
	}

	/** The window as the application builds it, with the user's home and the answers replaced */
	private KeyCopyPanel windowOfTheApplication(final CopyPassphrases passphrases) throws Exception
	{
		OpenPgpKeyMaintenance application = KeyMaintenanceOfTheApplication.load();
		return window(application::copySecretKeys,
			new CopyTrial(application::tryToSign, new GnuPgProgram()), passphrases);
	}

	private static void readTheKeys(final KeyCopyPanel panel) throws Exception
	{
		readTheKeys(panel, secretKeyFile);
	}

	private static void readTheKeys(final KeyCopyPanel panel, final Path file) throws Exception
	{
		EventThread.type(panel, "txtSecretKeyFile", file.toString());
		EventThread.press(panel, "btnReadSecretKeys");
	}

	private static void choose(final KeyCopyPanel panel, final CopyPurpose purpose) throws Exception
	{
		SwingUtilities.invokeAndWait(
			() -> named(panel, "cmbCopyPurpose", JComboBox.class).setSelectedItem(purpose));
	}

	/** The fingerprints of the rows whose box is ticked, as the table shows them */
	private static List<Object> ticked(final KeyCopyPanel panel) throws Exception
	{
		return EventThread.get(() -> {
			JTable table = named(panel, "tblKeysInFile", JTable.class);
			List<Object> fingerprints = new ArrayList<>();
			for (int row = 0; row < table.getRowCount(); row++)
			{
				if (Boolean.TRUE.equals(table.getValueAt(row, KeyCopyTableModel.COPY_COLUMN)))
				{
					fingerprints.add(table.getValueAt(row, KeyCopyTableModel.FINGERPRINT_COLUMN));
				}
			}
			return fingerprints;
		});
	}

	private static boolean isEnabled(final KeyCopyPanel panel, final String name) throws Exception
	{
		return EventThread.get(() -> named(panel, name, JComponent.class).isEnabled());
	}

	@Test
	@DisplayName("the window opens for the offline media, with no file and no key")
	void opening_readsNothing() throws Exception
	{
		KeyCopyPanel panel = window(copyingNothing(), null);

		assertEquals("No file read yet: name a file with secret keys",
			EventThread.textOf(panel, "lblKeysInFile"));
		assertEquals(CopyPurpose.OFFLINE_MEDIA, panel.getModelObject().getPurpose());
		assertEquals("Offline media: the chosen keys, on two media",
			purposeShown(panel, CopyPurpose.OFFLINE_MEDIA));
		assertEquals("Build server: one signing subkey alone",
			purposeShown(panel, CopyPurpose.BUILD_SERVER));
		assertEquals("This computer: the subkeys, without the primary key",
			purposeShown(panel, CopyPurpose.THIS_COMPUTER));
		assertEquals("", EventThread.textOf(panel, "txtFirstCopy"));
		assertTrue(isEnabled(panel, "txtSecondCopy"));
	}

	@SuppressWarnings("unchecked")
	private static String purposeShown(final KeyCopyPanel panel, final CopyPurpose purpose)
		throws Exception
	{
		return EventThread.get(() -> {
			ListCellRenderer<Object> renderer = named(panel, "cmbCopyPurpose", JComboBox.class)
				.getRenderer();
			Component shown = renderer.getListCellRendererComponent(new JList<>(), purpose, 0,
				false, false);
			return ((JLabel)shown).getText();
		});
	}

	@Test
	@DisplayName("reading a file ticks what the purpose starts with, and the build server gets its "
		+ "file proposed")
	void thePurpose_decidesWhatIsProposed() throws Exception
	{
		KeyCopyPanel panel = window(copyingNothing(), null);
		readTheKeys(panel);
		assertEquals("2 key(s) in the file, 2 with the secret part",
			EventThread.textOf(panel, "lblKeysInFile"));
		assertEquals(List.of(KeyRows.grouped(release), KeyRows.grouped(subkey)), ticked(panel));

		choose(panel, CopyPurpose.BUILD_SERVER);
		assertEquals(List.of(KeyRows.grouped(subkey)), ticked(panel));
		assertEquals(userHome.resolve("release-key-ci").resolve("ci-subkey.asc").toString(),
			EventThread.textOf(panel, "txtFirstCopy"));
		assertFalse(isEnabled(panel, "txtSecondCopy"));
		assertFalse(isEnabled(panel, "btnBrowseSecondCopy"));

		choose(panel, CopyPurpose.THIS_COMPUTER);
		assertEquals(List.of(KeyRows.grouped(subkey)), ticked(panel));
		assertEquals(userHome.resolve("release-key-step9").resolve("daily-subkeys.asc").toString(),
			EventThread.textOf(panel, "txtFirstCopy"));
		assertFalse(isEnabled(panel, "txtSecondCopy"));

		choose(panel, CopyPurpose.OFFLINE_MEDIA);
		assertEquals(List.of(KeyRows.grouped(release), KeyRows.grouped(subkey)), ticked(panel));
		assertEquals("", EventThread.textOf(panel, "txtFirstCopy"));
		assertTrue(isEnabled(panel, "txtSecondCopy"));
		assertTrue(isEnabled(panel, "btnBrowseSecondCopy"));
	}

	@Test
	@DisplayName("a file the user named is kept when the purpose changes")
	void aNamedFile_isKept() throws Exception
	{
		KeyCopyPanel panel = window(copyingNothing(), null);
		EventThread.type(panel, "txtFirstCopy", "/mine/copy.asc");

		choose(panel, CopyPurpose.BUILD_SERVER);

		assertEquals("/mine/copy.asc", EventThread.textOf(panel, "txtFirstCopy"));
	}

	@Test
	@DisplayName("something that is missing is said before anybody is asked for a passphrase")
	void missingFile_asksForNoPassphrase() throws Exception
	{
		KeyCopyPanel panel = window(copyingNothing(), null);
		readTheKeys(panel);

		EventThread.press(panel, "btnCopyKeys");

		assertEquals("No key was copied", EventThread.textOf(panel, "lblCopyResult"));
		assertEquals("choose the new file for the copy",
			EventThread.textOf(panel, "txtCopyDetails"));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("a cancelled dialog copies nothing")
	void cancelling_copiesNothing() throws Exception
	{
		KeyCopyPanel panel = window(copyingNothing(), null);
		readTheKeys(panel);
		EventThread.type(panel, "txtFirstCopy", directory.resolve("copy.asc").toString());

		EventThread.press(panel, "btnCopyKeys");

		assertEquals(1, asked.size());
		assertEquals("No key was copied", EventThread.textOf(panel, "lblCopyResult"));
		assertEquals("no passphrase was given", EventThread.textOf(panel, "txtCopyDetails"));
		assertTrue(EventThread.isEnabled(panel, "btnCopyKeys"));
	}

	@Test
	@DisplayName("the button is off while the keys are copied, and a failure is shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		CopyPassphrases passphrases = new CopyPassphrases(home.passphrase(), home.passphrase());
		KeyCopyPanel panel = window((request, passphrase, copyPassphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, passphrases);
		readTheKeys(panel);
		EventThread.type(panel, "txtFirstCopy", directory.resolve("copy.asc").toString());

		EventThread.press(panel, "btnCopyKeys");
		assertEquals("Copying the keys and trying the copy, this takes a few seconds",
			EventThread.textOf(panel, "lblCopyResult"));
		assertFalse(EventThread.isEnabled(panel, "btnCopyKeys"));
		looked.countDown();
		EventThread.awaitEnabled(panel, "btnCopyKeys");

		assertEquals("No key was copied", EventThread.textOf(panel, "lblCopyResult"));
		assertEquals("the process could not be started",
			EventThread.textOf(panel, "txtCopyDetails"));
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

	private static void copyAndWait(final KeyCopyPanel panel) throws Exception
	{
		EventThread.press(panel, "btnCopyKeys");
		EventThread.awaitEnabled(panel, "btnCopyKeys");
	}

	/** The fingerprints of the keys whose secret part gpg has after importing a copy */
	private Set<String> importedByGpg(final Path copy, final String name) throws IOException
	{
		try (ThrowawayGnuPgHome another = ThrowawayGnuPgHome.create(directory.resolve(name)))
		{
			another.importKeys(Files.readAllBytes(copy));
			return another.listKeys().stream().filter(ListedKey::secretHere)
				.map(ListedKey::fingerprint).collect(Collectors.toSet());
		}
	}

	@Test
	@DisplayName("the hardened process copies the whole key onto both media, the copy is tried, "
		+ "gpg takes it, and the file it was read from stays as it is")
	void copyingForTheOfflineMedia_writesWhatGpgTakes() throws Exception
	{
		byte[] before = Files.readAllBytes(secretKeyFile);
		Path first = Files.createDirectory(directory.resolve("first")).resolve("copy.asc");
		Path second = Files.createDirectory(directory.resolve("second")).resolve("copy.asc");
		CopyPassphrases passphrases = new CopyPassphrases(home.passphrase(), home.passphrase());
		KeyCopyPanel panel = windowOfTheApplication(passphrases);
		readTheKeys(panel);
		EventThread.type(panel, "txtFirstCopy", first.toString());
		EventThread.type(panel, "txtSecondCopy", second.toString());

		copyAndWait(panel);

		String details = EventThread.textOf(panel, "txtCopyDetails");
		assertEquals("Copied into " + first + ", " + second,
			EventThread.textOf(panel, "lblCopyResult"), details);
		assertTrue(panel.getModelObject().getReport().done());
		for (String key : List.of(release, subkey))
		{
			assertTrue(
				details.contains(
					KeyRows.grouped(key) + " signed a probe with the passphrase of the copy"),
				details);
		}
		assertTrue(
			details.contains(
				"gpg took the copy into an empty keyring, with the secret part of 2 key(s)"),
			details);
		assertArrayEquals(Files.readAllBytes(first), Files.readAllBytes(second));
		assertArrayEquals(before, Files.readAllBytes(secretKeyFile));
		assertEquals(Set.of(release, subkey), importedByGpg(second, "another"));
		assertArrayEquals(new char[passphrases.opening().length], passphrases.opening());
		assertArrayEquals(new char[passphrases.ofTheCopy().length], passphrases.ofTheCopy());
	}

	@Test
	@DisplayName("the copy for a build server holds the subkey alone, under a passphrase of its "
		+ "own, in the folder of the steps")
	void copyingForABuildServer_leavesThePrimaryKeyOut() throws Exception
	{
		String ownPassphrase = "throwaway-" + UUID.randomUUID();
		KeyCopyPanel panel = windowOfTheApplication(
			new CopyPassphrases(home.passphrase(), ownPassphrase.toCharArray()));
		readTheKeys(panel);
		choose(panel, CopyPurpose.BUILD_SERVER);

		copyAndWait(panel);

		Path copy = userHome.resolve("release-key-ci").resolve("ci-subkey.asc");
		String details = EventThread.textOf(panel, "txtCopyDetails");
		assertEquals("Copied into " + copy, EventThread.textOf(panel, "lblCopyResult"), details);
		assertTrue(
			details.contains(
				KeyRows.grouped(subkey) + " signed a probe with the passphrase of the copy"),
			details);
		assertFalse(details.contains(KeyRows.grouped(release) + " signed"), details);
		assertEquals(Set.of(subkey), importedByGpg(copy, "build-server"));
		assertEquals(List.of(false, true), SecretKeysInFile.in(copy.toString(), gnuPgHome).keys()
			.stream().map(SecretKeyInFile::secretHere).toList(), "the primary key is a stub");
	}

	@Test
	@DisplayName("a copy for this computer takes the subkey without the primary key, gpg signs with "
		+ "its own passphrase, and a home that has the key keeps the old one")
	void thisComputer_signsWithItsOwnPassphrase() throws Exception
	{
		Path signed = Files.writeString(userHome.resolve("notes.txt"), "what is signed");
		Path signature = userHome.resolve("notes.txt.asc");
		try (ThrowawayGnuPgHome daily = ThrowawayGnuPgHome.create(homes.resolve("daily")))
		{
			KeyCopyPanel panel = windowOfTheApplication(
				new CopyPassphrases(home.passphrase(), daily.passphrase()));
			readTheKeys(panel);
			choose(panel, CopyPurpose.THIS_COMPUTER);

			copyAndWait(panel);

			Path copy = userHome.resolve("release-key-step9").resolve("daily-subkeys.asc");
			assertEquals("Copied into " + copy, EventThread.textOf(panel, "lblCopyResult"),
				EventThread.textOf(panel, "txtCopyDetails"));
			daily.importKeys(Files.readAllBytes(copy));
			assertEquals(List.of(subkey),
				daily.listKeys().stream().filter(ThrowawayGnuPgHome.ListedKey::secretHere)
					.map(ThrowawayGnuPgHome.ListedKey::fingerprint).toList());
			daily.detachSign(subkey, signed, signature);
			daily.verify(signature, signed);

			home.importKeys(Files.readAllBytes(copy));
			Path another = userHome.resolve("notes.txt.another.asc");
			home.detachSign(subkey, signed, another);
			home.verify(another, signed);
		}
	}

	@Test
	@DisplayName("a copy made from an older one names the day the expiry was extended to since, and its "
		+ "subkey, which the older one calls expired, signs the probe")
	void anExpiryExtendedSince_isInTheCopy() throws Exception
	{
		try (ThrowawayGnuPgHome used = ThrowawayGnuPgHome.create(homes.resolve("extended")))
		{
			String key = used.generate("Used Test <used@example.org>", "ed25519", "sign,cert", "0");
			used.addSubkey(key, "ed25519", "sign", "seconds=1");
			String extended = used.listKeys().getLast().fingerprint();
			Path olderCopy = used.writeMedium(key, directory.resolve("older"))
				.resolve(key.substring(key.length() - 16) + "-secret.asc");
			used.setExpiryOfSubkey(key, extended, "3y");
			Instant newDay = used.listKeys().getLast().expires();
			Thread.sleep(2000);
			gnuPgHome = used.directory();
			KeyCopyPanel panel = windowOfTheApplication(
				new CopyPassphrases(used.passphrase(), used.passphrase()));
			readTheKeys(panel, olderCopy);
			Path copy = directory.resolve("copy.asc");
			EventThread.type(panel, "txtFirstCopy", copy.toString());

			copyAndWait(panel);

			String details = EventThread.textOf(panel, "txtCopyDetails");
			assertEquals("Copied into " + copy, EventThread.textOf(panel, "lblCopyResult"),
				details);
			assertTrue(
				details.contains(
					KeyRows.grouped(extended) + " signed a probe with the passphrase of the copy"),
				details);
			assertEquals(newDay, SecretKeysInFile.in(copy.toString(), userHome.resolve(".gnupg"))
				.keys().getLast().expires());
			try (ThrowawayGnuPgHome another = ThrowawayGnuPgHome
				.create(directory.resolve("restored")))
			{
				another.importKeys(Files.readAllBytes(copy));
				assertEquals(newDay, another.listKeys().getLast().expires(), "as gpg reads it");
			}
		}
	}
}
