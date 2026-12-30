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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the check at the start made of the plugins directory (#1093): per plugin zip whether it is
 * loaded and why not, which directories pf4j may load, and which directories were refused because
 * no verified zip stands beside them. The window shows it in Settings > Plugins, and the command
 * line prints what is refused.
 *
 * @param zips
 *            the plugin zips of the directory, in name order
 * @param loadableDirectories
 *            the directories unpacked from a zip that is loaded, and verified to hold what that zip
 *            holds: the only ones the plugin manager loads from
 * @param refusedDirectories
 *            the directories that no verified zip stands beside, which are not loaded
 */
public record PluginStartReport(List<ZipStatus> zips, List<Path> loadableDirectories,
	List<Path> refusedDirectories) {

	/** The report of a directory that was not checked: nothing is loadable */
	public static final PluginStartReport NOT_CHECKED = new PluginStartReport(List.of(), List.of(),
		List.of());

	/** Why a plugin zip is loaded or is not */
	public enum Standing
	{
		/** a trusted key signed it: loaded */
		SIGNED,
		/**
		 * no trusted key signed it, and the user accepted exactly this content (the consent
		 * record): loaded, and shown as unsigned, installed by the user, at every start
		 */
		INSTALLED_BY_USER,
		/** not loaded, for the reason the status gives */
		NOT_LOADED
	}

	/** The reasons a zip is not loaded */
	public enum Reason
	{
		/** no value: the zip is loaded */
		NONE,
		/** no {@code <zip>.asc} beside it, and the user never accepted this content */
		NO_SIGNATURE_FILE,
		/** the signature does not verify for this content, or is by a key that is not trusted */
		SIGNATURE_NOT_VALID,
		/** the signature is valid but not by the pinned signing key of a trusted certificate */
		SIGNING_KEY_NOT_PINNED,
		/** the check could not be made: no trusted key, or a signature file that cannot be read */
		CANNOT_BE_CHECKED,
		/** the zip could not be read, so it could not be checked */
		UNREADABLE,
		/** it is verified, but its directory could not be unpacked or is in use */
		NOT_UNPACKED,
		/**
		 * the directory it was unpacked into is, or holds, a link, which unpacking never makes: it
		 * was changed afterwards, so it is neither loaded nor touched
		 */
		UNSAFE_DIRECTORY,
		/**
		 * a name it owns (its directory, its checksum record, its digest record) is also owned by
		 * another zip, or differs from it in case only, so neither is loaded
		 */
		NAME_CLASH,
		/**
		 * it passed the check, but another zip of the directory holds the same plugin in a higher
		 * version, or in the same one under a name that comes first, and that one is loaded. This
		 * is what an update leaves behind, not a refusal
		 */
		OTHER_VERSION_LOADED
	}

	/**
	 * The report of one plugin zip
	 *
	 * @param zip
	 *            the zip
	 * @param standing
	 *            whether it is loaded
	 * @param reason
	 *            why it is not, {@link Reason#NONE} when it is
	 * @param detail
	 *            the library's own words for the reason, in English, empty for none; for a log or a
	 *            tooltip, not for a decision
	 * @param sha256
	 *            the zip's SHA-256 in lower case hex, empty when it could not be read
	 * @param signingKeyFingerprint
	 *            the full fingerprint of the key that signed it, empty when no trusted key did
	 */
	public record ZipStatus(Path zip, Standing standing, Reason reason, String detail,
		String sha256, String signingKeyFingerprint) {

		/**
		 * Instantiates a new {@link ZipStatus}
		 *
		 * @param zip
		 *            the zip
		 * @param standing
		 *            whether it is loaded
		 * @param reason
		 *            why it is not
		 * @param detail
		 *            the library's words for the reason
		 * @param sha256
		 *            the zip's SHA-256
		 * @param signingKeyFingerprint
		 *            the signing key's fingerprint, or empty
		 */
		public ZipStatus {
			Objects.requireNonNull(zip, "zip");
			Objects.requireNonNull(standing, "standing");
			Objects.requireNonNull(reason, "reason");
			Objects.requireNonNull(detail, "detail");
			Objects.requireNonNull(sha256, "sha256");
			Objects.requireNonNull(signingKeyFingerprint, "signingKeyFingerprint");
		}

		/**
		 * Whether the plugin of this zip is loaded
		 *
		 * @return false for {@link Standing#NOT_LOADED}
		 */
		public boolean loaded()
		{
			return standing != Standing.NOT_LOADED;
		}

		/**
		 * Whether the check refused the zip, so that its plugin is missing: a zip that only gives
		 * way to another version of its plugin is not loaded either, and is not refused
		 *
		 * @return false for a loaded zip and for {@link Reason#OTHER_VERSION_LOADED}
		 */
		public boolean refused()
		{
			return !loaded() && reason != Reason.OTHER_VERSION_LOADED;
		}
	}

	/**
	 * Instantiates a new {@link PluginStartReport}
	 *
	 * @param zips
	 *            the zips
	 * @param loadableDirectories
	 *            the directories pf4j may load
	 * @param refusedDirectories
	 *            the directories that are refused
	 */
	public PluginStartReport {
		zips = List.copyOf(zips);
		loadableDirectories = List.copyOf(loadableDirectories);
		refusedDirectories = List.copyOf(refusedDirectories);
	}

	/**
	 * The status of the zip a plugin directory was unpacked from
	 *
	 * @param directory
	 *            the plugin's directory, as the plugin manager names it
	 * @return the status, or empty when no zip of this report belongs to it
	 */
	public Optional<ZipStatus> statusOfDirectory(final Path directory)
	{
		Path wanted = directory.toAbsolutePath().normalize();
		return zips.stream().filter(status -> PluginArchives.directoryOf(status.zip())
			.toAbsolutePath().normalize().equals(wanted)).findFirst();
	}

	/**
	 * The zips that are not loaded
	 *
	 * @return the statuses of {@link Standing#NOT_LOADED}, in name order
	 */
	public List<ZipStatus> notLoaded()
	{
		return zips.stream().filter(status -> !status.loaded()).toList();
	}

	/**
	 * The zips the check refused, which is what the user is told about
	 *
	 * @return the statuses for which {@link ZipStatus#refused()} holds, in name order
	 */
	public List<ZipStatus> refusedZips()
	{
		return zips.stream().filter(ZipStatus::refused).toList();
	}

	/**
	 * Whether the plugin manager may load from the directory
	 *
	 * @param directory
	 *            a plugin directory
	 * @return true when the directory is one of the {@link #loadableDirectories()}
	 */
	public boolean isLoadable(final Path directory)
	{
		Path wanted = directory.toAbsolutePath().normalize();
		return loadableDirectories.stream()
			.anyMatch(loadable -> loadable.toAbsolutePath().normalize().equals(wanted));
	}

	/**
	 * This report with the status of one zip put in the place of the status of the same zip, or
	 * added: what an install made of the zip it was handed
	 *
	 * @param status
	 *            the status of the zip
	 * @return the new report
	 */
	public PluginStartReport with(final ZipStatus status)
	{
		Path zip = status.zip().toAbsolutePath().normalize();
		Path directory = PluginArchives.directoryOf(zip);
		List<ZipStatus> statuses = new ArrayList<>(zips.stream()
			.filter(other -> !other.zip().toAbsolutePath().normalize().equals(zip)).toList());
		statuses.add(status);
		statuses.sort(Comparator.comparing(ZipStatus::zip));
		List<Path> loadable = new ArrayList<>(loadableDirectories.stream()
			.filter(other -> !other.toAbsolutePath().normalize().equals(directory)).toList());
		if (status.loaded())
		{
			loadable.add(PluginArchives.directoryOf(status.zip()));
		}
		List<Path> refused = refusedDirectories.stream()
			.filter(other -> !other.toAbsolutePath().normalize().equals(directory)).toList();
		return new PluginStartReport(statuses, loadable, refused);
	}
}
