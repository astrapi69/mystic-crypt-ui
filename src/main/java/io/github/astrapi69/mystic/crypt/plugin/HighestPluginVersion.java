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
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.pf4j.DefaultVersionManager;
import org.pf4j.PluginDescriptor;
import org.pf4j.VersionManager;

import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/**
 * Chooses, of several zips that passed the check and hold the same plugin, the one that is loaded:
 * the one of the highest version (#1614).
 * <p>
 * The version of a plugin is part of the name of its zip, so an update puts the new zip beside the
 * old one, and both are signed. pf4j loads them in the order of their names and refuses the second
 * plugin of an id it has, which let the old version run.
 */
final class HighestPluginVersion
{

	private static final Logger LOGGER = Logger.getLogger(HighestPluginVersion.class.getName());

	/** Compares versions as {@link PluginZipInstallation#isDowngrade} does, with pf4j's own rule */
	private static final VersionManager VERSIONS = new DefaultVersionManager();

	private HighestPluginVersion()
	{
	}

	/**
	 * The given statuses, with every zip that gives way to another version of its plugin turned
	 * into one that is not loaded. A zip that is not loaded anyway takes no part, so one that does
	 * not pass the check never displaces one that does. Of two zips of the same version, or of
	 * versions that cannot be compared, the first one stays. A zip that was refused because it is
	 * made for another version of the plugin API gives way as well when a version that is as high
	 * is loaded: it is what an update left behind, and its plugin is not missing
	 *
	 * @param statuses
	 *            what the check made of each zip, in name order, each loaded one unpacked
	 * @return the statuses in the same order
	 */
	static List<ZipStatus> of(final List<ZipStatus> statuses)
	{
		Map<Path, PluginDescriptor> descriptors = new HashMap<>();
		Map<String, ZipStatus> highest = new HashMap<>();
		for (ZipStatus status : statuses)
		{
			PluginDescriptor descriptor = status.loaded() ? descriptorOf(status) : null;
			if (descriptor != null)
			{
				descriptors.put(status.zip(), descriptor);
				highest.merge(descriptor.getPluginId(), status,
					(first, second) -> isHigher(descriptors.get(second.zip()).getVersion(),
						descriptors.get(first.zip()).getVersion()) ? second : first);
			}
		}
		return statuses.stream().map(status -> {
			PluginDescriptor descriptor = status.reason() == Reason.API_VERSION_DOES_NOT_FIT
				? descriptorOfTheZip(status)
				: descriptors.get(status.zip());
			ZipStatus chosen = descriptor == null ? null : highest.get(descriptor.getPluginId());
			if (chosen == null || chosen.zip().equals(status.zip()))
			{
				return status;
			}
			String version = descriptors.get(chosen.zip()).getVersion();
			return !status.loaded() && isHigher(descriptor.getVersion(), version)
				? status
				: givingWayTo(status, chosen, version);
		}).toList();
	}

	/**
	 * What the zip itself says about its plugin, for one that was not unpacked; null when it can no
	 * longer be read, and it then stays refused
	 */
	private static PluginDescriptor descriptorOfTheZip(final ZipStatus status)
	{
		try
		{
			return PluginArchives.descriptorOf(status.zip());
		}
		catch (IOException gone)
		{
			LOGGER.log(Level.INFO, gone,
				() -> status.zip() + " can no longer be read: " + gone.getMessage());
			return null;
		}
	}

	private static ZipStatus givingWayTo(final ZipStatus status, final ZipStatus chosen,
		final String version)
	{
		return status.notLoadedBecause(Reason.OTHER_VERSION_LOADED,
			version + ": " + chosen.zip().getFileName());
	}

	/**
	 * What the directory the zip was unpacked into says about the plugin, since that is what pf4j
	 * loads; null when it says nothing, and pf4j then reports that itself
	 */
	static PluginDescriptor descriptorOf(final ZipStatus status)
	{
		try
		{
			return PluginArchives.descriptorOfDirectory(status.directory());
		}
		catch (IOException noDescriptor)
		{
			LOGGER.log(Level.WARNING, noDescriptor,
				() -> status.zip() + " names no plugin: " + noDescriptor.getMessage());
			return null;
		}
	}

	/**
	 * Whether a plugin of the one version is loaded in the place of the same plugin of the other. A
	 * version that is none by SemVer is lower than every one that is, and equal to any other
	 *
	 * @param one
	 *            the one version
	 * @param other
	 *            the other version
	 * @return true when the one is the higher
	 */
	static boolean isHigher(final String one, final String other)
	{
		boolean oneIsAVersion = isAVersion(one);
		boolean otherIsAVersion = isAVersion(other);
		return oneIsAVersion && otherIsAVersion
			? VERSIONS.compareVersions(one, other) > 0
			: oneIsAVersion && !otherIsAVersion;
	}

	private static boolean isAVersion(final String version)
	{
		try
		{
			VERSIONS.compareVersions(version, version);
			return true;
		}
		catch (RuntimeException notAVersion)
		{
			LOGGER.log(Level.FINE, notAVersion,
				() -> version + " is no version by SemVer: " + notAVersion.getMessage());
			return false;
		}
	}
}
