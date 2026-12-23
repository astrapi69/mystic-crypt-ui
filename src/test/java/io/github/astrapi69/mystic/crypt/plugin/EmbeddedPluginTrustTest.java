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
package io.github.astrapi69.mystic.crypt.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.bouncycastle.openpgp.api.OpenPGPCertificate;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.plugin.PluginZipVerdict.Outcome;

/**
 * The key the host embeds to trust plugin zips (#1093): the maintainer's release key as
 * keys.openpgp.org publishes it, with its plugin signing subkey pinned. No test signs with that
 * key, which stays with the maintainer; the tests read the embedded certificate with Bouncy Castle
 * and judge a zip signed by a throwaway key against it
 */
class EmbeddedPluginTrustTest
{

	/** the release key, as SECURITY.md publishes it */
	private static final String RELEASE_KEY = "5B2FA6B11E298BC09287F423D8C403518C49CA75";

	/** its plugin signing subkey, the one pinned for plugin zips */
	private static final String PLUGIN_SUBKEY = "1FE473B1B777570A73CA8C3722E9BA0CD1F35C4D";

	/** its release signing subkey, which signs the installer and no plugin zip */
	private static final String RELEASE_SUBKEY = "6D67F8442A6FCC96BD7C1B5E9FCF7C9710E2BD8D";

	/** when the plugin subkey was made, as gpg lists it from keys.openpgp.org */
	private static final Instant PLUGIN_SUBKEY_MADE = Instant.parse("2026-12-23T15:23:44Z");

	/** when the plugin subkey expires, two years later */
	private static final Instant PLUGIN_SUBKEY_EXPIRES = Instant.parse("2028-12-22T15:23:44Z");

	@TempDir
	Path directory;

	@Test
	@DisplayName("the host embeds one key: the release key's certificate, with its plugin signing subkey pinned")
	void embedded_isTheReleaseKey_withThePluginSubkeyPinned() throws IOException
	{
		assertEquals(1, PluginTrust.EMBEDDED.keys().size());
		assertEquals(PLUGIN_SUBKEY, PluginTrust.EMBEDDED.keys().get(0).signingKeyFingerprint());
		assertEquals(RELEASE_KEY, fingerprintOf(certificate().getPrimaryKey()));
	}

	/**
	 * Three keys of the certificate are marked for signing: the primary key, which is marked for
	 * certifying and signing, and the two signing subkeys. Only the pin decides which of them signs
	 * a plugin zip the host trusts; a signature by either of the other two is one by a key that is
	 * not pinned
	 */
	@Test
	@DisplayName("the certificate marks three keys for signing, the primary key and both signing subkeys, and the pin names the plugin subkey")
	void certificate_marksThreeKeysForSigning_andThePinNamesThePluginSubkey() throws IOException
	{
		Set<String> signingKeys = certificate()
			.getSigningKeys(Date.from(Instant.parse("2027-06-01T00:00:00Z"))).stream()
			.map(EmbeddedPluginTrustTest::fingerprintOf).collect(Collectors.toSet());

		assertEquals(Set.of(RELEASE_KEY, RELEASE_SUBKEY, PLUGIN_SUBKEY), signingKeys);
		assertEquals(PLUGIN_SUBKEY, PluginTrust.EMBEDDED.keys().get(0).signingKeyFingerprint());
	}

	@Test
	@DisplayName("the pinned key is a subkey of the embedded certificate, made on 2026-12-23 and expiring on 2028-12-22")
	void pinnedSubkey_isASubkey_withItsCreationAndExpiry() throws IOException
	{
		OpenPGPComponentKey subkey = pinnedSubkey();

		assertFalse(subkey.isPrimaryKey());
		assertEquals(PLUGIN_SUBKEY_MADE, subkey.getCreationTime().toInstant());
		assertEquals(PLUGIN_SUBKEY_EXPIRES, subkey.getKeyExpirationDate().toInstant());
	}

	/**
	 * A key counts for a signature made at a time when it is bound then and marked for signing
	 * then, as the library judges it: {@code isSigningKey} reads only the key flags in effect, so
	 * it still answers true after the expiry, which {@code isBoundAt} takes into account
	 */
	@ParameterizedTest(name = "{0}: a signing key {1}")
	@MethodSource("momentsAroundThePinnedSubkeysLife")
	@DisplayName("the pinned subkey is bound by the release key as a signing key between its creation and its expiry, and not outside")
	void pinnedSubkey_signsOnlyBetweenItsCreationAndItsExpiry(final String moment,
		final boolean signing, final Instant at) throws IOException
	{
		OpenPGPComponentKey subkey = pinnedSubkey();
		Date when = Date.from(at);

		assertEquals(signing, subkey.isBoundAt(when) && subkey.isSigningKey(when), moment);
	}

	static Stream<Arguments> momentsAroundThePinnedSubkeysLife()
	{
		return Stream.of(
			Arguments.of("a day before it was made", false,
				PLUGIN_SUBKEY_MADE.minus(1, ChronoUnit.DAYS)),
			Arguments.of("a day after it was made", true,
				PLUGIN_SUBKEY_MADE.plus(1, ChronoUnit.DAYS)),
			Arguments.of("a day before it expires", true,
				PLUGIN_SUBKEY_EXPIRES.minus(1, ChronoUnit.DAYS)),
			Arguments.of("a day after it expires", false,
				PLUGIN_SUBKEY_EXPIRES.plus(1, ChronoUnit.DAYS)));
	}

	@Test
	@DisplayName("a zip signed by a key the host does not embed is not trusted, and the library read the embedded certificate to say so")
	void judge_zipSignedByAThrowawayKey_isNotTrusted_underTheEmbeddedKey() throws Exception
	{
		OpenPGPKey stranger = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("stranger <stranger@example.invalid>");
		Path zip = PluginZipFixtures.zipOf(directory, "demo-plugin", "a demo plugin");
		Files.writeString(PluginZipTrust.signatureOf(zip),
			ThrowawayOpenPgpKeys.sign(stranger, Files.readAllBytes(zip)),
			StandardCharsets.US_ASCII);

		PluginZipVerdict verdict = PluginZipTrust.judge(zip, PluginTrust.EMBEDDED);

		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome(), verdict.reason());
		assertFalse(verdict.trusted());
		assertTrue(verdict.reason().contains("none of the given ones"), verdict.reason());
	}

	@Test
	@DisplayName("an application without the certificate embeds no key, so a check trusts nothing")
	void embeddedFrom_missingCertificate_isEmpty() throws IOException
	{
		try (URLClassLoader withoutTheCertificate = new URLClassLoader(new URL[0], null))
		{
			assertEquals(PluginTrustSet.EMPTY, PluginTrust.embeddedFrom(withoutTheCertificate));
		}
	}

	@Test
	@DisplayName("an empty certificate embeds no key, so a check trusts nothing")
	void embeddedFrom_emptyCertificate_isEmpty() throws IOException
	{
		Path resource = directory.resolve(PluginTrust.EMBEDDED_CERTIFICATE);
		Files.createDirectories(resource.getParent());
		Files.writeString(resource, "\n", StandardCharsets.US_ASCII);

		try (URLClassLoader withAnEmptyCertificate = new URLClassLoader(
			new URL[] { directory.toUri().toURL() }, null))
		{
			assertEquals(PluginTrustSet.EMPTY, PluginTrust.embeddedFrom(withAnEmptyCertificate));
		}
	}

	@Test
	@DisplayName("a certificate the library cannot read is kept, and every check refuses a signed zip as one that cannot be checked")
	void embeddedFrom_corruptCertificate_makesEveryCheckRefuse() throws Exception
	{
		Path resource = directory.resolve("classes").resolve(PluginTrust.EMBEDDED_CERTIFICATE);
		Files.createDirectories(resource.getParent());
		Files.writeString(resource, "not a certificate\n", StandardCharsets.US_ASCII);
		OpenPGPKey signer = ThrowawayOpenPgpKeys
			.ed25519WithSigningSubkey("signer <signer@example.invalid>");
		Path zip = PluginZipFixtures.zipOf(directory, "demo-plugin", "a demo plugin");
		Files.writeString(PluginZipTrust.signatureOf(zip),
			ThrowawayOpenPgpKeys.sign(signer, Files.readAllBytes(zip)), StandardCharsets.US_ASCII);

		try (URLClassLoader withACorruptCertificate = new URLClassLoader(
			new URL[] { directory.resolve("classes").toUri().toURL() }, null))
		{
			PluginTrustSet embedded = PluginTrust.embeddedFrom(withACorruptCertificate);

			assertEquals(1, embedded.keys().size());
			assertEquals(Outcome.CANNOT_BE_CHECKED, PluginZipTrust.judge(zip, embedded).outcome());
		}
	}

	private static OpenPGPCertificate certificate() throws IOException
	{
		return new BcOpenPGPApi().readKeyOrCertificate()
			.parseCertificate(PluginTrust.EMBEDDED.keys().get(0).armoredCertificate());
	}

	private static OpenPGPComponentKey pinnedSubkey() throws IOException
	{
		OpenPGPComponentKey subkey = certificate().getKeys().stream()
			.filter(key -> PLUGIN_SUBKEY.equals(fingerprintOf(key))).findFirst().orElse(null);
		assertNotNull(subkey, "the embedded certificate has no key " + PLUGIN_SUBKEY);
		return subkey;
	}

	private static String fingerprintOf(final OpenPGPComponentKey key)
	{
		return HexFormat.of().formatHex(key.getPGPPublicKey().getFingerprint())
			.toUpperCase(Locale.ROOT);
	}
}
