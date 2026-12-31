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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.openpgp.OpenPgpSignatures;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * End-to-end test of the release key plugin (#644): with a vault open, the status view reads a
 * GnuPG home that gpg wrote - a primary key taken offline and a signing subkey that stayed - and
 * shows what gpg would say about it, without writing a byte into that home. The offline media view
 * (#642, stage 1b) reads the folder of a medium gpg wrote the copies of that key to, and names the
 * working folder the release-key steps left in the home. The signing window (#1447) signs a file
 * with the subkey, and gpg accepts the signature. The window for a new signing subkey (#642, stage
 * 2) makes one on that medium with the primary key there, and gpg takes it and signs with it. The
 * window that copies keys writes the whole key onto two media and the subkey alone for a build
 * server, and gpg takes both. The window that revokes a subkey revokes one another has taken the
 * place of, or one somebody else may have, and gpg reads the revocation with its reason. The window
 * that extends an expiry gives a subkey a later day, and gpg reads it. The window that publishes
 * sends the public key to two key servers of the test's own, and gpg takes it from there. The
 * window that makes a revocation certificate writes one, and gpg revokes the key with it. A copy
 * made after an expiry was extended names the new day, though the file it is made from does not.
 * And one window lists the steps in their order and opens the window of the chosen one. While a key
 * of the release key is about to expire, a strip in the main window says so (stage 3).
 */
class ReleaseKeyPluginUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/** The mail address in the user ID of the throwaway key */
	private static final String MAIL_ADDRESS = "release@example.org";

	/** The next step of a copy for this computer */
	private static final String IMPORT_IT = "gpg does not know the copy yet: import the file, then delete it";

	@Test
	void showsTheStateOfAKeyThatGpgWrote() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			takeThePrimaryKeyOffline(key);
			Map<String, String> before = contentOf(home);

			File databaseFile = new File(tempHome, "release-key-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();
			application.openPluginTool("Key Status", "Release Key Status");

			GuiActionRunner.execute(() -> {
				frame.textBox("txtGnuPgHome").target().setText(home.toString());
				frame.textBox("txtReleaseKey").target().setText("");
			});
			robot.waitForIdle();
			GuiActionRunner.execute(() -> frame.button("btnRead").target().doClick());
			robot.waitForIdle();

			String result = label(frame, "lblResult");
			assertEquals(2, rowCount(frame, "tblKeys"),
				"the primary key and its subkey: " + result);
			assertEquals("primary", cell(frame, "tblKeys", 0, 0));
			assertEquals("offline", cell(frame, "tblKeys", 0, 6),
				"the primary key's secret part left");
			assertEquals("valid", cell(frame, "tblKeys", 0, 7),
				"gpg wrote a revocation certificate for it");
			assertEquals("subkey", cell(frame, "tblKeys", 1, 0));
			assertEquals("[S]", cell(frame, "tblKeys", 1, 2));
			assertEquals("here", cell(frame, "tblKeys", 1, 6), "the signing subkey stayed");
			assertTrue(result.contains("1 certificate"), result);
			assertEquals(before, contentOf(home), "the view wrote nothing into the GnuPG home");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void showsWhatAnOfflineMediumHolds() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		try
		{
			Path medium = mediumWrittenByGpg(key);
			Path workingFolder = Files
				.createDirectories(tempHome.toPath().resolve("release-key-ci"));
			Map<String, String> before = contentOf(medium);

			File databaseFile = new File(tempHome, "offline-media-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();
			application.openPluginTool("Offline Media", "Release Key Offline Media");

			assertEquals("No medium read yet: name the folder of a mounted offline medium",
				label(frame, "lblMediumResult"), "nothing is read before a folder is named");
			GuiActionRunner.execute(
				() -> frame.textBox("txtMediumFolder").target().setText(medium.toString()));
			robot.waitForIdle();
			GuiActionRunner.execute(() -> frame.button("btnReadMedium").target().doClick());
			robot.waitForIdle();

			String result = label(frame, "lblMediumResult");
			assertEquals(1, rowCount(frame, "tblMediumKeys"),
				"the one key on the medium: " + result);
			assertEquals(key.fingerprint().substring(key.fingerprint().length() - 16),
				cell(frame, "tblMediumKeys", 0, 0));
			assertEquals("primary key", cell(frame, "tblMediumKeys", 0, 2),
				"exported before the primary key left, so the copy holds its secret part");
			assertEquals("present", cell(frame, "tblMediumKeys", 0, 3));
			assertEquals("valid", cell(frame, "tblMediumKeys", 0, 4),
				"the revocation certificate gpg wrote verifies against the key");
			assertEquals("never", cell(frame, "tblMediumKeys", 0, 5));
			assertEquals("1 key(s) in " + medium + ", owner trust present", result);
			assertEquals("Still on this machine, for step 9 of the release-key steps to remove: "
				+ workingFolder, label(frame, "lblWorkingCopies"));
			assertEquals(before, contentOf(medium), "the view wrote nothing onto the medium");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", key.home().toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void signsAFileThatGpgAccepts() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			takeThePrimaryKeyOffline(key);
			Path file = Files.writeString(tempHome.toPath().resolve("notes.txt"),
				"what is signed\n");
			Path signature = file.resolveSibling("notes.txt.asc");
			Map<String, String> before = contentOf(home);

			File databaseFile = new File(tempHome, "sign-a-file-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();
			application.openPluginTool("Sign a file...", "Sign a File");
			GuiActionRunner.execute(() -> {
				frame.textBox("txtSigningHome").target().setText(home.toString());
				frame.button("btnReadSigningKeys").target().doClick();
				frame.textBox("txtFileToSign").target().setText(file.toString());
			});
			robot.waitForIdle();
			assertEquals("1 signing key(s) in " + home, label(frame, "lblSigningKeys"),
				"the subkey, the primary key is offline");
			assertEquals(signature.toString(), frame.textBox("txtSignatureTarget").text());

			SwingUtilities.invokeLater(() -> frame.button("btnSign").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			GuiActionRunner.execute(() -> robot.finder()
				.findByName(question.target(), "txtAskedPassphrase", JTextComponent.class, false)
				.setText(new String(key.passphrase(), StandardCharsets.UTF_8).strip()));
			question.buttonWithText("Sign").click();
			awaitTheAnswer(frame, "lblSigningResult", "Signing", "btnSign");

			assertEquals("Signed, and the signature is valid: " + signature,
				label(frame, "lblSigningResult"), frame.textBox("txtSigningDetails").text());
			assertEquals(before, contentOf(home), "signing wrote nothing into the GnuPG home");
			gpg(home, null, "--verify", signature.toString(), file.toString());

			String written = Files.readString(signature);
			SwingUtilities.invokeLater(() -> frame.button("btnSign").target().doClick());
			JOptionPaneFixture replace = awaitOptionPane();
			replace.requireTitle("Replace the existing file?");
			replace.noButton().click();
			awaitTheLabel(frame, "Not signed");
			assertEquals("the signature that was there is kept",
				frame.textBox("txtSigningDetails").text());
			assertEquals(written, Files.readString(signature));
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void makesASigningSubkeyThatGpgSignsWith() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			Path medium = mediumWrittenByGpg(key);
			takeThePrimaryKeyOffline(key);
			Path primaryKeyFile = medium.resolve(
				key.fingerprint().substring(key.fingerprint().length() - 16) + "-secret.asc");
			Path subkeyFile = medium.resolve("release-key-signing-secret.asc");
			Map<String, String> homeBefore = contentOf(home);
			Map<String, String> mediumBefore = contentOf(medium);

			File databaseFile = new File(tempHome, "new-subkey-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();
			application.openPluginTool("New signing subkey...", "New Signing Subkey");
			GuiActionRunner.execute(() -> {
				frame.textBox("txtSubkeyHome").target().setText(home.toString());
				frame.button("btnReadPrimaryKeys").target().doClick();
				frame.textBox("txtPrimaryKeyFile").target().setText(primaryKeyFile.toString());
			});
			robot.waitForIdle();
			assertEquals("1 primary key(s) in " + home, label(frame, "lblPrimaryKeys"));
			assertEquals(subkeyFile.toString(), frame.textBox("txtSubkeyFile").text(),
				"proposed beside the primary key, on the medium");

			SwingUtilities.invokeLater(() -> frame.button("btnMakeSubkey").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			GuiActionRunner.execute(() -> robot.finder()
				.findByName(question.target(), "txtAskedPassphrase", JTextComponent.class, false)
				.setText(new String(key.passphrase(), StandardCharsets.UTF_8).strip()));
			question.buttonWithText("Make the Subkey").click();
			awaitTheAnswer(frame, "lblSubkeyResult", "Making", "btnMakeSubkey");

			String details = frame.textBox("txtSubkeyDetails").text();
			assertEquals("The new signing subkey is in " + subkeyFile,
				label(frame, "lblSubkeyResult"), details);
			assertEquals(homeBefore, contentOf(home), "nothing was written into the GnuPG home");
			Map<String, String> mediumAfter = contentOf(medium);
			assertFalse(mediumBefore.equals(mediumAfter), "the new file is on the medium");
			mediumAfter.keySet().retainAll(mediumBefore.keySet());
			assertEquals(mediumBefore, mediumAfter, "the copies on the medium stay as they are");

			Matcher subkey = Pattern.compile("[0-9A-F]{40}").matcher(details);
			assertTrue(subkey.find(), details);
			gpg(home, null, "--import", subkeyFile.toString());
			Path file = Files.writeString(tempHome.toPath().resolve("notes.txt"),
				"what is signed\n");
			gpg(home, key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--local-user", subkey.group() + "!", "--armor", "--detach-sign", file.toString());
			gpg(home, null, "--verify", file + ".asc", file.toString());
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void copiesTheKeyOntoTwoMediaThatGpgTakes() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path another = emptyGnuPgHome("another-computer");
		try
		{
			Path medium = mediumWrittenByGpg(key);
			Map<String, String> mediumBefore = contentOf(medium);
			Path first = Files.createDirectories(tempHome.toPath().resolve("first-medium"))
				.resolve("release-key-secret.asc");
			Path second = Files.createDirectories(tempHome.toPath().resolve("second-medium"))
				.resolve("release-key-secret.asc");
			FrameFixture frame = copyingWindowWithTheKeysOf(key, medium);
			assertEquals(2, rowCount(frame, "tblKeysInFile"), "the primary key and its subkey");
			assertEquals("true", cell(frame, "tblKeysInFile", 0, 0));
			assertEquals("true", cell(frame, "tblKeysInFile", 1, 0));
			GuiActionRunner.execute(() -> {
				frame.textBox("txtFirstCopy").target().setText(first.toString());
				frame.textBox("txtSecondCopy").target().setText(second.toString());
			});

			SwingUtilities.invokeLater(() -> frame.button("btnCopyKeys").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Passphrases of the copy");
			typeInto(question, "txtOpeningPassphrase", key.typedPassphrase());
			question.buttonWithText("Copy the Keys").click();
			awaitTheAnswer(frame, "lblCopyResult", "Copying", "btnCopyKeys");

			assertEquals("Copied into " + first + ", " + second, label(frame, "lblCopyResult"),
				frame.textBox("txtCopyDetails").text());
			assertEquals(Files.readString(first), Files.readString(second));
			assertEquals(mediumBefore, contentOf(medium), "the file it was read from stays");
			gpg(another, null, "--import", second.toString());
			assertEquals(List.of("sec:+", "ssb:+"), secretPartsIn(another));
		}
		finally
		{
			run(null, "gpgconf", "--homedir", another.toString(), "--kill", "gpg-agent");
			run(null, "gpgconf", "--homedir", key.home().toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void copiesWhatTheGnuPgHomeSaysOfTheKeysSince() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		Path another = emptyGnuPgHome("another-computer");
		try
		{
			Path medium = mediumWrittenByGpg(key);
			String oldExpiry = expiryOfTheSubkeyIn(home);
			gpg(home, key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--quick-set-expire", key.fingerprint(), "3y",
				subkeysIn(home).keySet().iterator().next());
			String newExpiry = expiryOfTheSubkeyIn(home);
			assertFalse(oldExpiry.equals(newExpiry), "gpg extended the expiry");
			Map<String, String> settings = Map.of("gnupg.home", home.toString());
			PluginSettingsStore.save(PluginSettingsStore.configurationDirectory(),
				"release-key-plugin", settings, settings);
			Path copy = Files.createDirectories(tempHome.toPath().resolve("new-medium"))
				.resolve("release-key-secret.asc");
			FrameFixture frame = copyingWindowWithTheKeysOf(key, medium,
				"2 key(s) in the file, 2 with the secret part. Use and expiry are as " + home
					+ " has them now");
			assertEquals(LocalDate
				.ofInstant(Instant.ofEpochSecond(Long.parseLong(newExpiry)), ZoneOffset.UTC)
				.toString(), cell(frame, "tblKeysInFile", 1, 4));
			GuiActionRunner
				.execute(() -> frame.textBox("txtFirstCopy").target().setText(copy.toString()));

			SwingUtilities.invokeLater(() -> frame.button("btnCopyKeys").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			typeInto(question, "txtOpeningPassphrase", key.typedPassphrase());
			question.buttonWithText("Copy the Keys").click();
			awaitTheAnswer(frame, "lblCopyResult", "Copying", "btnCopyKeys");

			assertEquals("Copied into " + copy, label(frame, "lblCopyResult"),
				frame.textBox("txtCopyDetails").text());
			gpg(another, null, "--import", copy.toString());
			assertEquals(newExpiry, expiryOfTheSubkeyIn(another), "the copy names the new day");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", another.toString(), "--kill", "gpg-agent");
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void leadsThroughTheStepsAndOpensTheWindowOfOne() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			Map<String, String> settings = Map.of("gnupg.home", home.toString());
			PluginSettingsStore.save(PluginSettingsStore.configurationDirectory(),
				"release-key-plugin", settings, settings);
			File databaseFile = new File(tempHome, "steps-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();

			application.openPluginTool("The steps in their order...", "Release Key Steps");
			String situation = frame.textBox("txtReleaseKey").text();
			assertTrue(situation.contains("1 subkey(s) that sign and are not revoked"), situation);
			assertEquals("Extend the Expiry of a Subkey", cell(frame, "tblSteps", 0, 2));
			GuiActionRunner
				.execute(() -> frame.comboBox("cmbOccasion").target().setSelectedIndex(1));
			assertEquals("Make a revocation certificate, unless you have one",
				label(frame, "lblStepResult"));
			GuiActionRunner
				.execute(() -> frame.table("tblSteps").target().setRowSelectionInterval(5, 5));
			assertEquals("Copy the new subkey for the build server, if one signs",
				label(frame, "lblStepResult"));
			GuiActionRunner.execute(() -> frame.button("btnOpenStep").target().doClick());
			robot.waitForIdle();

			application.requireInternalFrame("Copy Secret Keys");
			assertTrue(frame.textBox("txtFirstCopy").text().endsWith("ci-subkey.asc"),
				frame.textBox("txtFirstCopy").text());

			GuiActionRunner
				.execute(() -> frame.comboBox("cmbOccasion").target().setSelectedIndex(2));
			assertEquals("Revoke the subkey somebody else has or may have",
				label(frame, "lblStepResult"));
			GuiActionRunner.execute(() -> frame.button("btnOpenStep").target().doClick());
			robot.waitForIdle();

			application.requireInternalFrame("Revoke a Subkey");
			assertEquals(
				"Somebody else has it or may have it: nothing it ever signed counts any more",
				GuiActionRunner.execute(() -> String
					.valueOf(frame.comboBox("cmbRevocationReason").target().getSelectedItem())));
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void letsGpgTakeAFileOnceTheUserReadWhatItHolds() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path another = emptyGnuPgHome("another-computer");
		try
		{
			Path medium = mediumWrittenByGpg(key);
			Map<String, String> mediumBefore = contentOf(medium);
			String subkey = subkeysIn(key.home()).keySet().iterator().next();
			FrameFixture frame = importingWindowWithTheSecretCopyOf(key, medium, another);

			SwingUtilities.invokeLater(() -> frame.button("btnImportFile").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Import a File into GnuPG");
			String shown = String.join("\n", ShownTexts.in(question.target()));
			assertTrue(shown.contains("secret part of the primary key"),
				"the dialog warns of the primary key: " + shown);
			question.buttonWithText("Cancel").click();
			awaitTheAnswer(frame, "lblImportResult", "gpg reads", "btnImportFile");
			assertEquals("Nothing was imported", label(frame, "lblImportResult"));
			assertEquals(Map.of(), contentOf(another), "gpg did not touch the home");

			SwingUtilities.invokeLater(() -> frame.button("btnImportFile").target().doClick());
			awaitOptionPane().buttonWithText("Import the File").click();
			awaitTheAnswer(frame, "lblImportResult", "gpg reads", "btnImportFile");

			String details = frame.textBox("txtImportDetails").text();
			assertEquals("gpg took the file into " + another, label(frame, "lblImportResult"),
				details);
			assertEquals(List.of("new, with its secret part", "new, with its secret part"),
				details.lines().map(line -> line.substring(line.indexOf("]: ") + 3)).toList(),
				details);
			assertEquals(List.of("sec:+", "ssb:+"), secretPartsIn(another));
			assertEquals(List.of(subkey), List.copyOf(subkeysIn(another).keySet()));
			assertEquals(mediumBefore, contentOf(medium), "the file it was read from stays");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", another.toString(), "--kill", "gpg-agent");
			run(null, "gpgconf", "--homedir", key.home().toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void copiesTheSubkeyAloneForABuildServer() throws Exception
	{
		String details = copiesTheSubkeyWithoutThePrimaryKey(1,
			Path.of("release-key-ci", "ci-subkey.asc"));

		assertFalse(details.contains(IMPORT_IT), details);
	}

	@Test
	void copiesTheSubkeysForThisComputer() throws Exception
	{
		String details = copiesTheSubkeyWithoutThePrimaryKey(2,
			Path.of("release-key-step9", "daily-subkeys.asc"));

		assertTrue(details.lines().anyMatch(IMPORT_IT::equals), details);
	}

	/** Copies for a purpose, lets a gpg that never had the key sign with it, returns the details */
	private String copiesTheSubkeyWithoutThePrimaryKey(final int purpose, final Path proposed)
		throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path takesTheCopy = emptyGnuPgHome("takes-the-copy");
		String ownPassphrase = TestPasswords.throwaway();
		try
		{
			Path medium = mediumWrittenByGpg(key);
			Path copy = tempHome.toPath().resolve(proposed);
			FrameFixture frame = copyingWindowWithTheKeysOf(key, medium);
			GuiActionRunner
				.execute(() -> frame.comboBox("cmbCopyPurpose").target().setSelectedIndex(purpose));
			robot.waitForIdle();
			assertEquals(copy.toString(), frame.textBox("txtFirstCopy").text(),
				"proposed in the folder of the release-key steps");
			assertEquals("false", cell(frame, "tblKeysInFile", 0, 0), "not the primary key");
			assertEquals("true", cell(frame, "tblKeysInFile", 1, 0));

			SwingUtilities.invokeLater(() -> frame.button("btnCopyKeys").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Passphrases of the copy");
			typeInto(question, "txtOpeningPassphrase", key.typedPassphrase());
			typeInto(question, "txtCopyPassphrase", ownPassphrase);
			typeInto(question, "txtRepeatedPassphrase", ownPassphrase);
			question.buttonWithText("Copy the Keys").click();
			awaitTheAnswer(frame, "lblCopyResult", "Copying", "btnCopyKeys");

			String details = frame.textBox("txtCopyDetails").text();
			assertEquals("Copied into " + copy, label(frame, "lblCopyResult"), details);
			gpg(takesTheCopy, null, "--import", copy.toString());
			assertEquals(List.of("sec:#", "ssb:+"), secretPartsIn(takesTheCopy),
				"the primary key is not in the copy");
			Path file = Files.writeString(tempHome.toPath().resolve("notes.txt"),
				"what is signed\n");
			gpg(takesTheCopy, (ownPassphrase + "\n").getBytes(StandardCharsets.UTF_8),
				"--pinentry-mode", "loopback", "--passphrase-fd", "0", "--armor", "--detach-sign",
				file.toString());
			gpg(takesTheCopy, null, "--verify", file + ".asc", file.toString());
			return details;
		}
		finally
		{
			run(null, "gpgconf", "--homedir", takesTheCopy.toString(), "--kill", "gpg-agent");
			run(null, "gpgconf", "--homedir", key.home().toString(), "--kill", "gpg-agent");
		}
	}

	@Test
	void extendsTheExpiryOfASubkeyAndGpgReadsTheNewDay() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			String subkey = subkeysIn(home).keySet().iterator().next();
			Path medium = mediumWrittenByGpg(key);
			takeThePrimaryKeyOffline(key);
			Path extendedFile = medium.resolve("release-key-extended-public.asc");
			String oldExpiry = expiryOfTheSubkeyIn(home);
			LocalDate newDay = LocalDate.now(ZoneOffset.UTC).plusYears(3);
			Map<String, String> homeBefore = contentOf(home);
			Map<String, String> mediumBefore = contentOf(medium);

			FrameFixture frame = windowWithThePrimaryKeyOf(key, medium,
				"Extend the expiry of a subkey...", "Extend the Expiry of a Subkey");
			assertEquals("1 subkey(s) that expire and are not revoked",
				label(frame, "lblExtendedSubkeys"));
			assertEquals(0,
				GuiActionRunner
					.execute(() -> frame.comboBox("cmbExtendedSubkey").target().getSelectedIndex()),
				"the only subkey there is comes chosen");
			assertEquals(extendedFile.toString(), frame.textBox("txtExtendedFile").text(),
				"proposed beside the primary key, on the medium");
			GuiActionRunner
				.execute(() -> frame.textBox("txtNewExpiry").target().setText(newDay.toString()));

			SwingUtilities.invokeLater(() -> frame.button("btnExtendSubkey").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			typeInto(question, "txtAskedPassphrase", key.typedPassphrase());
			question.buttonWithText("Extend the Expiry").click();
			awaitTheAnswer(frame, "lblExtensionResult", "Extending", "btnExtendSubkey");

			String details = frame.textBox("txtExtensionDetails").text();
			assertEquals("The public key with the new expiry is in " + extendedFile,
				label(frame, "lblExtensionResult"), details);
			assertTrue(details.contains(subkey), details);
			assertEquals(homeBefore, contentOf(home), "nothing was written into the GnuPG home");
			Map<String, String> mediumAfter = contentOf(medium);
			mediumAfter.keySet().retainAll(mediumBefore.keySet());
			assertEquals(mediumBefore, mediumAfter, "the copies on the medium stay as they are");

			assertEquals(oldExpiry, expiryOfTheSubkeyIn(home));
			gpg(home, null, "--import", extendedFile.toString());
			assertEquals(
				Long.toString(newDay.atStartOfDay(ZoneOffset.UTC).toInstant().getEpochSecond()),
				expiryOfTheSubkeyIn(home), "gpg reads the new day");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	/** When the first subkey of a home expires, as gpg lists it: in seconds since 1970 */
	private String expiryOfTheSubkeyIn(final Path home) throws IOException
	{
		return gpg(home, null, "--with-colons", "--list-keys").lines()
			.filter(line -> line.startsWith("sub:")).findFirst().orElseThrow().split(":", -1)[6];
	}

	@Test
	void revokesAReplacedSubkeyAndGpgReadsTheRevocation() throws Exception
	{
		revokesOneOfTwoSubkeys(new Revoking("It was replaced: what it signed before still counts",
			"2 subkey(s) that sign and are not revoked", ",01", true));
	}

	@Test
	void revokesASubkeySomebodyElseMayHaveAndNothingItSignedCounts() throws Exception
	{
		revokesOneOfTwoSubkeys(new Revoking(
			"Somebody else has it or may have it: nothing it ever signed counts any more",
			"2 subkey(s) that sign and whose signatures still count", ",02", false));
	}

	/**
	 * What the window is told and what has to come of it
	 *
	 * @param reason
	 *            the reason as the window offers it
	 * @param offered
	 *            what the window says of the subkeys it offers for that reason
	 * @param reasonGpgReads
	 *            the end of the field in which gpg lists the class and the reason of a revocation
	 * @param signatureCounts
	 *            whether a file the subkey signed before is still validly signed afterwards
	 */
	private record Revoking(String reason, String offered, String reasonGpgReads,
		boolean signatureCounts) {
	}

	/**
	 * Revokes the first of two signing subkeys in the window, with the primary key on a medium, and
	 * lets gpg read what came of it: the revocation with its reason, and what the subkey signed
	 * before
	 */
	private void revokesOneOfTwoSubkeys(final Revoking revoking) throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			String subkey = subkeysIn(home).keySet().iterator().next();
			gpg(home, key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--quick-add-key", key.fingerprint(), "ed25519", "sign", "1y");
			Path release = Files.writeString(tempHome.toPath().resolve("release.txt"),
				"what was released\n");
			Path signature = release.resolveSibling("release.txt.asc");
			gpg(home, key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--local-user", subkey + "!", "--armor", "--output", signature.toString(),
				"--detach-sign", release.toString());
			Path medium = mediumWrittenByGpg(key);
			takeThePrimaryKeyOffline(key);
			Path revokedFile = medium.resolve("release-key-revoked-public.asc");
			Map<String, String> homeBefore = contentOf(home);
			Map<String, String> mediumBefore = contentOf(medium);
			assertEquals(List.of("u", "u"), List.copyOf(subkeysIn(home).values()));

			FrameFixture frame = windowWithThePrimaryKeyOf(key, medium, "Revoke a subkey...",
				"Revoke a Subkey");
			chooseTheReason(frame, revoking.reason());
			assertEquals(revoking.offered(), label(frame, "lblRevokedSubkeys"));
			assertEquals(revokedFile.toString(), frame.textBox("txtRevokedFile").text(),
				"proposed beside the primary key, on the medium");
			assertEquals(-1,
				GuiActionRunner
					.execute(() -> frame.comboBox("cmbRevokedSubkey").target().getSelectedIndex()),
				"nobody chooses for the user which subkey is revoked");
			GuiActionRunner
				.execute(() -> frame.comboBox("cmbRevokedSubkey").target().setSelectedIndex(0));

			SwingUtilities.invokeLater(() -> frame.button("btnRevokeSubkey").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			typeInto(question, "txtAskedPassphrase", key.typedPassphrase());
			question.buttonWithText("Revoke the Subkey").click();
			awaitTheAnswer(frame, "lblRevocationResult", "Revoking", "btnRevokeSubkey");

			String details = frame.textBox("txtRevocationDetails").text();
			assertEquals("The public key with the revocation is in " + revokedFile,
				label(frame, "lblRevocationResult"), details);
			assertTrue(details.contains(subkey), details);
			assertEquals(homeBefore, contentOf(home), "nothing was written into the GnuPG home");
			Map<String, String> mediumAfter = contentOf(medium);
			mediumAfter.keySet().retainAll(mediumBefore.keySet());
			assertEquals(mediumBefore, mediumAfter, "the copies on the medium stay as they are");

			gpg(home, null, "--import", revokedFile.toString());
			Map<String, String> imported = subkeysIn(home);
			assertEquals("r", imported.remove(subkey), "gpg reads the revocation");
			assertEquals(List.of("u"), List.copyOf(imported.values()), "and that of no other key");
			String revocation = revocationIn(home);
			assertTrue(revocation.endsWith(revoking.reasonGpgReads()), revocation);
			assertEquals(revoking.signatureCounts(),
				OpenPgpSignatures.verifyDetached(release, signature, revokedFile).valid(),
				"whether what the subkey signed before still counts");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	/** Chooses what happened to the subkey, by the text the window offers it with */
	private void chooseTheReason(final FrameFixture frame, final String reason)
	{
		GuiActionRunner.execute(() -> {
			JComboBox<?> reasons = frame.comboBox("cmbRevocationReason").target();
			int chosen = IntStream.range(0, reasons.getItemCount())
				.filter(index -> reason.equals(String.valueOf(reasons.getItemAt(index))))
				.findFirst().orElseThrow(() -> new AssertionError("not offered: " + reason));
			reasons.setSelectedIndex(chosen);
		});
		robot.waitForIdle();
	}

	/**
	 * The class of the only revocation in a home as gpg lists it, followed by a comma and the
	 * number of its reason
	 */
	private String revocationIn(final Path home) throws IOException
	{
		List<String> revocations = gpg(home, null, "--with-colons", "--list-sigs").lines()
			.filter(line -> line.startsWith("rev:")).map(line -> line.split(":", -1)[10]).toList();
		assertEquals(1, revocations.size(), "the revocations gpg lists: " + revocations);
		return revocations.getFirst();
	}

	@Test
	void makesARevocationCertificateGpgRevokesTheKeyWith() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			Path medium = mediumWrittenByGpg(key);
			takeThePrimaryKeyOffline(key);
			Path certificateFile = Files.createDirectory(tempHome.toPath().resolve("third-place"))
				.resolve("release-key-revoke.asc");
			Map<String, String> homeBefore = contentOf(home);
			Map<String, String> mediumBefore = contentOf(medium);

			FrameFixture frame = windowWithThePrimaryKeyOf(key, medium,
				"Make a revocation certificate...", "Make a Revocation Certificate");
			assertEquals("", frame.textBox("txtCertificateFile").text(),
				"no file is proposed beside the primary key");
			GuiActionRunner.execute(() -> frame.textBox("txtCertificateFile").target()
				.setText(certificateFile.toString()));

			SwingUtilities.invokeLater(() -> frame.button("btnMakeCertificate").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			typeInto(question, "txtAskedPassphrase", key.typedPassphrase());
			question.buttonWithText("Make the Certificate").click();
			awaitTheAnswer(frame, "lblCertificateResult", "Making", "btnMakeCertificate");

			String details = frame.textBox("txtCertificateDetails").text();
			assertEquals("The revocation certificate is in " + certificateFile,
				label(frame, "lblCertificateResult"), details);
			assertTrue(details.contains(key.fingerprint()), details);
			assertEquals(homeBefore, contentOf(home), "nothing was written into the GnuPG home");
			assertEquals(mediumBefore, contentOf(medium), "the medium stays as it is");
			assertFalse(isRevoked(home), "the certificate alone revokes nothing");

			Path withoutTheColon = certificateFile.resolveSibling("without-the-colon.asc");
			Files.writeString(withoutTheColon,
				Files.readString(certificateFile).replace(":-----BEGIN", "-----BEGIN"));
			gpg(home, null, "--import", withoutTheColon.toString());
			assertTrue(isRevoked(home), "gpg takes the certificate");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	/** Whether gpg calls the primary key of a home revoked */
	private boolean isRevoked(final Path home) throws IOException
	{
		return gpg(home, null, "--with-colons", "--list-keys").lines()
			.anyMatch(line -> line.startsWith("pub:r:"));
	}

	@Test
	void publishesThePublicKeyAndSaysWhatTheServersHandOut() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path another = emptyGnuPgHome("somebody-else");
		try (LoopbackKeyServer hkp = LoopbackKeyServer.start(MAIL_ADDRESS);
			LoopbackKeyServer vks = LoopbackKeyServer.start(MAIL_ADDRESS))
		{
			storeTheKeyServers(hkp, vks);
			Map<String, String> homeBefore = contentOf(key.home());
			FrameFixture frame = publishingWindowWithTheKeyOf(key);
			Path file = tempHome.toPath().resolve("release-key-public.asc");
			GuiActionRunner
				.execute(() -> frame.textBox("txtPublicKeyFile").target().setText(file.toString()));

			assertEquals("The public key is in " + file,
				answerOf(frame, "btnWritePublicKey", "Writing"));
			assertEquals("Not every key server hands out the key as it is here",
				answerOf(frame, "btnComparePublicKey", "Asking"));
			assertEquals(hkp.address() + " does not have the key.\n\n" + vks.address()
				+ " does not have the key.", frame.textBox("txtPublishingDetails").text());

			askToPublish(frame).buttonWithText("Cancel").click();
			awaitTheAnswer(frame, "lblPublishingResult", "Not every", "btnPublishPublicKey");
			assertEquals("Nothing was done", label(frame, "lblPublishingResult"));
			assertNull(hkp.published(), "nothing goes out before the user has confirmed it");
			assertNull(vks.published(), "nothing goes out before the user has confirmed it");

			askToPublish(frame).buttonWithText("Publish the Key").click();
			awaitTheAnswer(frame, "lblPublishingResult", "Nothing", "btnPublishPublicKey");
			String details = frame.textBox("txtPublishingDetails").text();
			assertEquals("The key servers took the public key", label(frame, "lblPublishingResult"),
				details);
			assertTrue(details.contains("It sent a mail to " + MAIL_ADDRESS), details);
			assertTrue(details.contains(hkp.address() + " hands out the key as it is here."),
				details);
			assertTrue(details.contains(vks.address() + " hands out the key as it is here."),
				details);
			assertEquals(Files.readString(file), hkp.published());
			assertEquals(hkp.published(), vks.published());
			assertEquals(homeBefore, contentOf(key.home()),
				"nothing was written into the GnuPG home");

			gpg(another, hkp.published().getBytes(StandardCharsets.US_ASCII), "--import");
			assertEquals(subkeysIn(key.home()).keySet(), subkeysIn(another).keySet());

			gpg(key.home(), key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--quick-add-key", key.fingerprint(), "ed25519", "sign", "1y");
			assertEquals("Not every key server hands out the key as it is here",
				answerOf(frame, "btnComparePublicKey", "Asking"));
			assertTrue(frame.textBox("txtPublishingDetails").text().contains(
				"it does not have the subkey"), frame.textBox("txtPublishingDetails").text());
		}
		finally
		{
			run(null, "gpgconf", "--homedir", another.toString(), "--kill", "gpg-agent");
			run(null, "gpgconf", "--homedir", key.home().toString(), "--kill", "gpg-agent");
		}
	}

	/** Names the servers of the test in the settings, so that no other server is asked */
	private static void storeTheKeyServers(final LoopbackKeyServer hkp, final LoopbackKeyServer vks)
		throws IOException
	{
		Map<String, String> servers = Map.of("keyserver.hkp", hkp.address(), "keyserver.vks",
			vks.address());
		PluginSettingsStore.save(PluginSettingsStore.configurationDirectory(), "release-key-plugin",
			servers, servers);
	}

	/** The window that publishes a key, after it read the home */
	private FrameFixture publishingWindowWithTheKeyOf(final ThrowawayKey key) throws Exception
	{
		File databaseFile = new File(tempHome, "publish-a-key-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool("Publish the public key...", "Publish the Public Key");
		GuiActionRunner.execute(() -> {
			frame.textBox("txtSubkeyHome").target().setText(key.home().toString());
			frame.button("btnReadPrimaryKeys").target().doClick();
		});
		robot.waitForIdle();
		assertEquals("1 primary key(s) in " + key.home(), label(frame, "lblPrimaryKeys"));
		return frame;
	}

	/** Presses a button of the publishing window that asks nothing, and waits for its answer */
	private String answerOf(final FrameFixture frame, final String button, final String goingOn)
	{
		GuiActionRunner.execute(() -> frame.button(button).target().doClick());
		awaitTheAnswer(frame, "lblPublishingResult", goingOn, button);
		return label(frame, "lblPublishingResult");
	}

	/** Presses the button that publishes, up to the question it asks first */
	private JOptionPaneFixture askToPublish(final FrameFixture frame)
	{
		SwingUtilities.invokeLater(() -> frame.button("btnPublishPublicKey").target().doClick());
		JOptionPaneFixture question = awaitOptionPane();
		question.requireTitle("Publish the Public Key");
		return question;
	}

	/** A window that needs the primary key, after it read the home and was given the key's file */
	private FrameFixture windowWithThePrimaryKeyOf(final ThrowawayKey key, final Path medium,
		final String menuItem, final String title) throws Exception
	{
		File databaseFile = new File(tempHome, "primary-key-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool(menuItem, title);
		Path primaryKeyFile = medium
			.resolve(key.fingerprint().substring(key.fingerprint().length() - 16) + "-secret.asc");
		GuiActionRunner.execute(() -> {
			frame.textBox("txtSubkeyHome").target().setText(key.home().toString());
			frame.button("btnReadPrimaryKeys").target().doClick();
			frame.textBox("txtPrimaryKeyFile").target().setText(primaryKeyFile.toString());
		});
		robot.waitForIdle();
		return frame;
	}

	/**
	 * Each subkey gpg lists, in its order, with the validity gpg gives it: u when it counts, r when
	 * it is revoked
	 */
	private Map<String, String> subkeysIn(final Path home) throws IOException
	{
		Map<String, String> subkeys = new LinkedHashMap<>();
		String validity = null;
		for (String line : gpg(home, null, "--with-colons", "--list-keys").lines().toList())
		{
			String[] fields = line.split(":", -1);
			if ("sub".equals(fields[0]))
			{
				validity = fields[1];
			}
			else if ("fpr".equals(fields[0]) && validity != null)
			{
				subkeys.put(fields[9], validity);
			}
		}
		return subkeys;
	}

	/** The window that copies keys, after it read the secret copy on a medium */
	private FrameFixture copyingWindowWithTheKeysOf(final ThrowawayKey key, final Path medium)
		throws Exception
	{
		return copyingWindowWithTheKeysOf(key, medium,
			"2 key(s) in the file, 2 with the secret part");
	}

	private FrameFixture copyingWindowWithTheKeysOf(final ThrowawayKey key, final Path medium,
		final String whatWasRead) throws Exception
	{
		File databaseFile = new File(tempHome, "copy-keys-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool("Copy secret keys...", "Copy Secret Keys");
		Path secretKeyFile = medium
			.resolve(key.fingerprint().substring(key.fingerprint().length() - 16) + "-secret.asc");
		GuiActionRunner.execute(() -> {
			frame.textBox("txtSecretKeyFile").target().setText(secretKeyFile.toString());
			frame.button("btnReadSecretKeys").target().doClick();
		});
		robot.waitForIdle();
		assertEquals(whatWasRead, label(frame, "lblKeysInFile"));
		return frame;
	}

	/** The window that hands a file to gpg, with the secret copy on a medium and a home for it */
	private FrameFixture importingWindowWithTheSecretCopyOf(final ThrowawayKey key,
		final Path medium, final Path home) throws Exception
	{
		File databaseFile = new File(tempHome, "import-keys-database.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool("Import a file into GnuPG...", "Import a File into GnuPG");
		Path secretKeyFile = medium
			.resolve(key.fingerprint().substring(key.fingerprint().length() - 16) + "-secret.asc");
		GuiActionRunner.execute(() -> {
			frame.textBox("txtImportHome").target().setText(home.toString());
			frame.textBox("txtImportFile").target().setText(secretKeyFile.toString());
		});
		robot.waitForIdle();
		return frame;
	}

	private void typeInto(final JOptionPaneFixture question, final String field, final String text)
	{
		GuiActionRunner.execute(() -> robot.finder()
			.findByName(question.target(), field, JTextComponent.class, false).setText(text));
	}

	/** A GnuPG home without a key, for its owner alone as gpg wants it */
	private Path emptyGnuPgHome(final String name) throws IOException
	{
		Path home = Files.createDirectories(tempHome.toPath().resolve(name));
		return Files.setPosixFilePermissions(home, PosixFilePermissions.fromString("rwx------"));
	}

	/**
	 * Each secret key gpg lists with the mark of its secret part: + when it is there, # when not
	 */
	private List<String> secretPartsIn(final Path home) throws IOException
	{
		return gpg(home, null, "--with-colons", "--list-secret-keys").lines()
			.map(line -> line.split(":", -1))
			.filter(fields -> List.of("sec", "ssb").contains(fields[0]))
			.map(fields -> fields[0] + ":" + fields[14]).toList();
	}

	/**
	 * A subkey that expires within the days of the settings is named in the strip at the lower edge
	 * of the main window, not while the workspace is locked, and again after it was unlocked. Its
	 * button opens the window with the state of the key, and the strip goes when it is dismissed
	 */
	@Test
	void saysThatTheReleaseKeyIsAboutToExpire() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			gpg(home, key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--quick-add-key", key.fingerprint(), "ed25519", "sign", "30d");
			String expiring = gpg(home, null, "--with-colons", "--with-subkey-fingerprint",
				"--list-keys").lines().filter(line -> line.startsWith("fpr:")).toList().getLast()
					.split(":", -1)[9];
			Map<String, String> before = contentOf(home);
			Map<String, String> settings = Map.of("gnupg.home", home.toString(), "release.key",
				key.fingerprint());
			PluginSettingsStore.save(new File(tempHome, ".config/mystic-crypt-ui"),
				"release-key-plugin", settings, settings);

			File databaseFile = new File(tempHome, "expiring-key-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();

			awaitTheNotices(frame, true);
			String notice = label(frame, "lblNotice1");
			assertTrue(notice.matches("The release key: the subkey "
				+ expiring.replaceAll("(.{4})(?!$)", "$1 ") + " expires on \\d{4}-\\d{2}-\\d{2}"),
				notice);

			application.lockWorkspace();
			awaitTheNotices(frame, false);
			application.unlockWorkspace(MASTER_PASSWORD);
			awaitTheNotices(frame, true);
			assertEquals(notice, label(frame, "lblNotice1"));

			GuiActionRunner.execute(() -> frame.button("btnNotice1").target().doClick());
			robot.waitForIdle();
			application.requireInternalFrame("Release Key Steps");
			String situation = frame.textBox("txtReleaseKey").text();
			assertTrue(situation.contains(expiring.replaceAll("(.{4})(?!$)", "$1 ")), situation);

			GuiActionRunner.execute(() -> frame.button("btnDismissNotice1").target().doClick());
			awaitTheNotices(frame, false);
			assertEquals(before, contentOf(home), "nothing was written into the GnuPG home");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	/** Waits until the strip with the notices of the plugins is there, or gone */
	private void awaitTheNotices(final FrameFixture frame, final boolean there)
	{
		JPanel strip = robot.finder().findByName(frame.target(), "pnlNotices", JPanel.class, false);
		Pause.pause(new Condition("the notices are " + (there ? "there" : "gone"))
		{
			@Override
			public boolean test()
			{
				return GuiActionRunner.execute(strip::isVisible) == there;
			}
		}, TimeUnit.SECONDS.toMillis(20));
	}

	/**
	 * The workspace locks by itself while the passphrase is typed: the dialog goes with its window,
	 * and nothing is signed
	 */
	@Test
	void lockingTheWorkspaceClosesThePassphraseDialog() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		ThrowawayKey key = gnuPgHomeWithAReleaseKey();
		Path home = key.home();
		try
		{
			takeThePrimaryKeyOffline(key);
			Path file = Files.writeString(tempHome.toPath().resolve("notes.txt"),
				"what is signed\n");

			File databaseFile = new File(tempHome, "lock-while-signing-database.mcrdb");
			createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
			ApplicationSteps application = signInWithExistingDatabase(databaseFile,
				MASTER_PASSWORD);
			FrameFixture frame = application.showMainFrame();
			application.openPluginTool("Sign a file...", "Sign a File");
			GuiActionRunner.execute(() -> {
				frame.textBox("txtSigningHome").target().setText(home.toString());
				frame.button("btnReadSigningKeys").target().doClick();
				frame.textBox("txtFileToSign").target().setText(file.toString());
			});
			robot.waitForIdle();
			SwingUtilities.invokeLater(() -> frame.button("btnSign").target().doClick());
			JOptionPaneFixture question = awaitOptionPane();
			question.requireTitle("Key passphrase");
			JTextComponent field = robot.finder().findByName(question.target(),
				"txtAskedPassphrase", JTextComponent.class, false);
			GuiActionRunner.execute(
				() -> field.setText(new String(key.passphrase(), StandardCharsets.UTF_8).strip()));

			SwingUtilities.invokeLater(
				() -> MysticCryptApplicationFrame.getInstance().asLockableWorkspace().lock());
			Pause.pause(new Condition("the passphrase dialog is gone with its window")
			{
				@Override
				public boolean test()
				{
					return GuiActionRunner.execute(() -> !question.target().isShowing()
						&& field.getDocument().getLength() == 0);
				}
			}, TimeUnit.SECONDS.toMillis(20));

			application.unlockWorkspace(MASTER_PASSWORD);
			assertFalse(Files.exists(file.resolveSibling("notes.txt.asc")), "nothing is signed");
		}
		finally
		{
			run(null, "gpgconf", "--homedir", home.toString(), "--kill", "gpg-agent");
		}
	}

	/**
	 * Waits until the window has its answer: the button is on again and the line no longer says
	 * what is going on. The process that works with the key starts a JVM of its own, hence the long
	 * wait
	 */
	private void awaitTheAnswer(final FrameFixture frame, final String resultLabel,
		final String goingOn, final String button)
	{
		Pause.pause(new Condition("the window has its answer")
		{
			@Override
			public boolean test()
			{
				String result = label(frame, resultLabel);
				return !result.isBlank() && !result.startsWith(goingOn)
					&& GuiActionRunner.execute(() -> frame.button(button).target().isEnabled());
			}
		}, TimeUnit.SECONDS.toMillis(120));
	}

	/** Waits until the result line of the signing window says what is expected */
	private void awaitTheLabel(final FrameFixture frame, final String expected)
	{
		Pause.pause(new Condition("the signing window says '" + expected + "'")
		{
			@Override
			public boolean test()
			{
				return expected.equals(label(frame, "lblSigningResult"));
			}
		}, TimeUnit.SECONDS.toMillis(20));
	}

	/**
	 * A GnuPG home gpg wrote a key into, with what the tests need to work on it
	 *
	 * @param home
	 *            the GnuPG home
	 * @param fingerprint
	 *            the fingerprint of the primary key
	 * @param passphrase
	 *            the made-up passphrase of the key, as gpg reads it from standard input
	 */
	private record ThrowawayKey(Path home, String fingerprint, byte[] passphrase) {

		/** The passphrase as a user types it, without the line break gpg reads it to */
		private String typedPassphrase()
		{
			return new String(passphrase, StandardCharsets.UTF_8).strip();
		}
	}

	/**
	 * A GnuPG home written by gpg: an Ed25519 primary key that signs and certifies, and a signing
	 * subkey
	 */
	private ThrowawayKey gnuPgHomeWithAReleaseKey() throws IOException
	{
		Path home = Files.createDirectories(tempHome.toPath().resolve("gnupg-throwaway"));
		Files.setPosixFilePermissions(home, PosixFilePermissions.fromString("rwx------"));
		byte[] passphrase = ("throwaway-" + UUID.randomUUID() + "\n")
			.getBytes(StandardCharsets.UTF_8);
		gpg(home, passphrase, "--pinentry-mode", "loopback", "--passphrase-fd", "0",
			"--quick-gen-key", "Release Test <" + MAIL_ADDRESS + ">", "ed25519", "sign,cert", "0");
		String fingerprint = field(gpg(home, null, "--with-colons", "--list-keys"), "fpr");
		gpg(home, passphrase, "--pinentry-mode", "loopback", "--passphrase-fd", "0",
			"--quick-add-key", fingerprint, "ed25519", "sign", "1y");
		return new ThrowawayKey(home, fingerprint, passphrase);
	}

	/**
	 * Deletes the primary key's secret part from the home, which is what is left once it was moved
	 * to an offline medium
	 */
	private void takeThePrimaryKeyOffline(final ThrowawayKey key) throws IOException
	{
		String keygrip = field(gpg(key.home(), null, "--with-colons", "--with-keygrip",
			"--list-secret-keys", key.fingerprint()), "grp");
		Files.delete(key.home().resolve("private-keys-v1.d").resolve(keygrip + ".key"));
	}

	/**
	 * The folder of an offline medium with the copies of the key, each written by gpg with the
	 * command the release-key steps use: the secret key, the public key, the revocation certificate
	 * gpg made with the key, and the owner trust
	 */
	private Path mediumWrittenByGpg(final ThrowawayKey key) throws IOException
	{
		Path medium = Files
			.createDirectories(tempHome.toPath().resolve("medium").resolve("release-key-offline"));
		String keyId = key.fingerprint().substring(key.fingerprint().length() - 16);
		Files.writeString(medium.resolve(keyId + "-secret.asc"),
			gpg(key.home(), key.passphrase(), "--pinentry-mode", "loopback", "--passphrase-fd", "0",
				"--armor", "--export-secret-keys", key.fingerprint()));
		Files.writeString(medium.resolve(keyId + "-public.asc"),
			gpg(key.home(), null, "--armor", "--export", key.fingerprint()));
		Files.copy(key.home().resolve("openpgp-revocs.d").resolve(key.fingerprint() + ".rev"),
			medium.resolve(keyId + "-revoke.asc"));
		Files.writeString(medium.resolve("ownertrust.txt"),
			gpg(key.home(), null, "--export-ownertrust"));
		return medium;
	}

	/**
	 * The tenth field of the first line of the given kind, where gpg puts fingerprints and grips
	 */
	private static String field(final String colons, final String kind)
	{
		return colons.lines().filter(line -> line.startsWith(kind + ":")).findFirst()
			.map(line -> line.split(":", -1)[9])
			.orElseThrow(() -> new AssertionError("gpg printed no " + kind + " line: " + colons));
	}

	private String gpg(final Path home, final byte[] input, final String... arguments)
		throws IOException
	{
		List<String> command = new java.util.ArrayList<>(
			List.of("gpg", "--homedir", home.toString(), "--batch", "--no-tty"));
		command.addAll(List.of(arguments));
		return run(input, command.toArray(String[]::new));
	}

	private String run(final byte[] input, final String... command) throws IOException
	{
		ProcessBuilder builder = new ProcessBuilder(command)
			.redirectError(ProcessBuilder.Redirect.appendTo(new File(tempHome, "gpg.log")));
		builder.environment().put("LC_ALL", "C");
		builder.environment().remove("GNUPGHOME");
		Process process = builder.start();
		try (OutputStream in = process.getOutputStream())
		{
			if (input != null)
			{
				in.write(input);
			}
		}
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		try
		{
			assertTrue(process.waitFor(120, TimeUnit.SECONDS), "finished: " + List.of(command));
		}
		catch (InterruptedException exception)
		{
			Thread.currentThread().interrupt();
			throw new IOException("interrupted while waiting for " + List.of(command), exception);
		}
		assertEquals(0, process.exitValue(), "succeeded, see gpg.log: " + List.of(command));
		return output;
	}

	/** Every file of the directory with the SHA-256 of its content */
	private static Map<String, String> contentOf(final Path root) throws Exception
	{
		Map<String, String> content = new TreeMap<>();
		try (Stream<Path> files = Files.walk(root))
		{
			for (Path file : files.filter(Files::isRegularFile).toList())
			{
				content.put(root.relativize(file).toString(), HexFormat.of().formatHex(
					MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
			}
		}
		return content;
	}

	private int rowCount(final FrameFixture frame, final String table)
	{
		return GuiActionRunner.execute(() -> frame.table(table).target().getRowCount());
	}

	private String cell(final FrameFixture frame, final String table, final int row,
		final int column)
	{
		return GuiActionRunner
			.execute(() -> String.valueOf(frame.table(table).target().getValueAt(row, column)));
	}

	private String label(final FrameFixture frame, final String name)
	{
		return GuiActionRunner.execute(() -> frame.label(name).target().getText());
	}
}
