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

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import javax.swing.JInternalFrame;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JInternalFrameFixture;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * The windows of the release key plugin, their menu items and what they answer, in a German run
 * (#150). None of the cases needs gpg: an empty directory is a GnuPG home without a key.
 */
class TheReleaseKeyWindowsSpeakGermanUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private ApplicationSteps application;

	private Path emptyHome;

	/** The suite forks a JVM per class, so this is in place before a message bundle is read */
	@BeforeAll
	static void speakGerman()
	{
		Locale.setDefault(Locale.GERMANY);
	}

	@BeforeEach
	void signInWithThePlugin() throws Exception
	{
		installPluginRequiringItBuilt(RELEASE_KEY_ZIP);
		emptyHome = Files.createDirectories(tempHome.toPath().resolve("empty-gnupg-home"));
		File databaseFile = new File(tempHome, "german-release-key.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		application.showMainFrame();
	}

	@Test
	@DisplayName("the status of a GnuPG home is shown in German")
	void theStatusWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Schlüsselstatus", "Status des Release-Schlüssels");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:", "Lesen",
				"Schlüssel", "Fingerabdruck", "Verwendung", "läuft ab", "geheimer Teil",
				"Widerrufszertifikat", "Benutzerkennung"));
		type(tool, "txtGnuPgHome", emptyHome.toString());
		click(tool, "btnRead");
		assertEquals("0 Zertifikat(e) in " + emptyHome, label(tool, "lblResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("what an offline medium holds is shown in German")
	void theOfflineMediaWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Offline-Medien",
			"Offline-Medien des Release-Schlüssels");

		assertEquals(List.of(), ShownTexts.missingIn(tool.target(), "Ordner des Mediums:", "Lesen",
			"Schlüssel-ID", "geheime Kopie", "öffentliche Kopie"));
		assertEquals(
			"Noch kein Medium gelesen: Nenne den Ordner eines eingehängten Offline-Mediums",
			label(tool, "lblMediumResult"));
		type(tool, "txtMediumFolder", emptyHome.toString());
		click(tool, "btnReadMedium");
		assertEquals("0 Schlüssel in " + emptyHome + ", Ownertrust fehlt",
			label(tool, "lblMediumResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("signing a file is offered and refused in German")
	void theSigningWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Datei signieren...", "Datei signieren");

		assertEquals(List.of(), ShownTexts.missingIn(tool.target(), "Datei:", "Signatur:",
			"Signierschlüssel:", "Einzelheiten:", "Signieren", "Lesen"));
		type(tool, "txtSigningHome", emptyHome.toString());
		click(tool, "btnReadSigningKeys");
		assertEquals(
			"Kein Schlüssel in " + emptyHome
				+ " ist zum Signieren vorgesehen und hat dort seinen geheimen Teil",
			label(tool, "lblSigningKeys"));
		click(tool, "btnSign");
		assertEquals("Nicht signiert", label(tool, "lblSigningResult"));
		assertEquals("wähle die Datei, die signiert wird",
			GuiActionRunner.execute(() -> tool.textBox("txtSigningDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("making a signing subkey is offered and refused in German")
	void theSubkeyWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Neuer Signier-Unterschlüssel...",
			"Neuer Signier-Unterschlüssel");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:",
				"Datei des Hauptschlüssels:", "Algorithmus:", "Läuft ab:", "Neue Datei:",
				"Einzelheiten:", "Unterschlüssel erzeugen", "Lesen"));
		type(tool, "txtSubkeyHome", emptyHome.toString());
		click(tool, "btnReadPrimaryKeys");
		assertEquals("In " + emptyHome + " ist kein Schlüssel", label(tool, "lblPrimaryKeys"));
		click(tool, "btnMakeSubkey");
		assertEquals("Es wurde kein Unterschlüssel erzeugt", label(tool, "lblSubkeyResult"));
		assertEquals("wähle den Release-Schlüssel, der den Unterschlüssel bekommt",
			GuiActionRunner.execute(() -> tool.textBox("txtSubkeyDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("extending the expiry of a subkey is offered and refused in German")
	void theExtensionWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Gültigkeit eines Unterschlüssels verlängern...",
			"Gültigkeit eines Unterschlüssels verlängern");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:",
				"Datei des Hauptschlüssels:", "Unterschlüssel:", "Neues Ablaufdatum:",
				"Neue Datei:", "Einzelheiten:", "Gültigkeit verlängern", "Lesen"));
		type(tool, "txtSubkeyHome", emptyHome.toString());
		click(tool, "btnReadPrimaryKeys");
		assertEquals("In " + emptyHome + " ist kein Schlüssel", label(tool, "lblPrimaryKeys"));
		click(tool, "btnExtendSubkey");
		assertEquals("Es wurde keine Gültigkeit verlängert", label(tool, "lblExtensionResult"));
		assertEquals("wähle den Release-Schlüssel, zu dem der Unterschlüssel gehört",
			GuiActionRunner.execute(() -> tool.textBox("txtExtensionDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("copying secret keys is offered and refused in German")
	void theCopyWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Geheime Schlüssel kopieren...",
			"Geheime Schlüssel kopieren");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "Datei mit den Schlüsseln:", "Die Kopie ist für:",
				"Neue Datei:", "Auf dem zweiten Medium:", "Einzelheiten:", "Schlüssel kopieren",
				"Lesen", "kopieren", "geheimer Teil"));
		assertEquals("Noch keine Datei gelesen: Nenne eine Datei mit geheimen Schlüsseln",
			label(tool, "lblKeysInFile"));
		click(tool, "btnCopyKeys");
		assertEquals("Es wurde kein Schlüssel kopiert", label(tool, "lblCopyResult"));
		assertEquals("wähle die Datei mit den geheimen Schlüsseln",
			GuiActionRunner.execute(() -> tool.textBox("txtCopyDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("revoking a replaced subkey is offered and refused in German")
	void theRevocationWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Ersetzten Unterschlüssel widerrufen...",
			"Ersetzten Unterschlüssel widerrufen");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:",
				"Datei des Hauptschlüssels:", "Ersetzter Unterschlüssel:", "Neue Datei:",
				"Einzelheiten:", "Unterschlüssel widerrufen", "Lesen"));
		type(tool, "txtSubkeyHome", emptyHome.toString());
		click(tool, "btnReadPrimaryKeys");
		assertEquals("In " + emptyHome + " ist kein Schlüssel", label(tool, "lblPrimaryKeys"));
		click(tool, "btnRevokeSubkey");
		assertEquals("Es wurde kein Unterschlüssel widerrufen", label(tool, "lblRevocationResult"));
		assertEquals("wähle den Release-Schlüssel, zu dem der Unterschlüssel gehört",
			GuiActionRunner.execute(() -> tool.textBox("txtRevocationDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("the window that hands a file to gpg is in German")
	void theImportWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Datei in GnuPG importieren...",
			"Datei in GnuPG importieren");

		assertEquals(List.of(), ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:",
			"Datei zum Importieren:", "Einzelheiten:", "Importieren..."));
		click(tool, "btnImportFile");
		assertEquals("Es wurde nichts importiert", label(tool, "lblImportResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("the window that makes a revocation certificate is in German")
	void theCertificateWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Widerrufszertifikat erzeugen...",
			"Widerrufszertifikat erzeugen");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:",
				"Datei des Hauptschlüssels:", "Neue Datei:", "Einzelheiten:", "Zertifikat erzeugen",
				"Lesen"));
		click(tool, "btnMakeCertificate");
		assertEquals("Es wurde kein Widerrufszertifikat erzeugt",
			label(tool, "lblCertificateResult"));
		assertNothingIsCutOff(tool);
	}

	@Test
	@DisplayName("publishing the public key is offered and refused in German")
	void thePublishingWindow_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Öffentlichen Schlüssel veröffentlichen...",
			"Öffentlichen Schlüssel veröffentlichen");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "GnuPG-Verzeichnis:", "Release-Schlüssel:",
				"Neue Datei:", "Einzelheiten:", "Datei schreiben",
				"Mit den Schlüsselservern vergleichen", "Auf den Schlüsselservern veröffentlichen",
				"Lesen"));
		type(tool, "txtSubkeyHome", emptyHome.toString());
		click(tool, "btnReadPrimaryKeys");
		assertEquals("In " + emptyHome + " ist kein Schlüssel", label(tool, "lblPrimaryKeys"));
		click(tool, "btnPublishPublicKey");
		assertEquals("Es wurde nichts getan", label(tool, "lblPublishingResult"));
		assertEquals("wähle den Release-Schlüssel",
			GuiActionRunner.execute(() -> tool.textBox("txtPublishingDetails").target().getText()));
		assertNothingIsCutOff(tool);
	}

	/** Each window has a title of its own, so one an earlier case left open is never found here */
	@Test
	@DisplayName("the steps in their order are shown in German")
	void theWindowWithTheSteps_isShownInGerman()
	{
		JInternalFrameFixture tool = open("Die Schritte der Reihe nach...",
			"Schritte mit dem Release-Schlüssel");

		assertEquals(List.of(),
			ShownTexts.missingIn(tool.target(), "Release-Schlüssel:", "Was ansteht:", "Schritt",
				"was zu tun ist", "Fenster", "Einzelheiten:", "Fenster öffnen", "Neu lesen"));
		assertEquals("Dem Unterschlüssel ein späteres Ablaufdatum geben",
			label(tool, "lblStepResult"));
		assertNothingIsCutOff(tool);
	}

	private JInternalFrameFixture open(final String menuItem, final String title)
	{
		application.openPluginTool(menuItem, title);
		JInternalFrame window = application.internalFrame(title);
		return new JInternalFrameFixture(robot, window);
	}

	private void click(final JInternalFrameFixture tool, final String button)
	{
		GuiActionRunner.execute(() -> tool.button(button).target().doClick());
		robot.waitForIdle();
	}

	private void type(final JInternalFrameFixture tool, final String field, final String text)
	{
		GuiActionRunner.execute(() -> tool.textBox(field).target().setText(text));
	}

	private static String label(final JInternalFrameFixture tool, final String name)
	{
		return GuiActionRunner.execute(() -> tool.label(name).target().getText());
	}

	private static void assertNothingIsCutOff(final JInternalFrameFixture tool)
	{
		assertEquals(List.of(), GuiActionRunner.execute(() -> CutOffContent.of(tool.target())));
	}
}
