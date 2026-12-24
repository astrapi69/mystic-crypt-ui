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
import java.util.Objects;

import org.pf4j.DefaultPluginManager;
import org.pf4j.PluginRepository;

/**
 * The plugin manager of the application and of the command line (#1093): pf4j's, with a plugin
 * repository that offers only what {@link PluginStartCheck} found loadable. Until
 * {@link #checkBeforeLoading()} has run nothing is loadable, so a manager nobody checked loads
 * nothing: fail closed.
 * <p>
 * Limit, in this change: {@code loadPlugin(Path)} of pf4j, which the install of a zip in Settings >
 * Plugins calls for the zip it has just copied, still loads that one zip in the session it is
 * installed in; the next start refuses it unless it passes. Install from Zip gets its own check and
 * its consent dialog in a later change.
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
	 * What the check at the start made of the plugins directory
	 *
	 * @return the report, {@link PluginStartReport#NOT_CHECKED} before the check ran
	 */
	public PluginStartReport report()
	{
		return report;
	}
}
