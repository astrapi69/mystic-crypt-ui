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
import java.nio.file.LinkOption;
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
	 *             if the zip is no readable regular file, is larger than a plugin zip can be, or
	 *             cannot be copied
	 */
	public static PluginZipAdmission examine(final Path chosenZip, final PluginTrustSet trust,
		final PluginZipConsent consent) throws IOException
	{
		Objects.requireNonNull(trust, "trust");
		Objects.requireNonNull(consent, "consent");
		Path directory = Files.createTempDirectory("plugin-install-");
		try
		{
			Path copy = PluginZipCopy.copyForJudging(chosenZip, directory, true);
			PluginZipVerdict verdict = PluginZipTrust.judge(copy, trust);
			boolean consented = !verdict.trusted() && acceptedBefore(consent, verdict.sha256());
			return new PluginZipAdmission(directory, copy, verdict, consent, consented);
		}
		catch (IOException | RuntimeException failed)
		{
			remove(directory);
			throw failed;
		}
	}

	/**
	 * Whether the user accepted this content before; a record that cannot be read counts as no
	 * consent, as at the start, so that it asks again instead of stopping the install
	 */
	private static boolean acceptedBefore(final PluginZipConsent consent, final String sha256)
	{
		try
		{
			return consent.isAccepted(sha256);
		}
		catch (IOException | RuntimeException unreadable)
		{
			LOGGER.log(Level.WARNING, unreadable,
				() -> "the consent record cannot be read, so no zip counts as accepted: "
					+ unreadable.getMessage());
			return false;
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
	 * The outcome of the judgement
	 *
	 * @return the outcome
	 */
	public PluginZipVerdict.Outcome outcome()
	{
		return verdict.outcome();
	}

	/**
	 * The library's words for why the zip is not trusted, empty for a trusted zip
	 *
	 * @return the reason, in English
	 */
	public String reason()
	{
		return verdict.reason();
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

	/** A step of an installation that can fail */
	@FunctionalInterface
	public interface InstallStep
	{
		/**
		 * Runs the step
		 *
		 * @throws IOException
		 *             if the step fails
		 */
		void run() throws IOException;
	}

	/**
	 * Installs the judged copy at the target and runs the step that checks it in place. When the
	 * user accepted this content just now, the acceptance is recorded first, since the check in
	 * place reads it, and it is taken back, with the files this call put into the plugins
	 * directory, when the copy or the step fails: an acceptance given for an install that did not
	 * happen must not outlive it
	 *
	 * @param target
	 *            the zip's place in the plugins directory
	 * @param userAccepts
	 *            whether the user accepted this content just now
	 * @param checkInPlace
	 *            the step that runs after the copy, for example the check of the zip in place
	 * @throws IOException
	 *             if a file cannot be written or the step fails
	 */
	public void install(final Path target, final boolean userAccepts,
		final InstallStep checkInPlace) throws IOException
	{
		Path signatureTarget = PluginZipTrust.signatureOf(target);
		boolean zipWasThere = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
		boolean signatureWasThere = Files.exists(signatureTarget, LinkOption.NOFOLLOW_LINKS);
		if (userAccepts)
		{
			accept();
		}
		try
		{
			installInto(target);
			checkInPlace.run();
		}
		catch (IOException | RuntimeException failed)
		{
			if (userAccepts)
			{
				withdrawQuietly(failed);
			}
			if (!zipWasThere)
			{
				removeQuietly(target, failed);
			}
			if (!signatureWasThere)
			{
				removeQuietly(signatureTarget, failed);
			}
			throw failed;
		}
	}

	private void withdrawQuietly(final Exception failed)
	{
		try
		{
			consent.withdraw(verdict.sha256());
		}
		catch (IOException | RuntimeException stays)
		{
			failed.addSuppressed(stays);
		}
	}

	private static void removeQuietly(final Path file, final Exception failed)
	{
		try
		{
			Files.deleteIfExists(file);
		}
		catch (IOException stays)
		{
			failed.addSuppressed(stays);
		}
	}

	/**
	 * Puts the judged copy and its signature into the plugins directory under the given name; a
	 * signature that lies there from an earlier zip of this name is removed when this zip has none.
	 * Both files are written beside their places first, and the old ones are moved aside while the
	 * new ones move in, so a failure leaves the old zip and its signature as they were and never a
	 * zip with the signature of another
	 *
	 * @param target
	 *            the zip's place in the plugins directory
	 * @throws IOException
	 *             if a file cannot be written
	 */
	public void installInto(final Path target) throws IOException
	{
		installInto(target, () -> {
		});
	}

	/**
	 * As {@link #installInto(Path)}, running the step after the signature moved in and before the
	 * zip does, so that a test can fail the install between the two files
	 */
	void installInto(final Path target, final InstallStep betweenTheFiles) throws IOException
	{
		Path signatureTarget = PluginZipTrust.signatureOf(target);
		Path signature = PluginZipTrust.signatureOf(judgedZip);
		boolean signed = Files.isRegularFile(signature);
		Path stagedZip = hiddenBeside(target, ".part");
		Path stagedSignature = hiddenBeside(signatureTarget, ".part");
		Path zipBackup = hiddenBeside(target, ".old");
		Path signatureBackup = hiddenBeside(signatureTarget, ".old");
		boolean zipBackedUp = false;
		boolean signatureBackedUp = false;
		boolean signaturePlaced = false;
		boolean zipPlaced = false;
		try
		{
			Files.copy(judgedZip, stagedZip, StandardCopyOption.REPLACE_EXISTING);
			if (signed)
			{
				Files.copy(signature, stagedSignature, StandardCopyOption.REPLACE_EXISTING);
			}
			zipBackedUp = moveAside(target, zipBackup);
			signatureBackedUp = moveAside(signatureTarget, signatureBackup);
			if (signed)
			{
				Files.move(stagedSignature, signatureTarget);
				signaturePlaced = true;
			}
			betweenTheFiles.run();
			Files.move(stagedZip, target);
			zipPlaced = true;
			Files.deleteIfExists(zipBackup);
			Files.deleteIfExists(signatureBackup);
		}
		catch (IOException | RuntimeException failed)
		{
			putBack(target, zipPlaced, zipBackedUp, zipBackup, failed);
			putBack(signatureTarget, signaturePlaced, signatureBackedUp, signatureBackup, failed);
			throw failed;
		}
		finally
		{
			deleteHidden(stagedZip);
			deleteHidden(stagedSignature);
		}
	}

	/** A hidden file beside the place, which no zip name and no plugin directory name matches */
	private static Path hiddenBeside(final Path place, final String suffix)
	{
		return place.resolveSibling("." + place.getFileName() + suffix);
	}

	/** Moves the file out of the way, true when there was one */
	private static boolean moveAside(final Path place, final Path backup) throws IOException
	{
		if (!Files.exists(place, LinkOption.NOFOLLOW_LINKS))
		{
			return false;
		}
		Files.move(place, backup, StandardCopyOption.REPLACE_EXISTING);
		return true;
	}

	/** Takes back what a failed install changed at the place: the new file out, the old one in */
	private static void putBack(final Path place, final boolean placed, final boolean backedUp,
		final Path backup, final Exception failed)
	{
		try
		{
			if (placed)
			{
				Files.deleteIfExists(place);
			}
			if (backedUp)
			{
				Files.move(backup, place, StandardCopyOption.REPLACE_EXISTING);
			}
		}
		catch (IOException stays)
		{
			failed.addSuppressed(stays);
		}
	}

	private static void deleteHidden(final Path file)
	{
		try
		{
			Files.deleteIfExists(file);
		}
		catch (IOException stays)
		{
			LOGGER.log(Level.INFO, stays, () -> file + " stays: " + stays.getMessage());
		}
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
