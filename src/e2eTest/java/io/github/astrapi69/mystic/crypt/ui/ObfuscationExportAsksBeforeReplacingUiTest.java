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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.concurrent.TimeUnit;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.JFileChooserFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.key.PrivateKeyStringDecryptor;

/**
 * The Export button of both obfuscation windows asks before it replaces a file (#300)
 */
class ObfuscationExportAsksBeforeReplacingUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String QUESTION = "Replace the existing file?";

	private static final byte[] WHAT_WAS_THERE = "the rule table of another day"
		.getBytes(StandardCharsets.UTF_8);

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "Simple Obfuscation", "Operated Obfuscation" })
	@DisplayName("No leaves the file that is there, Yes writes the rule table in its place")
	void anExistingFile_isReplacedOnlyAfterYes(final String tool) throws Exception
	{
		installPluginRequiringItBuilt(OBFUSCATION_ZIP);
		File databaseFile = new File(tempHome, "export-over.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		KeyPair keyPair = KeyPairFactory.newKeyPair("RSA");
		KeyModel privateKeyInfo = KeyModelExtensions.toKeyModel(keyPair.getPrivate());
		GuiActionRunner.execute(() -> MysticCryptApplicationFrame.getInstance().getModelObject()
			.getMasterPwFileModelBean().setPrivateKeyInfo(privateKeyInfo));
		File existing = new File(tempHome, "rules.obf");
		Files.write(existing.toPath(), WHAT_WAS_THERE);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool(tool, tool);

		exportTo(frame, existing);
		String question = application.answerTheQuestion(QUESTION, "No");
		assertTrue(question.contains("rules.obf"), "the question names the file: " + question);
		assertArrayEquals(WHAT_WAS_THERE, Files.readAllBytes(existing.toPath()),
			"No leaves the file as it was");

		exportTo(frame, existing);
		application.answerTheQuestion(QUESTION, "Yes");
		robot.waitForIdle();
		String written = new PrivateKeyStringDecryptor(keyPair.getPrivate())
			.decrypt(Files.readAllBytes(existing.toPath()));
		assertTrue(written.contains("list"), "Yes writes the rule table: " + written);

		application.closeInternalFrame(tool);
	}

	private void exportTo(final FrameFixture frame, final File file)
	{
		SwingUtilities.invokeLater(() -> frame.button("btnExport").target().doClick());
		JFileChooser fileChooser = JFileChooserFinder.findFileChooser()
			.withTimeout(10, TimeUnit.SECONDS).using(robot).target();
		SwingUtilities.invokeLater(() -> {
			fileChooser.setSelectedFile(file);
			fileChooser.approveSelection();
		});
	}
}
