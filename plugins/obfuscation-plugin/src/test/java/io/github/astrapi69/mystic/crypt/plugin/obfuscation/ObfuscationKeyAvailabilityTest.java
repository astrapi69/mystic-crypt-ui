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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;

/**
 * Whether rule export and import can work is the host's answer since #678, and the encryption is
 * the host's too: the plugin hands over the rule table and never holds the vault's key. The
 * reproduction of #357, a master-password-only database, is a vault without a key file here
 */
class ObfuscationKeyAvailabilityTest
{

	private final ObfuscationVaultKey vaultKey = ObfuscationVaultKey.current();

	/** A stand-in for the host's encryption, so the plugin's side is tested without a window */
	private record HostCrypt(boolean available) implements VaultKeyCrypt {

		@Override
		public boolean isAvailable()
		{
			return available;
		}

		@Override
		public byte[] encrypt(final String plainText)
		{
			return new StringBuilder(plainText).reverse().toString()
				.getBytes(StandardCharsets.UTF_8);
		}

		@Override
		public String decrypt(final byte[] encrypted)
		{
			return new StringBuilder(new String(encrypted, StandardCharsets.UTF_8)).reverse()
				.toString();
		}
	}

	@AfterEach
	void disconnect()
	{
		vaultKey.connect(null);
	}

	@Test
	@DisplayName("a vault opened with a master password only has no key to export or import with")
	void keyIsAvailable_isFalse_forTheOrdinaryPasswordOnlyDatabase()
	{
		vaultKey.connect(new HostCrypt(false));

		assertFalse(ObfuscationKeyAvailability.keyIsAvailable(vaultKey),
			"the host answers false for a vault without a key file, the ordinary case that threw "
				+ "a NullPointerException before #357");
	}

	@Test
	@DisplayName("a vault opened with a key file has one, and the export goes through the host")
	void keyIsAvailable_isTrue_andTheHostEncrypts()
	{
		vaultKey.connect(new HostCrypt(true));

		assertTrue(ObfuscationKeyAvailability.keyIsAvailable(vaultKey));
		byte[] encrypted = vaultKey.encrypt("<rules/>");
		assertArrayEquals(">/selur<".getBytes(StandardCharsets.UTF_8), encrypted,
			"the bytes are the host's, the plugin adds nothing of its own");
		assertEquals("<rules/>", vaultKey.decrypt(encrypted));
	}

	@Test
	@DisplayName("before the host connects the plugin there is no key, and both operations refuse")
	void withoutAConnection_thereIsNoKey()
	{
		assertFalse(ObfuscationKeyAvailability.keyIsAvailable(vaultKey),
			"a panel opened without a running application, as in a panel test");
		assertThrows(VaultAccessRefusedException.class, () -> vaultKey.encrypt("<rules/>"));
		assertThrows(VaultAccessRefusedException.class, () -> vaultKey.decrypt(new byte[] { 1 }));
	}

	@Test
	@DisplayName("the disabled tooltip and the refusal both name the actual reason")
	void theTextsNameTheReason()
	{
		assertTrue(ObfuscationKeyAvailability.disabledTooltip().contains("key"),
			"a disabled control with no reason is exactly what i18n.md and the lock work have "
				+ "been moving away from");
		assertTrue(ObfuscationKeyAvailability.refusalMessage().contains("key"));
		assertFalse(ObfuscationKeyAvailability.refusalTitle().isBlank());
	}
}
