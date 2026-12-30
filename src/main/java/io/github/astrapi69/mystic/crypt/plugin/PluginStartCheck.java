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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.file.delete.DeleteFileExtensions;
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
 * <li>a directory with no passing zip beside it, which pf4j would load as it is, is refused, and so
 * is a directory that is or holds a link, and two zips that own one name</li>
 * <li>of several passing zips that hold the same plugin only the one of the highest version is
 * loaded ({@link HighestPluginVersion}, #1614)</li>
 * </ol>
 * Each zip is copied once and the copy is judged and unpacked, so what is unpacked is what was
 * judged. Nothing of a refused zip or directory is loaded, whatever an earlier start unpacked from
 * it. The limit of the record stays: the consent record lies in the writable configuration
 * directory, and a process that runs as the user can write there too.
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
		return run(pluginsDirectory, trust, consent, zip -> {
		});
	}

	/**
	 * As {@link #run(Path, PluginTrustSet, PluginZipConsent)}, calling the hook for each zip after
	 * it was judged and before it is unpacked, so a test can change the zip in between
	 */
	static PluginStartReport run(final Path pluginsDirectory, final PluginTrustSet trust,
		final PluginZipConsent consent, final Consumer<Path> afterJudging) throws IOException
	{
		if (!Files.isDirectory(pluginsDirectory))
		{
			return PluginStartReport.NOT_CHECKED;
		}
		PluginArchives.removeWhatWasMovedAside(pluginsDirectory);
		List<Path> zips = zipsOf(pluginsDirectory);
		Map<Path, Path> clashing = clashingNames(zips);
		List<ZipStatus> checked = new ArrayList<>();
		for (Path zip : zips)
		{
			checked.add(clashing.containsKey(zip)
				? nameClash(zip, clashing.get(zip))
				: checkOne(zip, trust, consent, afterJudging));
		}
		List<ZipStatus> statuses = HighestPluginVersion.of(checked);
		List<Path> loadable = statuses.stream().filter(ZipStatus::loaded)
			.map(status -> PluginArchives.directoryOf(status.zip())).toList();
		return new PluginStartReport(statuses, loadable,
			directoriesWithoutAZip(pluginsDirectory, statuses));
	}

	/**
	 * Judges one zip and unpacks it when it passes, reading the zip once: the file is copied to a
	 * directory only this process can enter, and the copy is judged and unpacked, so what runs is
	 * what the signature covers, whatever happens to the zip in the plugins directory meanwhile
	 *
	 * @param zip
	 *            the plugin zip
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 * @return what became of the zip
	 */
	static ZipStatus checkOne(final Path zip, final PluginTrustSet trust,
		final PluginZipConsent consent)
	{
		return checkOne(zip, trust, consent, judgedZip -> {
		});
	}

	/**
	 * Checks one zip that lies in the plugins directory, as the start does, after an install put it
	 * there: a name it owns that another zip of the directory owns too refuses it
	 *
	 * @param zip
	 *            the plugin zip in the plugins directory
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 * @return what became of the zip
	 * @throws IOException
	 *             if the plugins directory cannot be listed
	 */
	static ZipStatus checkInPlace(final Path zip, final PluginTrustSet trust,
		final PluginZipConsent consent) throws IOException
	{
		Path parent = zip.toAbsolutePath().normalize().getParent();
		Map<Path, Path> clashing = clashingNames(
			zipsOf(parent).stream().map(other -> other.toAbsolutePath().normalize()).toList());
		Path clashesWith = clashing.get(zip.toAbsolutePath().normalize());
		return clashesWith == null ? checkOne(zip, trust, consent) : nameClash(zip, clashesWith);
	}

	private static ZipStatus checkOne(final Path zip, final PluginTrustSet trust,
		final PluginZipConsent consent, final Consumer<Path> afterJudging)
	{
		Path privateDirectory;
		try
		{
			privateDirectory = Files.createTempDirectory("plugin-zip-");
		}
		catch (IOException noRoom)
		{
			return unreadable(zip, noRoom);
		}
		try
		{
			Path copy = PluginZipCopy.copyForJudging(zip, privateDirectory, false);
			ZipStatus judged = statusOf(zip, copy, trust, consent);
			afterJudging.accept(zip);
			return unpacked(judged, copy);
		}
		catch (IOException | RuntimeException unreadable)
		{
			return unreadable(zip, unreadable);
		}
		finally
		{
			deleteQuietly(privateDirectory);
		}
	}

	private static void deleteQuietly(final Path directory)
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

	private static ZipStatus unreadable(final Path zip, final Exception failed)
	{
		return new ZipStatus(zip, Standing.NOT_LOADED, Reason.UNREADABLE,
			failed.getMessage() == null ? failed.toString() : failed.getMessage(), "", "");
	}

	/**
	 * The zips that share a name of those they own: the directory a zip is unpacked into, the two
	 * records beside it, and the zip's own file and signature. Names are compared without regard to
	 * case, since two names that differ in case only are one on a file system that ignores it. Each
	 * such zip maps to another that shares a name with it
	 */
	private static Map<Path, Path> clashingNames(final List<Path> zips)
	{
		Map<String, Set<Path>> owners = new HashMap<>();
		for (Path zip : zips)
		{
			for (Path owned : namesOwnedBy(zip))
			{
				owners.computeIfAbsent(owned.getFileName().toString().toLowerCase(Locale.ROOT),
					name -> new LinkedHashSet<>()).add(zip);
			}
		}
		Map<Path, Path> clashing = new HashMap<>();
		for (Set<Path> sharing : owners.values())
		{
			if (sharing.size() > 1)
			{
				for (Path zip : sharing)
				{
					clashing.putIfAbsent(zip, sharing.stream().filter(other -> !other.equals(zip))
						.findFirst().orElseThrow());
				}
			}
		}
		return clashing;
	}

	/**
	 * What a zip owns beside the directory it is unpacked into and the two records of that
	 * directory: its own file and its signature, which unpacking another zip into a directory of
	 * that name would move aside and delete
	 */
	private static List<Path> namesOwnedBy(final Path zip)
	{
		Path directory = PluginArchives.directoryOf(zip);
		return List.of(directory, PluginArchives.recordOf(directory),
			PluginArchives.filesRecordOf(directory), zip, PluginZipTrust.signatureOf(zip));
	}

	private static ZipStatus nameClash(final Path zip, final Path other)
	{
		return new ZipStatus(zip, Standing.NOT_LOADED, Reason.NAME_CLASH,
			"a name it owns is also owned by " + other.getFileName(), "", "");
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

	/** Judges the copy of the zip; the status names the zip itself */
	private static ZipStatus statusOf(final Path zip, final Path copy, final PluginTrustSet trust,
		final PluginZipConsent consent) throws IOException
	{
		PluginZipVerdict verdict = PluginZipTrust.judge(copy, trust);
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
	 * Unpacks the judged copy of a zip that passes into the directory beside the zip, verifying
	 * that directory; a zip that cannot be unpacked, or whose directory is in use, is not loaded,
	 * since the directory beside it is then not what the verified zip holds, and a directory that
	 * is or holds a link is neither loaded nor touched
	 */
	private static ZipStatus unpacked(final ZipStatus status, final Path copy)
	{
		if (!status.loaded())
		{
			return status;
		}
		Path directory = PluginArchives.directoryOf(status.zip());
		try
		{
			Optional<Path> link = PluginDirectoryDigest.firstLinkIn(directory);
			if (link.isPresent())
			{
				return new ZipStatus(status.zip(), Standing.NOT_LOADED, Reason.UNSAFE_DIRECTORY,
					link.get() + " is a link", status.sha256(), status.signingKeyFingerprint());
			}
			if (PluginArchives.unpackIfChanged(copy, directory,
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
