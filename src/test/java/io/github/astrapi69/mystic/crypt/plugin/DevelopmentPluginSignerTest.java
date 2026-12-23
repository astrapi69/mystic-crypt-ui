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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.plugin.PluginZipVerdict.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentTrustFile;

/**
 * What the development binding of the plugin trust does (#1093): a throwaway key signs a zip, the
 * trust file carries the key to the host, and everything else, a damaged file included, trusts
 * nothing
 */
class DevelopmentPluginSignerTest
{

	@TempDir
	Path directory;

	@Test
	@DisplayName("a zip signed by a throwaway key is trusted by the set made of that key alone")
	void sign_zip_isTrustedByThatKey() throws Exception
	{
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		Path zip = aPluginZip("demo-plugin-1.0.0.zip");

		signer.sign(zip);
		PluginZipVerdict verdict = PluginZipTrust.judge(zip,
			PluginTrustSet.of(signer.trustedKey()));

		assertEquals(Outcome.SIGNED_BY_TRUSTED_KEY, verdict.outcome(), verdict.reason());
		assertTrue(Files.isRegularFile(PluginZipTrust.signatureOf(zip)));
	}

	@Test
	@DisplayName("the key of another run does not trust the zip: every run makes a key of its own")
	void sign_zip_isNotTrustedByAnotherRunsKey() throws Exception
	{
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		DevelopmentPluginSigner another = DevelopmentPluginSigner.withNewKey();
		Path zip = aPluginZip("demo-plugin-1.0.0.zip");

		signer.sign(zip);
		PluginZipVerdict verdict = PluginZipTrust.judge(zip,
			PluginTrustSet.of(another.trustedKey()));

		assertFalse(verdict.trusted());
		assertEquals(Outcome.SIGNATURE_NOT_VALID, verdict.outcome());
	}

	@Test
	@DisplayName("a zip changed after it was signed is not trusted")
	void sign_zipChangedAfterwards_isNotTrusted() throws Exception
	{
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		Path zip = aPluginZip("demo-plugin-1.0.0.zip");
		signer.sign(zip);

		Files.write(zip, aPluginZipBytes("changed"));
		PluginZipVerdict verdict = PluginZipTrust.judge(zip,
			PluginTrustSet.of(signer.trustedKey()));

		assertFalse(verdict.trusted());
	}

	@Test
	@DisplayName("the trust file written for a key reads back as that key, and its zip is trusted through it")
	void trustFile_roundTrip_trustsTheSignedZip() throws Exception
	{
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		Path zip = aPluginZip("demo-plugin-1.0.0.zip");
		signer.sign(zip);

		DevelopmentTrustFile.write(directory, List.of(signer.trustedKey()));
		List<PluginTrustSet.Key> read = DevelopmentTrustFile.read(directory);

		assertEquals(List.of(signer.trustedKey()), read);
		assertTrue(PluginZipTrust.judge(zip, new PluginTrustSet(read)).trusted());
	}

	@Test
	@DisplayName("two keys written come back as two keys, in order")
	void trustFile_twoKeys_comeBackInOrder() throws Exception
	{
		PluginTrustSet.Key first = DevelopmentPluginSigner.withNewKey().trustedKey();
		PluginTrustSet.Key second = DevelopmentPluginSigner.withNewKey().trustedKey();

		DevelopmentTrustFile.write(directory, List.of(first, second));

		assertEquals(List.of(first, second), DevelopmentTrustFile.read(directory));
	}

	@Test
	@DisplayName("no trust file means no key")
	void trustFile_absent_holdsNoKey()
	{
		assertEquals(List.of(), DevelopmentTrustFile.read(directory));
	}

	@ParameterizedTest(name = "damaged file {index}")
	@ValueSource(strings = { "", "another header\nkey 0000000000000000000000000000000000000000\n",
			"mystic-crypt-ui development plugin trust v1\nkey not-a-fingerprint\n-----BEGIN PGP PUBLIC KEY BLOCK-----\nx\n-----END PGP PUBLIC KEY BLOCK-----\n",
			"mystic-crypt-ui development plugin trust v1\nsomething else\n",
			"mystic-crypt-ui development plugin trust v1\nkey 0000000000000000000000000000000000000000\n-----BEGIN PGP PUBLIC KEY BLOCK-----\ncut off\n" })
	@DisplayName("a damaged trust file holds no key at all, not the keys before the damage")
	void trustFile_damaged_holdsNoKey(final String content) throws Exception
	{
		Files.writeString(directory.resolve(DevelopmentTrustFile.FILE_NAME), content,
			StandardCharsets.US_ASCII);

		assertEquals(List.of(), DevelopmentTrustFile.read(directory));
	}

	@Test
	@DisplayName("a damaged second entry takes the first one with it")
	void trustFile_damagedSecondEntry_holdsNoKey() throws Exception
	{
		PluginTrustSet.Key first = DevelopmentPluginSigner.withNewKey().trustedKey();
		DevelopmentTrustFile.write(directory, List.of(first));
		Path file = directory.resolve(DevelopmentTrustFile.FILE_NAME);
		Files.writeString(file, Files.readString(file, StandardCharsets.UTF_8) + "key broken\n",
			StandardCharsets.UTF_8);

		assertEquals(List.of(), DevelopmentTrustFile.read(directory));
	}

	@Test
	@DisplayName("a trust file that is a directory is no key")
	void trustFile_aDirectory_holdsNoKey() throws Exception
	{
		Files.createDirectory(directory.resolve(DevelopmentTrustFile.FILE_NAME));

		assertEquals(List.of(), DevelopmentTrustFile.read(directory));
	}

	private Path aPluginZip(final String name) throws IOException
	{
		Path zip = directory.resolve(name);
		Files.write(zip, aPluginZipBytes("a demo plugin"));
		return zip;
	}

	private static byte[] aPluginZipBytes(final String description) throws IOException
	{
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream out = new ZipOutputStream(bytes))
		{
			out.putNextEntry(new ZipEntry("plugin.properties"));
			out.write(("plugin.id=demo-plugin\nplugin.version=1.0.0\nplugin.description="
				+ description + "\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return bytes.toByteArray();
	}
}
