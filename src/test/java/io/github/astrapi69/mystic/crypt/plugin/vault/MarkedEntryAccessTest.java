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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;
import io.github.astrapi69.mystic.crypt.plugin.api.EntryProperty;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginEntry;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccess;
import io.github.astrapi69.mystic.crypt.plugin.api.VaultAccessRefusedException;

/**
 * A plugin's access to the open vault, after the principle of least privilege
 * (docs/decisions/plugin-vault-access-2026-10-31.md): it sees and changes only the entries with its
 * own marker, and the access refuses on its own when the vault is closed, locked or read-only.
 */
class MarkedEntryAccessTest
{

	private static final String MARKER = "lethenon.wallet";

	private HandheldVaultState vault;

	private VaultAccess access;

	private MysticCryptEntryModelBean marked;

	private MysticCryptEntryModelBean foreign;

	@BeforeEach
	void aVaultWithOneMarkedAndOneForeignEntry()
	{
		vault = new HandheldVaultState();
		marked = entry("my wallet", Map.of(MARKER, "1"));
		foreign = entry("the bank", Map.of("keystore.alias", "main"));
		vault.root.add(foreign);
		vault.group.add(marked);
		access = new MarkedEntryAccess(MARKER, vault);
	}

	@Test
	@DisplayName("a plugin reads only the entries with its marker, as copies")
	void readsOnlyItsOwnEntriesAsCopies()
	{
		List<PluginEntry> entries = access.entries();

		assertEquals(1, entries.size());
		assertEquals(marked.getId(), entries.get(0).getId());
		entries.get(0).setTitle("changed in the copy".toCharArray());
		assertEquals("my wallet", new String(marked.getTitle()), "the vault's entry is untouched");
	}

	@Test
	@DisplayName("a plugin can neither change nor remove an entry without its marker, even by its identifier")
	void cannotChangeOrRemoveAForeignEntry()
	{
		PluginEntry forged = new PluginEntry(foreign.getId());
		forged.setTitle("taken over".toCharArray());
		forged.setProperty(new EntryProperty(MARKER, "1", false));

		assertThrows(VaultAccessRefusedException.class, () -> access.change(forged));
		assertThrows(VaultAccessRefusedException.class, () -> access.remove(foreign.getId()));

		assertEquals("the bank", new String(foreign.getTitle()));
		assertEquals(Map.of("keystore.alias", "main"), VaultEntryProperties.valuesOf(foreign));
		assertTrue(vault.root.contains(foreign), "the foreign entry is still in the vault");
		assertEquals(0, vault.changes);
	}

	@Test
	@DisplayName("a change that takes the marker off is refused, and the stored entry keeps it")
	void cannotTakeTheMarkerOff()
	{
		PluginEntry unmarked = access.entries().get(0);
		unmarked.removeProperty(MARKER);

		assertThrows(VaultAccessRefusedException.class, () -> access.change(unmarked));

		assertEquals("1", VaultEntryProperties.valuesOf(marked).get(MARKER));
		assertEquals(0, vault.changes);
	}

	@Test
	@DisplayName("a change is taken over by the vault's own entry, which the entries table and an open edit dialog hold")
	void aChange_leavesTheVaultsEntryTheSameObject()
	{
		PluginEntry changed = access.entries().get(0);
		changed.setTitle("lethenon wallet (testnet)".toCharArray());

		access.change(changed);

		assertSame(marked, vault.group.get(0));
		assertEquals("lethenon wallet (testnet)", new String(marked.getTitle()));
	}

	@Test
	@DisplayName("a change to its own entry is stored and marks the vault changed")
	void changesItsOwnEntry()
	{
		PluginEntry changed = access.entries().get(0);
		changed.setTitle("lethenon wallet (testnet)".toCharArray());

		access.change(changed);

		MysticCryptEntryModelBean stored = vault.group.get(0);
		assertEquals("lethenon wallet (testnet)", new String(stored.getTitle()));
		assertEquals(marked.getId(), stored.getId(), "the same entry, in the same place");
		changed.setTitle("changed after it was handed back".toCharArray());
		assertEquals("lethenon wallet (testnet)", new String(stored.getTitle()),
			"the vault keeps a copy");
		assertEquals(1, vault.changes);
	}

	@Test
	@DisplayName("a change leaves the entry's earlier versions with it")
	void aChange_keepsTheEntrysEarlierVersions()
	{
		MysticCryptEntryModelBean first = entry("the first title", Map.of(MARKER, "1"));
		MysticCryptEntryModelBean second = entry("the second title", Map.of(MARKER, "1"));
		marked.setHistory(List.of(first, second));
		PluginEntry changed = access.entries().get(0);
		changed.setTitle("lethenon wallet (testnet)".toCharArray());
		access.change(changed);

		assertEquals(List.of(first, second), marked.getHistory());
	}

	@Test
	@DisplayName("a change leaves alone what the plugin does not see, also when the user changed it after the plugin read the entry (#1092)")
	void aChange_leavesAloneWhatThePluginDoesNotSee()
	{
		PluginEntry changed = access.entries().get(0);
		char[] password = TestPasswords.throwawayChars();
		marked.setPassword(password);
		marked.setUserName("someone".toCharArray());
		marked.setNotes("typed by the user".toCharArray());
		changed.setTitle("lethenon wallet (testnet)".toCharArray());

		access.change(changed);

		assertEquals("lethenon wallet (testnet)", new String(marked.getTitle()));
		assertArrayEquals(password, marked.getPassword(), "the new password was overwritten");
		assertEquals("someone", new String(marked.getUserName()));
		assertEquals("typed by the user", new String(marked.getNotes()));
	}

	@Test
	@DisplayName("a change keeps what the vault knows about an attachment the plugin did not touch, its checksum and path among it (#1092)")
	void aChange_keepsTheChecksumOfAnAttachment()
	{
		FileContentInfo receipt = FileContentInfo.builder().name("receipt.pdf")
			.path("/home/someone").checksum("made up").content(new byte[] { 1, 2, 3 }).build();
		marked.setResources(new ArrayList<>(List.of(receipt)));

		access.change(access.entries().get(0));

		assertEquals(1, marked.getResources().size());
		FileContentInfo kept = marked.getResources().get(0);
		assertEquals("made up", kept.getChecksum());
		assertEquals("/home/someone", kept.getPath());
		assertArrayEquals(new byte[] { 1, 2, 3 }, kept.getContent());
	}

	@Test
	@DisplayName("a changed property and a changed attachment are stored, the others stay as they are, two of one name included (#1092)")
	void aChange_storesWhatIsDifferent()
	{
		marked.setProperties(new ArrayList<>(List.of(new KeyValuePair<>(MARKER, "1"),
			new KeyValuePair<>("note", "the first"), new KeyValuePair<>("note", "the second"))));
		marked.setProtectedPropertyKeys(new LinkedHashSet<>(Set.of("note", "removed long ago")));
		marked.setResources(new ArrayList<>(List.of(attachment("wallet.lethwf", 1),
			attachment("scan.png", 2), attachment("scan.png", 3))));
		PluginEntry changed = access.entries().get(0);
		assertEquals(List.of("wallet.lethwf", "scan.png"), changed.getAttachmentNames());

		changed.setProperty(new EntryProperty("lethenon.mnemonic", "made up", true));
		changed.setAttachment("wallet.lethwf", new byte[] { 9 });
		changed.setAttachment("new.txt", new byte[] { 4 });
		access.change(changed);

		assertEquals(List.of(new KeyValuePair<>(MARKER, "1"),
			new KeyValuePair<>("note", "the first"), new KeyValuePair<>("note", "the second"),
			new KeyValuePair<>("lethenon.mnemonic", "made up")), marked.getProperties());
		assertEquals(Set.of("note", "removed long ago", "lethenon.mnemonic"),
			marked.getProtectedPropertyKeys());
		assertEquals(List.of("wallet.lethwf 9", "scan.png 2", "scan.png 3", "new.txt 4"),
			marked.getResources().stream()
				.map(stored -> stored.getName() + " " + stored.getContent()[0]).toList());
	}

	@Test
	@DisplayName("a property that is no longer protected loses its mark, and one that is removed too (#1092)")
	void aChange_takesTheProtectionOff()
	{
		VaultEntryProperties.replace(marked, Map.of(MARKER, "1", "PIN", "made up", "note", "text"),
			Set.of("PIN", "note"));
		PluginEntry changed = access.entries().get(0);

		changed.setProperty(new EntryProperty("PIN", "made up", false));
		changed.removeProperty("note");
		access.change(changed);

		assertEquals(Set.of(), VaultEntryProperties.protectedNamesOf(marked));
		assertEquals(Map.of(MARKER, "1", "PIN", "made up"), VaultEntryProperties.valuesOf(marked));
	}

	@Test
	@DisplayName("an added entry goes into the root group with an identifier, and marks the vault changed")
	void addsIntoTheRootGroup()
	{
		PluginEntry wallet = newEntry("new wallet", MARKER);
		wallet.setAttachment("wallet.lethwf", new byte[] { 1, 2, 3 });

		access.add(wallet);

		assertEquals(2, vault.root.size());
		MysticCryptEntryModelBean added = vault.root.get(1);
		assertEquals(wallet.getId(), added.getId());
		assertEquals("new wallet", new String(added.getTitle()));
		assertEquals("wallet.lethwf", added.getResources().get(0).getName());
		assertArrayEquals(new byte[] { 1, 2, 3 }, added.getResources().get(0).getContent());
		assertEquals(1, vault.changes);
		assertEquals(2, access.entries().size());
	}

	@Test
	@DisplayName("an entry whose identifier the vault already has is not added, not even a foreign one's (#1092)")
	void doesNotAddAnIdentifierTwice()
	{
		PluginEntry again = access.entries().get(0);
		PluginEntry foreignId = new PluginEntry(foreign.getId());
		foreignId.setProperty(new EntryProperty(MARKER, "1", false));

		assertThrows(VaultAccessRefusedException.class, () -> access.add(again));
		assertThrows(VaultAccessRefusedException.class, () -> access.add(foreignId));

		assertEquals(List.of(foreign), vault.root);
		assertEquals(0, vault.changes);
	}

	@Test
	@DisplayName("an entry without the plugin's marker is not added")
	void doesNotAddAnEntryWithoutItsMarker()
	{
		assertThrows(VaultAccessRefusedException.class,
			() -> access.add(newEntry("no marker", "note")));

		assertEquals(1, vault.root.size());
		assertEquals(0, vault.changes);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("vaultsThatRefuse")
	@DisplayName("adding, changing and removing are refused with the reason, and the vault stays as it was")
	void refusesWhenTheVaultMayNotBeWritten(final String state,
		final Consumer<HandheldVaultState> make, final String reason)
	{
		make.accept(vault);
		PluginEntry changed = new PluginEntry(marked.getId());
		changed.setTitle("changed".toCharArray());
		changed.setProperty(new EntryProperty(MARKER, "1", false));

		VaultAccessRefusedException adding = assertThrows(VaultAccessRefusedException.class,
			() -> access.add(newEntry("new", MARKER)));
		assertThrows(VaultAccessRefusedException.class, () -> access.change(changed));
		assertThrows(VaultAccessRefusedException.class, () -> access.remove(marked.getId()));

		assertTrue(adding.getMessage().contains(reason), adding.getMessage());
		assertEquals(1, vault.root.size());
		assertEquals("my wallet", new String(marked.getTitle()));
		assertTrue(vault.group.contains(marked));
		assertEquals(0, vault.changes);
	}

	static Stream<Arguments> vaultsThatRefuse()
	{
		return Stream.of(
			Arguments.of("no vault open", (Consumer<HandheldVaultState>)state -> state.open = false,
				"no vault is open"),
			Arguments.of("the vault is locked",
				(Consumer<HandheldVaultState>)state -> state.unlocked = false, "locked"),
			Arguments.of("the vault is read-only",
				(Consumer<HandheldVaultState>)state -> state.readOnlyReason = "written by 9.0",
				"written by 9.0"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("vaultsThatRefuse")
	@DisplayName("a closed or locked vault reads as no entries; a read-only one can still be read")
	void readsNothingWhileUnavailable(final String state, final Consumer<HandheldVaultState> make,
		final String reason)
	{
		make.accept(vault);

		boolean readable = vault.open && vault.unlocked;
		assertEquals(readable, access.isAvailable());
		assertEquals(readable ? 1 : 0, access.entries().size());
	}

	@Test
	@DisplayName("removing its own entry takes it out of the vault and marks the vault changed")
	void removesItsOwnEntry()
	{
		access.remove(marked.getId());

		assertFalse(vault.group.contains(marked));
		assertEquals(1, vault.changes);
	}

	private static FileContentInfo attachment(final String name, final int content)
	{
		return FileContentInfo.builder().name(name).content(new byte[] { (byte)content }).build();
	}

	private static PluginEntry newEntry(final String title, final String propertyName)
	{
		PluginEntry entry = new PluginEntry();
		entry.setTitle(title.toCharArray());
		entry.setProperty(new EntryProperty(propertyName, "1", false));
		return entry;
	}

	private static MysticCryptEntryModelBean entry(final String title,
		final Map<String, String> properties)
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().id(UUID.randomUUID())
			.title(title.toCharArray()).build();
		VaultEntryProperties.replace(entry, properties, Set.of());
		return entry;
	}
}
