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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest.Reason;

/**
 * The work with keys the application hands this plugin, before and after it does
 */
class HostKeyMaintenanceTest
{

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final Path KEYS = Path.of("primary.asc");

	private final OpenPgpSubkeyRequest subkeyRequest = new OpenPgpSubkeyRequest(KEYS, FINGERPRINT,
		Algorithm.RSA4096, LocalDate.of(2028, 12, 31), Path.of("subkey.asc"));

	private final OpenPgpSubkeyExtensionRequest extensionRequest = new OpenPgpSubkeyExtensionRequest(
		KEYS, Path.of("public.asc"), FINGERPRINT, LocalDate.of(2030, 12, 31),
		Path.of("extended.asc"));

	private final OpenPgpSubkeyRevocationRequest revocationRequest = new OpenPgpSubkeyRevocationRequest(
		KEYS, Path.of("public.asc"), FINGERPRINT, Reason.SUPERSEDED, Path.of("revoked.asc"));

	private final OpenPgpRevocationCertificateRequest certificateRequest = new OpenPgpRevocationCertificateRequest(
		KEYS, FINGERPRINT, Path.of("revoke.asc"));

	private final OpenPgpKeyCopyRequest copyRequest = new OpenPgpKeyCopyRequest(KEYS,
		Path.of("public.asc"), List.of(FINGERPRINT), Path.of("copy.asc"));

	private final char[] passphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();

	private final char[] copyPassphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();

	/** Checks that it is given what the plugin gave, and answers with the name of the work */
	private final class Application implements OpenPgpKeyMaintenance
	{

		@Override
		public OpenPgpKeyMaintenanceAnswer makeSigningSubkey(final OpenPgpSubkeyRequest request,
			final char[] given)
		{
			assertSame(subkeyRequest, request);
			assertSame(passphrase, given);
			return answer("made");
		}

		@Override
		public OpenPgpKeyMaintenanceAnswer extendSubkey(final OpenPgpSubkeyExtensionRequest request,
			final char[] given)
		{
			assertSame(extensionRequest, request);
			assertSame(passphrase, given);
			return answer("extended");
		}

		@Override
		public OpenPgpKeyMaintenanceAnswer revokeSubkey(
			final OpenPgpSubkeyRevocationRequest request, final char[] given)
		{
			assertSame(revocationRequest, request);
			assertSame(passphrase, given);
			return answer("revoked");
		}

		@Override
		public OpenPgpKeyMaintenanceAnswer makeRevocationCertificate(
			final OpenPgpRevocationCertificateRequest request, final char[] given)
		{
			assertSame(certificateRequest, request);
			assertSame(passphrase, given);
			return answer("certified");
		}

		@Override
		public OpenPgpKeyMaintenanceAnswer copySecretKeys(final OpenPgpKeyCopyRequest request,
			final char[] given, final char[] givenForTheCopy)
		{
			assertSame(copyRequest, request);
			assertSame(passphrase, given);
			assertSame(copyPassphrase, givenForTheCopy);
			return answer("copied");
		}

		@Override
		public OpenPgpKeyMaintenanceAnswer tryToSign(final Path secretKeyFile,
			final String fingerprint, final char[] given)
		{
			assertSame(KEYS, secretKeyFile);
			assertEquals(FINGERPRINT, fingerprint);
			assertSame(passphrase, given);
			return answer("signed");
		}

		private static OpenPgpKeyMaintenanceAnswer answer(final String detail)
		{
			return new OpenPgpKeyMaintenanceAnswer(Outcome.DONE, detail, List.of());
		}
	}

	private static void assertNotConnected(final Executable work)
	{
		assertEquals("the application did not hand this plugin the work with keys",
			assertThrows(IOException.class, work).getMessage());
	}

	@Test
	@DisplayName("before the application connects it no subkey is made, and the passphrase is "
		+ "overwritten")
	void notConnected_makesNoSubkey()
	{
		assertNotConnected(
			() -> new HostKeyMaintenance().makeSigningSubkey(subkeyRequest, passphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("before the application connects it no expiry is extended, and the passphrase is "
		+ "overwritten")
	void notConnected_extendsNoSubkey()
	{
		assertNotConnected(
			() -> new HostKeyMaintenance().extendSubkey(extensionRequest, passphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("before the application connects it no subkey is revoked, and the passphrase is "
		+ "overwritten")
	void notConnected_revokesNoSubkey()
	{
		assertNotConnected(
			() -> new HostKeyMaintenance().revokeSubkey(revocationRequest, passphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("before the application connects it no revocation certificate is made, and the "
		+ "passphrase is overwritten")
	void notConnected_makesNoRevocationCertificate()
	{
		assertNotConnected(() -> new HostKeyMaintenance()
			.makeRevocationCertificate(certificateRequest, passphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("before the application connects it no key is copied, and both passphrases are "
		+ "overwritten")
	void notConnected_copiesNoKey()
	{
		assertNotConnected(
			() -> new HostKeyMaintenance().copySecretKeys(copyRequest, passphrase, copyPassphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
		assertArrayEquals(new char[copyPassphrase.length], copyPassphrase);
	}

	@Test
	@DisplayName("before the application connects it nothing is signed, and the passphrase is "
		+ "overwritten")
	void notConnected_signsNoProbe()
	{
		assertNotConnected(() -> new HostKeyMaintenance().tryToSign(KEYS, FINGERPRINT, passphrase));

		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	@DisplayName("what the application hands over gets what the plugin asked, and its answer comes "
		+ "back")
	void connected_handsTheWorkOn() throws IOException
	{
		HostKeyMaintenance maintenance = new HostKeyMaintenance();
		maintenance.connect(new Application());

		assertEquals("made", maintenance.makeSigningSubkey(subkeyRequest, passphrase).detail());
		assertEquals("extended", maintenance.extendSubkey(extensionRequest, passphrase).detail());
		assertEquals("revoked", maintenance.revokeSubkey(revocationRequest, passphrase).detail());
		assertEquals("certified",
			maintenance.makeRevocationCertificate(certificateRequest, passphrase).detail());
		assertEquals("copied",
			maintenance.copySecretKeys(copyRequest, passphrase, copyPassphrase).detail());
		assertEquals("signed", maintenance.tryToSign(KEYS, FINGERPRINT, passphrase).detail());
	}

	@Test
	@DisplayName("the contribution connects the one the windows use")
	void theContribution_connectsTheCurrentOne() throws IOException
	{
		try
		{
			new ReleaseKeyMaintenanceContribution().connect(new Application());

			assertEquals("made",
				HostKeyMaintenance.current().makeSigningSubkey(subkeyRequest, passphrase).detail());
		}
		finally
		{
			HostKeyMaintenance.current().connect(null);
		}
	}
}
