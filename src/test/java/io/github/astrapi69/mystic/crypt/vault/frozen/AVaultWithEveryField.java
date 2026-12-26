/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.vault.frozen;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.collection.pair.KeySetPair;
import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A model in which every field a vault stores has a value of its own, so that a field the frozen
 * copies or the converter miss is missing from what comes out
 */
final class AVaultWithEveryField
{

	private AVaultWithEveryField()
	{
	}

	/** The model; {@code FrozenCopiesHoldEveryStoredFieldTest} holds that no field is left out */
	static ApplicationModelBean model()
	{
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = node();
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> tree = new LinkedHashMap<>();
		tree.put(root.getId(), root);
		Map<Long, List<MysticCryptEntryModelBean>> entriesOfNodes = new LinkedHashMap<>();
		entriesOfNodes.put(4L, listOf(entry(5, "kept beside the tree")));
		ApplicationModelBean model = new ApplicationModelBean();
		model.setMasterPwFileModelBean(signIn());
		model.setRootTreeAsMap(tree);
		model.setDataOfNodes(entriesOfNodes);
		model.setShowSplash(true);
		model.setSignedIn(true);
		model.setDirty(true);
		model.setLastId(7L);
		model.setFormatVersion(2);
		return model;
	}

	static MasterPwFileModelBean signIn()
	{
		MasterPwFileModelBean signIn = new MasterPwFileModelBean();
		signIn.setApplicationFileInfo(file(new FileInfo(), "vault.mcrdb"));
		signIn.setSelectedApplicationFilePath("/home/someone/vault.mcrdb");
		signIn.setApplicationFilePaths(listOf("", "/home/someone/other.mcrdb"));
		signIn.setKeyFileInfo(file(new FileInfo(), "private.pem"));
		signIn.setSelectedKeyFilePath("/home/someone/private.pem");
		signIn.setKeyFilePaths(listOf("", "/home/someone/other.pem"));
		signIn.setMinPasswordLength(6);
		signIn.setShowMasterPw(true);
		signIn.setWithKeyFile(true);
		signIn.setNewApplicationFile(true);
		signIn.setWithMasterPw(true);
		return signIn;
	}

	static TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node()
	{
		TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node = new TreeIdNode<>();
		node.setId(4L);
		node.setParentId(3L);
		node.setChildrenIds(new LinkedHashSet<>(List.of(8L, 6L)));
		node.setDisplayValue("shown as");
		node.setValue(group());
		node.setLeaf(true);
		return node;
	}

	static GenericTreeElement<List<MysticCryptEntryModelBean>> group()
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> group = new GenericTreeElement<>();
		group.setProperties(new LinkedHashMap<>());
		group.setDefaultContent(listOf(entry(1, "the bank"), entry(2, "the mail")));
		group.getProperties().put("keepass.uuid", new UUID(8L, 9L));
		group.setName("named");
		group.setLeaf(true);
		group.setWithText(true);
		group.setIconPath("icons/folder.png");
		group.setSelectedIconPath("icons/folder-open.png");
		return group;
	}

	static MysticCryptEntryModelBean entry(final int number, final String title)
	{
		MysticCryptEntryModelBean entry = new MysticCryptEntryModelBean();
		entry.setId(new UUID(3L, number));
		entry.setTitle(title.toCharArray());
		entry.setUserName(("holder " + number).toCharArray());
		entry.setPassword(TestPasswords.throwawayChars());
		entry.setRepeat(TestPasswords.throwawayChars());
		entry.setUrl(("https://example.org/" + number).toCharArray());
		entry.setNotes("Gr\u00fc\u00dfe\nand a second line".toCharArray());
		entry.setExpirable(true);
		entry.setExpires(LocalDate.of(2030, 1, number));
		entry.setIcon("icons/key.png");
		entry.setPreciseExpiryTime(time(1, number));
		entry.setCreationTime(time(2, number));
		entry.setLastAccessTime(time(3, number));
		entry.setLastModificationTime(time(4, number));
		entry.setKeePassIconIndex(20 + number);
		entry.setShowPassword(true);
		entry.setResources(listOf(attachment()));
		entry.setProperties(listOf(property()));
		entry.setDateTimesOfModification(modificationTimes(number));
		entry.setHistory(listOf(earlier(number)));
		entry.setProtectedPropertyKeys(new LinkedHashSet<>(Set.of("TOTP seed")));
		return entry;
	}

	private static MysticCryptEntryModelBean earlier(final int number)
	{
		MysticCryptEntryModelBean earlier = new MysticCryptEntryModelBean();
		earlier.setId(new UUID(3L, number));
		earlier.setTitle("an earlier title".toCharArray());
		return earlier;
	}

	static FileContentInfo attachment()
	{
		FileContentInfo attachment = file(new FileContentInfo(), "codes.txt");
		attachment.setChecksum("a checksum");
		attachment.setContent("the recovery codes".getBytes(StandardCharsets.UTF_8));
		return attachment;
	}

	private static <F extends FileInfo> F file(final F file, final String name)
	{
		file.setName(name);
		file.setPath("/home/someone");
		file.setDirectory(true);
		return file;
	}

	static KeyValuePair<String, String> property()
	{
		KeyValuePair<String, String> property = new KeyValuePair<>();
		property.setKey("TOTP seed");
		property.setValue("JBSWY3DPEHPK3PXP");
		return property;
	}

	private static KeySetPair<String, OffsetDateTime> modificationTimes(final int number)
	{
		KeySetPair<String, OffsetDateTime> times = new KeySetPair<>();
		times.setKey("title");
		times.setValues(new LinkedHashSet<>(List.of(time(6, number), time(5, number))));
		return times;
	}

	private static OffsetDateTime time(final int month, final int day)
	{
		return OffsetDateTime.parse("2024-0" + month + "-0" + day + "T07:08:09+02:00");
	}

	@SafeVarargs
	private static <T> List<T> listOf(final T... items)
	{
		return new ArrayList<>(List.of(items));
	}
}
