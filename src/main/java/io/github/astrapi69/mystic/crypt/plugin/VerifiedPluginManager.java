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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.pf4j.DefaultPluginManager;
import org.pf4j.ExtensionWrapper;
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
 * <p>
 * The system version of pf4j is the version of the plugin API (#1092). The check refuses a plugin
 * made for another one before pf4j sees it, since pf4j keeps such a plugin as a disabled one and
 * writes the reason into the log only.
 */
public class VerifiedPluginManager extends DefaultPluginManager
{

	private static final Logger LOGGER = Logger.getLogger(VerifiedPluginManager.class.getName());

	private final PluginTrustSet trust;

	private final PluginZipConsent consent;

	private final Optional<ShippedPlugins> shipped;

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
		this(pluginsDirectory, trust, consent, Optional.empty());
	}

	/**
	 * Instantiates a new {@link VerifiedPluginManager} that also loads the plugins the application
	 * ships. The user's plugins directory stays its only root: an install writes there, and pf4j
	 * keeps the list of disabled plugins there, for the shipped ones too
	 *
	 * @param pluginsDirectory
	 *            the user's plugins directory
	 * @param trust
	 *            the keys trusted to sign plugin zips
	 * @param consent
	 *            the zips the user accepted although no trusted key signed them
	 * @param shipped
	 *            the plugins that come with the application, empty for none
	 */
	public VerifiedPluginManager(final Path pluginsDirectory, final PluginTrustSet trust,
		final PluginZipConsent consent, final Optional<ShippedPlugins> shipped)
	{
		super(pluginsDirectory);
		this.trust = Objects.requireNonNull(trust, "trust");
		this.consent = Objects.requireNonNull(consent, "consent");
		this.shipped = Objects.requireNonNull(shipped, "shipped");
		setSystemVersion(PluginApiVersion.ofThisApplication());
	}

	/**
	 * The plugin manager of the running application, for its window and its command line alike: the
	 * keys this host trusts, the user's consent record and the plugins the application ships
	 *
	 * @param pluginsDirectory
	 *            the user's plugins directory
	 * @return the manager, whose check has not run yet
	 */
	public static VerifiedPluginManager ofThisApplication(final Path pluginsDirectory)
	{
		return new VerifiedPluginManager(pluginsDirectory, PluginTrust.forHost(pluginsDirectory),
			PluginZipConsent.in(PluginTrust.configurationDirectoryOf(pluginsDirectory)),
			ShippedPlugins.ofThisApplication());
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
	 * Checks the shipped zips and those of the plugins directory and unpacks the ones that pass,
	 * before the plugins are loaded; to be called once at the start
	 *
	 * @return what became of each zip
	 * @throws IOException
	 *             if one of the two directories cannot be listed
	 */
	public PluginStartReport checkBeforeLoading() throws IOException
	{
		report = PluginStartCheck.run(getPluginsRoots().getFirst(), shipped, trust, consent);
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
	 * Whether a plugin comes with the application, so that it is updated with it and not by an
	 * install of a zip
	 *
	 * @param plugin
	 *            a plugin of this manager
	 * @return true when it is loaded from the folder the shipped zips are unpacked into
	 */
	public boolean isShipped(final PluginWrapper plugin)
	{
		return shipped.map(ShippedPlugins::unpacked)
			.filter(unpacked -> unpacked.toAbsolutePath().normalize()
				.equals(plugin.getPluginPath().toAbsolutePath().normalize().getParent()))
			.isPresent();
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
	 * Loads every plugin the check passed. A user who installed no plugin of their own may have no
	 * plugins directory. pf4j writes a warning about a missing root, which would reach the standard
	 * error of every command (#1612), so in that case the shipped plugins are loaded here
	 */
	@Override
	public void loadPlugins()
	{
		if (Files.isDirectory(getPluginsRoot()))
		{
			super.loadPlugins();
			return;
		}
		for (Path directory : report.loadableDirectories())
		{
			try
			{
				loadPluginFromPath(directory);
			}
			catch (PluginRuntimeException notLoaded)
			{
				LOGGER.log(Level.SEVERE, notLoaded,
					() -> "the plugin in " + directory + " cannot be loaded");
			}
		}
		resolvePlugins();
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
	 * Makes the extensions. pf4j leaves out one whose constructor throws an exception; one that
	 * needs a class or a method the application no longer has fails with a {@link LinkageError},
	 * which pf4j lets through to whoever asked for the extensions, so it is left out here as well
	 */
	@Override
	protected <T> List<T> getExtensions(final List<ExtensionWrapper<T>> wrappers)
	{
		List<T> extensions = new ArrayList<>(wrappers.size());
		for (ExtensionWrapper<T> wrapper : wrappers)
		{
			try
			{
				extensions.add(wrapper.getExtension());
			}
			catch (PluginRuntimeException | LinkageError failed)
			{
				LOGGER.log(Level.SEVERE, failed, () -> "the extension "
					+ wrapper.getDescriptor().extensionClass.getName() + " cannot be used");
			}
		}
		return extensions;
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
