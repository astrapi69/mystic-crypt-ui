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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javax.swing.JMenuItem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.pf4j.PluginRuntimeException;
import org.pf4j.PluginState;
import org.pf4j.PluginWrapper;

import io.github.astrapi69.mystic.crypt.plugin.api.PluginMenuContribution;
import io.github.astrapi69.mystic.crypt.plugin.development.DevelopmentPluginSigner;

/**
 * The plugin manager of the application with the real pf4j (#1093): it loads what the check found
 * loadable and nothing else, and a manager nobody checked loads nothing
 */
class VerifiedPluginManagerTest
{

	@TempDir
	Path configuration;

	@Test
	@DisplayName("after the check the manager loads the signed zip's plugin and not the unsigned zip's")
	void loadPlugins_afterTheCheck_loadsOnlyWhatPassed() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipOf(plugins, "signed-plugin", "a"));
		PluginZipFixtures.zipOf(plugins, "unsigned-plugin", "b");
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));

		manager.checkBeforeLoading();
		manager.loadPlugins();

		assertEquals(List.of("signed-plugin"),
			manager.getPlugins().stream().map(PluginWrapper::getPluginId).toList());
		assertTrue(manager.report()
			.statusOfDirectory(manager.getPlugin("signed-plugin").getPluginPath()).isPresent());
		assertTrue(Files.notExists(plugins.resolve("unsigned-plugin-1.0.0")),
			"pf4j's own unpacking of every zip is not in this manager's repository");
	}

	@Test
	@DisplayName("an update that brings a new version beside the old one: the new version is loaded")
	void loadPlugins_twoVersionsOfOnePlugin_loadsTheHigher() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.0.0", "old"));
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));
		signer.sign(PluginZipFixtures.zipOfVersion(plugins, "signed-plugin", "1.1.0", "new"));

		manager.checkBeforeLoading();
		manager.loadPlugins();

		assertEquals(List.of("1.1.0"), manager.getPlugins().stream()
			.map(plugin -> plugin.getDescriptor().getVersion()).toList());
	}

	@Test
	@DisplayName("a manager whose check never ran loads nothing, though a signed zip and a directory lie there")
	void loadPlugins_withoutTheCheck_loadsNothing() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipOf(plugins, "signed-plugin", "a"));
		PluginStartCheck.run(plugins, PluginTrustSet.of(signer.trustedKey()),
			PluginZipConsent.in(configuration));
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));

		manager.loadPlugins();

		assertEquals(List.of(), manager.getPlugins());
	}

	@Test
	@DisplayName("a loose directory with a plugin in it is not loaded, nor is a jar")
	void loadPlugins_looseDirectoryAndJar_areNotLoaded() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		Path loose = Files.createDirectories(plugins.resolve("loose-plugin-1.0.0"));
		Files.writeString(loose.resolve("plugin.properties"),
			"plugin.id=loose-plugin\nplugin.version=1.0.0\n");
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(DevelopmentPluginSigner.withNewKey().trustedKey()),
			PluginZipConsent.in(configuration));

		manager.checkBeforeLoading();
		manager.loadPlugins();

		assertEquals(List.of(), manager.getPlugins());
		assertEquals(List.of(loose), manager.report().refusedDirectories());
	}

	@Test
	@DisplayName("a signed zip that the check never saw is not loaded by loadPlugin, and neither is a directory")
	void loadPlugin_unadmittedZipAndDirectory_areRefused() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));
		manager.checkBeforeLoading();
		Path zip = PluginZipFixtures.zipOf(plugins, "late-plugin", "a");
		signer.sign(zip);
		Path loose = Files.createDirectories(plugins.resolve("loose-plugin-1.0.0"));
		Files.writeString(loose.resolve("plugin.properties"),
			"plugin.id=loose-plugin\nplugin.version=1.0.0\n");

		assertThrows(PluginRuntimeException.class, () -> manager.loadPlugin(zip));
		assertThrows(PluginRuntimeException.class, () -> manager.loadPlugin(loose));

		assertEquals(List.of(), manager.getPlugins());
		assertTrue(Files.notExists(plugins.resolve("late-plugin-1.0.0")),
			"a refused path is not unpacked either");
	}

	@Test
	@DisplayName("a zip put into the plugins directory after the start is loaded once admit passed it")
	void admit_signedZip_canBeLoaded() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));
		manager.checkBeforeLoading();
		Path zip = PluginZipFixtures.zipOf(plugins, "late-plugin", "a");
		signer.sign(zip);

		PluginStartReport.ZipStatus status = manager.admit(zip);

		assertEquals(PluginStartReport.Standing.SIGNED, status.standing(), status.detail());
		assertEquals("late-plugin", manager.loadPlugin(zip));
		assertTrue(manager.report().statusOfDirectory(PluginArchives.directoryOf(zip)).isPresent());
	}

	@Test
	@DisplayName("a zip nobody signed is refused by admit and cannot be loaded, unless the user accepted its content")
	void admit_unsignedZip_isLoadedOnlyWithConsent() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		PluginZipConsent consent = PluginZipConsent.in(configuration);
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(DevelopmentPluginSigner.withNewKey().trustedKey()), consent);
		manager.checkBeforeLoading();
		Path zip = PluginZipFixtures.zipOf(plugins, "late-plugin", "a");

		PluginStartReport.ZipStatus refused = manager.admit(zip);

		assertEquals(PluginStartReport.Reason.NO_SIGNATURE_FILE, refused.reason());
		assertThrows(PluginRuntimeException.class, () -> manager.loadPlugin(zip));
		assertTrue(Files.notExists(plugins.resolve("late-plugin-1.0.0")));

		consent.accept(refused.sha256());
		PluginStartReport.ZipStatus accepted = manager.admit(zip);

		assertEquals(PluginStartReport.Standing.INSTALLED_BY_USER, accepted.standing());
		assertEquals("late-plugin", manager.loadPlugin(zip));
	}

	@Test
	@DisplayName("a zip made for another version of the plugin API is refused by admit and cannot be loaded")
	void admit_zipForAnotherApiVersion_isRefused() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));
		manager.checkBeforeLoading();
		Path zip = PluginZipFixtures.zipThatRequires(plugins, "late-plugin", "1.0.0", "^999.0.0");
		signer.sign(zip);

		PluginStartReport.ZipStatus status = manager.admit(zip);

		assertEquals(PluginStartReport.Standing.NOT_LOADED, status.standing());
		assertThrows(PluginRuntimeException.class, () -> manager.loadPlugin(zip));
	}

	@ParameterizedTest(name = "plugin.requires={0}")
	@ValueSource(strings = { "^1.0.0", ">=1.0.0 & <2.0.0", "1.0.0", "*" })
	@DisplayName("a plugin the check lets through is enabled by pf4j as well, which compares the same range with the same version")
	void loadPlugins_zipForThisApiVersion_isResolved(final String requires) throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipThatRequires(plugins, "signed-plugin", "1.0.0", requires));
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));

		manager.checkBeforeLoading();
		manager.loadPlugins();

		assertEquals(PluginApiVersion.ofThisApplication(), manager.getSystemVersion());
		assertEquals(PluginState.RESOLVED, manager.getPlugin("signed-plugin").getPluginState());
	}

	private VerifiedPluginManager managerWithAShippedPlugin(final Path plugins,
		final DevelopmentPluginSigner signer) throws Exception
	{
		Path installed = Files.createDirectories(configuration.resolve("installation"));
		signer.sign(PluginZipFixtures.zipOf(installed, "shipped-plugin", "shipped"));
		return new VerifiedPluginManager(plugins, PluginTrustSet.of(signer.trustedKey()),
			PluginZipConsent.in(configuration),
			Optional.of(new ShippedPlugins(installed, configuration.resolve("cache"))));
	}

	@Test
	@DisplayName("the shipped plugin is loaded beside the user's own, and only it is updated with the application")
	void loadPlugins_shippedPluginAndOwnOne_areBothLoaded() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipOf(plugins, "own-plugin", "own"));
		VerifiedPluginManager manager = managerWithAShippedPlugin(plugins, signer);

		manager.checkBeforeLoading();
		manager.loadPlugins();

		PluginWrapper shipped = manager.getPlugin("shipped-plugin");
		assertEquals(configuration.resolve("cache/shipped-plugin-1.0.0"), shipped.getPluginPath());
		assertTrue(manager.isShipped(shipped));
		assertFalse(manager.isShipped(manager.getPlugin("own-plugin")));
		assertEquals(PluginStartReport.Standing.SIGNED,
			manager.report().statusOfDirectory(shipped.getPluginPath()).orElseThrow().standing());
	}

	@Test
	@DisplayName("without a plugins directory of the user the shipped plugin is loaded, and a manager without shipped plugins ships none")
	void loadPlugins_missingPluginsDirectory_loadsTheShippedOne() throws Exception
	{
		Path missing = configuration.resolve("plugins");
		VerifiedPluginManager manager = managerWithAShippedPlugin(missing,
			DevelopmentPluginSigner.withNewKey());

		manager.checkBeforeLoading();
		manager.loadPlugins();

		assertEquals(List.of("shipped-plugin"),
			manager.getPlugins().stream().map(PluginWrapper::getPluginId).toList());
		assertFalse(new VerifiedPluginManager(missing, manager.trust(), manager.consent())
			.isShipped(manager.getPlugin("shipped-plugin")));
	}

	@Test
	@DisplayName("without a plugins directory of the user a shipped plugin that cannot be loaded does not stop the others")
	void loadPlugins_missingPluginsDirectory_loadsTheOthersBesideABrokenOne() throws Exception
	{
		Path missing = configuration.resolve("plugins");
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(
			PluginZipFixtures.zipOf(Files.createDirectories(configuration.resolve("installation")),
				"broken-plugin", "broken"));
		VerifiedPluginManager manager = managerWithAShippedPlugin(missing, signer);
		manager.checkBeforeLoading();
		Files.delete(configuration.resolve("cache/broken-plugin-1.0.0/plugin.properties"));

		manager.loadPlugins();

		assertEquals(List.of("shipped-plugin"),
			manager.getPlugins().stream().map(PluginWrapper::getPluginId).toList());
	}

	@Test
	@DisplayName("a shipped plugin the user disabled stays disabled at the next start, recorded in the user's folder")
	void disablePlugin_shippedPlugin_holdsAtTheNextStart() throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		VerifiedPluginManager manager = managerWithAShippedPlugin(plugins, signer);
		manager.checkBeforeLoading();
		manager.loadPlugins();

		manager.disablePlugin("shipped-plugin");

		assertTrue(Files.readString(plugins.resolve("disabled.txt")).contains("shipped-plugin"));
		VerifiedPluginManager next = managerWithAShippedPlugin(plugins, signer);
		next.checkBeforeLoading();
		next.loadPlugins();
		assertEquals(PluginState.DISABLED, next.getPlugin("shipped-plugin").getPluginState());
	}

	/** The menu of a plugin that fits */
	public static class FittingMenu implements PluginMenuContribution
	{
		@Override
		public List<JMenuItem> getMenuItems()
		{
			return List.of();
		}
	}

	/** The menu of a plugin that needs a class the application no longer has to be made at all */
	public static class MenuMissingAClass extends FittingMenu
	{
		/** Fails as the JVM does when the class is gone */
		public MenuMissingAClass()
		{
			throw new NoClassDefFoundError("a/class/the/host/no/longer/has");
		}
	}

	/** The menu of a plugin whose constructor fails */
	public static class MenuThatFails extends FittingMenu
	{
		/** Fails */
		public MenuThatFails()
		{
			throw new IllegalStateException("the plugin is broken");
		}
	}

	@ParameterizedTest
	@ValueSource(classes = { MenuMissingAClass.class, MenuThatFails.class })
	@DisplayName("a plugin whose extension cannot be made is left out, and the extensions of the others are there")
	void getExtensions_leavesOutWhatCannotBeMade(final Class<?> failing) throws Exception
	{
		Path plugins = Files.createDirectories(configuration.resolve("plugins"));
		DevelopmentPluginSigner signer = DevelopmentPluginSigner.withNewKey();
		signer.sign(PluginZipFixtures.zipWithExtensions(plugins, "a-failing-plugin", failing));
		signer.sign(
			PluginZipFixtures.zipWithExtensions(plugins, "fitting-plugin", FittingMenu.class));
		VerifiedPluginManager manager = new VerifiedPluginManager(plugins,
			PluginTrustSet.of(signer.trustedKey()), PluginZipConsent.in(configuration));
		manager.checkBeforeLoading();
		manager.loadPlugins();
		manager.startPlugins();

		assertEquals(List.of(FittingMenu.class.getName()),
			manager.getExtensions(PluginMenuContribution.class).stream()
				.map(extension -> extension.getClass().getName()).toList());
		assertEquals(List.of(),
			manager.getExtensions(PluginMenuContribution.class, "a-failing-plugin"));
	}
}
