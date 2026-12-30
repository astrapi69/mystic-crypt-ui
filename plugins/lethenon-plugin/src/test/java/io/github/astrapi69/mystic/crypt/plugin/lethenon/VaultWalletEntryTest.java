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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryAttachments;
import io.github.astrapi69.mystic.crypt.panel.dbtree.VaultEntryProperties;

/**
 * The wallet's properties survive the move into the vault's entry model and back, with their
 * protection flag: the words are protected, the network is not. What an action reads out of the
 * entry is overwritten when the action ends (lethenon#311).
 */
class VaultWalletEntryTest
{

	/** Stands in for the 24 words; two are enough to see the buffer overwritten */
	private static final String KEPT = "abandon zoo";

	@Test
	@DisplayName("a protected words property keeps its protection in the vault's entry model")
	void theProtectionOfTheWordsSurvivesTheMoveIntoTheEntry()
	{
		WalletEntry wallet = WalletEntry.empty();
		WalletInVault.store(wallet, "abandon zoo".toCharArray(), WordsChoice.STORE_IN_VAULT);
		wallet.setProperty(WalletEntry.NETWORK, "testnet".toCharArray(), false);
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();

		VaultWalletEntry.write(wallet, entry);
		WalletEntry back = VaultWalletEntry.read(entry);

		assertTrue(back.hasProperty(WalletInVault.MNEMONIC));
		assertTrue(back.isProtected(WalletInVault.MNEMONIC), "the words must stay protected");
		assertFalse(back.isProtected(WalletEntry.NETWORK), "the network is a plain hint");
		assertEquals("testnet", back.textOf(WalletEntry.NETWORK));
	}

	@Test
	@DisplayName("the sealed wallet travels as the attachment wallet.lethwf, beside the entry's other attachments")
	void theSealedWalletTravelsAsItsOwnAttachment()
	{
		char[] password = ThrowawayPasswords.next();
		try (CreatedWallet created = WalletVault.create("testnet", password))
		{
			MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
			entry.getResources().add(FileContentInfo.builder().name("receipt.pdf")
				.content(new byte[] { 1, 2, 3 }).build());

			VaultWalletEntry.write(created.entry(), entry);
			WalletEntry back = VaultWalletEntry.read(entry);

			assertArrayEquals(created.entry().sealed(),
				VaultEntryAttachments.contentOf(entry, WalletVault.ATTACHMENT).orElseThrow());
			assertArrayEquals(created.entry().sealed(), back.sealed());
			assertTrue(WalletVault.isWallet(back));
			assertEquals(2, entry.getResources().size(), "the other attachment stays");
			assertEquals("lethenon wallet (testnet)", new String(entry.getTitle()),
				"people read the title, the plugin reads the marker");
		}
	}

	@Test
	@DisplayName("what an action read from the entry is overwritten when the action ends")
	void whatAnActionRead_isOverwritten()
	{
		MysticCryptEntryModelBean entry = entryKeepingWords();

		char[] read = VaultWalletEntry.reading(entry, wallet -> {
			assertEquals(KEPT, wallet.textOf(WalletInVault.MNEMONIC));
			return wallet.protectedBuffer(WalletInVault.MNEMONIC);
		});

		assertArrayEquals(new char[KEPT.length()], read);
		assertEquals(KEPT, wordsKeptIn(entry), "the entry itself keeps its words");
	}

	@Test
	@DisplayName("what an action read from the entry is overwritten when the action fails, too")
	void whatAFailedActionRead_isOverwritten()
	{
		MysticCryptEntryModelBean entry = entryKeepingWords();
		AtomicReference<char[]> read = new AtomicReference<>();

		assertThrows(IOException.class, () -> VaultWalletEntry.reading(entry, wallet -> {
			read.set(wallet.protectedBuffer(WalletInVault.MNEMONIC));
			throw new IOException("the disk is full");
		}));

		assertArrayEquals(new char[KEPT.length()], read.get());
	}

	@Test
	@DisplayName("a change reaches the entry, and the copy it worked on is overwritten")
	void aChange_reachesTheEntry_andItsCopyIsOverwritten()
	{
		MysticCryptEntryModelBean entry = entryKeepingWords();
		AtomicReference<char[]> read = new AtomicReference<>();

		VaultWalletEntry.change(entry, wallet -> {
			read.set(wallet.protectedBuffer(WalletInVault.MNEMONIC));
			wallet.setProperty(WalletEntry.NETWORK, "mainnet".toCharArray(), false);
		});

		assertEquals("mainnet", VaultEntryProperties.valuesOf(entry).get(WalletEntry.NETWORK));
		assertEquals(KEPT, wordsKeptIn(entry), "a change of something else keeps the words");
		assertArrayEquals(new char[KEPT.length()], read.get());
	}

	@Test
	@DisplayName("a change that fails leaves the entry as it was, and its copy is overwritten")
	void aFailedChange_leavesTheEntry_andItsCopyIsOverwritten()
	{
		MysticCryptEntryModelBean entry = entryKeepingWords();
		AtomicReference<char[]> read = new AtomicReference<>();

		assertThrows(IllegalStateException.class, () -> VaultWalletEntry.change(entry, wallet -> {
			read.set(wallet.protectedBuffer(WalletInVault.MNEMONIC));
			wallet.setProperty(WalletEntry.NETWORK, "mainnet".toCharArray(), false);
			throw new IllegalStateException("nothing was replaced");
		}));

		assertEquals("testnet", VaultEntryProperties.valuesOf(entry).get(WalletEntry.NETWORK));
		assertArrayEquals(new char[KEPT.length()], read.get());
	}

	@Test
	@DisplayName("a change of the wallet keeps the title a person gave its entry")
	void aChange_keepsTheTitleAPersonGave()
	{
		MysticCryptEntryModelBean entry = sealedWallet("testnet");
		entry.setTitle("My savings".toCharArray());

		VaultWalletEntry.change(entry, WalletInVault::remove);

		assertEquals("My savings", new String(entry.getTitle()));
	}

	@Test
	@DisplayName("a change of the network reaches the title the plugin gave, not one a person gave")
	void aNewNetwork_reachesOnlyTheTitleThePluginGave()
	{
		MysticCryptEntryModelBean untouched = sealedWallet("testnet");
		MysticCryptEntryModelBean renamed = sealedWallet("testnet");
		renamed.setTitle("My savings".toCharArray());

		for (MysticCryptEntryModelBean entry : List.of(untouched, renamed))
		{
			VaultWalletEntry.change(entry,
				wallet -> wallet.setProperty(WalletEntry.NETWORK, "mainnet".toCharArray(), false));
		}

		assertEquals("lethenon wallet (mainnet)", new String(untouched.getTitle()));
		assertEquals("My savings", new String(renamed.getTitle()));
	}

	@Test
	@DisplayName("a wallet's entry whose title was emptied gets one again")
	void anEmptyTitle_isFilled()
	{
		MysticCryptEntryModelBean entry = sealedWallet("testnet");
		entry.setTitle(new char[0]);

		VaultWalletEntry.change(entry, WalletInVault::remove);

		assertEquals("lethenon wallet (testnet)", new String(entry.getTitle()));
	}

	private static MysticCryptEntryModelBean sealedWallet(final String network)
	{
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		try (CreatedWallet created = WalletVault.create(network, ThrowawayPasswords.next()))
		{
			VaultWalletEntry.write(created.entry(), entry);
		}
		return entry;
	}

	private static String wordsKeptIn(final MysticCryptEntryModelBean entry)
	{
		return VaultEntryProperties.valuesOf(entry).get(WalletInVault.MNEMONIC);
	}

	private static MysticCryptEntryModelBean entryKeepingWords()
	{
		WalletEntry wallet = WalletEntry.newEntry("testnet");
		WalletInVault.store(wallet, KEPT.toCharArray(), WordsChoice.STORE_IN_VAULT);
		MysticCryptEntryModelBean entry = MysticCryptEntryModelBean.builder().build();
		VaultWalletEntry.write(wallet, entry);
		return entry;
	}
}
