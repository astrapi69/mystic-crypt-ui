/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import java.io.File;

import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;

/**
 * The window "Verify OpenPGP Signature" of the checksum plugin, opened through the Plugins menu
 * (#1257)
 */
final class SignatureCheckSteps
{

	private static final String WINDOW = "Verify OpenPGP Signature";

	private static final String CHECKING = "checking the signature";

	private static final long ANSWER_MILLIS = 30_000;

	private final Robot robot;

	private final FrameFixture frame;

	private SignatureCheckSteps(final Robot robot, final FrameFixture frame)
	{
		this.robot = robot;
		this.frame = frame;
	}

	/**
	 * Opens the window
	 *
	 * @param robot
	 *            the robot of the test
	 * @param application
	 *            the application, signed in, with the checksum plugin installed
	 * @param frame
	 *            its main frame
	 * @return the steps in the open window
	 */
	static SignatureCheckSteps open(final Robot robot, final ApplicationSteps application,
		final FrameFixture frame)
	{
		application.openPluginTool(WINDOW, WINDOW);
		return new SignatureCheckSteps(robot, frame);
	}

	/**
	 * Fills the window in, all but the signature, which it then looks for beside the file
	 *
	 * @param signedFile
	 *            the file that was signed
	 * @param key
	 *            the signer's public key
	 * @param fingerprint
	 *            the expected fingerprint, as a user types it
	 */
	void choose(final File signedFile, final File key, final String fingerprint)
	{
		GuiActionRunner.execute(() -> {
			frame.textBox("txtSignedFile").target().setText(signedFile.getAbsolutePath());
			frame.textBox("txtKeyFile").target().setText(key.getAbsolutePath());
			frame.textBox("txtExpectedFingerprint").target().setText(fingerprint);
		});
		robot.waitForIdle();
	}

	/**
	 * Presses Verify and waits for the answer, which arrives after the click has returned
	 *
	 * @return the result line
	 */
	String verify()
	{
		GuiActionRunner.execute(() -> frame.button("btnVerifySignature").target().doClick());
		Pause.pause(new Condition("the signature check has answered")
		{
			@Override
			public boolean test()
			{
				String result = result();
				return !result.isBlank() && !CHECKING.equals(result);
			}
		}, ANSWER_MILLIS);
		return result();
	}

	/**
	 * What the field "Signature" holds
	 *
	 * @return the path of the signature
	 */
	String signatureFile()
	{
		return text("txtSignatureFile");
	}

	/**
	 * What the window says about who signed
	 *
	 * @return the lines of "Signer"
	 */
	String signer()
	{
		return text("txtSigner");
	}

	private String result()
	{
		return GuiActionRunner.execute(() -> frame.label("lblSignatureResult").target().getText());
	}

	private String text(final String name)
	{
		return GuiActionRunner.execute(() -> frame.textBox(name).target().getText());
	}
}
