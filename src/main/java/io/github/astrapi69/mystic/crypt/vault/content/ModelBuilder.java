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
package io.github.astrapi69.mystic.crypt.vault.content;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.keepass.KeePassIcons;
import io.github.astrapi69.mystic.crypt.keepass.KeePassTreeConverter;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * Builds today's application model from a 9.0 document (docs/vault-content-9.0.md, section 4, read
 * backwards). Groups get the node ids 1, 2, 3 in the order of the document's {@code groups}; a
 * group's entries are the entries that name it, in document order; the history versions of an entry
 * carry the entry's id (decision 8). What the objects have no place for is listed by
 * {@link #notCarried()}.
 */
final class ModelBuilder
{

	private static final String NOT_CARRIED_IDENTITY = "the vault id, the ids and the last-move "
		+ "times of groups and entries";

	private final VaultDocument document;

	private final Map<String, byte[]> blobs;

	private final Map<String, AttachmentInfo> attachmentsById = new HashMap<>();

	private final List<byte[]> cloned = new ArrayList<>();

	private final List<char[]> clonedCharacters = new ArrayList<>();

	ModelBuilder(final VaultDocument document, final Map<String, byte[]> blobs)
	{
		this.document = document;
		this.blobs = blobs;
		for (AttachmentInfo attachment : document.attachments())
		{
			attachmentsById.put(attachment.id(), attachment);
		}
	}

	/**
	 * The byte arrays this builder cloned from the blobs, for the caller to wipe and for the
	 * failure path of {@link #build}.
	 */
	List<byte[]> cloned()
	{
		return cloned;
	}

	/**
	 * The character arrays this builder cloned for the beans, which {@link #build} overwrites on a
	 * failure.
	 */
	List<char[]> clonedCharacters()
	{
		return clonedCharacters;
	}

	ApplicationModelBean build(final MasterPwFileModelBean signIn)
	{
		try
		{
			return buildModel(signIn);
		}
		catch (RuntimeException e)
		{
			for (byte[] clone : cloned)
			{
				Arrays.fill(clone, (byte)0);
			}
			for (char[] clone : clonedCharacters)
			{
				Arrays.fill(clone, '\0');
			}
			throw e;
		}
	}

	private ApplicationModelBean buildModel(final MasterPwFileModelBean signIn)
	{
		Map<String, Long> nodeIds = new LinkedHashMap<>();
		long counter = 0;
		for (VaultGroup group : document.groups())
		{
			nodeIds.put(group.id(), ++counter);
		}
		checkReferences(nodeIds);
		Map<String, Set<Long>> childrenOf = childrenOf(nodeIds);
		Map<String, List<MysticCryptEntryModelBean>> entriesOf = entriesOf();
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> nodes = new LinkedHashMap<>();
		for (VaultGroup group : document.groups())
		{
			Long nodeId = nodeIds.get(group.id());
			GenericTreeElement<List<MysticCryptEntryModelBean>> element = elementOf(group,
				entriesOf.getOrDefault(group.id(), new ArrayList<>()));
			nodes.put(nodeId,
				TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
					.id(nodeId)
					.parentId(group.parentId() == null ? null : nodeIds.get(group.parentId()))
					.childrenIds(childrenOf.getOrDefault(group.id(), new LinkedHashSet<>()))
					.displayValue(group.name()).value(element).leaf(group.leaf()).build());
		}
		return ApplicationModelBean.builder().masterPwFileModelBean(signIn).rootTreeAsMap(nodes)
			.lastId(counter == 0 ? null : counter).build();
	}

	/**
	 * Fails closed on a document the reader did not validate: an entry whose group does not exist
	 * and a group whose parent does not exist would be dropped or made a root by the maps below.
	 */
	private void checkReferences(final Map<String, Long> nodeIds)
	{
		for (VaultGroup group : document.groups())
		{
			if (group.parentId() != null && !nodeIds.containsKey(group.parentId()))
			{
				throw new VaultMappingException("the group " + group.id() + " names the parent "
					+ group.parentId() + ", which is no group of the document");
			}
		}
		for (VaultEntry entry : document.entries())
		{
			if (!nodeIds.containsKey(entry.groupId()))
			{
				throw new VaultMappingException("the entry " + entry.id() + " names the group "
					+ entry.groupId() + ", which is no group of the document");
			}
		}
	}

	private Map<String, Set<Long>> childrenOf(final Map<String, Long> nodeIds)
	{
		Map<String, Set<Long>> children = new HashMap<>();
		for (VaultGroup group : document.groups())
		{
			if (group.parentId() != null)
			{
				children.computeIfAbsent(group.parentId(), parent -> new LinkedHashSet<>())
					.add(nodeIds.get(group.id()));
			}
		}
		return children;
	}

	private Map<String, List<MysticCryptEntryModelBean>> entriesOf()
	{
		Map<String, List<MysticCryptEntryModelBean>> entries = new HashMap<>();
		for (VaultEntry entry : document.entries())
		{
			entries.computeIfAbsent(entry.groupId(), group -> new ArrayList<>()).add(beanOf(entry));
		}
		return entries;
	}

	private GenericTreeElement<List<MysticCryptEntryModelBean>> elementOf(final VaultGroup group,
		final List<MysticCryptEntryModelBean> entries)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name(group.name()).leaf(group.leaf())
			.build();
		element.setDefaultContent(entries);
		Map<String, Object> properties = element.getProperties();
		if (group.keepassUuid() != null)
		{
			properties.put(KeePassTreeConverter.KEEPASS_UUID_PROPERTY,
				UUID.fromString(group.keepassUuid()));
		}
		if (group.iconIndex() != null)
		{
			properties.put(KeePassTreeConverter.KEEPASS_ICON_INDEX_PROPERTY, group.iconIndex());
			element.setIconPath(KeePassIcons.pathOf(group.iconIndex()));
			element.setWithText(true);
		}
		if (group.recycleBin() != null)
		{
			properties.put(KeePassTreeConverter.KEEPASS_RECYCLE_BIN_PROPERTY, group.recycleBin());
		}
		putTime(properties, KeePassTreeConverter.KEEPASS_CREATION_TIME_PROPERTY,
			group.creationTime());
		putTime(properties, KeePassTreeConverter.KEEPASS_LAST_MODIFICATION_TIME_PROPERTY,
			group.lastModificationTime());
		putTime(properties, KeePassTreeConverter.KEEPASS_LAST_ACCESS_TIME_PROPERTY,
			group.lastAccessTime());
		putTime(properties, KeePassTreeConverter.KEEPASS_EXPIRY_TIME_PROPERTY, group.expiryTime());
		if (group.expires() != null)
		{
			properties.put(KeePassTreeConverter.KEEPASS_EXPIRES_PROPERTY, group.expires());
		}
		return element;
	}

	private static void putTime(final Map<String, Object> properties, final String key,
		final Instant time)
	{
		if (time != null)
		{
			properties.put(key, time.toString());
		}
	}

	private MysticCryptEntryModelBean beanOf(final VaultEntry entry)
	{
		UUID id = UUID.fromString(entry.id());
		MysticCryptEntryModelBean bean = beanOf(entry.content(), id);
		List<MysticCryptEntryModelBean> history = new ArrayList<>();
		for (EntryContent version : entry.history())
		{
			history.add(beanOf(version, id));
		}
		bean.setHistory(history);
		return bean;
	}

	private MysticCryptEntryModelBean beanOf(final EntryContent content, final UUID id)
	{
		Instant expiry = content.expiryTime();
		MysticCryptEntryModelBean bean = MysticCryptEntryModelBean.builder().id(id)
			.title(chars(content.title())).userName(chars(content.userName()))
			.password(chars(content.password())).url(chars(content.url()))
			.notes(chars(content.notes())).expirable(Boolean.TRUE.equals(content.expires()))
			.expires(expiry == null
				? null
				: LocalDateTime.ofInstant(expiry, ZoneOffset.UTC).toLocalDate())
			.preciseExpiryTime(offsetOf(expiry)).creationTime(offsetOf(content.creationTime()))
			.lastAccessTime(offsetOf(content.lastAccessTime()))
			.lastModificationTime(offsetOf(content.lastModificationTime()))
			.keePassIconIndex(content.iconIndex()).resources(resourcesOf(content))
			.properties(propertiesOf(content)).build();
		bean.setProtectedPropertyKeys(protectedKeysOf(content));
		return bean;
	}

	private List<FileContentInfo> resourcesOf(final EntryContent content)
	{
		List<FileContentInfo> resources = new ArrayList<>();
		for (String attachmentId : content.attachmentIds())
		{
			AttachmentInfo info = attachmentsById.get(attachmentId);
			byte[] bytes = blobs.get(attachmentId);
			if (info == null || bytes == null)
			{
				throw new VaultMappingException("the attachment " + attachmentId
					+ " has no index element or no bytes; the document cannot be mapped");
			}
			byte[] copy = bytes.clone();
			cloned.add(copy);
			resources.add(FileContentInfo.builder().name(info.name()).content(copy).build());
		}
		return resources;
	}

	private static List<KeyValuePair<String, String>> propertiesOf(final EntryContent content)
	{
		List<KeyValuePair<String, String>> properties = new ArrayList<>();
		for (CustomField field : content.customFields())
		{
			properties.add(KeyValuePair.<String, String> builder().key(field.name())
				.value(field.value()).build());
		}
		return properties;
	}

	private static Set<String> protectedKeysOf(final EntryContent content)
	{
		Set<String> keys = new LinkedHashSet<>();
		for (CustomField field : content.customFields())
		{
			if (field.protectedValue())
			{
				keys.add(field.name());
			}
		}
		return keys;
	}

	private static OffsetDateTime offsetOf(final Instant time)
	{
		return time == null ? null : time.atOffset(ZoneOffset.UTC);
	}

	private char[] chars(final char[] source)
	{
		if (source == null)
		{
			return null;
		}
		char[] copy = source.clone();
		clonedCharacters.add(copy);
		return copy;
	}

	/**
	 * Names what the document holds and today's objects cannot.
	 *
	 * @return one fact per line, never null
	 */
	List<String> notCarried()
	{
		List<String> facts = new ArrayList<>();
		facts.add(NOT_CARRIED_IDENTITY);
		if (!document.tombstones().isEmpty())
		{
			facts.add("tombstones: " + document.tombstones().size());
		}
		if (!document.approvedPlugins().isEmpty())
		{
			facts.add("approved plugins: " + document.approvedPlugins().size());
		}
		int mixed = fieldsOfMixedProtection();
		if (mixed > 0)
		{
			facts.add("custom field names of the same name with different protection: " + mixed
				+ "; the model protects by name, so all fields of such a name are protected");
		}
		int extra = extraMembersOf(document);
		if (extra > 0)
		{
			facts.add("extensions and unknown members: " + extra);
		}
		return facts;
	}

	private int fieldsOfMixedProtection()
	{
		int count = 0;
		for (VaultEntry entry : document.entries())
		{
			count += mixedNamesOf(entry.content());
			for (EntryContent version : entry.history())
			{
				count += mixedNamesOf(version);
			}
		}
		return count;
	}

	private static int mixedNamesOf(final EntryContent content)
	{
		Map<String, Boolean> protection = new HashMap<>();
		Set<String> mixed = new LinkedHashSet<>();
		for (CustomField field : content.customFields())
		{
			Boolean before = protection.put(field.name(), field.protectedValue());
			if (before != null && before != field.protectedValue())
			{
				mixed.add(field.name());
			}
		}
		return mixed.size();
	}

	private static int extraMembersOf(final VaultDocument document)
	{
		int count = countOf(document.extensions() != null, document.additionalMembers().size());
		for (VaultGroup group : document.groups())
		{
			count += countOf(group.extensions() != null, group.additionalMembers().size());
		}
		for (VaultEntry entry : document.entries())
		{
			count += contentExtras(entry.content());
			for (EntryContent version : entry.history())
			{
				count += contentExtras(version);
			}
		}
		for (AttachmentInfo attachment : document.attachments())
		{
			count += countOf(attachment.extensions() != null, attachment.additionalMembers().size())
				+ (attachment.contentType() != null ? 1 : 0);
		}
		return count;
	}

	private static int contentExtras(final EntryContent content)
	{
		int count = countOf(content.extensions() != null, content.additionalMembers().size());
		for (CustomField field : content.customFields())
		{
			count += field.additionalMembers().size();
		}
		return count;
	}

	private static int countOf(final boolean extensions, final int additional)
	{
		return (extensions ? 1 : 0) + additional;
	}
}
