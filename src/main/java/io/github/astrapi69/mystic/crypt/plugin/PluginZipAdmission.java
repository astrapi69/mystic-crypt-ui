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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.file.delete.DeleteFileExtensions;

/**
 * A plugin zip the user chose to install, judged before anything of it reaches the plugins
 * directory (#1093): the zip and the {@code .asc} beside it are copied once into a temporary
 * directory of this process, the copy is judged against the trust set, and what is installed later
 * is that copy, so the bytes installed are the bytes judged.
 * <p>
 * A zip passes when a trusted key signed it or when the user accepted exactly this content before
 * (the consent record). Any other zip is installed only after the user accepted it in a dialog,
 * which {@link #accept()} writes to the consent record. No Swing type appears here: the dialog is
 * the caller's.
 */
public final class PluginZipAdmission implements AutoCloseable
{

	private static final Logger LOGGER = Logger.getLogger(PluginZipAdmission.class.getName());

	private final Path privateDirectory;

	private final Path judgedZip;

	private final PluginZipVerdict verdict;

	private final PluginZipConsent consent;

	private final boolean consented;

	private PluginZipAdmission(final Path privateDirectory, final Path judgedZip,
		final PluginZipVerdict verdict, final PluginZipConsent consent, final boolean consented)
	{
		this.privateDirectory = privateDirectory;
		this.judgedZip = judgedZip;
		this.verdict = verdict;
		this.consent = consent;
		this.consented = consented;
	}

	/**
	 * Copies the chosen zip and the signature beside it, and judges the copy
	 *
	 * @param chosenZip
	 *            the zip the user chose
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 * @return the admission; close it to remove the copy
	 * @throws IOException
	 *             if the zip is no readable file or cannot be copied
	 */
	public static PluginZipAdmission examine(final Path chosenZip, final PluginTrustSet trust,
		final PluginZipConsent consent) throws IOException
	{
		Objects.requireNonNull(trust, "trust");
		Objects.requireNonNull(consent, "consent");
		if (!Files.isRegularFile(chosenZip))
		{
			throw new IOException(chosenZip + " is not a file");
		}
		Path directory = Files.createTempDirectory("plugin-install-");
		try
		{
			Path copy = directory.resolve(chosenZip.getFileName().toString());
			Files.copy(chosenZip, copy);
			Path signature = PluginZipTrust.signatureOf(chosenZip);
			if (Files.isRegularFile(signature))
			{
				Files.copy(signature, PluginZipTrust.signatureOf(copy));
			}
			PluginZipVerdict verdict = PluginZipTrust.judge(copy, trust);
			boolean consented = !verdict.trusted() && consent.isAccepted(verdict.sha256());
			return new PluginZipAdmission(directory, copy, verdict, consent, consented);
		}
		catch (IOException | RuntimeException failed)
		{
			remove(directory);
			throw failed;
		}
	}

	/**
	 * The copy that was judged, under the name of the chosen zip: read the plugin descriptor from
	 * it, never from the chosen file
	 *
	 * @return the judged copy
	 */
	public Path judgedZip()
	{
		return judgedZip;
	}

	/**
	 * The file name of the chosen zip
	 *
	 * @return the name
	 */
	public String fileName()
	{
		return judgedZip.getFileName().toString();
	}

	/**
	 * The SHA-256 of the content that was judged
	 *
	 * @return lower case hex
	 */
	public String sha256()
	{
		return verdict.sha256();
	}

	/**
	 * The fingerprint of the key that made a valid signature, even one nobody trusts
	 *
	 * @return the full fingerprint, empty when there is no valid signature
	 */
	public String signingKeyFingerprint()
	{
		return verdict.signingKeyFingerprint();
	}

	/**
	 * Whether the zip may be installed without asking: a trusted key signed it, or the user
	 * accepted exactly this content before
	 *
	 * @return true when no question is needed
	 */
	public boolean passes()
	{
		return verdict.trusted() || consented;
	}

	/**
	 * Records the user's acceptance of exactly this content in the consent record
	 *
	 * @throws IOException
	 *             if the record cannot be written
	 */
	public void accept() throws IOException
	{
		consent.accept(verdict.sha256());
	}

	/**
	 * Puts the judged copy and its signature into the plugins directory under the given name; a
	 * signature that lies there from an earlier zip of this name is removed when this zip has none
	 *
	 * @param target
	 *            the zip's place in the plugins directory
	 * @throws IOException
	 *             if a file cannot be written
	 */
	public void installInto(final Path target) throws IOException
	{
		Path signature = PluginZipTrust.signatureOf(judgedZip);
		if (Files.isRegularFile(signature))
		{
			Files.copy(signature, PluginZipTrust.signatureOf(target),
				StandardCopyOption.REPLACE_EXISTING);
		}
		else
		{
			Files.deleteIfExists(PluginZipTrust.signatureOf(target));
		}
		Files.copy(judgedZip, target, StandardCopyOption.REPLACE_EXISTING);
	}

	/** Removes the copy */
	@Override
	public void close()
	{
		remove(privateDirectory);
	}

	private static void remove(final Path directory)
	{
		try
		{
			DeleteFileExtensions.delete(directory);
		}
		catch (IOException stays)
		{
			LOGGER.log(Level.INFO, stays,
				() -> directory + " stays in the temporary directory: " + stays.getMessage());
		}
	}
}
