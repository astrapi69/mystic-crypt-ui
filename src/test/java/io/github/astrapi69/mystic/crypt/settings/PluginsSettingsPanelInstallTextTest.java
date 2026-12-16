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
package io.github.astrapi69.mystic.crypt.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.PluginTrustSet;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipAdmission;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipConsent;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;

/**
 * The texts of the install dialogs of Settings > Plugins (#1093): the consent dialog must not say
 * "no signature" about a signature that exists and failed, and a failure with no message still
 * names what failed
 */
class PluginsSettingsPanelInstallTextTest
{

	@TempDir
	Path directory;

	private DevelopmentPluginSigner signer;

	private PluginTrustSet trust;

	private PluginZipConsent consent;

	private Path zip;

	@BeforeEach
	void makeTheKeyAndTheZip() throws Exception
	{
		signer = DevelopmentPluginSigner.withNewKey();
		trust = PluginTrustSet.of(signer.trustedKey());
		consent = PluginZipConsent.in(directory);
		zip = directory.resolve("demo-plugin-1.0.0.zip");
		Files.write(zip, "the bytes of a zip".getBytes(StandardCharsets.US_ASCII));
	}

	@Test
	@DisplayName("a zip with no signature is shown as having none")
	void signerTextOf_noSignature_saysSo() throws Exception
	{
		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			assertEquals("no signature", PluginsSettingsPanel.signerTextOf(admission));
		}
	}

	@Test
	@DisplayName("a zip changed after it was signed is shown as a signature that does not verify, with the reason, not as unsigned")
	void signerTextOf_tamperedZip_namesTheFailedSignature() throws Exception
	{
		signer.sign(zip);
		Files.write(zip, "other bytes than were signed".getBytes(StandardCharsets.US_ASCII));

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			String text = PluginsSettingsPanel.signerTextOf(admission);

			assertFalse(text.contains("no signature"), text);
			assertTrue(text.contains("does not verify"), text);
			assertFalse(admission.reason().isEmpty());
			assertTrue(text.contains(admission.reason()), text);
		}
	}

	@Test
	@DisplayName("a zip signed by a key nobody trusts is shown as a signature that does not verify, with the reason")
	void signerTextOf_zipOfAStranger_namesTheFailedSignature() throws Exception
	{
		DevelopmentPluginSigner.withNewKey().sign(zip);

		try (PluginZipAdmission admission = PluginZipAdmission.examine(zip, trust, consent))
		{
			String text = PluginsSettingsPanel.signerTextOf(admission);

			assertFalse(text.contains("no signature"), text);
			assertTrue(text.contains(admission.reason()), text);
		}
	}

	@Test
	@DisplayName("a failure with no message is named by its class, not shown as null")
	void failureReasonOf_noMessage_namesTheClass()
	{
		String text = PluginsSettingsPanel.failureReasonOf(new IllegalStateException());

		assertFalse(text.contains("null"), text);
		assertTrue(text.contains("IllegalStateException"), text);
	}

	@Test
	@DisplayName("a failure with a message shows that message")
	void failureReasonOf_message_isShown()
	{
		assertEquals("the disk is full",
			PluginsSettingsPanel.failureReasonOf(new java.io.IOException("the disk is full")));
	}
}
