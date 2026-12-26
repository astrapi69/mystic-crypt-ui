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
package io.github.astrapi69.mystic.crypt.panel.keygen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;

import javax.swing.JLabel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Where {@link EnDecryptPanel} puts the sentence that says why encrypting is out of reach (#189):
 * it has to be readable, and it must not move or widen the form when it appears
 */
class EnDecryptPanelLayoutTest
{

	private static final String REASON = "The hex encrypt/decrypt demo needs an RSA or an EC key pair. "
		+ "Choose one of them and press Generate.";

	private static EnDecryptPanel laidOut()
	{
		EnDecryptPanel panel = new EnDecryptPanel();
		panel.setSize(panel.getPreferredSize());
		panel.doLayout();
		return panel;
	}

	@Test
	@DisplayName("the reason why encrypting is out of reach is as wide as the buttons, its text needs more")
	void theReason_isCutToTheWidthOfTheButtons_whenEncryptingIsOutOfReach()
	{
		EnDecryptPanel panel = laidOut();

		panel.setEnDecryptAvailable(false, REASON);
		panel.doLayout();

		JLabel reason = panel.getLblReason();
		assertEquals(panel.getBtnDecrypt().getWidth(), reason.getWidth());
		assertTrue(reason.getWidth() < reason.getPreferredSize().width,
			"the reason is " + reason.getWidth() + " pixels wide, its text needs "
				+ reason.getPreferredSize().width);
	}

	@Test
	@DisplayName("the reason neither changes the size the panel asks for nor moves its fields")
	void theReason_movesNothing_whenItAppears()
	{
		EnDecryptPanel panel = laidOut();
		Dimension preferred = panel.getPreferredSize();
		String before = placesOf(panel);

		panel.setEnDecryptAvailable(false, REASON);
		panel.doLayout();

		assertEquals(preferred, panel.getPreferredSize());
		assertEquals(before, placesOf(panel));
	}

	private static String placesOf(final EnDecryptPanel panel)
	{
		return panel.getScpToEncrypt().getBounds() + " " + panel.getScpEncrypted().getBounds() + " "
			+ panel.getBtnEncrypt().getBounds() + " " + panel.getBtnDecrypt().getBounds();
	}
}
