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
package io.github.astrapi69.mystic.crypt.plugin.checksum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The window of the OpenPGP signature check (#1257) holds its state in its model and checks off the
 * event dispatch thread: the answer arrives after the button's click has returned.
 */
class SignatureCheckPanelTest
{

	private static final byte[] SIGNED_CONTENT = "the release, as it was signed\n"
		.getBytes(StandardCharsets.UTF_8);

	private static OpenPGPKey alice;

	@TempDir
	Path directory;

	@BeforeAll
	static void makeTheKey() throws Exception
	{
		alice = ThrowawayOpenPgpKeys.ed25519WithSigningSubkey("Alice <alice@example.org>");
	}

	@Test
	@DisplayName("what is typed into the window is in its model before any button is pressed")
	void whatIsTypedIsInTheModel() throws Exception
	{
		SignatureCheckPanel panel = onTheEventThread(SignatureCheckPanel::new);

		SwingUtilities.invokeAndWait(() -> {
			find(panel, "txtSignedFile", JTextField.class).setText("/downloads/release.bin");
			find(panel, "txtSignatureFile", JTextField.class).setText("/downloads/release.bin.asc");
			find(panel, "txtKeyFile", JTextField.class).setText("/downloads/KEYS");
			find(panel, "txtExpectedFingerprint", JTextField.class).setText("5B2F A6B1");
		});

		SignatureCheckPanelModel model = panel.getModelObject();
		assertEquals("/downloads/release.bin", model.getSignedFile());
		assertEquals("/downloads/release.bin.asc", model.getSignatureFile());
		assertEquals("/downloads/KEYS", model.getKeyFile());
		assertEquals("5B2F A6B1", model.getExpectedFingerprint());
	}

	@Test
	@DisplayName("every field, button and answer of the window says in a tooltip what it is for")
	void everyComponentHasATooltip() throws Exception
	{
		SignatureCheckPanel panel = onTheEventThread(SignatureCheckPanel::new);

		for (String name : new String[] { "txtSignedFile", "btnBrowseSignedFile",
				"txtSignatureFile", "btnBrowseSignatureFile", "txtKeyFile", "btnBrowseKeyFile",
				"txtExpectedFingerprint", "btnVerifySignature", "txtSigner",
				"lblSignatureResult" })
		{
			String tooltip = find(panel, name, JComponent.class).getToolTipText();
			assertTrue(tooltip != null && !tooltip.isBlank(), name + " has no tooltip");
		}
	}

	@Test
	@DisplayName("Verify checks off the event thread, takes the signature beside the file and shows the signer")
	void verifyChecksOffTheEventThreadAndShowsTheSigner() throws Exception
	{
		Path file = Files.write(directory.resolve("release.bin"), SIGNED_CONTENT);
		Path signature = Files.writeString(directory.resolve("release.bin.asc"),
			ThrowawayOpenPgpKeys.sign(alice, SIGNED_CONTENT));
		Path keys = Files.writeString(directory.resolve("alice.asc"),
			ThrowawayOpenPgpKeys.publicKeyOf(alice));
		SignatureCheckPanel panel = onTheEventThread(SignatureCheckPanel::new);

		AtomicReference<String> rightAfterTheClick = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			find(panel, "txtSignedFile", JTextField.class).setText(file.toString());
			find(panel, "txtKeyFile", JTextField.class).setText(keys.toString());
			find(panel, "btnVerifySignature", JButton.class).doClick();
			rightAfterTheClick.set(panel.getResultText());
		});

		assertEquals("checking the signature", rightAfterTheClick.get(),
			"the click returns before the check is done, so the window does not freeze");
		String verdict = awaitTheAnswer(panel);
		assertEquals("the signature is valid: the file is signed by the key below", verdict);
		assertEquals(signature.toString(), panel.getModelObject().getSignatureFile(),
			"the signature beside the file was taken, and the field says which");
		String signer = onTheEventThread(() -> find(panel, "txtSigner", JTextArea.class).getText());
		assertTrue(signer.contains(
			SignatureCheckSupport.grouped(ThrowawayOpenPgpKeys.fingerprintOf(alice))), signer);
		assertEquals(signer, panel.getModelObject().getSigner());
		assertTrue(onTheEventThread(
			() -> find(panel, "btnVerifySignature", JButton.class).isEnabled()),
			"the button is on again once the answer is there");
	}

	@Test
	@DisplayName("a check that cannot be made says why, and the signer field is emptied")
	void aCheckThatCannotBeMadeSaysWhy() throws Exception
	{
		SignatureCheckPanel panel = onTheEventThread(SignatureCheckPanel::new);

		SwingUtilities.invokeAndWait(() -> {
			find(panel, "txtSigner", JTextArea.class).setText("an earlier answer");
			find(panel, "btnVerifySignature", JButton.class).doClick();
		});

		assertEquals("not checked: choose the file that was signed", awaitTheAnswer(panel));
		assertEquals("", panel.getModelObject().getSigner());
		assertFalse(panel.getResultText().contains("valid"), panel.getResultText());
	}

	private static String awaitTheAnswer(final SignatureCheckPanel panel) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
		while (System.nanoTime() < deadline)
		{
			String text = onTheEventThread(panel::getResultText);
			if (!text.isBlank() && !text.equals("checking the signature"))
			{
				return text;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no answer within 30 seconds: " + panel.getResultText());
	}

	private static <T> T onTheEventThread(final java.util.function.Supplier<T> supplier)
		throws Exception
	{
		AtomicReference<T> value = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> value.set(supplier.get()));
		return value.get();
	}

	private static <T extends Component> T find(final Container root, final String name,
		final Class<T> type)
	{
		T found = search(root, name, type);
		assertNotNull(found, "no " + type.getSimpleName() + " named " + name + " in the panel");
		return found;
	}

	private static <T extends Component> T search(final Container root, final String name,
		final Class<T> type)
	{
		for (Component component : root.getComponents())
		{
			if (type.isInstance(component) && name.equals(component.getName()))
			{
				return type.cast(component);
			}
			if (component instanceof Container container)
			{
				T found = search(container, name, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}
}
