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
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/**
 * The check at the start of the application and of the command line (#1093), made before anything
 * is unpacked and before pf4j loads a plugin:
 * <ol>
 * <li>every plugin zip of the directory is judged by its detached signature against the trust set;
 * a zip no trusted key signed is still loaded when the user accepted exactly its content (the
 * consent record), and is then reported as installed by the user</li>
 * <li>only the zips that pass are unpacked, and a directory unpacked from one is unpacked again
 * when it no longer holds what it held (T3 of the threat model), so a plugin directory changed
 * afterwards is replaced by the verified zip's content, never loaded as it is</li>
 * <li>a directory with no passing zip beside it, which pf4j would load as it is, is refused</li>
 * </ol>
 * Nothing of a refused zip or directory is loaded, whatever an earlier start unpacked from it. The
 * limit of the record stays: the consent record lies in the writable configuration directory, and a
 * process that runs as the user can write there too.
 */
public final class PluginStartCheck
{

	private static final Logger LOGGER = Logger.getLogger(PluginStartCheck.class.getName());

	private PluginStartCheck()
	{
	}

	/**
	 * Checks the plugins directory and unpacks what passes
	 *
	 * @param pluginsDirectory
	 *            the plugins directory; nothing is loadable when it does not exist
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 * @return what became of each zip and which directories may be loaded
	 * @throws IOException
	 *             if the directory cannot be listed
	 */
	public static PluginStartReport run(final Path pluginsDirectory, final PluginTrustSet trust,
		final PluginZipConsent consent) throws IOException
	{
		if (!Files.isDirectory(pluginsDirectory))
		{
			return PluginStartReport.NOT_CHECKED;
		}
		PluginArchives.removeWhatWasMovedAside(pluginsDirectory);
		List<ZipStatus> statuses = new ArrayList<>();
		List<Path> loadable = new ArrayList<>();
		for (Path zip : zipsOf(pluginsDirectory))
		{
			ZipStatus status = unpacked(statusOf(zip, trust, consent));
			statuses.add(status);
			if (status.loaded())
			{
				loadable.add(PluginArchives.directoryOf(zip));
			}
		}
		return new PluginStartReport(statuses, loadable,
			directoriesWithoutAZip(pluginsDirectory, statuses));
	}

	private static List<Path> zipsOf(final Path pluginsDirectory) throws IOException
	{
		List<Path> zips = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(pluginsDirectory,
			entry -> PluginArchives.isZipName(entry) && !Files.isDirectory(entry)))
		{
			stream.forEach(zips::add);
		}
		Collections.sort(zips);
		return zips;
	}

	private static ZipStatus statusOf(final Path zip, final PluginTrustSet trust,
		final PluginZipConsent consent)
	{
		PluginZipVerdict verdict;
		try
		{
			verdict = PluginZipTrust.judge(zip, trust);
		}
		catch (IOException unreadable)
		{
			return new ZipStatus(zip, Standing.NOT_LOADED, Reason.UNREADABLE,
				unreadable.getMessage() == null ? unreadable.toString() : unreadable.getMessage(),
				"", "");
		}
		if (verdict.trusted())
		{
			return new ZipStatus(zip, Standing.SIGNED, Reason.NONE, "", verdict.sha256(),
				verdict.signingKeyFingerprint());
		}
		if (acceptedByTheUser(consent, verdict))
		{
			return new ZipStatus(zip, Standing.INSTALLED_BY_USER, Reason.NONE, verdict.reason(),
				verdict.sha256(), "");
		}
		return new ZipStatus(zip, Standing.NOT_LOADED, reasonOf(verdict), verdict.reason(),
			verdict.sha256(), "");
	}

	private static boolean acceptedByTheUser(final PluginZipConsent consent,
		final PluginZipVerdict verdict)
	{
		try
		{
			return consent.isAccepted(verdict.sha256());
		}
		catch (IOException | RuntimeException unreadable)
		{
			LOGGER.log(Level.WARNING, unreadable,
				() -> "the consent record cannot be read, so no zip counts as accepted: "
					+ unreadable.getMessage());
			return false;
		}
	}

	private static Reason reasonOf(final PluginZipVerdict verdict)
	{
		return switch (verdict.outcome())
		{
			case NO_SIGNATURE_FILE -> Reason.NO_SIGNATURE_FILE;
			case SIGNATURE_NOT_VALID -> Reason.SIGNATURE_NOT_VALID;
			case SIGNING_KEY_NOT_PINNED -> Reason.SIGNING_KEY_NOT_PINNED;
			case CANNOT_BE_CHECKED, SIGNED_BY_TRUSTED_KEY -> Reason.CANNOT_BE_CHECKED;
		};
	}

	/**
	 * Unpacks a zip that passes, verifying the directory it is unpacked into; a zip that cannot be
	 * unpacked, or whose directory is in use, is not loaded, since the directory beside it is then
	 * not what the verified zip holds
	 */
	private static ZipStatus unpacked(final ZipStatus status)
	{
		if (!status.loaded())
		{
			return status;
		}
		try
		{
			if (PluginArchives.unpackIfChanged(status.zip(),
				true) == PluginArchives.Outcome.AFTER_RESTART)
			{
				return notUnpacked(status, "the directory is in use and cannot be replaced");
			}
			return status;
		}
		catch (IOException failed)
		{
			LOGGER.log(Level.WARNING, failed,
				() -> status.zip() + " cannot be unpacked: " + failed.getMessage());
			return notUnpacked(status,
				failed.getMessage() == null ? failed.toString() : failed.getMessage());
		}
	}

	private static ZipStatus notUnpacked(final ZipStatus status, final String detail)
	{
		return new ZipStatus(status.zip(), Standing.NOT_LOADED, Reason.NOT_UNPACKED, detail,
			status.sha256(), status.signingKeyFingerprint());
	}

	/**
	 * The directories of the plugins directory that no zip beside them accounts for, hidden ones
	 * (what a replacement moved aside) left out
	 */
	private static List<Path> directoriesWithoutAZip(final Path pluginsDirectory,
		final List<ZipStatus> statuses) throws IOException
	{
		Set<Path> accounted = new HashSet<>();
		for (ZipStatus status : statuses)
		{
			accounted.add(PluginArchives.directoryOf(status.zip()));
		}
		List<Path> refused = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(pluginsDirectory,
			entry -> Files.isDirectory(entry) && !entry.getFileName().toString().startsWith(".")))
		{
			for (Path directory : stream)
			{
				if (!accounted.contains(directory))
				{
					refused.add(directory);
				}
			}
		}
		Collections.sort(refused);
		return refused;
	}
}
