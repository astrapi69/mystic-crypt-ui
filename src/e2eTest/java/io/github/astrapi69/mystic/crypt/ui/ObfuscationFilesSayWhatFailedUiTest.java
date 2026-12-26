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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JInternalFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.key.PublicKeyStringEncryptor;

/**
 * Import and Export of both obfuscation windows say why nothing was read or written. The reason
 * used to go to the log only, so the click did nothing
 */
class ObfuscationFilesSayWhatFailedUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "Simple Obfuscation", "Operated Obfuscation" })
	@DisplayName("a rule file of another database and a folder that is not there are both said")
	void aRuleFileOfAnotherDatabase_andAFolderThatIsNotThere_areSaid(final String tool)
		throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "obfuscation-says-what-failed.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		KeyModel privateKeyInfo = KeyModelExtensions
			.toKeyModel(KeyPairFactory.newKeyPair("RSA").getPrivate());
		GuiActionRunner.execute(() -> MysticCryptApplicationFrame.getInstance().getModelObject()
			.getMasterPwFileModelBean().setPrivateKeyInfo(privateKeyInfo));
		KeyPair keyOfAnotherDatabase = KeyPairFactory.newKeyPair("RSA");
		File foreign = new File(tempHome, "of-another-database.obf");
		Files.write(foreign.toPath(),
			new PublicKeyStringEncryptor(keyOfAnotherDatabase.getPublic()).encrypt("<list/>"));
		application.showMainFrame();
		JInternalFrame window = application.openNewPluginTool(tool, tool);

		String notImported = whatIsSaid(application, window, "btnImport", foreign,
			"Rule table not imported");
		assertTrue(notImported.contains("of-another-database.obf"), notImported);
		assertTrue(notImported.contains("could not be decrypted"), notImported);

		File inNoFolder = new File(new File(tempHome, "no-such-folder"), "rules.obf");
		String notExported = whatIsSaid(application, window, "btnExport", inNoFolder,
			"Rule table not exported");
		assertTrue(notExported.contains("rules.obf"), notExported);

		application.closeInternalFrame(tool);
	}

	/** Chooses the file in the dialog the button opens and reads the message that follows */
	private String whatIsSaid(final ApplicationSteps application, final JInternalFrame window,
		final String button, final File file, final String title)
	{
		// not waited for: the click blocks the event thread until the message is closed
		JButton pressed = robot.finder().findByName(window, button, JButton.class);
		SwingUtilities.invokeLater(pressed::doClick);
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(file);
			fileChooser.approveSelection();
		});
		DialogFixture message = application.findDialogWithTitle(title);
		String said = GuiActionRunner.execute(() -> String
			.valueOf(robot.finder().findByType(message.target(), JOptionPane.class).getMessage()));
		assertEquals(List.of(), CutOffContent.onceLaidOut(message.target()));
		message.close();
		robot.waitForIdle();
		return said;
	}
}
