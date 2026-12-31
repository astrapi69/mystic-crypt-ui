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
package io.github.astrapi69.mystic.crypt.plugin.vault;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.keepass.EntryExportChoice;
import io.github.astrapi69.mystic.crypt.keepass.EntryExportField;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSignerContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessContribution;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultExport;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultKeyCrypt;
import io.github.astrapi69.mystic.crypt.signing.KeyMaintenanceForPlugins;
import io.github.astrapi69.mystic.crypt.signing.SignerForPlugins;

/**
 * How the host hands a plugin its access (docs/decisions/plugin-vault-access-2026-10-31.md): only
 * for a marker in the plugin's own namespace, and with an event before the vault locks or closes;
 * and which plugin's line the host shows before something leaves the vault (#810).
 */
class PluginVaultConnectionsTest
{

	@ParameterizedTest(name = "{0} marking {1}: connected {2}")
	@CsvSource(delimiter = '|', nullValues = "null", value = {
			"lethenon-plugin|lethenon.wallet|true", "lethenon|lethenon.wallet|true",
			"lethenon-plugin|keystore.alias|false", "lethenon-plugin|lethenon|false",
			"lethenon-plugin|lethenonx.wallet|false", "lethenon-plugin|''|false",
			"lethenon-plugin|null|false", "lethenon-plugin|lethenon.|false" })
	@DisplayName("a plugin is connected only for a marker in its own namespace")
	void connectsOnlyForAMarkerInTheOwnNamespace(final String pluginId, final String marker,
		final boolean connected)
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		RecordingContribution contribution = new RecordingContribution(marker);

		boolean accepted = connections.connect(pluginId, contribution);

		assertEquals(connected, accepted);
		assertEquals(connected, contribution.access != null,
			"a refused plugin gets no access at all");
	}

	@Test
	@DisplayName("every connected plugin hears once that the vault is going, while its entries are still there")
	void tellsEachConnectedPluginOnceBeforeTheVaultGoes()
	{
		HandheldVaultState vault = new HandheldVaultState();
		vault.root.add(io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean
			.builder().id(java.util.UUID.randomUUID()).build());
		io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties.replace(
			vault.root.get(0), java.util.Map.of("lethenon.wallet", "1"), java.util.Set.of());
		PluginVaultConnections connections = new PluginVaultConnections(vault);
		RecordingContribution lethenon = new RecordingContribution("lethenon.wallet");
		RecordingContribution refused = new RecordingContribution("keystore.alias");
		connections.connect("lethenon-plugin", lethenon);
		connections.connect("lethenon-plugin", refused);

		connections.vaultClosing();

		assertEquals(List.of(1), lethenon.entriesSeenWhenClosing,
			"told once, and its entry was still readable then");
		assertEquals(List.of(), refused.entriesSeenWhenClosing, "a refused plugin hears nothing");
	}

	@Test
	@DisplayName("a plugin connected twice is told once")
	void aPluginConnectedTwiceIsToldOnce()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		RecordingContribution lethenon = new RecordingContribution("lethenon.wallet");
		connections.connect("lethenon-plugin", lethenon);
		connections.connect("lethenon-plugin", lethenon);

		connections.vaultClosing();

		assertEquals(1, lethenon.entriesSeenWhenClosing.size());
		assertNotNull(lethenon.access);
		assertNull(new RecordingContribution("x.y").access);
	}

	@Test
	@DisplayName("a plugin with two kinds of entries declares a contribution for each, and each reaches the entries of its own marker alone (#1281)")
	void aPluginWithTwoKindsOfEntries_getsAnAccessForEach()
	{
		HandheldVaultState vault = new HandheldVaultState();
		vault.root.addAll(List.of(anEntryWith("lethenon.wallet"), anEntryWith("lethenon.contact"),
			anEntryWith("lethenon.contact"), anEntryWith("note")));
		PluginVaultConnections connections = new PluginVaultConnections(vault);
		RecordingContribution wallets = new RecordingContribution("lethenon.wallet");
		RecordingContribution contacts = new RecordingContribution("lethenon.contact");

		assertTrue(connections.connect("lethenon-plugin", wallets));
		assertTrue(connections.connect("lethenon-plugin", contacts));

		assertEquals(List.of(vault.root.get(0).getId()), idsOf(wallets.access));
		assertEquals(List.of(vault.root.get(1).getId(), vault.root.get(2).getId()),
			idsOf(contacts.access));
		connections.vaultClosing();
		assertEquals(List.of(1), wallets.entriesSeenWhenClosing);
		assertEquals(List.of(2), contacts.entriesSeenWhenClosing);
	}

	private static List<UUID> idsOf(final VaultAccess access)
	{
		return access.entries().stream().map(PluginEntry::getId).toList();
	}

	static Stream<Named<Runnable>> failures()
	{
		return Stream.of(Named.of("an exception", () -> {
			throw new IllegalStateException("the plugin is broken");
		}), Named.of("a class of the plugin that is gone", () -> {
			throw new NoClassDefFoundError("a/plugin/Class");
		}));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails while the vault is going stops neither the lock nor the plugin after it")
	void aPluginThatFailsStopsNeitherTheLockNorTheOthers(final Runnable failure)
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		RecordingContribution lethenon = new RecordingContribution("lethenon.wallet");
		connections.connect("failing-plugin", new RecordingContribution("failing.entry")
		{
			@Override
			public void vaultClosing()
			{
				failure.run();
			}
		});
		connections.connect("lethenon-plugin", lethenon);

		assertDoesNotThrow(connections::vaultClosing);

		assertEquals(1, lethenon.entriesSeenWhenClosing.size(), "the next plugin heard nothing");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails when it is handed its access is reported as not connected, and still hears that the vault is going")
	void aPluginThatFailsWhileItIsConnected_isNotConnected(final Runnable failure)
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		RecordingContribution failing = new RecordingContribution("failing.entry")
		{
			@Override
			public void connect(final VaultAccess vaultAccess)
			{
				super.connect(vaultAccess);
				failure.run();
			}
		};

		assertFalse(connections.connect("failing-plugin", failing));

		connections.vaultClosing();
		assertEquals(1, failing.entriesSeenWhenClosing.size(),
			"it was handed the access before it failed, so it has to let go of it");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails when it is asked for its marker gets no access")
	void aPluginThatFailsToNameItsMarker_getsNoAccess(final Runnable failure)
	{
		RecordingContribution failing = new RecordingContribution("failing.entry")
		{
			@Override
			public String getEntryMarker()
			{
				failure.run();
				return super.getEntryMarker();
			}
		};

		assertFalse(new PluginVaultConnections(new HandheldVaultState()).connect("failing-plugin",
			failing));

		assertNull(failing.access);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails when it is handed the encryption by the key file is reported as not connected")
	void aPluginThatFailsWithTheKeyCrypt_isNotConnected(final Runnable failure)
	{
		assertFalse(PluginVaultConnections.connect("failing-plugin", keyCrypt -> failure.run(),
			new SignedInKeyCrypt(() -> null)));
	}

	@Test
	@DisplayName("a plugin that asks for the encryption by the key file is handed it")
	void aPluginThatAsksForTheKeyCrypt_isHandedIt()
	{
		List<VaultKeyCrypt> handed = new ArrayList<>();
		VaultKeyCrypt keyCrypt = new SignedInKeyCrypt(() -> null);

		assertTrue(PluginVaultConnections.connect("obfuscation-plugin", handed::add, keyCrypt));

		assertEquals(List.of(keyCrypt), handed);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails when it is handed the signing of files is reported as not connected")
	void aPluginThatFailsWithTheSigner_isNotConnected(final Runnable failure)
	{
		assertFalse(PluginVaultConnections.connect("failing-plugin",
			(OpenPgpSignerContribution)signer -> failure.run(), new SignerForPlugins()));
	}

	@Test
	@DisplayName("a plugin that asks for the signing of files is handed it")
	void aPluginThatAsksForTheSigner_isHandedIt()
	{
		List<OpenPgpSigner> handed = new ArrayList<>();
		OpenPgpSigner signer = new SignerForPlugins();

		assertTrue(PluginVaultConnections.connect("release-key-plugin",
			(OpenPgpSignerContribution)handed::add, signer));

		assertEquals(List.of(signer), handed);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("a plugin that fails when it is handed the maintenance of keys is reported as not connected")
	void aPluginThatFailsWithTheKeyMaintenance_isNotConnected(final Runnable failure)
	{
		assertFalse(PluginVaultConnections.connect("failing-plugin",
			(OpenPgpKeyMaintenanceContribution)keyMaintenance -> failure.run(),
			new KeyMaintenanceForPlugins()));
	}

	@Test
	@DisplayName("a plugin that asks for the maintenance of keys is handed it")
	void aPluginThatAsksForTheKeyMaintenance_isHandedIt()
	{
		List<OpenPgpKeyMaintenance> handed = new ArrayList<>();
		OpenPgpKeyMaintenance keyMaintenance = new KeyMaintenanceForPlugins();

		assertTrue(PluginVaultConnections.connect("release-key-plugin",
			(OpenPgpKeyMaintenanceContribution)handed::add, keyMaintenance));

		assertEquals(List.of(keyMaintenance), handed);
	}

	@Test
	@DisplayName("a plugin whose line needs a class that is gone gives none, and the export goes on")
	void aPluginWhoseLineMissesAClass_givesNoLine()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		connections.connect("failing-plugin", new NoticeContribution("failing.entry", export -> {
			throw new NoClassDefFoundError("a/plugin/Class");
		}));
		connections.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("wallets")));

		assertEquals(List.of("wallets"), connections.databaseExportNotices());
	}

	@Test
	@DisplayName("the export of the vault gets the line of every connected plugin that gives one, in their order")
	void databaseExportNotices_areTheLinesOfTheConnectedPlugins()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		connections.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("wallets, " + export)));
		connections.connect("keystore-plugin", new RecordingContribution("keystore.alias"));
		connections.connect("other-plugin",
			new NoticeContribution("other.thing", export -> Optional.of("things, " + export)));

		assertEquals(List.of("wallets, DATABASE", "things, DATABASE"),
			connections.databaseExportNotices());
	}

	@Test
	@DisplayName("a plugin that fails, gives a blank line or gives null gives none, and the others still give theirs")
	void aPluginThatFailsOrGivesNothing_givesNoLine()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		connections.connect("failing-plugin", new NoticeContribution("failing.entry", export -> {
			throw new IllegalStateException("the plugin is broken");
		}));
		connections.connect("blank-plugin",
			new NoticeContribution("blank.entry", export -> Optional.of("  ")));
		connections.connect("null-plugin", new NoticeContribution("null.entry", export -> null));
		connections.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("the good line")));

		assertEquals(List.of("the good line"), connections.databaseExportNotices());
	}

	@Test
	@DisplayName("saving an attachment gets the line of the plugin that marks the entry, and of no other")
	void attachmentExportNotice_isTheLineOfThePluginThatMarksTheEntry()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		connections.connect("other-plugin",
			new NoticeContribution("other.thing", export -> Optional.of("thing, " + export)));
		connections.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("wallet, " + export)));
		connections.connect("lethenon-plugin",
			new NoticeContribution("keystore.alias", export -> Optional.of("refused, " + export)));

		assertEquals(Optional.of("wallet, ATTACHMENT"),
			connections.attachmentExportNotice(anEntryWith("lethenon.wallet")));
		assertEquals(Optional.empty(), connections.attachmentExportNotice(anEntryWith("note")),
			"an entry no plugin marks got a line");
		assertEquals(Optional.empty(),
			connections.attachmentExportNotice(anEntryWith("keystore.alias")),
			"a plugin that was refused its marker spoke for the entry");
	}

	@Test
	@DisplayName("saving an attachment of an entry with two markers gets the line of each, and one that gives none hides no other")
	void attachmentExportNotice_ofAnEntryWithTwoMarkers_hasTheLineOfEach()
	{
		MysticCryptEntryModelBean both = anEntryWith("lethenon.contact");
		VaultEntryProperties.replace(both, Map.of("lethenon.contact", "1", "lethenon.wallet", "1"),
			Set.of());
		PluginVaultConnections silent = new PluginVaultConnections(new HandheldVaultState());
		silent.connect("lethenon-plugin",
			new NoticeContribution("lethenon.contact", export -> Optional.empty()));
		silent.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("a sealed wallet")));
		PluginVaultConnections talking = new PluginVaultConnections(new HandheldVaultState());
		talking.connect("lethenon-plugin",
			new NoticeContribution("lethenon.contact", export -> Optional.of("a recipient")));
		talking.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("a sealed wallet")));

		assertEquals(Optional.of("a sealed wallet"), silent.attachmentExportNotice(both));
		assertEquals(Optional.of("a recipient\na sealed wallet"),
			talking.attachmentExportNotice(both));
	}

	@Test
	@DisplayName("the export of chosen entries asks only the plugins that mark one of them, with what goes into the file (#1118)")
	void selectedEntriesExportNotices_askOnlyThePluginsThatMarkAChosenEntry()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		SubsetContribution lethenon = new SubsetContribution("lethenon.wallet");
		SubsetContribution other = new SubsetContribution("other.thing");
		connections.connect("lethenon-plugin", lethenon);
		connections.connect("other-plugin", other);
		MysticCryptEntryModelBean wallet = anEntryWith("lethenon.wallet");
		wallet.setTitle("wallet".toCharArray());
		MysticCryptEntryModelBean note = anEntryWith("note");
		EntryExportChoice titlesOnly = new EntryExportChoice(EnumSet.of(EntryExportField.TITLE),
			false);

		List<String> notices = connections.selectedEntriesExportNotices(List.of(wallet, note),
			titlesOnly);

		assertEquals(List.of("lethenon.wallet: 1 entries"), notices);
		assertTrue(other.exported.isEmpty(), "a plugin that marks no chosen entry was asked");
		assertEquals(1, lethenon.exported.size(),
			"the plugin was handed an entry it does not mark");
		assertTrue(lethenon.exported.get(0).getProperties().isEmpty(),
			"the plugin was handed the vault's entry, not what goes into the file");
		assertEquals(1, wallet.getProperties().size(),
			"asking the plugin changed the vault's entry");
	}

	@Test
	@DisplayName("a plugin that gives only the line of one kind of export is asked with the kind of chosen entries (#1118)")
	void aPluginWithTheOneKindLine_isAskedForChosenEntries()
	{
		PluginVaultConnections connections = new PluginVaultConnections(new HandheldVaultState());
		connections.connect("lethenon-plugin",
			new NoticeContribution("lethenon.wallet", export -> Optional.of("wallet, " + export)));

		assertEquals(List.of("wallet, SELECTED_ENTRIES"),
			connections.selectedEntriesExportNotices(List.of(anEntryWith("lethenon.wallet")),
				new EntryExportChoice(EnumSet.allOf(EntryExportField.class), true)));
	}

	private static MysticCryptEntryModelBean anEntryWith(final String propertyName)
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().id(UUID.randomUUID())
			.build();
		VaultEntryProperties.replace(entry, Map.of(propertyName, "1"), Set.of());
		return entry;
	}

	private static final class NoticeContribution implements VaultAccessContribution
	{

		private final String marker;

		private final Function<VaultExport, Optional<String>> notice;

		private NoticeContribution(final String marker,
			final Function<VaultExport, Optional<String>> notice)
		{
			this.marker = marker;
			this.notice = notice;
		}

		@Override
		public String getEntryMarker()
		{
			return marker;
		}

		@Override
		public void connect(final VaultAccess access)
		{
		}

		@Override
		public Optional<String> exportNotice(final VaultExport export)
		{
			return notice.apply(export);
		}
	}

	/** A plugin that answers the export of chosen entries with what it was handed */
	private static final class SubsetContribution implements VaultAccessContribution
	{

		private final String marker;

		private final List<PluginEntry> exported = new ArrayList<>();

		private SubsetContribution(final String marker)
		{
			this.marker = marker;
		}

		@Override
		public String getEntryMarker()
		{
			return marker;
		}

		@Override
		public void connect(final VaultAccess access)
		{
		}

		@Override
		public Optional<String> exportNotice(final VaultExport export,
			final List<PluginEntry> entries)
		{
			exported.addAll(entries);
			return Optional.of(marker + ": " + entries.size() + " entries");
		}
	}

	private static class RecordingContribution implements VaultAccessContribution
	{

		private final String marker;

		private final List<Integer> entriesSeenWhenClosing = new ArrayList<>();

		private VaultAccess access;

		private RecordingContribution(final String marker)
		{
			this.marker = marker;
		}

		@Override
		public String getEntryMarker()
		{
			return marker;
		}

		@Override
		public void connect(final VaultAccess access)
		{
			this.access = access;
		}

		@Override
		public void vaultClosing()
		{
			entriesSeenWhenClosing.add(access.entries().size());
		}
	}
}
