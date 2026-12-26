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

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

import io.github.astrapi69.collection.pair.KeySetPair;
import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Turns the frozen copies an old vault was read into into the application's model (#866). This is
 * the one place that knows both, so a change of the model ends here and not in the old format.
 * <p>
 * The model is the one the vault's xml describes: what the xml does not hold stays null, and what
 * it refers to twice is one object in the model as well. The characters and the attachments' bytes
 * are handed over, not copied, so no second copy of a secret is left to overwrite.
 */
public final class FrozenVaultConverter
{

	/** The copies that were converted already, each with what it became */
	private final Map<Object, Object> converted = new IdentityHashMap<>();

	private FrozenVaultConverter()
	{
	}

	/**
	 * The application's model of an old vault
	 *
	 * @param vault
	 *            what the vault was read into, or null
	 * @return the model, or null for null
	 */
	public static ApplicationModelBean toModel(final FrozenVault vault)
	{
		return new FrozenVaultConverter().vault(vault);
	}

	private ApplicationModelBean vault(final FrozenVault vault)
	{
		return once(vault, ApplicationModelBean::new, (from, to) -> {
			to.setMasterPwFileModelBean(signIn(from.masterPwFileModelBean));
			to.setRootTreeAsMap(map(from.rootTreeAsMap, this::node));
			to.setDataOfNodes(map(from.dataOfNodes, this::entries));
			to.setShowSplash(from.showSplash);
			to.setSignedIn(from.signedIn);
			to.setDirty(from.dirty);
			to.setLastId(from.lastId);
			to.setFormatVersion(from.formatVersion);
		});
	}

	private MasterPwFileModelBean signIn(final FrozenSignIn signIn)
	{
		return once(signIn, MasterPwFileModelBean::new, (from, to) -> {
			to.setApplicationFileInfo(file(from.applicationFileInfo));
			to.setSelectedApplicationFilePath(from.selectedApplicationFilePath);
			to.setApplicationFilePaths(from.applicationFilePaths);
			to.setKeyFileInfo(file(from.keyFileInfo));
			to.setSelectedKeyFilePath(from.selectedKeyFilePath);
			to.setKeyFilePaths(from.keyFilePaths);
			to.setMinPasswordLength(from.minPasswordLength);
			to.setShowMasterPw(from.showMasterPw);
			to.setWithKeyFile(from.withKeyFile);
			to.setNewApplicationFile(from.newApplicationFile);
			to.setWithMasterPw(from.withMasterPw);
		});
	}

	private FileInfo file(final FrozenFile file)
	{
		return once(file, FileInfo::new, FrozenVaultConverter::fillTheFile);
	}

	private static void fillTheFile(final FrozenFile from, final FileInfo to)
	{
		to.setName(from.name);
		to.setPath(from.path);
		to.setDirectory(from.directory);
	}

	private TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node(
		final FrozenTreeNode node)
	{
		return once(node,
			TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>::new,
			(from, to) -> {
				to.setId(from.id);
				to.setParentId(from.parentId);
				to.setChildrenIds(from.childrenIds);
				to.setDisplayValue(from.displayValue);
				to.setValue(group(from.value));
				to.setLeaf(from.leaf);
			});
	}

	private GenericTreeElement<List<MysticCryptEntryModelBean>> group(final FrozenTreeElement group)
	{
		return once(group, GenericTreeElement<List<MysticCryptEntryModelBean>>::new, (from, to) -> {
			to.setProperties(map(from.properties, this::propertyOfAGroup));
			to.setName(from.name);
			to.setLeaf(from.leaf);
			to.setWithText(from.withText);
			to.setIconPath(from.iconPath);
			to.setSelectedIconPath(from.selectedIconPath);
		});
	}

	/**
	 * What a group holds under a name: the list of its entries, or a value of the JDK that an
	 * import kept. A copy of any type a vault names becomes that type, as the application's own
	 * reader builds it wherever it stands, so no copy is left in the model
	 *
	 * @param value
	 *            the value as it was read
	 * @return the value for the model
	 */
	private Object propertyOfAGroup(final Object value)
	{
		return switch (value)
		{
			case List<?> list -> list(list, this::propertyOfAGroup);
			case FrozenEntry entry -> entry(entry);
			case FrozenProperty property -> property(property);
			case FrozenAttachment attachment -> attachment(attachment);
			case FrozenTreeElement group -> group(group);
			case FrozenTreeNode node -> node(node);
			case FrozenVault vault -> vault(vault);
			case null, default -> value;
		};
	}

	private List<MysticCryptEntryModelBean> entries(final List<FrozenEntry> entries)
	{
		return list(entries, this::entry);
	}

	private MysticCryptEntryModelBean entry(final FrozenEntry entry)
	{
		return once(entry, MysticCryptEntryModelBean::new, (from, to) -> {
			to.setId(from.id);
			to.setTitle(from.title);
			to.setUserName(from.userName);
			to.setPassword(from.password);
			to.setRepeat(from.repeat);
			to.setUrl(from.url);
			to.setNotes(from.notes);
			to.setExpirable(from.expirable);
			to.setExpires(from.expires);
			to.setIcon(from.icon);
			to.setPreciseExpiryTime(from.preciseExpiryTime);
			to.setCreationTime(from.creationTime);
			to.setLastAccessTime(from.lastAccessTime);
			to.setLastModificationTime(from.lastModificationTime);
			to.setKeePassIconIndex(from.keePassIconIndex);
			to.setShowPassword(from.showPassword);
			to.setResources(list(from.resources, this::attachment));
			to.setProperties(list(from.properties, this::property));
			to.setDateTimesOfModification(modificationTimes(from.dateTimesOfModification));
			to.setHistory(entries(from.history));
			to.setProtectedPropertyKeys(from.protectedPropertyKeys);
		});
	}

	private FileContentInfo attachment(final FrozenAttachment attachment)
	{
		return once(attachment, FileContentInfo::new, (from, to) -> {
			fillTheFile(from, to);
			to.setChecksum(from.checksum);
			to.setContent(from.content);
		});
	}

	private KeyValuePair<String, String> property(final FrozenProperty property)
	{
		return once(property, KeyValuePair<String, String>::new, (from, to) -> {
			to.setKey(from.key);
			to.setValue(from.value);
		});
	}

	private KeySetPair<String, OffsetDateTime> modificationTimes(
		final FrozenModificationTimes times)
	{
		return once(times, KeySetPair<String, OffsetDateTime>::new, (from, to) -> {
			to.setKey(from.key);
			to.setValues(from.values);
		});
	}

	private <S, T> List<T> list(final List<S> source, final Function<S, T> each)
	{
		return once(source, ArrayList<T>::new,
			(from, to) -> from.forEach(item -> to.add(each.apply(item))));
	}

	private <K, S, T> Map<K, T> map(final Map<K, S> source, final Function<S, T> each)
	{
		return once(source, LinkedHashMap<K, T>::new,
			(from, to) -> from.forEach((key, value) -> to.put(key, each.apply(value))));
	}

	/**
	 * Converts a copy the first time it is met, and gives back the same object every time after
	 *
	 * @param copy
	 *            what was read, or null
	 * @param empty
	 *            makes the object of the model
	 * @param fill
	 *            fills it from the copy
	 * @return the object of the model, or null for null
	 */
	@SuppressWarnings("unchecked")
	private <S, M, T extends M> M once(final S copy, final Supplier<T> empty,
		final BiConsumer<S, T> fill)
	{
		if (copy == null)
		{
			return null;
		}
		if (converted.containsKey(copy))
		{
			// each copy is converted by one method, so what it became has that method's type
			return (M)converted.get(copy);
		}
		T model = empty.get();
		converted.put(copy, model);
		fill.accept(copy, model);
		return model;
	}
}
