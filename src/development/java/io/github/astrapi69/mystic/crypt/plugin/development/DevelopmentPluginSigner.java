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
package io.github.astrapi69.mystic.crypt.plugin.development;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPApi;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.SignatureParameters;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;

import io.github.astrapi69.mystic.crypt.plugin.PluginTrustSet;
import io.github.astrapi69.mystic.crypt.plugin.PluginZipTrust;

/**
 * Signs plugin zips with a key made for the run and kept in memory only (#1093): the key of a
 * development build, which is never the plugin signing key of a release. It has no passphrase
 * because it never leaves the process that made it; the file of its public part, which
 * {@link DevelopmentTrustFile} writes, is all that outlives the run.
 * <p>
 * Used by {@code make run}, through {@link #main}, which signs the zips of the isolated profile and
 * trusts the key there, and by the end-to-end suites, which sign the zips they install. Like every
 * class of the {@code development} source set it is not in the jar of a release version.
 */
public final class DevelopmentPluginSigner
{

	private static final OpenPGPApi API = new BcOpenPGPApi();

	private final OpenPGPKey key;

	private DevelopmentPluginSigner(final OpenPGPKey key)
	{
		this.key = key;
	}

	/**
	 * Makes a signer with a new key: an Ed25519 primary key that certifies and an Ed25519 subkey
	 * that signs, the shape gpg gives a new key, made a day ago so that a signature made now is
	 * younger than the key
	 *
	 * @return the signer
	 * @throws IOException
	 *             if the key cannot be made
	 */
	public static DevelopmentPluginSigner withNewKey() throws IOException
	{
		try
		{
			Date aDayAgo = Date.from(Instant.now().minus(1, ChronoUnit.DAYS));
			return new DevelopmentPluginSigner(API.generateKey(PublicKeyPacket.VERSION_4, aDayAgo)
				.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
				.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
				.addUserId("mystic-crypt-ui development plugins <development@example.invalid>")
				.build());
		}
		catch (PGPException failed)
		{
			throw new IOException("the development signing key cannot be made: " + failed, failed);
		}
	}

	/**
	 * The entry of the trust set that trusts this signer's signing key and no other
	 *
	 * @return the armored certificate and the full fingerprint of the signing key
	 * @throws IOException
	 *             if the certificate cannot be written out
	 */
	public PluginTrustSet.Key trustedKey() throws IOException
	{
		// line ends as the trust file writes them, whatever the platform's line separator is, so
		// that the key read back from the file equals the key written to it
		String certificate = key.toCertificate().toAsciiArmoredString().strip().replace("\r\n",
			"\n") + "\n";
		return new PluginTrustSet.Key(certificate, HexFormat.of().withUpperCase()
			.formatHex(signingKey().getPGPPublicKey().getFingerprint()));
	}

	/**
	 * Writes the detached signature of the zip beside it, replacing an older one
	 *
	 * @param zip
	 *            the plugin zip
	 * @throws IOException
	 *             if the zip cannot be read or the signature cannot be made or written
	 */
	public void sign(final Path zip) throws IOException
	{
		try
		{
			String armored = API.createDetachedSignature()
				.addSigningKey(key.getSecretKey(signingKey()), (char[])null,
					new SignatureParameters.Callback()
					{
						@Override
						public SignatureParameters apply(final SignatureParameters parameters)
						{
							return parameters;
						}
					})
				.sign(new ByteArrayInputStream(Files.readAllBytes(zip))).get(0)
				.toAsciiArmoredString();
			Files.writeString(PluginZipTrust.signatureOf(zip), armored, StandardCharsets.US_ASCII);
		}
		catch (PGPException failed)
		{
			throw new IOException(zip + " cannot be signed: " + failed, failed);
		}
	}

	private OpenPGPComponentKey signingKey()
	{
		List<OpenPGPComponentKey> signingKeys = key.getSigningKeys();
		return signingKeys.get(signingKeys.size() - 1);
	}

	/**
	 * Signs every plugin zip of the plugins directory with a new key and trusts that key in the
	 * directory that holds the plugins directory, the way the host reads it: the helper of the
	 * tests that put plugin zips on disk themselves
	 *
	 * @param pluginsDirectory
	 *            the plugins directory, whose parent is the configuration directory
	 * @throws IOException
	 *             if a zip cannot be signed or the trust file cannot be written
	 */
	public static void signAndTrustAllIn(final Path pluginsDirectory) throws IOException
	{
		DevelopmentPluginSigner signer = withNewKey();
		try (Stream<Path> files = Files.list(pluginsDirectory))
		{
			for (Path zip : files.filter(file -> file.getFileName().toString().endsWith(".zip"))
				.toList())
			{
				signer.sign(zip);
			}
		}
		DevelopmentTrustFile.write(pluginsDirectory.toAbsolutePath().getParent(),
			List.of(signer.trustedKey()));
	}

	/**
	 * Signs the given plugin zips with a new key and trusts that key in the given configuration
	 * directory, replacing the trust file there: the step of {@code make run} between building the
	 * plugins and starting the application
	 *
	 * @param arguments
	 *            the configuration directory, then the plugin zips to sign
	 * @throws IOException
	 *             if a zip cannot be signed or the trust file cannot be written
	 */
	public static void main(final String... arguments) throws IOException
	{
		if (arguments.length < 2)
		{
			System.err.println(
				"usage: DevelopmentPluginSigner <configuration directory> " + "<plugin zip>...");
			System.exit(2);
			return;
		}
		DevelopmentPluginSigner signer = withNewKey();
		for (int index = 1; index < arguments.length; index++)
		{
			signer.sign(Path.of(arguments[index]));
		}
		DevelopmentTrustFile.write(Path.of(arguments[0]), List.of(signer.trustedKey()));
		System.out.println("==> " + (arguments.length - 1)
			+ " plugin zips signed with a key made for" + " this run, trusted in " + arguments[0]);
	}
}
