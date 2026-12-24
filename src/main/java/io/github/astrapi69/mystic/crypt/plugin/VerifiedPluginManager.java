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
import java.util.Objects;

import org.pf4j.DefaultPluginManager;
import org.pf4j.PluginRepository;
import org.pf4j.PluginRuntimeException;
import org.pf4j.PluginWrapper;

/**
 * The plugin manager of the application and of the command line (#1093): pf4j's, with a plugin
 * repository that offers only what {@link PluginStartCheck} found loadable. Until
 * {@link #checkBeforeLoading()} has run nothing is loadable, so a manager nobody checked loads
 * nothing: fail closed.
 * <p>
 * {@code loadPlugin(Path)} of pf4j, which the install of a zip in Settings > Plugins calls, is held
 * to the same rule: it loads a directory, or the directory of a zip, only when the start check or
 * {@link #admit(Path)} passed it, and refuses anything else.
 */
public class VerifiedPluginManager extends DefaultPluginManager
{

	private final PluginTrustSet trust;

	private final PluginZipConsent consent;

	private volatile PluginStartReport report = PluginStartReport.NOT_CHECKED;

	/**
	 * Instantiates a new {@link VerifiedPluginManager}
	 *
	 * @param pluginsDirectory
	 *            the plugins directory
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 */
	public VerifiedPluginManager(final Path pluginsDirectory, final PluginTrustSet trust,
		final PluginZipConsent consent)
	{
		super(pluginsDirectory);
		this.trust = Objects.requireNonNull(trust, "trust");
		this.consent = Objects.requireNonNull(consent, "consent");
	}

	/**
	 * Called by pf4j's constructor, before this class's fields are set: the repository reads the
	 * report only when it is asked for the plugin paths
	 */
	@Override
	protected PluginRepository createPluginRepository()
	{
		return new VerifiedPluginRepository(getPluginsRoots(), () -> report);
	}

	/**
	 * Checks the zips of the plugins directory and unpacks the ones that pass, before the plugins
	 * are loaded; to be called once at the start
	 *
	 * @return what became of each zip
	 * @throws IOException
	 *             if the plugins directory cannot be listed
	 */
	public PluginStartReport checkBeforeLoading() throws IOException
	{
		report = PluginStartCheck.run(getPluginsRoots().getFirst(), trust, consent);
		return report;
	}

	/**
	 * Checks one zip that an install has put into the plugins directory, as the start checks every
	 * zip: it is judged, unpacked when it passes, and then may be loaded
	 *
	 * @param zip
	 *            the plugin zip in the plugins directory
	 * @return what became of the zip
	 * @throws IOException
	 *             if the plugins directory cannot be listed
	 */
	public PluginStartReport.ZipStatus admit(final Path zip) throws IOException
	{
		PluginStartReport.ZipStatus status = PluginStartCheck.checkInPlace(zip, trust, consent);
		report = report.with(status);
		return status;
	}

	/**
	 * The keys trusted to sign plugin zips
	 *
	 * @return the trust set
	 */
	public PluginTrustSet trust()
	{
		return trust;
	}

	/**
	 * The zips the user accepted although no trusted key signed them
	 *
	 * @return the consent record
	 */
	public PluginZipConsent consent()
	{
		return consent;
	}

	/**
	 * Loads only what passed: the path of a zip stands for its directory, which pf4j would unpack
	 * on its own and load as it finds it
	 */
	@Override
	protected PluginWrapper loadPluginFromPath(final Path pluginPath)
	{
		Path directory = PluginArchives.isZipName(pluginPath) && !Files.isDirectory(pluginPath)
			? PluginArchives.directoryOf(pluginPath)
			: pluginPath;
		if (!report.isLoadable(directory))
		{
			throw new PluginRuntimeException(
				"{} is not loaded: no check of the plugins directory passed it", pluginPath);
		}
		return super.loadPluginFromPath(directory);
	}

	/**
	 * What the check at the start made of the plugins directory
	 *
	 * @return the report, {@link PluginStartReport#NOT_CHECKED} before the check ran
	 */
	public PluginStartReport report()
	{
		return report;
	}
}
